package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.SaleLine
import zw.tuckshopbooks.money.SaleMath

/**
 * Writes the `E-####` estimate sale a stock count produces, for one currency.
 *
 * Split out of [StockRepository] to keep both files under the 400-line rule, and because it
 * is a different job: the repository asks what left the shelf, this turns that into a sale.
 * The money goes through [SaleMath], so an estimate obeys exactly the same payment rules as
 * a sale over the counter — including that mobile money cannot exceed the total and that
 * unallocated credit needs a customer.
 */
internal class EstimateWriter(private val db: LedgerDatabase) {

    private val dao get() = db.ledgerDao()

    suspend fun record(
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
}
