package zw.tuckshopbooks.money

import java.time.Instant
import java.time.ZoneId

enum class Period(val label: String, val lookbackDays: Long) {
    TODAY("Today", 0),
    WEEK("This week", 6),
    MONTH("This month", 29),
    ALL("All time", 0)
}

/** A half-inclusive-feeling window, stated as inclusive on both ends by [contains]. */
data class PeriodRange(val startMillis: Long, val endMillis: Long) {
    fun contains(millis: Long): Boolean = millis in startMillis..endMillis
}

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
object PeriodMath {

    val HARARE: ZoneId = ZoneId.of("Africa/Harare")

    fun range(period: Period, nowMillis: Long, zone: ZoneId = HARARE): PeriodRange =
        PeriodRange(0L, 0L)
}
