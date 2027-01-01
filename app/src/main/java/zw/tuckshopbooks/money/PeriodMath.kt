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
 * Section 8 of `docs/money-rules.md`: the four report filters.
 *
 * The day boundary is **shop-local midnight**, because an owner in Harare counts days from
 * their own midnight. Zimbabwe is on CAT (UTC+2) all year with no daylight saving, so
 * midnight happens exactly once per day and needs no ambiguity handling; that assumption is
 * checked by a test rather than assumed silently.
 */
object PeriodMath {

    val HARARE: ZoneId = ZoneId.of("Africa/Harare")

    fun range(period: Period, nowMillis: Long, zone: ZoneId = HARARE): PeriodRange {
        if (period == Period.ALL) return PeriodRange(0L, nowMillis)

        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val start = today.minusDays(period.lookbackDays).atStartOfDay(zone).toInstant().toEpochMilli()

        return PeriodRange(start, nowMillis)
    }
}
