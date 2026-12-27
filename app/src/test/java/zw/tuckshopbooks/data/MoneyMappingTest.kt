package zw.tuckshopbooks.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

class MoneyMappingTest {

    @Test
    fun readsBothCurrenciesBackFromTheDatabaseCode() {
        assertEquals(CurrencyCode.USD, MoneyMapping.currencyOf("USD"))
        assertEquals(CurrencyCode.ZIG, MoneyMapping.currencyOf("ZIG"))
        assertEquals(Money.of(1050, CurrencyCode.USD), MoneyMapping.moneyOf(1050, "USD"))
        assertEquals(Money.of(1050, CurrencyCode.ZIG), MoneyMapping.moneyOf(1050, "ZIG"))
    }

    @Test
    fun roundTripsWithoutLosingTheCurrency() {
        listOf(CurrencyCode.USD, CurrencyCode.ZIG).forEach { currency ->
            val original = Money.of(123_456, currency)
            val restored = MoneyMapping.moneyOf(MoneyMapping.minorOf(original), MoneyMapping.codeOf(original))

            assertEquals(original, restored)
        }
    }

    @Test
    fun refusesAnUnknownCurrencyInsteadOfAssumingDollars() {
        // Reading "ZWL" or a typo as USD would silently mislabel a shop's money.
        val failure = assertThrows(IllegalArgumentException::class.java) {
            MoneyMapping.moneyOf(100, "ZWL")
        }

        assertTrue(
            "Message should name the bad code, was: ${failure.message}",
            failure.message.orEmpty().contains("ZWL")
        )
    }
}
