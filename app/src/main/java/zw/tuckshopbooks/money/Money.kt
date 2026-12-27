package zw.tuckshopbooks.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * An amount in exactly one currency, stored as integer minor units (cents).
 *
 * Two rules, both enforced here rather than hoped for:
 *
 * 1. **No floating point.** Amounts are `Long` minor units; parsing goes through
 *    [BigDecimal] and rounds half-up *once*, at the edge.
 * 2. **Currencies never mix.** [plus], [minus] and [compareTo] reject a different
 *    currency with [IllegalArgumentException]. A ZiG sale can never quietly become
 *    part of a USD total.
 *
 * A plain data class rather than a `value class`: Kotlin's inline classes hold exactly
 * one property and this needs two, and the allocation is irrelevant next to a database
 * round trip.
 */
data class Money(val minor: Long, val currency: CurrencyCode) : Comparable<Money> {

    companion object {

        fun of(minor: Long, currency: CurrencyCode): Money = Money(minor, currency)

        fun zero(currency: CurrencyCode): Money = Money(0, currency)

        /**
         * Parses what an owner actually types: `12.50`, `$12.50`, `1,250`, `ZiG 10`.
         *
         * Returns `null` for anything unparseable **and for negatives** — user input is
         * never negative; negative amounts come from arithmetic like a variance.
         */
        fun parse(input: String, currency: CurrencyCode): Money? {
            val cleaned = input.trim()
                .replace(",", "")
                .replace("$", "")
                .replace("ZiG", "", ignoreCase = true)
                .trim()

            if (cleaned.isEmpty()) return null

            return try {
                val minor = BigDecimal(cleaned)
                    .multiply(BigDecimal(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
                if (minor < 0L) null else Money(minor, currency)
            } catch (_: NumberFormatException) {
                null
            } catch (_: ArithmeticException) {
                null
            }
        }

        private fun sameCurrency(a: Money, b: Money) {
            require(a.currency == b.currency) {
                "Cannot combine ${a.currency.code} and ${b.currency.code} amounts: " +
                    "${a.format()} with ${b.format()}. USD and ZiG are separate ledgers."
            }
        }
    }

    /** `US$10.50`, `ZiG 100.00`, `-US$2.25` — the same text 1.1.0 showed. */
    fun format(): String {
        val absolute = if (minor < 0) -minor else minor
        val major = String.format(Locale.US, "%,d", absolute / 100)
        val cents = (absolute % 100).toString().padStart(2, '0')
        val sign = if (minor < 0) "-" else ""
        return "$sign${currency.symbol}$major.$cents"
    }

    operator fun plus(other: Money): Money {
        sameCurrency(this, other)
        return Money(minor + other.minor, currency)
    }

    operator fun minus(other: Money): Money {
        sameCurrency(this, other)
        return Money(minor - other.minor, currency)
    }

    operator fun times(quantity: Int): Money = Money(minor * quantity, currency)

    operator fun unaryMinus(): Money = Money(-minor, currency)

    override fun compareTo(other: Money): Int {
        sameCurrency(this, other)
        return minor.compareTo(other.minor)
    }

    val isZero: Boolean get() = minor == 0L

    val isNegative: Boolean get() = minor < 0L

    val absoluteValue: Money get() = if (minor < 0L) Money(-minor, currency) else this
}
