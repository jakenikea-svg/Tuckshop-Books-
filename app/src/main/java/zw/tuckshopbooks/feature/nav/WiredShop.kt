package zw.tuckshopbooks.feature.nav

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlinx.coroutines.launch
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.repository.ProductCreationRepository
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.feature.backup.BackupActions
import zw.tuckshopbooks.feature.backup.BackupScreen
import zw.tuckshopbooks.feature.backup.BackupState
import zw.tuckshopbooks.feature.cash.CashActions
import zw.tuckshopbooks.feature.cash.CashScreen
import zw.tuckshopbooks.feature.cash.CashState
import zw.tuckshopbooks.feature.debts.DebtsActions
import zw.tuckshopbooks.feature.debts.DebtsScreen
import zw.tuckshopbooks.feature.debts.DebtsState
import zw.tuckshopbooks.feature.expenses.ExpenseActions
import zw.tuckshopbooks.feature.expenses.ExpenseScreen
import zw.tuckshopbooks.feature.expenses.ExpenseState
import zw.tuckshopbooks.feature.history.HistoryActions
import zw.tuckshopbooks.feature.history.HistoryScreen
import zw.tuckshopbooks.feature.history.HistoryState
import zw.tuckshopbooks.feature.home.HomeStateLoader
import zw.tuckshopbooks.feature.ledger.LedgerActions
import zw.tuckshopbooks.feature.ledger.LedgerScreen
import zw.tuckshopbooks.feature.ledger.LedgerState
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
import zw.tuckshopbooks.feature.stock.StockProductDraft
import zw.tuckshopbooks.feature.stock.StockScreen
import zw.tuckshopbooks.feature.stock.StockState
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.feature.stockcount.StockCountActions
import zw.tuckshopbooks.feature.stockcount.StockCountScreen
import zw.tuckshopbooks.feature.stockcount.StockCountState
import zw.tuckshopbooks.money.Period

/**
 * Binds every screen that is a read of the database to the shell.
 *
 * Screens whose job needs something this layer cannot supply stay out rather than appear with
 * an invented empty state: Debts needs a customer loop over `CreditRepository.position`,
 * Ledger needs a customer picker, and Backup needs a document picker owned by the Activity.
 */
@Composable
fun WiredShop(
    db: LedgerDatabase,
    shopId: String,
    version: String,
    modifier: Modifier = Modifier,
    clock: () -> Long = System::currentTimeMillis
) {
    val loaders = remember(db, shopId) { ShopLoaders(db, shopId, clock) }
    val backup = remember(db) { BackupRepository(db) }

    TuckshopNavHost(
        loadHome = { HomeStateLoader(db, clock).load(shopId) },
        loadSell = { currency, basket -> SellStateLoader(db).load(shopId, currency, basket) },
        modifier = modifier,
        slots = mapOf(
            TuckshopTab.STOCK to { StockTab(db, shopId, loaders, clock) },
            TuckshopTab.DEBTS to { DebtsTab(loaders) }
        ),
        moreLinks = listOf(
            MoreLink("expenses", "Expenses") to { ExpensesTab(loaders) },
            MoreLink("cash", "Cash") to { CashTab(loaders) },
            MoreLink("reports", "Reports") to { ReportsTab(loaders) },
            MoreLink("history", "History") to { HistoryTab(loaders) },
            MoreLink("stock-count", "Stock count") to { StockCountTab(loaders) },
            MoreLink("backup", "Backup") to { BackupTab(backup, shopId) },
            MoreLink("settings", "Settings") to { SettingsTab(loaders, version) }
        )
    )
}

@Composable
private fun StockTab(db: LedgerDatabase, shopId: String, loaders: ShopLoaders, clock: () -> Long) {
    var state by remember { mutableStateOf(StockState()) }
    var search by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val stockRepository = remember(db, clock) { ProductCreationRepository(db, clock) }
    LaunchedEffect(Unit) { state = loaders.stock() }

    StockScreen(
        state = state.copy(search = search),
        actions = StockActions(
            onSearchChange = { search = it },
            onAddProduct = {
                state = state.copy(
                    isAddingProduct = true,
                    error = null,
                    notice = null,
                    draft = StockProductDraft(currency = state.currency)
                )
            },
            onDraftChange = { draft -> state = state.copy(draft = draft, error = null) },
            onCancelAdd = {
                state = state.copy(isAddingProduct = false, isSaving = false, error = null)
            },
            onSaveProduct = { draft ->
                if (!state.isSaving) scope.launch {
                    state = state.copy(isSaving = true, error = null)
                    try {
                        val cost = Money.parse(draft.costPrice, draft.currency)
                            ?: throw IllegalArgumentException("Enter a valid cost price.")
                        val selling = Money.parse(draft.sellingPrice, draft.currency)
                            ?: throw IllegalArgumentException("Enter a valid selling price.")
                        val openingQuantity = draft.openingQuantity.toIntOrNull()
                            ?: throw IllegalArgumentException("Enter a whole opening quantity.")
                        val lowStockLevel = draft.lowStockLevel.toIntOrNull()
                            ?: throw IllegalArgumentException("Enter a whole low-stock level.")
                        val actorUserId = db.ledgerDao().primaryUser()?.id ?: "owner"
                        val added = stockRepository.addProduct(
                            shopId = shopId,
                            actorUserId = actorUserId,
                            name = draft.name,
                            category = draft.category,
                            unit = draft.unit,
                            currency = draft.currency,
                            costPriceMinor = cost.minor,
                            sellingPriceMinor = selling.minor,
                            openingQuantity = openingQuantity,
                            lowStockLevel = lowStockLevel
                        )
                        // The transaction is already committed. Update the visible shelf from its
                        // return value instead of making a fallible read look like a failed save.
                        state = state.withAddedProduct(added.id, added.name, added.quantity)
                    } catch (failure: IllegalArgumentException) {
                        state = state.copy(isSaving = false, error = failure.message ?: "Check the product details.")
                    } catch (_: Exception) {
                        state = state.copy(isSaving = false, error = "The product could not be saved. Try again.")
                    }
                }
            }
        )
    )
}

