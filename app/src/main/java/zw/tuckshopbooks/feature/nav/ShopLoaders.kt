package zw.tuckshopbooks.feature.nav

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import zw.tuckshopbooks.data.db.LedgerDatabase
import kotlinx.coroutines.launch
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.repository.CreditRepository
import zw.tuckshopbooks.feature.backup.BackupActions
import zw.tuckshopbooks.feature.backup.BackupScreen
import zw.tuckshopbooks.feature.backup.BackupState
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.feature.debts.DebtRow
import zw.tuckshopbooks.feature.debts.DebtsActions
import zw.tuckshopbooks.feature.debts.DebtsScreen
import zw.tuckshopbooks.feature.debts.DebtsState
import zw.tuckshopbooks.feature.ledger.LedgerActions
import zw.tuckshopbooks.feature.ledger.LedgerEntry
import zw.tuckshopbooks.feature.ledger.LedgerScreen
import zw.tuckshopbooks.feature.ledger.LedgerState
import zw.tuckshopbooks.feature.cash.CashActions
import zw.tuckshopbooks.feature.cash.CashScreen
import zw.tuckshopbooks.feature.cash.CashState
import zw.tuckshopbooks.feature.expenses.ExpenseActions
import zw.tuckshopbooks.feature.expenses.ExpenseRow
import zw.tuckshopbooks.feature.expenses.ExpenseScreen
import zw.tuckshopbooks.feature.expenses.ExpenseState
import zw.tuckshopbooks.feature.history.HistoryActions
import zw.tuckshopbooks.feature.history.HistoryRow
import zw.tuckshopbooks.feature.history.HistoryScreen
import zw.tuckshopbooks.feature.history.HistoryState
import zw.tuckshopbooks.feature.home.HomeStateLoader
import zw.tuckshopbooks.feature.reports.PeriodTotals
import zw.tuckshopbooks.feature.reports.ReportActions
import zw.tuckshopbooks.feature.reports.ReportScreen
import zw.tuckshopbooks.feature.reports.ReportState
import zw.tuckshopbooks.feature.sell.SellStateLoader
import zw.tuckshopbooks.feature.settings.SettingsActions
import zw.tuckshopbooks.feature.settings.SettingsScreen
import zw.tuckshopbooks.feature.settings.SettingsState
import zw.tuckshopbooks.feature.shell.MoreLink
import zw.tuckshopbooks.feature.shell.TuckshopTab
import zw.tuckshopbooks.feature.stock.StockActions
import zw.tuckshopbooks.feature.stock.StockRow
import zw.tuckshopbooks.feature.stock.StockScreen
import zw.tuckshopbooks.feature.stock.StockState
import zw.tuckshopbooks.feature.stockcount.CountRow
import zw.tuckshopbooks.feature.stockcount.StockCountActions
import zw.tuckshopbooks.feature.stockcount.StockCountScreen
import zw.tuckshopbooks.feature.stockcount.StockCountState
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.Period
import zw.tuckshopbooks.money.PeriodMath

/**
 * Reads one shop out of the database in the shape each screen wants.
 *
 * Plain suspend reads with no Compose in them, so the screens stay testable on their own and
 * this class can be exercised against a Room database without a UI.
 */
