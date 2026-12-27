package zw.tuckshopbooks.money

/**
 * The two currencies that circulate side by side in a Zimbabwean tuckshop.
 *
 * There is no exchange rate anywhere in this app on purpose: USD and ZiG are separate
 * ledgers, and [Money] refuses to combine them.
 */
enum class CurrencyCode(val code: String, val symbol: String, val displayLabel: String) {
    USD("USD", "US$", "US Dollar (USD)"),
    ZIG("ZIG", "ZiG ", "Zimbabwe Gold (ZiG)");

    companion object {
        fun fromCode(raw: String): CurrencyCode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: USD
    }
}