@Composable
private fun DebtsTab(loaders: ShopLoaders) {
    var state by remember { mutableStateOf(DebtsState()) }
    var openCustomer by remember { mutableStateOf<String?>(null) }
    var ledger by remember { mutableStateOf(LedgerState()) }

    LaunchedEffect(Unit) { state = loaders.debts() }
    LaunchedEffect(openCustomer) {
        openCustomer?.let { customerId -> ledger = loaders.ledger(customerId) }
    }

    val customer = openCustomer
    if (customer == null) {
        DebtsScreen(state = state, actions = DebtsActions(onOpenCustomer = { openCustomer = it }))
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryButton(
                label = "Back to debts",
                onClick = { openCustomer = null },
                modifier = Modifier.padding(TuckshopSpace.md)
            )
            LedgerScreen(state = ledger, actions = LedgerActions())
        }
    }
}

@Composable
private fun StockCountTab(loaders: ShopLoaders) {
    var state by remember { mutableStateOf(StockCountState()) }
    LaunchedEffect(Unit) { state = loaders.stockCount() }

    StockCountScreen(state = state, actions = StockCountActions())
}

@Composable
private fun ExpensesTab(loaders: ShopLoaders) {
    var state by remember { mutableStateOf(ExpenseState()) }
    LaunchedEffect(Unit) { state = loaders.expenses() }

    ExpenseScreen(state = state, actions = ExpenseActions())
}

@Composable
private fun CashTab(loaders: ShopLoaders) {
    var state by remember { mutableStateOf(CashState()) }
    LaunchedEffect(Unit) { state = loaders.cash() }

    CashScreen(state = state, actions = CashActions())
}

@Composable
private fun HistoryTab(loaders: ShopLoaders) {
    var state by remember { mutableStateOf(HistoryState()) }
    LaunchedEffect(Unit) { state = loaders.history() }

    HistoryScreen(state = state, actions = HistoryActions())
}

@Composable
private fun ReportsTab(loaders: ShopLoaders) {
    var period by remember { mutableStateOf(Period.TODAY) }
    var state by remember { mutableStateOf(ReportState(period = period)) }
    LaunchedEffect(period) { state = loaders.reports(period) }

    ReportScreen(state = state, actions = ReportActions(onPeriodChange = { period = it }))
}

/**
 * Backup, with the two document pickers it needs.
 *
 * The picker is an Activity concern, which is why this screen was the last one wired: the
 * export goes out through `CreateDocument` and the restore comes in through `OpenDocument`.
 * A restore always writes a safety copy into the app's own files first, because the one
 * irreversible thing this app can do to an owner is replace their books by mistake.
 */
@Composable
private fun BackupTab(backup: BackupRepository, shopId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(BackupState()) }

    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            state = state.copy(isWorking = true, error = null, notice = null)
            runCatching {
                val json = backup.export(shopId)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray())
                } ?: error("no stream")
            }.onSuccess {
                state = state.copy(isWorking = false, lastExportText = "Saved just now")
            }.onFailure {
                state = state.copy(isWorking = false, error = "The books could not be saved.")
            }
        }
    }

    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            state = state.copy(isWorking = true, error = null, notice = null)
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()
                    ?.use { it.readText() } ?: error("no stream")
                backup.restore(json) { safetyCopy ->
                    File(context.filesDir, "before-restore-\${System.currentTimeMillis()}.json")
                        .writeText(safetyCopy)
                }
            }.onSuccess {
                state = state.copy(isWorking = false, notice = "Books brought back.")
            }.onFailure {
                state = state.copy(isWorking = false, error = "That file could not be read as books.")
            }
        }
    }

    BackupScreen(
        state = state,
        actions = BackupActions(
            onExport = { create.launch("tuckshop-books.json") },
            onRestore = { open.launch(arrayOf("application/json")) }
        )
    )
}

@Composable
private fun SettingsTab(loaders: ShopLoaders, version: String) {
    var state by remember { mutableStateOf(SettingsState(version = version)) }
    LaunchedEffect(Unit) { state = loaders.settings(version) }

    SettingsScreen(state = state, actions = SettingsActions())
}
