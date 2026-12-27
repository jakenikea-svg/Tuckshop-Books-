package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.StockSessionEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.model.SessionStatus
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.SaleLine
import zw.tuckshopbooks.money.SaleMath
import zw.tuckshopbooks.money.StockCountMath

/** What the owner took for one currency when closing a stock count. */
data class CountPayments(
    val cash: Money,
    val mobile: Money,
    val creditCustomerId: String? = null
)

/**
 * The shelf: movements that explain every change in quantity, the end-of-day count that
 * turns a shelf into sales, and the estimate sales a count produces.
 *
 * A physical count is evidence, not a guess, so the arithmetic is delegated to
 * [StockCountMath] — the one place that knows a count can never invent negative sales.
 */
class StockRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun recordMovement(
        shopId: String,
        actorUserId: String,
        productId: String,
        type: StockMovementType,
        quantityDelta: Int,
        reason: String
    ): StockMovementEntity = db.withTransaction {
        require(quantityDelta != 0) { "A stock movement of zero explains nothing. Pick a quantity." }

        val now = clock()
        val product = dao.productById(productId)
            ?: throw IllegalStateException(
                "That product no longer exists. Refresh the stock screen and try again."
            )

        val newQuantity = product.quantity + quantityDelta
        if (newQuantity < 0) {
            throw IllegalStateException(
                "Not enough stock: ${product.name} (${product.quantity} left, need ${-quantityDelta})."
            )
        }

        dao.updateProduct(product.copy(quantity = newQuantity, updatedAt = now))

        val movement = StockMovementEntity(
            shopId = product.shopId,
            productId = product.id,
            productName = product.name,
            movementType = type.name,
            quantityChange = quantityDelta,
            reason = reason.trim().ifBlank { type.label },
            createdAt = now
        )
        dao.insertStockMovement(movement)

        // A restock or a breakage during a stock count must move that count's numbers too,
        // otherwise closing the session silently overwrites what the owner just recorded.
        val open = dao.openStockSession(product.shopId)
        if (open != null && open.mode == SaleMode.STOCK_COUNT.name) {
            dao.stockCounts(open.id).firstOrNull { it.productId == product.id }?.let { line ->
                dao.updateStockCount(applyMovementToCount(line, type, quantityDelta))
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = product.shopId,
                userId = actorUserId,
                action = "STOCK_${type.name}",
                entityType = "stock_movements",
                entityId = movement.id,
                details = "${product.name}: ${signed(quantityDelta)} (${movement.reason})",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = product.shopId,
                entityType = "stock_movements",
                entityId = movement.id,
                operation = "INSERT",
                payloadSummary = "${product.name} ${signed(quantityDelta)} → $newQuantity",
                createdAt = now
            )
        )

        movement
    }

    suspend fun startStockCount(shopId: String, actorUserId: String): StockSessionEntity =
        db.withTransaction {
            val now = clock()

            dao.openStockSession(shopId)?.let { open ->
                dao.updateStockSession(open.copy(status = SessionStatus.CLOSED.name, closedAt = now))
            }

            val session = StockSessionEntity(
                shopId = shopId,
                mode = SaleMode.STOCK_COUNT.name,
                status = SessionStatus.OPEN.name,
                startedAt = now
            )
            dao.insertStockSession(session)

            val counts = dao.activeProducts(shopId).map { product ->
                StockCountEntity(
                    sessionId = session.id,
                    shopId = shopId,
                    productId = product.id,
                    productName = product.name,
                    currency = product.currency,
                    costPriceMinor = product.costPriceMinor,
                    sellingPriceMinor = product.sellingPriceMinor,
                    openingQuantity = product.quantity,
                    closingQuantity = product.quantity,
                    estimatedSold = 0
                )
            }
            if (counts.isNotEmpty()) dao.insertStockCounts(counts)

            dao.insertAuditLog(
                AuditLogEntity(
                    shopId = shopId,
                    userId = actorUserId,
                    action = "STOCK_COUNT_STARTED",
                    entityType = "stock_sessions",
                    entityId = session.id,
                    details = "Stock count opened with ${counts.size} products",
                    createdAt = now
                )
            )
            dao.insertSyncQueue(
                SyncQueueEntity(
                    shopId = shopId,
                    entityType = "stock_sessions",
                    entityId = session.id,
                    operation = "INSERT",
                    payloadSummary = "Stock count opened (${counts.size} products)",
                    createdAt = now
                )
            )

            session
        }

    suspend fun updateCountLine(
        count: StockCountEntity,
        closingQuantity: Int,
        restockedQuantity: Int,
        wastedQuantity: Int
    ): StockCountEntity {
        val closing = closingQuantity.coerceAtLeast(0)
        val restocked = restockedQuantity.coerceAtLeast(0)
        val wasted = wastedQuantity.coerceAtLeast(0)

        val updated = count.copy(
            closingQuantity = closing,
            restockedQuantity = restocked,
            wastedQuantity = wasted,
            estimatedSold = StockCountMath.estimatedSold(
                opening = count.openingQuantity,
                restocked = restocked,
                closing = closing,
                wasted = wasted
            )
        )
        dao.updateStockCount(updated)
        return updated
    }

    /**
     * Closes the count: one estimate sale per currency that has something to report, the shelf
     * set to what the owner counted, and a fresh individual session so selling can resume.
     */
    suspend fun reconcileStockCount(
        shopId: String,
        actorUserId: String,
        sessionId: String,
        usd: CountPayments,
        zig: CountPayments
    ): List<SaleEntity> = db.withTransaction {
        val now = clock()
        val counts = dao.stockCounts(sessionId)
        require(counts.isNotEmpty()) {
            "There is nothing counted in this session. Start the count again from the stock screen."
        }

        val sales = listOfNotNull(
            recordEstimate(shopId, actorUserId, sessionId, CurrencyCode.USD, counts, usd, now),
            recordEstimate(shopId, actorUserId, sessionId, CurrencyCode.ZIG, counts, zig, now)
        )

        counts.forEach { count ->
            val closing = (count.closingQuantity ?: count.openingQuantity).coerceAtLeast(0)
            val product = dao.productById(count.productId)
            if (product != null && product.quantity != closing) {
                dao.updateProduct(product.copy(quantity = closing, updatedAt = now))
            }
            if (count.estimatedSold > 0) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        shopId = shopId,
                        productId = count.productId,
                        productName = count.productName,
                        movementType = StockMovementType.SALE.name,
                        quantityChange = -count.estimatedSold,
                        referenceId = sessionId,
                        reason = "End-of-day stock count (est. sold)",
                        createdAt = now
                    )
                )
            }
            if (count.wastedQuantity > 0) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        shopId = shopId,
                        productId = count.productId,
                        productName = count.productName,
                        movementType = StockMovementType.DAMAGED.name,
                        quantityChange = -count.wastedQuantity,
                        referenceId = sessionId,
                        reason = "Stock count wastage",
                        createdAt = now
                    )
                )
            }
        }

        dao.stockSessionById(sessionId)?.let { session ->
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

        sales
    }

    private suspend fun recordEstimate(
        shopId: String,
        actorUserId: String,
        sessionId: String,
        currency: CurrencyCode,
        counts: List<StockCountEntity>,
        payments: CountPayments,
        now: Long
    ): SaleEntity? {
        val items = counts.filter { it.currency == currency.code && it.estimatedSold > 0 }
        if (items.isEmpty()) return null

        val lines = items.map { item ->
            SaleLine(Money.of(item.sellingPriceMinor, currency), item.estimatedSold)
        }
        val checkout = SaleMath.checkout(
            lines = lines,
            discount = Money.zero(currency),
            cashTendered = payments.cash,
            mobilePaid = payments.mobile
        )

        require(checkout.creditPortion.isZero || !payments.creditCustomerId.isNullOrBlank()) {
            "Please allocate the ${currency.code} credit of ${checkout.creditPortion.format()} " +
                "to a customer before closing the count."
        }

        val saleNumber = "E-" + (dao.saleCount(shopId) + 1).toString().padStart(4, '0')
        val sale = SaleEntity(
            shopId = shopId,
            sessionId = sessionId,
            saleNumber = saleNumber,
            saleMode = SaleMode.STOCK_COUNT.name,
            customerId = if (checkout.creditPortion.isZero) null else payments.creditCustomerId,
            currency = currency.code,
            subtotalMinor = checkout.subtotal.minor,
            discountMinor = checkout.discount.minor,
            totalMinor = checkout.total.minor,
            status = SaleStatus.COMPLETED.name,
            isEstimate = true,
            createdAt = now
        )
        dao.insertSale(sale)
        dao.insertSaleItems(
            items.map { item ->
                SaleItemEntity(
                    saleId = sale.id,
                    productId = item.productId,
                    productName = item.productName,
                    quantity = item.estimatedSold,
                    costPriceMinor = item.costPriceMinor,
                    sellingPriceMinor = item.sellingPriceMinor,
                    lineTotalMinor = item.sellingPriceMinor * item.estimatedSold
                )
            }
        )

        val rows = buildList {
            if (checkout.appliedCash.minor > 0L) {
                add(paymentRow(shopId, sale.id, checkout.appliedCash, PaymentMethod.CASH, now))
            }
            if (checkout.appliedMobile.minor > 0L) {
                add(paymentRow(shopId, sale.id, checkout.appliedMobile, PaymentMethod.MOBILE_MONEY, now))
            }
        }
        if (rows.isNotEmpty()) dao.insertPayments(rows)

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "STOCK_COUNT_SALE",
                entityType = "sales",
                entityId = sale.id,
                details = "Estimated $saleNumber (${currency.code}): ${checkout.total.format()} " +
                    "(${checkout.creditPortion.format()} credit)",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "sales",
                entityId = sale.id,
                operation = "INSERT",
                payloadSummary = "Estimate $saleNumber ${checkout.total.format()}",
                createdAt = now
            )
        )

        return sale
    }

    private fun paymentRow(
        shopId: String,
        saleId: String,
        amount: Money,
        method: PaymentMethod,
        now: Long
    ) = PaymentEntity(
        shopId = shopId,
        saleId = saleId,
        amountMinor = amount.minor,
        currency = amount.currency.code,
        paymentMethod = method.name,
        createdAt = now
    )

    private fun applyMovementToCount(
        line: StockCountEntity,
        type: StockMovementType,
        quantityDelta: Int
    ): StockCountEntity {
        val restocked = if (type == StockMovementType.RESTOCK) {
            line.restockedQuantity + quantityDelta.coerceAtLeast(0)
        } else {
            line.restockedQuantity
        }
        val wasted = if (
            type == StockMovementType.DAMAGED || type == StockMovementType.EXPIRED
        ) {
            line.wastedQuantity + kotlin.math.abs(quantityDelta)
        } else {
            line.wastedQuantity
        }
        val closing = ((line.closingQuantity ?: line.openingQuantity) + quantityDelta).coerceAtLeast(0)

        return line.copy(
            restockedQuantity = restocked,
            wastedQuantity = wasted,
            closingQuantity = closing,
            estimatedSold = StockCountMath.estimatedSold(
                opening = line.openingQuantity,
                restocked = restocked,
                closing = closing,
                wasted = wasted
            )
        )
    }

    private fun signed(quantityDelta: Int) = if (quantityDelta >= 0) "+$quantityDelta" else "$quantityDelta"
}
