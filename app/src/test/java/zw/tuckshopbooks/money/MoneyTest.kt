package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [Money] replaces the 1.1.0 pair of a bare `Long` and a helper object. The formatting
 * cases are copied from the old `FinancialEngineTest` so 2.0 cannot silently change what
 * an owner reads on screen; the currency cases are new, and are the reason the type exists.
 */
class MoneyTest {

    private val usd = CurrencyCode.USD
    private val zig = CurrencyCode.ZIG

    // --- formatting keeps 1.1.0 output exactly -------------------------------------------

    @Test
    fun formatsWholeAmountsWithTwoDecimals() {
        assertEquals("US$10.50", Money.of(1050, usd).format())
        assertEquals("US$0.00", Money.of(0, usd).format())
        assertEquals("ZiG 100.00", Money.of(10000, zig).format())
    }

    @Test
    fun formatsThousandsWithSeparators() {
        assertEquals("US$1,234.00", Money.of(123_400, usd).format())
        assertEquals("US$1,234,567.89", Money.of(123_456_789, usd).format())
    }

    @Test
    fun putsTheSignBeforeTheSymbol() {
        assertEquals("-US$2.25", Money.of(-225, usd).format())
        assertEquals("-ZiG 5.00", Money.of(-500, zig).format())
    }

    // --- parsing ------------------------------------------------------------------------

    @Test
    fun parsesWhatAnOwnerActuallyTypes() {
        assertEquals(Money.of(1250, usd), Money.parse("12.5", usd))
        assertEquals(Money.of(1250, usd), Money.parse("$12.50", usd))
        assertEquals(Money.of(125_000, usd), Money.parse("1,250", usd))
        assertEquals(Money.of(1000, zig), Money.parse("ZiG 10", zig))
        assertEquals(Money.of(999, usd), Money.parse("  9.99  ", usd))
    }

    @Test
    fun roundsHalfUpOnceWhenParsing() {
        // 1.005 * 100 = 100.5 exactly, so half-up gives 101 cents, not 100. My first
        // expectation here was wrong; the rounding rule was not.
        assertEquals(Money.of(101, usd), Money.parse("1.005", usd))
        assertEquals(Money.of(3, usd), Money.parse("0.025", usd))
    }

    @Test
    fun rejectsGarbageAndNegatives() {
        assertNull(Money.parse("", usd))
        assertNull(Money.parse("abc", usd))
        assertNull(Money.parse("1.2.3", usd))
        assertNull(Money.parse("-5.00", usd))
    }

    // --- arithmetic ---------------------------------------------------------------------

    @Test
    fun addsSubtractsAndMultipliesWithinOneCurrency() {
        assertEquals(Money.of(1500, usd), Money.of(1000, usd) + Money.of(500, usd))
        assertEquals(Money.of(250, usd), Money.of(1000, usd) - Money.of(750, usd))
        assertEquals(Money.of(360, usd), Money.of(120, usd) * 3)
        assertEquals(Money.of(-500, usd), -Money.of(500, usd))
    }

    @Test
    fun knowsWhenItIsZeroOrNegative() {
        assertTrue(Money.of(0, usd).isZero)
        assertTrue(Money.of(-1, usd).isNegative)
        assertTrue(!Money.of(1, usd).isNegative)
        assertTrue(!Money.of(1, usd).isZero)
    }

    @Test
    fun comparesWithinOneCurrency() {
        assertTrue(Money.of(100, usd) > Money.of(99, usd))
        assertTrue(Money.of(5, usd) <= Money.of(5, usd))
        assertEquals(Money.of(10, usd), Money.of(-10, usd).absoluteValue)
    }

    // --- the whole point: currencies never mix ------------------------------------------

    @Test
    fun addingAcrossCurrenciesThrowsInsteadOfInventingANumber() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            Money.of(1000, usd) + Money.of(1000, zig)
        }

        assertTrue(
            "Message should name both currencies, was: ${failure.message}",
            failure.message.orEmpty().contains("USD") && failure.message.orEmpty().contains("ZIG")
        )
    }

    @Test
    fun subtractingAndComparingAcrossCurrenciesAlsoThrow() {
        assertThrows(IllegalArgumentException::class.java) {
            Money.of(1000, usd) - Money.of(1000, zig)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Money.of(1000, usd) > Money.of(1000, zig)
        }
    }

    @Test
    fun zeroIsPerCurrency() {
        assertEquals(Money.of(0, usd), Money.zero(usd))
        assertEquals(Money.of(0, zig), Money.zero(zig))
    }
}
