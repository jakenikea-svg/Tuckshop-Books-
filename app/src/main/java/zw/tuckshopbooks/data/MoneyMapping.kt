package zw.tuckshopbooks.data

import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The boundary between `Money` and the database's `Long` + currency code columns.
 *
 * Placeholder: `MoneyMappingTest` states the behaviour; implementing is the next commit.
 */
object MoneyMapping {

    fun currencyOf(code: String): CurrencyCode = CurrencyCode.USD

    fun moneyOf(minor: Long, currencyCode: String): Money = Money.of(minor, CurrencyCode.USD)

    fun minorOf(money: Money): Long = money.minor

    fun codeOf(money: Money): String = money.currency.code
}
