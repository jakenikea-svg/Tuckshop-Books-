package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.local.CashSessionEntity
import zw.tuckshopbooks.data.local.CustomerEntity
import zw.tuckshopbooks.data.local.DebtPaymentEntity
import zw.tuckshopbooks.data.local.ExpenseEntity
import zw.tuckshopbooks.data.local.PaymentEntity
import zw.tuckshopbooks.data.local.ProductEntity
import zw.tuckshopbooks.data.local.SaleEntity
import zw.tuckshopbooks.data.local.SaleItemEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.DateRangeFilter
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CurrencySummary(
    val currency: CurrencyCode,
    val totalSalesMinor: Long = 0L,
    val estimatedSalesMinor: Long = 0L,
    val hasEstimatedSales: Boolean = false,
    val cashReceivedMinor: Long = 0L,
    val mobileMoneyMinor: Long = 0L,
    val creditIssuedMinor: Long = 0L,
    val debtRepaymentsMinor: Long = 0L,
    val operatingExpensesMinor: Long = 0L,
    val stockPurchasesMinor: Long = 0L,
    val cogsMinor: Long = 0L,
    val grossProfitMinor: Long = 0L,
    val netProfitMinor: Long = 0L,
    val saleCount: Int = 0,
    val totalOutstandingDebtMinor: Long = 0L
)

data class CustomerDebtSummary(
    val customer: CustomerEntity,
    val usdBalanceMinor: Long,
    val zigBalanceMinor: Long,
    val lastCreditAt: Long?,
    val isOverdue: Boolean,
    val usdOverdue: Boolean = false,
    val zigOverdue: Boolean = false
)

data class LedgerEntry(
    val id: String,
    val timestamp: Long,
    val title: String,
    val subtitle: String,
    val currency: CurrencyCode,
    val amountDeltaMinor: Long, // positive = increases debt, negative = reduces debt
    val runningBalanceMinor: Long = 0L,
    val isRepayment: Boolean = false
)

data class StockHealthSummary(
    val totalActive: Int,
    val inStock: Int,
    val lowStock: Int,
    val outOfStock: Int
)

data class CashAccountSummary(
    val currency: CurrencyCode,
    val paymentMethod: PaymentMethod,
    val session: CashSessionEntity?,
    val openingBalanceMinor: Long,
    val saleReceiptsMinor: Long,
    val debtRepaymentsMinor: Long,
    val expensePaymentsMinor: Long,
    val expectedClosingMinor: Long,
    val actualClosingMinor: Long?,
    val differenceMinor: Long?,
    val lastClosedVarianceMinor: Long? = null,
    val lastClosedAt: Long? = null
)

/**
 * Pure integer minor-unit financial engine for Tuckshop Books.
 * Strictly separates USD and ZiG ledgers; never mixes currencies.
 */
object FinancialEngine {

    private const val HARARE_TZ_ID = "Africa/Harare"
    private const val OVERDUE_DAYS = 14L
    private const val MILLIS_PER_DAY = 86_400_000L

    private fun harareTimeZone(): TimeZone = TimeZone.getTimeZone(HARARE_TZ_ID)

    fun formatMoney(minorUnits: Long, currency: CurrencyCode, showPlus: Boolean = false): String {
        val sign = when {
            minorUnits < 0 -> "-"
            showPlus && minorUnits > 0 -> "+"
            else -> ""
        }
        val absMinor = kotlin.math.abs(minorUnits)
        val major = absMinor / 100
        val cents = absMinor % 100
        val symbols = DecimalFormatSymbols(Locale.US)
        val formattedMajor = DecimalFormat("#,##0", symbols).format(major)
        val formattedCents = cents.toString().padStart(2, '0')
        return "$sign${currency.symbol}$formattedMajor.$formattedCents"
    }

    fun formatMinorPlain(minorUnits: Long): String {
        val absMinor = kotlin.math.abs(minorUnits)
        val major = absMinor / 100
        val cents = absMinor % 100
        val sign = if (minorUnits < 0) "-" else ""
        return "$sign$major.${cents.toString().padStart(2, '0')}"
    }

