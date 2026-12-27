package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/** One product and how many of it are in the basket. */
data class BasketLine(val productId: String, val quantity: Int)

/**
 * Record sales. The only write path for `sales`, `sale_items`, `payments` and the stock
 * movements a sale causes.
 *
 * Placeholder: `SalesRepositoryTest` states the behaviour; implementing is the next commit.
 */
class SalesRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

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
    ): SaleEntity = SaleEntity(
        shopId = shopId,
        sessionId = "unused",
        saleNumber = "S-0000",
        saleMode = "INDIVIDUAL",
        currency = currency.code,
        subtotalMinor = 0,
        totalMinor = 0,
        createdAt = clock()
    )
}
