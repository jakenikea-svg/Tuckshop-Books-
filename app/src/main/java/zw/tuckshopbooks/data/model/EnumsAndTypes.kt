package zw.tuckshopbooks.data.model

enum class CurrencyCode(val code: String, val symbol: String, val displayLabel: String) {
    USD("USD", "US$", "US Dollar (USD)"),
    ZIG("ZIG", "ZiG ", "Zimbabwe Gold (ZiG)");

    companion object {
        fun fromCode(raw: String): CurrencyCode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: USD
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    MOBILE_MONEY("Mobile Money");

    companion object {
        fun fromName(raw: String): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class SaleMode(val label: String) {
    INDIVIDUAL("Individual"),
    STOCK_COUNT("Stock Count");

    companion object {
        fun fromName(raw: String): SaleMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INDIVIDUAL
    }
}

enum class SaleStatus(val label: String) {
    COMPLETED("Completed"),
    REVERSED("Reversed");

    companion object {
        fun fromName(raw: String): SaleStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COMPLETED
    }
}

enum class SessionStatus(val label: String) {
    OPEN("Open"),
    CLOSED("Closed");

    companion object {
        fun fromName(raw: String): SessionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class StockMovementType(val label: String, val isOutflow: Boolean) {
    OPENING("Opening Stock", false),
    RESTOCK("Restock", false),
    SALE("Sale", true),
    DAMAGED("Damaged", true),
    EXPIRED("Expired", true),
    ADJUSTMENT("Correction", false),
    RETURN("Customer Return", false),
    REVERSAL("Sale Reversal", false);

    companion object {
        fun fromName(raw: String): StockMovementType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ADJUSTMENT
    }
}

enum class ExpenseCategory(val label: String, val isOperatingExpense: Boolean) {
    STOCK_PURCHASE("Stock Purchases", false),
    TRANSPORT("Transport", true),
    RENT("Rent", true),
    ELECTRICITY("Electricity", true),
    WAGES("Wages", true),
    REPAIRS("Repairs", true),
    OTHER("Other Expenses", true);

    companion object {
        fun fromName(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class SyncStatus(val label: String) {
    PENDING("Pending"),
    SYNCED("Synced"),
    FAILED("Failed")
}

enum class DateRangeFilter(val label: String, val daysBack: Int?) {
    TODAY("Today", 0),
    WEEK("7 Days", 7),
    MONTH("30 Days", 30),
    ALL("All Time", null)
}

object ProductCatalogDefaults {
    val categories = listOf(
        "Groceries",
        "Drinks",
        "Bread & Bakery",
        "Dairy",
        "Snacks",
        "Toiletries",
        "Airtime & Data",
        "Household",
        "Other"
    )

    val units = listOf(
        "Piece",
        "Bottle",
        "Packet",
        "Loaf",
        "Can",
        "kg",
        "Litre",
        "Box",
        "Bundle"
    )
}