    /**
     * Parses user-entered decimal string (e.g. "12.5", "12.50", "1,000") into integer minor units.
     * Returns null if invalid or negative (unless allowNegative is true).
     */
    fun parseMoneyToMinor(input: String, allowNegative: Boolean = false): Long? {
        val cleaned = input.trim().replace(",", "").replace("$", "").replace("ZiG", "", ignoreCase = true).trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
                .multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
            val result = bd.longValueExact()
            if (!allowNegative && result < 0L) null else result
        } catch (_: Exception) {
            null
        }
    }

    fun formatDateTimeHarare(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).apply {
            timeZone = harareTimeZone()
        }
        return fmt.format(Date(epochMillis))
    }

    fun formatDateHarare(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = harareTimeZone()
        }
        return fmt.format(Date(epochMillis))
    }

    fun formatTimeHarare(epochMillis: Long): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = harareTimeZone()
        }
        return fmt.format(Date(epochMillis))
    }

    fun startOfTodayHarareMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(harareTimeZone()).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startMillisForFilter(filter: DateRangeFilter, nowMillis: Long = System.currentTimeMillis()): Long {
        val todayStart = startOfTodayHarareMillis(nowMillis)
        return when (filter) {
            DateRangeFilter.TODAY -> todayStart
            DateRangeFilter.WEEK -> todayStart - (6L * MILLIS_PER_DAY)
            DateRangeFilter.MONTH -> todayStart - (29L * MILLIS_PER_DAY)
            DateRangeFilter.ALL -> 0L
        }
    }

    /**
     * Formula from spec §3.3B:
     * Estimated quantity sold = Opening + Restocked - Closing - Wastage
     */
    fun calculateEstimatedSold(
        openingQuantity: Int,
        restockedQuantity: Int,
        closingQuantity: Int,
        wastedQuantity: Int
    ): Int {
        return (openingQuantity + restockedQuantity - closingQuantity - wastedQuantity).coerceAtLeast(0)
    }

    /**
     * Computes complete currency-isolated summary matching spec §3.6, §3.7, §6.2, §6.4:
     * - Stock purchases are tracked separately and NOT deducted as operating expenses.
     * - Debt repayments are cash/mobile receipts, NOT new sales.
     * - Reversed/voided sales are excluded from revenue, COGS, credit, and checkout receipts.
     */
    fun computeCurrencySummary(
        currency: CurrencyCode,
        sales: List<SaleEntity>,
        saleItems: List<SaleItemEntity>,
        payments: List<PaymentEntity>,
        debtPayments: List<DebtPaymentEntity>,
        expenses: List<ExpenseEntity>,
        fromMillis: Long,
        toMillis: Long = Long.MAX_VALUE
    ): CurrencySummary {
        val validSalesInPeriod = sales.filter {
            it.currency == currency.code &&
                SaleStatus.fromName(it.status) == SaleStatus.COMPLETED &&
                it.createdAt in fromMillis..toMillis
        }
        val validSaleIdsInPeriod = validSalesInPeriod.map { it.id }.toSet()

        val allValidSaleIdsForCurrency = sales.filter {
            it.currency == currency.code && SaleStatus.fromName(it.status) == SaleStatus.COMPLETED
        }.map { it.id }.toSet()

        val totalSales = validSalesInPeriod.sumOf { it.totalMinor }
        val estimatedSales = validSalesInPeriod.filter { it.isEstimate }.sumOf { it.totalMinor }

        val periodPayments = payments.filter { it.saleId in validSaleIdsInPeriod && it.currency == currency.code }
        val cashFromSales = periodPayments.filter { PaymentMethod.fromName(it.paymentMethod) == PaymentMethod.CASH }
            .sumOf { it.amountMinor }
        val mobileFromSales = periodPayments.filter { PaymentMethod.fromName(it.paymentMethod) == PaymentMethod.MOBILE_MONEY }
            .sumOf { it.amountMinor }

        val creditIssued = validSalesInPeriod.sumOf { sale ->
            val paid = periodPayments.filter { it.saleId == sale.id }.sumOf { it.amountMinor }
            (sale.totalMinor - paid).coerceAtLeast(0L)
        }

        val periodDebtPayments = debtPayments.filter {
            it.currency == currency.code && it.createdAt in fromMillis..toMillis
        }
        val debtRepaymentsTotal = periodDebtPayments.sumOf { it.amountMinor }
        val cashFromDebt = periodDebtPayments.filter { PaymentMethod.fromName(it.paymentMethod) == PaymentMethod.CASH }
            .sumOf { it.amountMinor }
        val mobileFromDebt = periodDebtPayments.filter { PaymentMethod.fromName(it.paymentMethod) == PaymentMethod.MOBILE_MONEY }
            .sumOf { it.amountMinor }

        val periodExpenses = expenses.filter {
            it.currency == currency.code && it.createdAt in fromMillis..toMillis
        }
        val operatingExpenses = periodExpenses.filter {
            ExpenseCategory.fromName(it.category).isOperatingExpense
        }.sumOf { it.amountMinor }
        val stockPurchases = periodExpenses.filter {
            !ExpenseCategory.fromName(it.category).isOperatingExpense
        }.sumOf { it.amountMinor }

        val cogs = saleItems.filter { it.saleId in validSaleIdsInPeriod }
            .sumOf { it.costPriceMinor * it.quantity.toLong() }

        val grossProfit = totalSales - cogs
        val netProfit = grossProfit - operatingExpenses

        // Total outstanding debt (sum per-customer non-negative balances so one customer's
        // overpayment never offsets another customer's unpaid balance)
        val paymentsBySale = payments.groupBy { it.saleId }
        val creditByCustomer = sales.filter { it.id in allValidSaleIdsForCurrency }
            .groupBy { it.customerId ?: "" }
            .mapValues { (_, custSales) ->
                custSales.sumOf { sale ->
                    val paid = paymentsBySale[sale.id].orEmpty().sumOf { it.amountMinor }
                    (sale.totalMinor - paid).coerceAtLeast(0L)
                }
            }
        val repaidByCustomer = debtPayments.filter { it.currency == currency.code }
            .groupBy { it.customerId }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        val customerKeys = creditByCustomer.keys + repaidByCustomer.keys
        val totalOutstandingDebt = customerKeys.sumOf { key ->
            ((creditByCustomer[key] ?: 0L) - (repaidByCustomer[key] ?: 0L)).coerceAtLeast(0L)
        }

        return CurrencySummary(
            currency = currency,
            totalSalesMinor = totalSales,
            estimatedSalesMinor = estimatedSales,
            hasEstimatedSales = estimatedSales > 0L,
            cashReceivedMinor = cashFromSales + cashFromDebt,
            mobileMoneyMinor = mobileFromSales + mobileFromDebt,
            creditIssuedMinor = creditIssued,
            debtRepaymentsMinor = debtRepaymentsTotal,
            operatingExpensesMinor = operatingExpenses,
            stockPurchasesMinor = stockPurchases,
            cogsMinor = cogs,
            grossProfitMinor = grossProfit,
            netProfitMinor = netProfit,
            saleCount = validSalesInPeriod.size,
            totalOutstandingDebtMinor = totalOutstandingDebt
        )
    }

    fun computeCustomerDebts(
        customers: List<CustomerEntity>,
        sales: List<SaleEntity>,
        payments: List<PaymentEntity>,
        debtPayments: List<DebtPaymentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<CustomerDebtSummary> {
        val overdueCutoff = nowMillis - (OVERDUE_DAYS * MILLIS_PER_DAY)
        val paymentsBySale = payments.groupBy { it.saleId }

        return customers.map { customer ->
            val customerSales = sales.filter {
                it.customerId == customer.id && SaleStatus.fromName(it.status) == SaleStatus.COMPLETED
            }
            val customerDebtPayments = debtPayments.filter { it.customerId == customer.id }

            fun creditSalesFor(currency: CurrencyCode): List<Pair<SaleEntity, Long>> {
                return customerSales
                    .filter { it.currency == currency.code }
                    .sortedBy { it.createdAt }
                    .mapNotNull { sale ->
                        val paid = paymentsBySale[sale.id].orEmpty().sumOf { it.amountMinor }
                        val unpaid = (sale.totalMinor - paid).coerceAtLeast(0L)
                        if (unpaid > 0L) sale to unpaid else null
                    }
            }

            fun balanceAndOverdueFor(currency: CurrencyCode): Pair<Long, Boolean> {
                val creditSales = creditSalesFor(currency)
                var remainingRepaid = customerDebtPayments
                    .filter { it.currency == currency.code }
                    .sumOf { it.amountMinor }
                val totalCredit = creditSales.sumOf { it.second }
                val balance = (totalCredit - remainingRepaid).coerceAtLeast(0L)

                // Allocate repayments FIFO against oldest credit sales first so paid-off old
                // sales never falsely mark a customer overdue.
                var overdue = false
                for ((sale, unpaid) in creditSales) {
                    if (remainingRepaid >= unpaid) {
                        remainingRepaid -= unpaid
                    } else {
                        remainingRepaid = 0L
                        if (sale.createdAt < overdueCutoff) {
                            overdue = true
                        }
                        break
                    }
                }
                return balance to (balance > 0L && overdue)
            }

            val (usdBal, usdOverdue) = balanceAndOverdueFor(CurrencyCode.USD)
            val (zigBal, zigOverdue) = balanceAndOverdueFor(CurrencyCode.ZIG)
            val lastCredit = customerSales
                .filter { sale ->
                    val paid = paymentsBySale[sale.id].orEmpty().sumOf { it.amountMinor }
                    sale.totalMinor > paid
                }
                .maxOfOrNull { it.createdAt }

            CustomerDebtSummary(
                customer = customer,
                usdBalanceMinor = usdBal,
                zigBalanceMinor = zigBal,
                lastCreditAt = lastCredit,
                isOverdue = usdOverdue || zigOverdue,
                usdOverdue = usdOverdue,
                zigOverdue = zigOverdue
            )
        }
    }

    fun buildCustomerLedger(
        customerId: String,
        currency: CurrencyCode,
        sales: List<SaleEntity>,
        payments: List<PaymentEntity>,
        debtPayments: List<DebtPaymentEntity>
    ): List<LedgerEntry> {
        val paymentsBySale = payments.groupBy { it.saleId }
        val entries = mutableListOf<LedgerEntry>()

        sales.filter {
            it.customerId == customerId &&
                it.currency == currency.code &&
                SaleStatus.fromName(it.status) == SaleStatus.COMPLETED
        }.forEach { sale ->
            val paid = paymentsBySale[sale.id].orEmpty().sumOf { it.amountMinor }
            val unpaid = sale.totalMinor - paid
            if (unpaid > 0L) {
                val subtitle = if (paid > 0L) {
                    "Sale ${sale.saleNumber} • Total ${formatMoney(sale.totalMinor, currency)}, paid ${formatMoney(paid, currency)}"
                } else {
                    "Credit sale ${sale.saleNumber}"
                }
                entries.add(
                    LedgerEntry(
                        id = "sale_${sale.id}",
                        timestamp = sale.createdAt,
                        title = "Credit sale",
                        subtitle = subtitle,
                        currency = currency,
                        amountDeltaMinor = unpaid,
                        isRepayment = false
                    )
                )
            }
        }

        debtPayments.filter {
            it.customerId == customerId && it.currency == currency.code
        }.forEach { dp ->
            val method = PaymentMethod.fromName(dp.paymentMethod).label
            entries.add(
                LedgerEntry(
                    id = "dp_${dp.id}",
                    timestamp = dp.createdAt,
                    title = "Payment received",
                    subtitle = buildString {
                        append(method)
                        if (!dp.note.isNullOrBlank()) append(" • ${dp.note}")
                    },
                    currency = currency,
                    amountDeltaMinor = -dp.amountMinor,
                    isRepayment = true
                )
            )
        }

        val chronological = entries.sortedBy { it.timestamp }
        var running = 0L
        return chronological.map { entry ->
            running += entry.amountDeltaMinor
            entry.copy(runningBalanceMinor = running)
        }.reversed()
    }

    fun computeStockHealth(products: List<ProductEntity>): StockHealthSummary {
        val active = products.filter { it.isActive }
        return StockHealthSummary(
            totalActive = active.size,
            inStock = active.count { it.quantity > it.lowStockLevel },
            lowStock = active.count { it.quantity in 1..it.lowStockLevel },
            outOfStock = active.count { it.quantity <= 0 }
        )
    }

    fun computeCashAccountSummary(
        currency: CurrencyCode,
        paymentMethod: PaymentMethod,
        sessions: List<CashSessionEntity>,
        sales: List<SaleEntity>,
        payments: List<PaymentEntity>,
        debtPayments: List<DebtPaymentEntity>,
        expenses: List<ExpenseEntity>
    ): CashAccountSummary {
        val latestSession = sessions
            .filter { it.currency == currency.code && it.paymentAccount == paymentMethod.name }
            .maxByOrNull { it.openedAt }

        val sinceMillis = latestSession?.openedAt ?: startOfTodayHarareMillis()
        val opening = latestSession?.openingBalanceMinor ?: 0L
        val validSaleIds = sales.filter {
            it.currency == currency.code && SaleStatus.fromName(it.status) == SaleStatus.COMPLETED
        }.map { it.id }.toSet()

        val saleReceipts = payments.filter {
            it.saleId in validSaleIds &&
                it.currency == currency.code &&
                it.paymentMethod == paymentMethod.name &&
                it.createdAt >= sinceMillis
        }.sumOf { it.amountMinor }

        val debtReceipts = debtPayments.filter {
            it.currency == currency.code &&
                it.paymentMethod == paymentMethod.name &&
                it.createdAt >= sinceMillis
        }.sumOf { it.amountMinor }

        val expensePayments = expenses.filter {
            it.currency == currency.code &&
                it.paymentMethod == paymentMethod.name &&
                it.createdAt >= sinceMillis
        }.sumOf { it.amountMinor }

        val expected = opening + saleReceipts + debtReceipts - expensePayments
        val actual = latestSession?.actualClosingMinor
        val diff = if (actual != null) actual - expected else null
        val lastClosedSession = sessions
            .filter {
                it.currency == currency.code &&
                    it.paymentAccount == paymentMethod.name &&
                    it.status == "CLOSED" &&
                    it.differenceMinor != null
            }
            .maxByOrNull { it.closedAt ?: it.openedAt }

        return CashAccountSummary(
            currency = currency,
            paymentMethod = paymentMethod,
            session = latestSession,
            openingBalanceMinor = opening,
            saleReceiptsMinor = saleReceipts,
            debtRepaymentsMinor = debtReceipts,
            expensePaymentsMinor = expensePayments,
            expectedClosingMinor = expected,
            actualClosingMinor = actual,
            differenceMinor = diff,
            lastClosedVarianceMinor = lastClosedSession?.differenceMinor,
            lastClosedAt = lastClosedSession?.closedAt ?: lastClosedSession?.openedAt
        )
    }

    fun buildWhatsAppReminderMessage(
        customerName: String,
        shopName: String,
        usdBalanceMinor: Long,
        zigBalanceMinor: Long
    ): String {
        val cleanShop = shopName.trim().ifBlank { "our" }
        val shopPhrase = if (cleanShop.contains("tuckshop", ignoreCase = true)) cleanShop else "$cleanShop tuckshop"
        val parts = mutableListOf<String>()
        if (usdBalanceMinor > 0L) parts.add(formatMoney(usdBalanceMinor, CurrencyCode.USD))
        if (zigBalanceMinor > 0L) parts.add(formatMoney(zigBalanceMinor, CurrencyCode.ZIG))
        if (parts.isEmpty()) {
            return "Hello $customerName, thank you! Your $shopPhrase account is currently settled with no outstanding balance."
        }
        val amountText = parts.joinToString(" and ")
        return "Hello $customerName, your outstanding $shopPhrase balance is $amountText. Please arrange payment when convenient. Thank you."
    }

    fun normalizeZimbabwePhoneForWhatsApp(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.startsWith("263") -> digits
            digits.startsWith("0") && digits.length == 10 -> "263" + digits.drop(1)
            else -> digits
        }
    }

    fun generateSalesReportCsv(
        currency: CurrencyCode,
        sales: List<SaleEntity>,
        payments: List<PaymentEntity>,
        customers: List<CustomerEntity>,
        fromMillis: Long
    ): String {
        val custMap = customers.associateBy { it.id }
        val payMap = payments.groupBy { it.saleId }
        val rows = sales.filter { it.currency == currency.code && it.createdAt >= fromMillis }
            .sortedByDescending { it.createdAt }

        val sb = StringBuilder()
        sb.appendLine("SaleNumber,Date(Africa/Harare),Mode,Status,Customer,Currency,Total,CashPaid,MobilePaid,CreditIssued,IsEstimate")
        rows.forEach { sale ->
            val pList = payMap[sale.id].orEmpty()
            val cash = pList.filter { it.paymentMethod == PaymentMethod.CASH.name }.sumOf { it.amountMinor }
            val mobile = pList.filter { it.paymentMethod == PaymentMethod.MOBILE_MONEY.name }.sumOf { it.amountMinor }
            val credit = (sale.totalMinor - cash - mobile).coerceAtLeast(0L)
            val rawCustomerName = sale.customerId?.let { custMap[it]?.name } ?: "Walk-in"
            val customerName = csvCell(rawCustomerName)
            sb.appendLine(
                "${csvCell(sale.saleNumber)},${csvCell(formatDateTimeHarare(sale.createdAt).replace(",", ""))},${sale.saleMode},${sale.status},$customerName,${sale.currency},${formatMinorPlain(sale.totalMinor)},${formatMinorPlain(cash)},${formatMinorPlain(mobile)},${formatMinorPlain(credit)},${sale.isEstimate}"
            )
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val sanitized = raw.replace("\r", " ").replace("\n", " ").trim()
        return if (sanitized.contains(',') || sanitized.contains('"')) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }
}
