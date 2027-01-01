package zw.tuckshopbooks.data

import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The boundary between `Money` and the database's `Long` + currency-code columns.
 *
 * [currencyOf] **refuses** an unknown code instead of falling back to USD. A silent fallback
 * would relabel a ZiG amount as dollars, which is the kind of bug an owner only discovers
 * when the totals do not add up weeks later.
 */
object MoneyMapping {

    fun currencyOf(code: String): CurrencyCode =
        CurrencyCode.entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
            ?: throw IllegalArgumentException(
                "Unknown currency code '$code' in the database. " +
                    "Expected one of ${CurrencyCode.entries.joinToString { it.code }}."
            )

    fun moneyOf(minor: Long, currencyCode: String): Money = Money.of(minor, currencyOf(currencyCode))

    fun minorOf(money: Money): Long = money.minor

    fun codeOf(money: Money): String = money.currency.code
}
