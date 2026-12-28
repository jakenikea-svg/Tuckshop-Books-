package zw.tuckshopbooks.feature.home

import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * Everything the Home screen shows, as plain data with no database and no Compose in sight.
 *
 * The two currencies stay apart all the way to the screen: there is no field here that could
 * hold a total of USD and ZiG, because such a number would not mean anything.
 */
data class HomeState(
    val shopName: String = "",
    val todaySalesCount: Int = 0,
    val todayUsd: Money = Money.zero(CurrencyCode.USD),
    val todayZig: Money = Money.zero(CurrencyCode.ZIG),
    val debtsUsd: Money = Money.zero(CurrencyCode.USD),
    val debtsZig: Money = Money.zero(CurrencyCode.ZIG),
    val cashExpectedUsd: Money = Money.zero(CurrencyCode.USD),
    val cashCountedUsd: Money? = null,
    val lowStockNames: List<String> = emptyList(),
    val isLoading: Boolean = true
) {
    val hasSoldToday: Boolean get() = todaySalesCount > 0

    /** The worst a shelf can be: named, so the owner can go and look. */
    val lowStockSummary: String?
        get() = when (lowStockNames.size) {
            0 -> null
            1 -> "${lowStockNames.first()} is running out"
            2 -> "${lowStockNames[0]} and ${lowStockNames[1]} are running out"
            else -> "${lowStockNames[0]}, ${lowStockNames[1]} and ${lowStockNames.size - 2} more are running out"
        }
}

/** The one place a Home screen is allowed to tell the app what to do. */
data class HomeActions(
    val onRecordSale: () -> Unit = {},
    val onOpenStock: () -> Unit = {},
    val onOpenDebts: () -> Unit = {}
)
