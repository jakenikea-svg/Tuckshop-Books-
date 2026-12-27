package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.MoneyMapping
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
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

/** One product and how many of it are in the basket. */
data class BasketLine(val productId: String, val quantity: Int)

/**
 * The only write path for `sales`, `sale_items`, `payments` and the stock a sale consumes.
 *
 * Everything happens in one Room transaction: a sale that wrote a payment but failed to
 * deduct stock would leave the books wrong in a way nobody notices until closing time.
 * Prices and costs are read **inside** the transaction, so a basket built minutes ago
 * cannot sell at yesterday's price.
 */
class SalesRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun recordIndividualSale(
        shopId: String,
        actorUserId: String,
        currency: CurrencyCode,
        lines: List<BasketLine>,
        discount: Money,
        cashTendered: Money,
        mobilePaid: Money,
        customerId: String? = null,
        allowStockOverride: Boolean = false
    ): SaleEntity = db.withTransaction {
        require(lines.isNotEmpty()) { "Basket is empty." }

        val now = clock()
        val session = ensureIndividualSession(shopId, now)

        val priced = lines.map { line ->
            require(line.quantity > 0) { "Quantity must be at least 1 (was ${line.quantity})." }
            val product = dao.productById(line.productId)
                ?: throw IllegalStateException(
                    "A product in the basket no longer exists. Refresh the stock screen and try again."
                )
            require(product.isActive) { "${product.name} is archived and cannot be sold." }
            require(product.currency.equals(currency.code, ignoreCase = true)) {
                "Cannot mix a ${product.currency} item (${product.name}) into a ${currency.code} sale. " +
                    "USD and ZiG are separate ledgers."
            }
            product to line.quantity
        }

        val saleLines = priced.map { (product, quantity) ->
            SaleLine(MoneyMapping.moneyOf(product.sellingPriceMinor, product.currency), quantity)
        }
        val checkout = SaleMath.checkout(saleLines, discount, cashTendered, mobilePaid)

        require(checkout.creditPortion.isZero || !customerId.isNullOrBlank()) {
            "Select or add a customer for credit sales: " +
                "${checkout.creditPortion.format()} would be left owing."
        }

        val shortfalls = priced.filter { (product, quantity) -> quantity > product.quantity }
        if (shortfalls.isNotEmpty() && !allowStockOverride) {
            val details = shortfalls.joinToString(", ") { (product, quantity) ->
                "${product.name} (${product.quantity.coerceAtLeast(0)} left, need $quantity)"
            }
            throw IllegalStateException(
                "Not enough stock: $details. Reduce quantity or enable owner stock override."
            )
        }

        val saleNumber = "S-" + (dao.saleCount(shopId) + 1).toString().padStart(4, '0')
        val sale = SaleEntity(
            shopId = shopId,
            sessionId = session.id,
            saleNumber = saleNumber,
            saleMode = SaleMode.INDIVIDUAL.name,
            customerId = if (checkout.creditPortion.isZero) null else customerId,
            currency = currency.code,
            subtotalMinor = checkout.subtotal.minor,
            discountMinor = checkout.discount.minor,
            totalMinor = checkout.total.minor,
            status = SaleStatus.COMPLETED.name,
            isEstimate = false,
            createdAt = now
        )
        dao.insertSale(sale)

        dao.insertSaleItems(
            priced.map { (product, quantity) ->
                SaleItemEntity(
                    saleId = sale.id,
                    productId = product.id,
                    productName = product.name,
                    quantity = quantity,
                    costPriceMinor = product.costPriceMinor,
                    sellingPriceMinor = product.sellingPriceMinor,
                    lineTotalMinor = product.sellingPriceMinor * quantity
                )
            }
        )

        val payments = buildList {
            if (checkout.appliedCash.minor > 0L) {
                add(
                    PaymentEntity(
                        shopId = shopId,
                        saleId = sale.id,
                        amountMinor = checkout.appliedCash.minor,
                        currency = currency.code,
                        paymentMethod = PaymentMethod.CASH.name,
                        createdAt = now
                    )
                )
            }
            if (checkout.appliedMobile.minor > 0L) {
                add(
                    PaymentEntity(
                        shopId = shopId,
                        saleId = sale.id,
                        amountMinor = checkout.appliedMobile.minor,
                        currency = currency.code,
                        paymentMethod = PaymentMethod.MOBILE_MONEY.name,
                        createdAt = now
                    )
                )
            }
        }
        if (payments.isNotEmpty()) dao.insertPayments(payments)

        priced.forEach { (product, quantity) ->
            dao.updateProduct(product.copy(quantity = product.quantity - quantity, updatedAt = now))
            dao.insertStockMovement(
                StockMovementEntity(
                    shopId = shopId,
                    productId = product.id,
                    productName = product.name,
                    movementType = StockMovementType.SALE.name,
                    quantityChange = -quantity,
                    referenceId = sale.id,
                    reason = "Sale $saleNumber",
                    createdAt = now
                )
            )
        }

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "SALE_RECORDED",
                entityType = "sales",
                entityId = sale.id,
                details = "Sale $saleNumber for ${checkout.total.format()} " +
                    "(${checkout.appliedCash.format()} cash, ${checkout.appliedMobile.format()} mobile, " +
                    "${checkout.creditPortion.format()} credit, ${checkout.changeDue.format()} change)",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "sales",
                entityId = sale.id,
                operation = "INSERT",
                payloadSummary = "Sale $saleNumber ${checkout.total.format()}",
                createdAt = now
            )
        )

        sale
    }

    private suspend fun ensureIndividualSession(shopId: String, now: Long): StockSessionEntity {
        val open = dao.openStockSession(shopId)
        if (open != null && open.mode == SaleMode.INDIVIDUAL.name) return open

        val created = StockSessionEntity(
            shopId = shopId,
            mode = SaleMode.INDIVIDUAL.name,
            status = SessionStatus.OPEN.name,
            startedAt = now
        )
        dao.insertStockSession(created)
        return created
    }
}
