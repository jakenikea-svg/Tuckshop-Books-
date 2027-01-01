package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.local.AuditLogEntity
import zw.tuckshopbooks.data.local.CashSessionEntity
import zw.tuckshopbooks.data.local.CustomerEntity
import zw.tuckshopbooks.data.local.DebtPaymentEntity
import zw.tuckshopbooks.data.local.ExpenseEntity
import zw.tuckshopbooks.data.local.PaymentEntity
import zw.tuckshopbooks.data.local.ProductEntity
import zw.tuckshopbooks.data.local.SaleEntity
import zw.tuckshopbooks.data.local.SaleItemEntity
import zw.tuckshopbooks.data.local.ShopEntity
import zw.tuckshopbooks.data.local.StockCountEntity
import zw.tuckshopbooks.data.local.StockMovementEntity
import zw.tuckshopbooks.data.local.StockSessionEntity
import zw.tuckshopbooks.data.local.SyncQueueEntity
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.local.UserEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.model.SessionStatus
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.data.prefs.AppPreferences
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

data class CartLine(
    val product: ProductEntity,
    val quantity: Int
) {
    val lineTotalMinor: Long get() = product.sellingPriceMinor * quantity.toLong()
}

/**
 * Read-only summary of a backup file, shown to the owner before a restore is allowed
 * to replace live data.
 */
data class BackupPreview(
    val shopName: String,
    val backupVersion: Int,
    val exportedAt: Long,
    val saleCount: Int,
    val customerCount: Int,
    val productCount: Int
)

data class CheckoutPaymentInput(
    val cashPaidMinor: Long,
    val mobilePaidMinor: Long,
    val customerId: String?,
    val discountMinor: Long = 0L,
    val allowStockOverride: Boolean = false
)

@JsonClass(generateAdapter = true)
data class TuckshopBackupPayload(
    val backupVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val user: UserEntity?,
    val shop: ShopEntity,
    val products: List<ProductEntity>,
    val customers: List<CustomerEntity>,
    val stockSessions: List<StockSessionEntity>,
    val stockCounts: List<StockCountEntity>,
    val sales: List<SaleEntity>,
    val saleItems: List<SaleItemEntity>,
    val payments: List<PaymentEntity>,
    val debtPayments: List<DebtPaymentEntity>,
    val expenses: List<ExpenseEntity>,
    val stockMovements: List<StockMovementEntity>,
    val cashSessions: List<CashSessionEntity>,
    val auditLogs: List<AuditLogEntity>
)

/**
 * Offline-first repository using Room SQLite transactions as the single source of truth.
 * Every mutation writes an audit log and a pending sync_queue entry for future cloud sync.
 */