class ShopLoaders(
    private val db: LedgerDatabase,
    private val shopId: String,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    private suspend fun shopCurrency(): CurrencyCode =
        currencyOf(dao.shopById(shopId)?.defaultCurrency)

    private fun currencyOf(code: String?): CurrencyCode =
        CurrencyCode.entries.firstOrNull { it.code == code } ?: CurrencyCode.USD

    suspend fun stock(): StockState = StockState(
        currency = shopCurrency(),
        rows = dao.products(shopId)
            .filter { it.isActive }
            .map { StockRow(id = it.id, name = it.name, onHand = it.quantity) }
            .sortedBy { it.name }
    )

    suspend fun stockCount(): StockCountState = StockCountState(
        rows = dao.products(shopId)
            .filter { it.isActive }
            .map { CountRow(productId = it.id, name = it.name, expected = it.quantity) }
            .sortedBy { it.name }
    )

    suspend fun expenses(): ExpenseState = ExpenseState(
        rows = dao.expenses(shopId)
            .sortedByDescending { it.createdAt }
            .map { expense ->
                ExpenseRow(
                    id = expense.id,
                    label = expense.description,
                    category = expense.category,
                    amount = Money.of(expense.amountMinor, currencyOf(expense.currency))
                )
            }
    )

    suspend fun history(): HistoryState {
        val formatter = SimpleDateFormat("d MMM HH:mm", Locale.UK)
        return HistoryState(
            rows = dao.sales(shopId)
                .sortedByDescending { it.createdAt }
                .map { sale ->
                    HistoryRow(
                        id = sale.id,
                        saleNumber = sale.saleNumber,
                        whenText = formatter.format(Date(sale.createdAt)),
                        total = Money.of(sale.totalMinor, currencyOf(sale.currency)),
                        isReversed = sale.reversedAt != null
                    )
                }
        )
    }

    suspend fun reports(period: Period): ReportState {
        val range = PeriodMath.range(period, clock())
        val sold = dao.sales(shopId).filter { it.status == "COMPLETED" && range.contains(it.createdAt) }
        val usd = sold.filter { it.currency == CurrencyCode.USD.code }.sumOf { it.totalMinor }
        val zig = sold.filter { it.currency == CurrencyCode.ZIG.code }.sumOf { it.totalMinor }

        return ReportState(
            period = period,
            totals = PeriodTotals(
                sales = sold.size,
                usdSales = Money.of(usd, CurrencyCode.USD),
                zigSales = Money.of(zig, CurrencyCode.ZIG)
            )
        )
    }

    suspend fun cash(): CashState {
        val currency = shopCurrency()
        val session = dao.cashSessions(shopId)
            .filter { it.status == "OPEN" && it.currency == currency.code }
            .maxByOrNull { it.openedAt }
            ?: return CashState()

        return CashState(
            expected = Money.of(session.expectedClosingMinor, currency),
            counted = session.actualClosingMinor?.let { Money.of(it, currency) }
        )
    }

    /**
     * Every customer who owes the shop money, largest first.
     *
     * The position comes from `CreditRepository`, which allocates repayments oldest-sale-first:
     * re-deriving a balance here would be a second set of money rules, and two sets of money
     * rules is how a shop argues with its own books.
     */
    suspend fun debts(): DebtsState {
        val credit = CreditRepository(db, clock)
        val currency = shopCurrency()
        val rows = dao.customers(shopId)
            .filter { it.isActive }
            .mapNotNull { customer ->
                val position = credit.position(shopId, customer.id, currency)
                if (position.balance.minor <= 0L) return@mapNotNull null
                val days = position.oldestUnpaidSaleMillis
                    ?.let { ((clock() - it) / MILLIS_PER_DAY).toInt() }
                    ?: 0
                DebtRow(
                    customerId = customer.id,
                    customerName = customer.name,
                    owing = position.balance,
                    daysOwing = days
                )
            }
            .sortedByDescending { it.owing.minor }

        return DebtsState(rows = rows)
    }

    /** One customer's book: what they took on credit, and what is left owing. */
    suspend fun ledger(customerId: String): LedgerState {
        val formatter = SimpleDateFormat("d MMM HH:mm", Locale.UK)
        val customer = dao.customers(shopId).firstOrNull { it.id == customerId }
        val position = CreditRepository(db, clock).position(shopId, customerId, shopCurrency())

        val entries = dao.sales(shopId)
            .filter { it.customerId == customerId }
            .sortedByDescending { it.createdAt }
            .map { sale ->
                LedgerEntry(
                    id = sale.id,
                    whenText = formatter.format(Date(sale.createdAt)),
                    description = sale.saleNumber,
                    amount = Money.of(sale.totalMinor, currencyOf(sale.currency))
                )
            }

        return LedgerState(
            customerName = customer?.name ?: "",
            entries = entries,
            owes = position.balance
        )
    }

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L
    }

    suspend fun settings(version: String): SettingsState = SettingsState(
        shopName = dao.shopById(shopId)?.name ?: "",
        ownerName = dao.primaryUser()?.fullName ?: "",
        currency = shopCurrency(),
        version = version
    )
}
