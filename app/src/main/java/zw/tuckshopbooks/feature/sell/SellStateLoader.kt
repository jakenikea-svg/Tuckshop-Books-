package zw.tuckshopbooks.feature.sell

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * Feeds the sell screen from the real shelf: active products, in the chosen currency, at the
 * price and quantity the database holds right now.
 *
 * A basket is carried through a reload rather than rebuilt, because a reload happens whenever
 * anything else changes — and losing a half-built basket to a background refresh would be a
 * bug an owner would never forgive.
 */
class SellStateLoader(private val db: LedgerDatabase) {

    suspend fun load(
        shopId: String,
        currency: CurrencyCode,
        basket: List<SellLine> = emptyList()
    ): SellState {
        val products = db.ledgerDao().products(shopId)
            .filter { product -> product.isActive && product.currency == currency.code }
            .sortedBy { product -> product.name }
            .map { product ->
                SellProduct(
                    id = product.id,
                    name = product.name,
                    unitPrice = Money.of(product.sellingPriceMinor, currency),
                    onHand = product.quantity
                )
            }

        return SellState(
            currency = currency,
            products = products,
            basket = basket,
            discount = Money.zero(currency)
        )
    }
}
