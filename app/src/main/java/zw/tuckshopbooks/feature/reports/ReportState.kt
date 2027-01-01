package zw.tuckshopbooks.feature.reports

import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.Period

/** What one period sold, in the currencies the shop actually takes. */
data class PeriodTotals(
    val sales: Int = 0,
    val usdSales: Money = Money.of(0, CurrencyCode.USD),
    val zigSales: Money = Money.of(0, CurrencyCode.ZIG)
)

data class ReportState(
    val period: Period = Period.TODAY,
    val totals: PeriodTotals? = null,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val hasSales: Boolean get() = (totals?.sales ?: 0) > 0

    val countText: String
        get() = when (val sold = totals?.sales ?: 0) {
            0 -> "No sales in this period"
            1 -> "1 sale"
            else -> "$sold sales"
        }
}

data class ReportActions(
    val onPeriodChange: (Period) -> Unit = {}
)
