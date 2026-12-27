package zw.tuckshopbooks.money

/**
 * An amount in one currency, stored as integer minor units (cents), never as a Double.
 *
 * Placeholder: `MoneyTest` states the behaviour this must have; implementing is the
 * next commit.
 */
data class Money(val minor: Long, val currency: CurrencyCode) {

    companion object {
        fun of(minor: Long, currency: CurrencyCode): Money = Money(minor, currency)

        fun parse(input: String, currency: CurrencyCode): Money? = null
    }

    operator fun plus(other: Money): Money = Money(minor + other.minor, currency)

    operator fun minus(other: Money): Money = Money(minor - other.minor, currency)

    operator fun times(quantity: Int): Money = Money(minor * quantity, currency)

    fun format(): String = ""
}
