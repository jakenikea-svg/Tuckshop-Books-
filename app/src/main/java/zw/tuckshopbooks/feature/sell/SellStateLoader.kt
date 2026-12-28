package zw.tuckshopbooks.feature.sell

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class SellStateLoader(private val db: LedgerDatabase) {

    suspend fun load(
        shopId: String,
        currency: CurrencyCode,
        basket: List<SellLine> = emptyList()
    ): SellState = SellState(currency = currency, basket = basket)
}