class TuckshopRepository(
    private val db: TuckshopDatabase,
    private val prefs: AppPreferences
) {
    private val dao = db.tuckshopDao()
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val backupAdapter = moshi.adapter(TuckshopBackupPayload::class.java)

    // Reactive streams
    val primaryUser: Flow<UserEntity?> = dao.observePrimaryUser()
    val activeShop: Flow<ShopEntity?> = dao.observeActiveShop()
    fun observeProducts(shopId: String): Flow<List<ProductEntity>> = dao.observeAllProducts(shopId)
    fun observeCustomers(shopId: String): Flow<List<CustomerEntity>> = dao.observeCustomers(shopId)
    fun observeOpenStockSession(shopId: String): Flow<StockSessionEntity?> = dao.observeOpenStockSession(shopId)
    fun observeStockCounts(sessionId: String): Flow<List<StockCountEntity>> = dao.observeStockCountsForSession(sessionId)
    fun observeSales(shopId: String): Flow<List<SaleEntity>> = dao.observeSales(shopId)
    fun observeSaleItems(shopId: String): Flow<List<SaleItemEntity>> = dao.observeAllSaleItems(shopId)
    fun observePayments(shopId: String): Flow<List<PaymentEntity>> = dao.observePayments(shopId)
    fun observeDebtPayments(shopId: String): Flow<List<DebtPaymentEntity>> = dao.observeDebtPayments(shopId)
    fun observeExpenses(shopId: String): Flow<List<ExpenseEntity>> = dao.observeExpenses(shopId)
    fun observeStockMovements(shopId: String): Flow<List<StockMovementEntity>> = dao.observeStockMovements(shopId)
    fun observeCashSessions(shopId: String): Flow<List<CashSessionEntity>> = dao.observeCashSessions(shopId)
    fun observeAuditLogs(shopId: String): Flow<List<AuditLogEntity>> = dao.observeAuditLogs(shopId)
    fun observeSyncQueue(shopId: String): Flow<List<SyncQueueEntity>> = dao.observeSyncQueue(shopId)

    private suspend fun recordAuditAndSync(
        shopId: String,
        userId: String,
        action: String,
        entityType: String,
        entityId: String,
        operation: String,
        summary: String
    ) {
        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = userId,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = summary
            )
        )
        dao.insertSyncQueueEntry(
            SyncQueueEntity(
                shopId = shopId,
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadSummary = summary,
                status = "PENDING"
            )
        )
    }

    suspend fun setupShop(
        ownerName: String,
        ownerPhone: String,
        ownerEmail: String?,
        shopName: String,
        shopAddress: String?,
        defaultCurrency: CurrencyCode,
        openingUsdCashMinor: Long,
        openingUsdMobileMinor: Long,
        openingZigCashMinor: Long,
        openingZigMobileMinor: Long,
        addStarterProducts: Boolean
    ): ShopEntity = db.withTransaction {
        val now = System.currentTimeMillis()
        val user = UserEntity(
            fullName = ownerName.trim(),
            phone = ownerPhone.trim(),
            email = ownerEmail?.trim()?.ifBlank { null },
            createdAt = now
        )
        val shop = ShopEntity(
            ownerId = user.id,
            name = shopName.trim(),
            phone = ownerPhone.trim(),
            address = shopAddress?.trim()?.ifBlank { null },
            defaultCurrency = defaultCurrency.code,
            openingDate = now,
            createdAt = now
        )
        dao.insertUser(user)
        dao.insertShop(shop)

        // Create initial opening cash sessions for all 4 accounts
        val accounts = listOf(
            Triple(CurrencyCode.USD, PaymentMethod.CASH, openingUsdCashMinor),
            Triple(CurrencyCode.USD, PaymentMethod.MOBILE_MONEY, openingUsdMobileMinor),
            Triple(CurrencyCode.ZIG, PaymentMethod.CASH, openingZigCashMinor),
            Triple(CurrencyCode.ZIG, PaymentMethod.MOBILE_MONEY, openingZigMobileMinor)
        )
        accounts.forEach { (currency, method, opening) ->
            val session = CashSessionEntity(
                shopId = shop.id,
                currency = currency.code,
                paymentAccount = method.name,
                openingBalanceMinor = opening,
                expectedClosingMinor = opening,
                status = SessionStatus.OPEN.name,
                openedAt = now
            )
            dao.insertCashSession(session)
        }

        // Open initial Individual stock session
        dao.insertStockSession(
            StockSessionEntity(
                shopId = shop.id,
                mode = SaleMode.INDIVIDUAL.name,
                status = SessionStatus.OPEN.name,
                startedAt = now
            )
        )

        if (addStarterProducts) {
            seedStarterProductsInternal(shop.id, user.id, now)
        }

        recordAuditAndSync(
            shopId = shop.id,
            userId = user.id,
            action = "SHOP_CREATED",
            entityType = "shops",
            entityId = shop.id,
            operation = "INSERT",
            summary = "Created shop ${shop.name}"
        )

        prefs.setActiveShopId(shop.id)
        shop
    }

    private suspend fun seedStarterProductsInternal(shopId: String, userId: String, now: Long) {
        val starters = listOf(
            ProductEntity(shopId = shopId, name = "Bread (Standard Loaf)", category = "Bread & Bakery", unit = "Loaf", currency = "USD", costPriceMinor = 85L, sellingPriceMinor = 100L, quantity = 30, lowStockLevel = 8, updatedAt = now),
            ProductEntity(shopId = shopId, name = "Fresh Milk 500ml", category = "Dairy", unit = "Packet", currency = "USD", costPriceMinor = 70L, sellingPriceMinor = 100L, quantity = 24, lowStockLevel = 6, updatedAt = now),
            ProductEntity(shopId = shopId, name = "White Sugar 2kg", category = "Groceries", unit = "Packet", currency = "USD", costPriceMinor = 210L, sellingPriceMinor = 250L, quantity = 15, lowStockLevel = 4, updatedAt = now),
            ProductEntity(shopId = shopId, name = "Cooking Oil 2L", category = "Groceries", unit = "Bottle", currency = "USD", costPriceMinor = 320L, sellingPriceMinor = 380L, quantity = 12, lowStockLevel = 3, updatedAt = now),
            ProductEntity(shopId = shopId, name = "Mazoe Orange 2L", category = "Drinks", unit = "Bottle", currency = "USD", costPriceMinor = 290L, sellingPriceMinor = 350L, quantity = 10, lowStockLevel = 3, updatedAt = now),
            ProductEntity(shopId = shopId, name = "Soft Drink 300ml", category = "Drinks", unit = "Can", currency = "USD", costPriceMinor = 40L, sellingPriceMinor = 60L, quantity = 40, lowStockLevel = 10, updatedAt = now),
            ProductEntity(shopId = shopId, name = "Biscuits Pack", category = "Snacks", unit = "Packet", currency = "ZIG", costPriceMinor = 800L, sellingPriceMinor = 1200L, quantity = 30, lowStockLevel = 8, updatedAt = now),
            ProductEntity(shopId = shopId, name = "Bath Soap 175g", category = "Toiletries", unit = "Piece", currency = "ZIG", costPriceMinor = 1400L, sellingPriceMinor = 1900L, quantity = 18, lowStockLevel = 5, updatedAt = now)
        )
        starters.forEach { product ->
            dao.insertProduct(product)
            dao.insertStockMovement(
                StockMovementEntity(
                    shopId = shopId,
                    productId = product.id,
                    productName = product.name,
                    movementType = StockMovementType.OPENING.name,
                    quantityChange = product.quantity,
                    reason = "Opening stock (starter item)",
                    createdAt = now
                )
            )
        }
        recordAuditAndSync(
            shopId = shopId,
            userId = userId,
            action = "STARTER_PRODUCTS_ADDED",
            entityType = "products",
            entityId = shopId,
            operation = "INSERT",
            summary = "Added ${starters.size} starter products"
        )
    }

    suspend fun loadStarterCatalog(shopId: String) = db.withTransaction {
        val user = dao.getPrimaryUser()
        seedStarterProductsInternal(shopId, user?.id ?: "owner", System.currentTimeMillis())
    }

    suspend fun updateShopProfile(shop: ShopEntity) = db.withTransaction {
        require(shop.name.isNotBlank()) { "Shop name cannot be empty." }
        dao.updateShop(shop.copy(name = shop.name.trim()))
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shop.id,
            userId = user?.id ?: "owner",
            action = "SHOP_UPDATED",
            entityType = "shops",
            entityId = shop.id,
            operation = "UPDATE",
            summary = "Updated shop details for ${shop.name}"
        )
    }

    // --- PRODUCTS & STOCK ---

    suspend fun addProduct(
        shopId: String,
        name: String,
        category: String,
        unit: String,
        currency: CurrencyCode,
        costPriceMinor: Long,
        sellingPriceMinor: Long,
        openingQuantity: Int,
        lowStockLevel: Int
    ): ProductEntity = db.withTransaction {
        require(name.isNotBlank()) { "Product name cannot be empty." }
        require(costPriceMinor >= 0L) { "Cost price cannot be negative." }
        require(sellingPriceMinor > 0L) { "Selling price must be greater than zero." }
        require(lowStockLevel >= 0) { "Low-stock alert cannot be negative." }
        val now = System.currentTimeMillis()
        val product = ProductEntity(
            shopId = shopId,
            name = name.trim(),
            category = category.trim(),
            unit = unit.trim(),
            currency = currency.code,
            costPriceMinor = costPriceMinor,
            sellingPriceMinor = sellingPriceMinor,
            quantity = openingQuantity,
            lowStockLevel = lowStockLevel,
            isActive = true,
            updatedAt = now
        )
        dao.insertProduct(product)
        if (openingQuantity != 0) {
            dao.insertStockMovement(
                StockMovementEntity(
                    shopId = shopId,
                    productId = product.id,
                    productName = product.name,
                    movementType = StockMovementType.OPENING.name,
                    quantityChange = openingQuantity,
                    reason = "Opening stock",
                    createdAt = now
                )
            )
        }
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "PRODUCT_ADDED",
            entityType = "products",
            entityId = product.id,
            operation = "INSERT",
            summary = "Added ${product.name} (${FinancialEngine.formatMoney(sellingPriceMinor, currency)})"
        )
        product
    }

    suspend fun updateProduct(updated: ProductEntity) = db.withTransaction {
        require(updated.name.isNotBlank()) { "Product name cannot be empty." }
        require(updated.costPriceMinor >= 0L) { "Cost price cannot be negative." }
        require(updated.sellingPriceMinor > 0L) { "Selling price must be greater than zero." }
        require(updated.lowStockLevel >= 0) { "Low-stock alert cannot be negative." }
        val existing = dao.getProductById(updated.id)
        val now = System.currentTimeMillis()
        val next = updated.copy(
            name = updated.name.trim(),
            version = (existing?.version ?: updated.version) + 1,
            updatedAt = now
        )
        dao.updateProduct(next)
        if (existing != null && existing.quantity != next.quantity) {
            val delta = next.quantity - existing.quantity
            dao.insertStockMovement(
                StockMovementEntity(
                    shopId = next.shopId,
                    productId = next.id,
                    productName = next.name,
                    movementType = StockMovementType.ADJUSTMENT.name,
                    quantityChange = delta,
                    reason = "Manual edit correction",
                    createdAt = now
                )
            )
        }
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = next.shopId,
            userId = user?.id ?: "owner",
            action = "PRODUCT_UPDATED",
            entityType = "products",
            entityId = next.id,
            operation = "UPDATE",
            summary = "Updated ${next.name} (past sales unaffected)"
        )
    }

    suspend fun toggleArchiveProduct(product: ProductEntity) = db.withTransaction {
        val next = product.copy(isActive = !product.isActive, version = product.version + 1, updatedAt = System.currentTimeMillis())
        dao.updateProduct(next)
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = next.shopId,
            userId = user?.id ?: "owner",
            action = if (next.isActive) "PRODUCT_RESTORED" else "PRODUCT_ARCHIVED",
            entityType = "products",
            entityId = next.id,
            operation = "UPDATE",
            summary = "${if (next.isActive) "Restored" else "Archived"} ${next.name}"
        )
    }

    suspend fun recordStockMovement(
        product: ProductEntity,
        type: StockMovementType,
        quantityDelta: Int,
        reason: String
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        val latest = dao.getProductById(product.id) ?: product
        val newQty = latest.quantity + quantityDelta
        dao.updateProductQuantity(latest.id, newQty, now)
        val movement = StockMovementEntity(
            shopId = latest.shopId,
            productId = latest.id,
            productName = latest.name,
            movementType = type.name,
            quantityChange = quantityDelta,
            reason = reason.trim().ifBlank { type.label },
            createdAt = now
        )
        dao.insertStockMovement(movement)

        // Keep open Stock Count session accurate for restocked/wasted quantities
        val openSession = dao.getOpenStockSession(latest.shopId)
        if (openSession != null && SaleMode.fromName(openSession.mode) == SaleMode.STOCK_COUNT) {
            val counts = dao.getStockCountsForSession(openSession.id)
            val matching = counts.firstOrNull { it.productId == latest.id }
            if (matching != null) {
                val baseClosing = matching.closingQuantity ?: matching.openingQuantity
                val nextRestocked = if (type == StockMovementType.RESTOCK) {
                    matching.restockedQuantity + quantityDelta.coerceAtLeast(0)
                } else {
                    matching.restockedQuantity
                }
                val nextWasted = if (type == StockMovementType.DAMAGED || type == StockMovementType.EXPIRED) {
                    matching.wastedQuantity + kotlin.math.abs(quantityDelta)
                } else {
                    matching.wastedQuantity
                }
                val nextClosing = (baseClosing + quantityDelta).coerceAtLeast(0)
                val nextEstSold = FinancialEngine.calculateEstimatedSold(
                    openingQuantity = matching.openingQuantity,
                    restockedQuantity = nextRestocked,
                    closingQuantity = nextClosing,
                    wastedQuantity = nextWasted
                )
                dao.updateStockCount(
                    matching.copy(
                        restockedQuantity = nextRestocked,
                        wastedQuantity = nextWasted,
                        closingQuantity = nextClosing,
                        estimatedSold = nextEstSold
                    )
                )
            }
        }

        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = latest.shopId,
            userId = user?.id ?: "owner",
            action = "STOCK_${type.name}",
            entityType = "stock_movements",
            entityId = movement.id,
            operation = "INSERT",
            summary = "${latest.name}: ${if (quantityDelta >= 0) "+$quantityDelta" else "$quantityDelta"} (${movement.reason})"
        )
    }

    // --- SALES (INDIVIDUAL MODE) ---

    suspend fun recordIndividualSale(
        shopId: String,
        currency: CurrencyCode,
        lines: List<CartLine>,
        payment: CheckoutPaymentInput
    ): SaleEntity = db.withTransaction {
        require(lines.isNotEmpty()) { "Basket is empty." }
        val now = System.currentTimeMillis()
        val existingSession = dao.getOpenStockSession(shopId)
        val sessionId = if (existingSession != null && SaleMode.fromName(existingSession.mode) == SaleMode.INDIVIDUAL) {
            existingSession.id
        } else {
            val created = StockSessionEntity(
                shopId = shopId,
                mode = SaleMode.INDIVIDUAL.name,
                status = SessionStatus.OPEN.name,
                startedAt = now
            )
            dao.insertStockSession(created)
            created.id
        }

        val resolvedProducts = lines.map { line ->
            require(line.quantity > 0) { "Quantity for ${line.product.name} must be at least 1." }
            val currentProduct = dao.getProductById(line.product.id)
                ?: throw IllegalStateException("Product '${line.product.name}' no longer exists.")
            require(currentProduct.isActive) { "${currentProduct.name} is archived and cannot be sold." }
            require(currentProduct.currency == currency.code) {
                "Cannot mix ${currentProduct.currency} item (${currentProduct.name}) into a ${currency.code} sale."
            }
            line to currentProduct
        }

        val subtotal = resolvedProducts.sumOf { (line, product) ->
            product.sellingPriceMinor * line.quantity.toLong()
        }
        require(payment.cashPaidMinor >= 0L && payment.mobilePaidMinor >= 0L) {
            "Payment amounts cannot be negative."
        }
        require(payment.discountMinor in 0L..subtotal) {
            "Discount must be between ${FinancialEngine.formatMoney(0L, currency)} and ${FinancialEngine.formatMoney(subtotal, currency)}."
        }
        val discount = payment.discountMinor
        val total = subtotal - discount
        val mobilePaid = payment.mobilePaidMinor
        require(mobilePaid <= total) {
            "Mobile money cannot exceed the sale total. Record the excess as cash change instead."
        }
        // Customers routinely hand over a larger note. Only the amount actually owed is
        // applied to the sale; the remainder is change handed back and is never booked
        // as revenue, cash received, or debt.
        val appliedCash = payment.cashPaidMinor.coerceAtMost(total - mobilePaid)
        val appliedPaidNow = appliedCash + mobilePaid
        val changeDueMinor = (payment.cashPaidMinor + mobilePaid - total).coerceAtLeast(0L)
        val creditPortion = total - appliedPaidNow
        if (creditPortion > 0L) {
            require(!payment.customerId.isNullOrBlank()) { "Select or add a customer for credit sales." }
        }

        val shortStockItems = resolvedProducts.filter { (line, product) -> line.quantity > product.quantity }
        if (shortStockItems.isNotEmpty() && !payment.allowStockOverride) {
            val details = shortStockItems.joinToString(", ") { (line, product) ->
                "${product.name} (${product.quantity.coerceAtLeast(0)} left, need ${line.quantity})"
            }
            throw IllegalStateException("Not enough stock: $details. Reduce quantity or enable owner stock override.")
        }

        val saleNumber = "S-" + (dao.getSaleCount(shopId) + 1).toString().padStart(4, '0')
        val sale = SaleEntity(
            shopId = shopId,
            sessionId = sessionId,
            saleNumber = saleNumber,
            saleMode = SaleMode.INDIVIDUAL.name,
            customerId = payment.customerId?.takeIf { creditPortion > 0L || it.isNotBlank() },
            currency = currency.code,
            subtotalMinor = subtotal,
            discountMinor = discount,
            totalMinor = total,
            status = SaleStatus.COMPLETED.name,
            isEstimate = false,
            createdAt = now
        )
        dao.insertSale(sale)

        val saleItems = resolvedProducts.map { (line, currentProduct) ->
            SaleItemEntity(
                saleId = sale.id,
                productId = currentProduct.id,
                productName = currentProduct.name,
                quantity = line.quantity,
                costPriceMinor = currentProduct.costPriceMinor,
                sellingPriceMinor = currentProduct.sellingPriceMinor,
                lineTotalMinor = currentProduct.sellingPriceMinor * line.quantity.toLong()
            )
        }
        dao.insertSaleItems(saleItems)

        val paymentRows = mutableListOf<PaymentEntity>()
        if (appliedCash > 0L) {
            paymentRows.add(
                PaymentEntity(
                    shopId = shopId,
                    saleId = sale.id,
                    amountMinor = appliedCash,
                    currency = currency.code,
                    paymentMethod = PaymentMethod.CASH.name,
                    createdAt = now
                )
            )
        }
        if (payment.mobilePaidMinor > 0L) {
            paymentRows.add(
                PaymentEntity(
                    shopId = shopId,
                    saleId = sale.id,
                    amountMinor = payment.mobilePaidMinor,
                    currency = currency.code,
                    paymentMethod = PaymentMethod.MOBILE_MONEY.name,
                    createdAt = now
                )
            )
        }
        if (paymentRows.isNotEmpty()) {
            dao.insertPayments(paymentRows)
        }

        // Deduct stock automatically and record movement audit trail
        resolvedProducts.forEach { (line, currentProduct) ->
            val newQty = currentProduct.quantity - line.quantity
            dao.updateProductQuantity(currentProduct.id, newQty, now)
            dao.insertStockMovement(
                StockMovementEntity(
                    shopId = shopId,
                    productId = currentProduct.id,
                    productName = currentProduct.name,
                    movementType = StockMovementType.SALE.name,
                    quantityChange = -line.quantity,
                    referenceId = sale.id,
                    reason = "Sale $saleNumber" + if (newQty < 0) " (owner stock override)" else "",
                    createdAt = now
                )
            )
        }

        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "SALE_RECORDED",
            entityType = "sales",
            entityId = sale.id,
            operation = "INSERT",
            summary = "Sale $saleNumber: ${FinancialEngine.formatMoney(total, currency)}" +
                (if (creditPortion > 0L) " (Credit ${FinancialEngine.formatMoney(creditPortion, currency)})" else "") +
                (if (changeDueMinor > 0L) " (Change ${FinancialEngine.formatMoney(changeDueMinor, currency)} returned)" else "")
        )
        sale
    }

    /**
     * Reverses/voids a sale without deleting history, restoring stock and recording an audit trail.
     */
    suspend fun reverseSale(saleId: String, reason: String) = db.withTransaction {
        val sale = dao.getSaleById(saleId)
            ?: throw IllegalStateException("Sale not found. Refresh and try again.")
        if (SaleStatus.fromName(sale.status) == SaleStatus.REVERSED) {
            throw IllegalStateException("${sale.saleNumber} is already reversed.")
        }
        val now = System.currentTimeMillis()
        val cleanReason = reason.trim().ifBlank { "Reversed by owner" }
        dao.updateSale(
            sale.copy(
                status = SaleStatus.REVERSED.name,
                voidReason = cleanReason,
                reversedAt = now
            )
        )
        // Individual sales deducted stock at checkout, so a reversal puts it back.
        // Estimated stock-count sales are the exception: their product quantities were
        // already set to the physical closing count during reconciliation, so adding the
        // estimated quantity back would inflate stock. Their stock stays as counted.
        if (!sale.isEstimate) {
            val items = dao.getSaleItemsForSale(sale.id)
            items.forEach { item ->
                val product = dao.getProductById(item.productId)
                if (product != null) {
                    dao.updateProductQuantity(product.id, product.quantity + item.quantity, now)
                    dao.insertStockMovement(
                        StockMovementEntity(
                            shopId = sale.shopId,
                            productId = product.id,
                            productName = item.productName,
                            movementType = StockMovementType.REVERSAL.name,
                            quantityChange = item.quantity,
                            referenceId = sale.id,
                            reason = "Reversed ${sale.saleNumber}: $cleanReason",
                            createdAt = now
                        )
                    )
                }
            }
        }
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = sale.shopId,
            userId = user?.id ?: "owner",
            action = "SALE_REVERSED",
            entityType = "sales",
            entityId = sale.id,
            operation = "UPDATE",
            summary = "Reversed ${sale.saleNumber}: $cleanReason" +
                if (sale.isEstimate) " (estimated stock-count sale: stock left as counted)" else ""
        )
    }

    // --- TRADING SESSIONS & END-OF-DAY STOCK COUNT ---

    suspend fun closeCurrentSessionAndSwitchMode(shopId: String, targetMode: SaleMode) = db.withTransaction {
        val now = System.currentTimeMillis()
        val open = dao.getOpenStockSession(shopId)
        if (open != null) {
            dao.updateStockSession(open.copy(status = SessionStatus.CLOSED.name, closedAt = now))
        }
        val nextSession = StockSessionEntity(
            shopId = shopId,
            mode = targetMode.name,
            status = SessionStatus.OPEN.name,
            startedAt = now
        )
        dao.insertStockSession(nextSession)

        if (targetMode == SaleMode.STOCK_COUNT) {
            val activeProducts = dao.getActiveProducts(shopId)
            val counts = activeProducts.map { p ->
                StockCountEntity(
                    sessionId = nextSession.id,
                    shopId = shopId,
                    productId = p.id,
                    productName = p.name,
                    currency = p.currency,
                    costPriceMinor = p.costPriceMinor,
                    sellingPriceMinor = p.sellingPriceMinor,
                    openingQuantity = p.quantity,
                    closingQuantity = p.quantity,
                    estimatedSold = 0
                )
            }
            if (counts.isNotEmpty()) {
                dao.insertStockCounts(counts)
            }
        }

        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "SESSION_MODE_SWITCHED",
            entityType = "stock_sessions",
            entityId = nextSession.id,
            operation = "INSERT",
            summary = "Started ${targetMode.label} session"
        )
    }

    suspend fun updateStockCountLine(
        count: StockCountEntity,
        closingQuantity: Int,
        restockedQuantity: Int,
        wastedQuantity: Int
    ) {
        val estSold = FinancialEngine.calculateEstimatedSold(
            openingQuantity = count.openingQuantity,
            restockedQuantity = restockedQuantity,
            closingQuantity = closingQuantity,
            wastedQuantity = wastedQuantity
        )
        dao.updateStockCount(
            count.copy(
                closingQuantity = closingQuantity.coerceAtLeast(0),
                restockedQuantity = restockedQuantity.coerceAtLeast(0),
                wastedQuantity = wastedQuantity.coerceAtLeast(0),
                estimatedSold = estSold
            )
        )
    }

    /**
     * Reconciles an open stock-count session: creates separate USD & ZiG estimated sales,
     * allocates optional credit to a selected customer (never auto-assigning unallocated debt),
     * updates stock quantities, and switches back to an open Individual session.
     */
    suspend fun reconcileStockCountSession(
        shopId: String,
        sessionId: String,
        usdCashMinor: Long,
        usdMobileMinor: Long,
        usdCreditCustomerId: String?,
        zigCashMinor: Long,
        zigMobileMinor: Long,
        zigCreditCustomerId: String?
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        val counts = dao.getStockCountsForSession(sessionId)
        val soldCounts = counts.filter { it.estimatedSold > 0 }

        suspend fun recordEstimatedCurrencySale(
            currency: CurrencyCode,
            items: List<StockCountEntity>,
            cashMinor: Long,
            mobileMinor: Long,
            creditCustomerId: String?
        ) {
            if (items.isEmpty()) return
            val total = items.sumOf { it.sellingPriceMinor * it.estimatedSold.toLong() }
            require(cashMinor >= 0L && mobileMinor >= 0L) {
                "${currency.code} payment amounts cannot be negative."
            }
            val paidNow = cashMinor + mobileMinor
            require(paidNow <= total) {
                "${currency.code} Cash + Mobile (${FinancialEngine.formatMoney(paidNow, currency)}) exceeds estimated sales total (${FinancialEngine.formatMoney(total, currency)})."
            }
            val unpaid = total - paidNow
            if (unpaid > 0L) {
                require(!creditCustomerId.isNullOrBlank()) {
                    "Please allocate ${currency.code} credit (${FinancialEngine.formatMoney(unpaid, currency)}) to a customer."
                }
            }
            val saleNumber = "E-" + (dao.getSaleCount(shopId) + 1).toString().padStart(4, '0')
            val sale = SaleEntity(
                shopId = shopId,
                sessionId = sessionId,
                saleNumber = saleNumber,
                saleMode = SaleMode.STOCK_COUNT.name,
                customerId = if (unpaid > 0L) creditCustomerId else null,
                currency = currency.code,
                subtotalMinor = total,
                discountMinor = 0L,
                totalMinor = total,
                status = SaleStatus.COMPLETED.name,
                isEstimate = true,
                createdAt = now
            )
            dao.insertSale(sale)
            dao.insertSaleItems(
                items.map { c ->
                    SaleItemEntity(
                        saleId = sale.id,
                        productId = c.productId,
                        productName = c.productName,
                        quantity = c.estimatedSold,
                        costPriceMinor = c.costPriceMinor,
                        sellingPriceMinor = c.sellingPriceMinor,
                        lineTotalMinor = c.sellingPriceMinor * c.estimatedSold.toLong()
                    )
                }
            )
            val payList = mutableListOf<PaymentEntity>()
            if (cashMinor > 0L) {
                payList.add(PaymentEntity(shopId = shopId, saleId = sale.id, amountMinor = cashMinor, currency = currency.code, paymentMethod = PaymentMethod.CASH.name, createdAt = now))
            }
            if (mobileMinor > 0L) {
                payList.add(PaymentEntity(shopId = shopId, saleId = sale.id, amountMinor = mobileMinor, currency = currency.code, paymentMethod = PaymentMethod.MOBILE_MONEY.name, createdAt = now))
            }
            if (payList.isNotEmpty()) dao.insertPayments(payList)

            val user = dao.getPrimaryUser()
            recordAuditAndSync(
                shopId = shopId,
                userId = user?.id ?: "owner",
                action = "STOCK_COUNT_SALE",
                entityType = "sales",
                entityId = sale.id,
                operation = "INSERT",
                summary = "Estimated $saleNumber (${currency.code}): ${FinancialEngine.formatMoney(total, currency)}"
            )
        }

        recordEstimatedCurrencySale(
            CurrencyCode.USD,
            soldCounts.filter { it.currency == CurrencyCode.USD.code },
            usdCashMinor,
            usdMobileMinor,
            usdCreditCustomerId
        )
        recordEstimatedCurrencySale(
            CurrencyCode.ZIG,
            soldCounts.filter { it.currency == CurrencyCode.ZIG.code },
            zigCashMinor,
            zigMobileMinor,
            zigCreditCustomerId
        )

        // Apply closing stock quantities and log movements
        counts.forEach { c ->
            val closingQty = c.closingQuantity ?: c.openingQuantity
            val product = dao.getProductById(c.productId)
            if (product != null && product.quantity != closingQty) {
                dao.updateProductQuantity(product.id, closingQty, now)
            }
            if (c.estimatedSold > 0) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        shopId = shopId,
                        productId = c.productId,
                        productName = c.productName,
                        movementType = StockMovementType.SALE.name,
                        quantityChange = -c.estimatedSold,
                        referenceId = sessionId,
                        reason = "End-of-day stock count (est. sold)",
                        createdAt = now
                    )
                )
            }
            if (c.wastedQuantity > 0) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        shopId = shopId,
                        productId = c.productId,
                        productName = c.productName,
                        movementType = StockMovementType.DAMAGED.name,
                        quantityChange = -c.wastedQuantity,
                        referenceId = sessionId,
                        reason = "Stock count wastage",
                        createdAt = now
                    )
                )
            }
        }

        val session = dao.getOpenStockSession(shopId)
        if (session != null) {
            dao.updateStockSession(session.copy(status = SessionStatus.CLOSED.name, closedAt = now))
        }
        dao.insertStockSession(
            StockSessionEntity(
                shopId = shopId,
                mode = SaleMode.INDIVIDUAL.name,
                status = SessionStatus.OPEN.name,
                startedAt = now
            )
        )
    }

    // --- CUSTOMERS & DEBTS ---

    suspend fun addCustomer(shopId: String, name: String, phone: String, notes: String?): CustomerEntity = db.withTransaction {
        require(name.isNotBlank()) { "Customer name cannot be empty." }
        val customer = CustomerEntity(
            shopId = shopId,
            name = name.trim(),
            phone = phone.trim(),
            notes = notes?.trim()?.ifBlank { null }
        )
        dao.insertCustomer(customer)
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "CUSTOMER_ADDED",
            entityType = "customers",
            entityId = customer.id,
            operation = "INSERT",
            summary = "Registered customer ${customer.name}"
        )
        customer
    }

    suspend fun recordDebtPayment(
        shopId: String,
        customerId: String,
        currency: CurrencyCode,
        paymentMethod: PaymentMethod,
        amountMinor: Long,
        note: String?,
        allowOverpayment: Boolean = false
    ) = db.withTransaction {
        require(amountMinor > 0L) { "Payment amount must be greater than zero." }
        val customerSales = dao.getAllSales(shopId).filter {
            it.customerId == customerId &&
                it.currency == currency.code &&
                SaleStatus.fromName(it.status) == SaleStatus.COMPLETED
        }
        val paymentsBySale = dao.getAllPayments(shopId).groupBy { it.saleId }
        val totalCredit = customerSales.sumOf { sale ->
            val paid = paymentsBySale[sale.id].orEmpty().sumOf { it.amountMinor }
            (sale.totalMinor - paid).coerceAtLeast(0L)
        }
        val totalRepaid = dao.getAllDebtPayments(shopId)
            .filter { it.customerId == customerId && it.currency == currency.code }
            .sumOf { it.amountMinor }
        val outstandingMinor = (totalCredit - totalRepaid).coerceAtLeast(0L)

        if (!allowOverpayment && amountMinor > outstandingMinor) {
            throw IllegalStateException(
                "Payment exceeds balance owed (${FinancialEngine.formatMoney(outstandingMinor, currency)}). Enable owner override to proceed."
            )
        }

        val overrideSuffix = if (amountMinor > outstandingMinor) " (owner overpayment override)" else ""
        val cleanNote = listOfNotNull(
            note?.trim()?.ifBlank { null },
            overrideSuffix.trim().ifBlank { null }
        ).joinToString(" • ").ifBlank { null }

        val payment = DebtPaymentEntity(
            shopId = shopId,
            customerId = customerId,
            amountMinor = amountMinor,
            currency = currency.code,
            paymentMethod = paymentMethod.name,
            note = cleanNote
        )
        dao.insertDebtPayment(payment)
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "DEBT_REPAYMENT",
            entityType = "debt_payments",
            entityId = payment.id,
            operation = "INSERT",
            summary = "Debt repayment ${FinancialEngine.formatMoney(amountMinor, currency)} via ${paymentMethod.label}$overrideSuffix"
        )
    }

    // --- EXPENSES ---

    suspend fun addExpense(
        shopId: String,
        category: ExpenseCategory,
        description: String,
        amountMinor: Long,
        currency: CurrencyCode,
        paymentMethod: PaymentMethod,
        receiptUri: String?
    ) = db.withTransaction {
        require(amountMinor > 0L) { "Expense amount must be greater than zero." }
        val expense = ExpenseEntity(
            shopId = shopId,
            category = category.name,
            description = description.trim().ifBlank { category.label },
            amountMinor = amountMinor,
            currency = currency.code,
            paymentMethod = paymentMethod.name,
            receiptUri = receiptUri
        )
        dao.insertExpense(expense)
        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "EXPENSE_ADDED",
            entityType = "expenses",
            entityId = expense.id,
            operation = "INSERT",
            summary = "${category.label}: ${FinancialEngine.formatMoney(amountMinor, currency)}"
        )
    }

    // --- CASH MANAGEMENT ---

    suspend fun openOrUpdateCashSession(
        shopId: String,
        currency: CurrencyCode,
        paymentMethod: PaymentMethod,
        openingBalanceMinor: Long
    ) = db.withTransaction {
        require(openingBalanceMinor >= 0L) { "Opening balance cannot be negative." }
        val now = System.currentTimeMillis()
        val existingOpen = dao.getAllCashSessions(shopId).firstOrNull {
            it.currency == currency.code &&
                it.paymentAccount == paymentMethod.name &&
                it.status == SessionStatus.OPEN.name
        }
        if (existingOpen != null) {
            dao.updateCashSession(existingOpen.copy(openingBalanceMinor = openingBalanceMinor, expectedClosingMinor = openingBalanceMinor))
        } else {
            val created = CashSessionEntity(
                shopId = shopId,
                currency = currency.code,
                paymentAccount = paymentMethod.name,
                openingBalanceMinor = openingBalanceMinor,
                expectedClosingMinor = openingBalanceMinor,
                status = SessionStatus.OPEN.name,
                openedAt = now
            )
            dao.insertCashSession(created)
        }
    }

    suspend fun reconcileCashAccount(
        shopId: String,
        summary: CashAccountSummary,
        actualClosingMinor: Long
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        val diff = actualClosingMinor - summary.expectedClosingMinor
        val existing = summary.session
        val updated = if (existing != null) {
            existing.copy(
                expectedClosingMinor = summary.expectedClosingMinor,
                actualClosingMinor = actualClosingMinor,
                differenceMinor = diff,
                status = SessionStatus.CLOSED.name,
                closedAt = now
            )
        } else {
            CashSessionEntity(
                shopId = shopId,
                currency = summary.currency.code,
                paymentAccount = summary.paymentMethod.name,
                openingBalanceMinor = summary.openingBalanceMinor,
                expectedClosingMinor = summary.expectedClosingMinor,
                actualClosingMinor = actualClosingMinor,
                differenceMinor = diff,
                status = SessionStatus.CLOSED.name,
                openedAt = FinancialEngine.startOfTodayHarareMillis(now),
                closedAt = now
            )
        }
        dao.insertCashSession(updated)

        // Start a fresh open session carrying forward actual counted closing balance
        dao.insertCashSession(
            CashSessionEntity(
                shopId = shopId,
                currency = summary.currency.code,
                paymentAccount = summary.paymentMethod.name,
                openingBalanceMinor = actualClosingMinor,
                expectedClosingMinor = actualClosingMinor,
                status = SessionStatus.OPEN.name,
                openedAt = now + 1
            )
        )

        val user = dao.getPrimaryUser()
        recordAuditAndSync(
            shopId = shopId,
            userId = user?.id ?: "owner",
            action = "CASH_RECONCILED",
            entityType = "cash_sessions",
            entityId = updated.id,
            operation = "UPDATE",
            summary = "${summary.currency.code} ${summary.paymentMethod.label}: variance ${FinancialEngine.formatMoney(diff, summary.currency, showPlus = true)}"
        )
    }

    // --- BACKUP & RESTORE ---

    suspend fun exportBackupJson(shopId: String): String {
        val shop = dao.getShopById(shopId) ?: error("Shop not found.")
        val payload = TuckshopBackupPayload(
            user = dao.getPrimaryUser(),
            shop = shop,
            products = dao.getAllProducts(shopId),
            customers = dao.getAllCustomers(shopId),
            stockSessions = dao.getAllStockSessions(shopId),
            stockCounts = dao.getAllStockCounts(shopId),
            sales = dao.getAllSales(shopId),
            saleItems = dao.getAllSaleItems(shopId),
            payments = dao.getAllPayments(shopId),
            debtPayments = dao.getAllDebtPayments(shopId),
            expenses = dao.getAllExpenses(shopId),
            stockMovements = dao.getAllStockMovements(shopId),
            cashSessions = dao.getAllCashSessions(shopId),
            auditLogs = dao.getAllAuditLogs(shopId)
        )
        return withContext(Dispatchers.Default) { backupAdapter.toJson(payload) }
    }

    /**
     * Describes a backup file without changing anything. The restore screen uses this
     * to show the owner exactly what is in the file before replacing live data.
     */
    suspend fun inspectBackupJson(json: String): BackupPreview {
        val payload = parseBackupPayload(json)
        return BackupPreview(
            shopName = payload.shop.name,
            backupVersion = payload.backupVersion,
            exportedAt = payload.exportedAt,
            saleCount = payload.sales.size,
            customerCount = payload.customers.size,
            productCount = payload.products.size
        )
    }

    /** Parses and validates a backup payload. Never touches the database. */
    private suspend fun parseBackupPayload(json: String): TuckshopBackupPayload {
        val payload = withContext(Dispatchers.Default) {
            runCatching { backupAdapter.fromJson(json) }.getOrElse { cause ->
                // Never surface raw Moshi text in the UI; owners need one clear sentence.
                throw IllegalStateException(
                    "Invalid backup file format. Choose a JSON file exported by Tuckshop Books.",
                    cause
                )
            }
        } ?: error("Invalid backup file format. Choose a JSON file exported by Tuckshop Books.")
        require(payload.backupVersion == 1) { "Unsupported backup version (${payload.backupVersion})." }
        require(payload.shop.id.isNotBlank() && payload.shop.name.isNotBlank()) {
            "Backup file is missing shop details."
        }
        return payload
    }

    suspend fun restoreBackupJson(json: String): ShopEntity {
        // Validation happens before the destructive transaction opens, so a corrupt or
        // newer-format file can never cost the owner their existing books.
        val payload = parseBackupPayload(json)
        return db.withTransaction {
            dao.clearStockCounts()
            dao.clearStockSessions()
            dao.clearPayments()
            dao.clearSaleItems()
            dao.clearSales()
            dao.clearDebtPayments()
            dao.clearExpenses()
            dao.clearStockMovements()
            dao.clearCashSessions()
            dao.clearAuditLogs()
            dao.clearSyncQueue()
            dao.clearCustomers()
            dao.clearProducts()
            dao.clearShops()
            dao.clearUsers()

            payload.user?.let { dao.insertUser(it) }
            dao.insertShop(payload.shop)
            payload.products.forEach { dao.insertProduct(it) }
            payload.customers.forEach { dao.insertCustomer(it) }
            payload.stockSessions.forEach { dao.insertStockSession(it) }
            if (payload.stockCounts.isNotEmpty()) dao.insertStockCounts(payload.stockCounts)
            payload.sales.forEach { dao.insertSale(it) }
            if (payload.saleItems.isNotEmpty()) dao.insertSaleItems(payload.saleItems)
            if (payload.payments.isNotEmpty()) dao.insertPayments(payload.payments)
            payload.debtPayments.forEach { dao.insertDebtPayment(it) }
            payload.expenses.forEach { dao.insertExpense(it) }
            if (payload.stockMovements.isNotEmpty()) dao.insertStockMovements(payload.stockMovements)
            payload.cashSessions.forEach { dao.insertCashSession(it) }
            payload.auditLogs.forEach { dao.insertAuditLog(it) }

            prefs.setActiveShopId(payload.shop.id)
            payload.shop
        }
    }
}
