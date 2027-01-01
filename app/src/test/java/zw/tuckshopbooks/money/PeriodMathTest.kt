package zw.tuckshopbooks.money

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Section 8 of `docs/money-rules.md`: the report filters.
 *
 * "This week" is the week an owner is standing in, and an owner in Harare counts days from
 * Harare midnight — not from UTC, and not from wherever the phone was last set. Zimbabwe has
 * no daylight saving, which is the only reason midnight is a safe boundary here.
 */
class PeriodMathTest {

    private fun harare(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
        second: Int = 0
    ): Long = ZonedDateTime.of(year, month, day, hour, minute, second, 0, PeriodMath.HARARE)
        .toInstant()
        .toEpochMilli()

    @Test
    fun todayStartsAtShopMidnight() {
        val now = harare(2026, 12, 26, hour = 10, minute = 30)

        val range = PeriodMath.range(Period.TODAY, now)

        assertEquals(harare(2026, 12, 26), range.startMillis)
        assertEquals(now, range.endMillis)
    }

    @Test
    fun thisWeekIncludesTodaySoItStartsSixDaysBack() {
        val now = harare(2026, 12, 26, hour = 10, minute = 30)

        val range = PeriodMath.range(Period.WEEK, now)

        assertEquals(harare(2026, 12, 20), range.startMillis)
    }

    @Test
    fun thisMonthStartsTwentyNineDaysBack() {
        val now = harare(2026, 12, 26, hour = 10)

        val range = PeriodMath.range(Period.MONTH, now)

        assertEquals(harare(2026, 11, 27), range.startMillis)
    }

    @Test
    fun allTimeStartsAtTheEpoch() {
        val range = PeriodMath.range(Period.ALL, harare(2026, 12, 26))

        assertEquals(0L, range.startMillis)
    }

    @Test
    fun harareMidnightIsNotUtcMidnight() {
        // 00:30 on 1 January in Harare is still 31 December in UTC. A report that used UTC
        // would put this sale in last year.
        val now = harare(2025, 1, 1, hour = 0, minute = 30)

        val range = PeriodMath.range(Period.TODAY, now)

        assertEquals(harare(2025, 1, 1), range.startMillis)
        assertEquals(now, range.endMillis)
    }

    @Test
    fun aRangeIncludesItsOwnEdgesAndNothingBefore() {
        val now = harare(2026, 12, 26, hour = 10)
        val range = PeriodMath.range(Period.WEEK, now)

        assertTrue(range.contains(range.startMillis))
        assertTrue(range.contains(now))
        assertFalse(range.contains(range.startMillis - 1))
    }
}
