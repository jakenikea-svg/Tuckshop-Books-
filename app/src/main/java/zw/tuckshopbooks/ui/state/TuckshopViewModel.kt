package zw.tuckshopbooks.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import zw.tuckshopbooks.data.local.AuditLogEntity
import zw.tuckshopbooks.data.local.CashSessionEntity
import zw.tuckshopbooks.data.local.CustomerEntity
import zw.tuckshopbooks.data.local.DebtPaymentEntity
import zw.tuckshopbooks.data.local.ExpenseEntity
import zw.tuckshopbooks.data.local.PaymentEntity
import zw.tuckshopbooks.data.local.ProductEntity
import zw.tuckshopbooks.data.local.SaleEntity
import zw.tuckshopbooks.data.local.SaleItemEntity
import zw.tuckshopbooks.data.local.ShopEntity
import zw.tuckshopbooks.data.local.StockCountEntity
import zw.tuckshopbooks.data.local.StockMovementEntity
import zw.tuckshopbooks.data.local.StockSessionEntity
import zw.tuckshopbooks.data.local.SyncQueueEntity
import zw.tuckshopbooks.data.local.UserEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.DateRangeFilter
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.data.prefs.AppPreferences
import zw.tuckshopbooks.data.prefs.AppPrefsSnapshot
import zw.tuckshopbooks.data.prefs.PinAttemptResult
import zw.tuckshopbooks.data.repository.BackupPreview
import zw.tuckshopbooks.data.repository.CartLine
import zw.tuckshopbooks.data.repository.CheckoutPaymentInput
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.data.repository.TuckshopRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppEvent {
    data class Message(val text: String, val isError: Boolean = false) : AppEvent
    data class SaleCompleted(val saleNumber: String, val totalText: String) : AppEvent
}

data class ShopBundle(
    val isLoading: Boolean = true,
    val user: UserEntity? = null,
    val shop: ShopEntity? = null,
    val prefs: AppPrefsSnapshot = AppPrefsSnapshot(),
    val products: List<ProductEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val openSession: StockSessionEntity? = null,
    val stockCounts: List<StockCountEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val cashSessions: List<CashSessionEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val syncQueue: List<SyncQueueEntity> = emptyList()
)

private data class PartA(
    val products: List<ProductEntity>,
    val customers: List<CustomerEntity>,
    val openSession: StockSessionEntity?,
    val sales: List<SaleEntity>,
    val saleItems: List<SaleItemEntity>
)

private data class PartB(
    val payments: List<PaymentEntity>,
    val debtPayments: List<DebtPaymentEntity>,
    val expenses: List<ExpenseEntity>,
    val stockMovements: List<StockMovementEntity>,
    val cashSessions: List<CashSessionEntity>
)

private data class PartC(
    val stockCounts: List<StockCountEntity>,
    val auditLogs: List<AuditLogEntity>,
    val syncQueue: List<SyncQueueEntity>
)

@OptIn(ExperimentalCoroutinesApi::class)
class TuckshopViewModel(
    private val repository: TuckshopRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    /** Feedback for the lock screen: wrong-PIN guidance and lockout countdowns. */
    private val _lockMessage = MutableStateFlow<String?>(null)
    val lockMessage: StateFlow<String?> = _lockMessage.asStateFlow()

    /** When the app last left the foreground, used for the re-lock grace period. */
    private var backgroundedAtMillis: Long? = null

    // Cart state kept separate per currency so USD and ZiG are never mixed
    private val _activeSellCurrency = MutableStateFlow(CurrencyCode.USD)
    val activeSellCurrency: StateFlow<CurrencyCode> = _activeSellCurrency.asStateFlow()

    private val _cartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())
    val cartQuantities: StateFlow<Map<String, Int>> = _cartQuantities.asStateFlow()

    private val _reportFilter = MutableStateFlow(DateRangeFilter.TODAY)
    val reportFilter: StateFlow<DateRangeFilter> = _reportFilter.asStateFlow()

    private val _reportCurrency = MutableStateFlow(CurrencyCode.USD)
    val reportCurrency: StateFlow<CurrencyCode> = _reportCurrency.asStateFlow()

    val bundle: StateFlow<ShopBundle> = combine(
        repository.primaryUser,
        repository.activeShop,
        preferences.prefs
    ) { user, shop, prefs ->
        Triple(user, shop, prefs)
    }.flatMapLatest { (user, shop, prefs) ->
        if (shop == null) {
            flowOf(ShopBundle(isLoading = false, user = user, shop = null, prefs = prefs))
        } else {
            val partA = combine(
                repository.observeProducts(shop.id),
                repository.observeCustomers(shop.id),
                repository.observeOpenStockSession(shop.id),
                repository.observeSales(shop.id),
                repository.observeSaleItems(shop.id)
            ) { products, customers, openSession, sales, saleItems ->
                PartA(products, customers, openSession, sales, saleItems)
            }

            val partB = combine(
                repository.observePayments(shop.id),
                repository.observeDebtPayments(shop.id),
                repository.observeExpenses(shop.id),
                repository.observeStockMovements(shop.id),
                repository.observeCashSessions(shop.id)
            ) { payments, debtPayments, expenses, stockMovements, cashSessions ->
                PartB(payments, debtPayments, expenses, stockMovements, cashSessions)
            }

            val stockCountsFlow = repository.observeOpenStockSession(shop.id).flatMapLatest { sess ->
                if (sess != null && SaleMode.fromName(sess.mode) == SaleMode.STOCK_COUNT) {
                    repository.observeStockCounts(sess.id)
                } else {
                    flowOf(emptyList())
                }
            }

            val partC = combine(
                stockCountsFlow,
                repository.observeAuditLogs(shop.id),
                repository.observeSyncQueue(shop.id)
            ) { counts, audits, sync ->
                PartC(counts, audits, sync)
            }

            combine(partA, partB, partC) { a, b, c ->
                ShopBundle(
                    isLoading = false,
                    user = user,
                    shop = shop,
                    prefs = prefs,
                    products = a.products,
                    customers = a.customers,
                    openSession = a.openSession,
                    stockCounts = c.stockCounts,
                    sales = a.sales,
                    saleItems = a.saleItems,
                    payments = b.payments,
                    debtPayments = b.debtPayments,
                    expenses = b.expenses,
                    stockMovements = b.stockMovements,
                    cashSessions = b.cashSessions,
                    auditLogs = c.auditLogs,
                    syncQueue = c.syncQueue
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ShopBundle(isLoading = true)
    )

    private fun currentShopId(): String? = bundle.value.shop?.id

    fun setReportFilter(filter: DateRangeFilter) { _reportFilter.value = filter }
    fun setReportCurrency(currency: CurrencyCode) { _reportCurrency.value = currency }

    fun setSellCurrency(currency: CurrencyCode) {
        if (_activeSellCurrency.value != currency) {
            _activeSellCurrency.value = currency
            _cartQuantities.value = emptyMap()
        }
    }

    fun addToCart(product: ProductEntity) {
        if (product.currency != _activeSellCurrency.value.code) {
            _activeSellCurrency.value = CurrencyCode.fromCode(product.currency)
            _cartQuantities.value = mapOf(product.id to 1)
            return
        }
        _cartQuantities.update { current ->
            current + (product.id to ((current[product.id] ?: 0) + 1))
        }
    }

    fun updateCartQuantity(productId: String, qty: Int) {
        _cartQuantities.update { current ->
            if (qty <= 0) current - productId else current + (productId to qty)
        }
    }

    fun clearCart() { _cartQuantities.value = emptyMap() }

    /**
     * Attempts to unlock with [pin]. The outcome is surfaced through [lockMessage]
     * so the lock screen can distinguish a wrong PIN from a lockout without owning
     * any security policy itself.
     */
    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            when (val result = preferences.attemptPin(pin)) {
                is PinAttemptResult.Unlocked, is PinAttemptResult.PinNotSet -> {
                    _isUnlocked.value = true
                    _lockMessage.value = null
                }

                is PinAttemptResult.WrongPin -> {
                    _lockMessage.value = if (result.attemptsRemaining > 0) {
                        "Incorrect PIN. ${result.attemptsRemaining} attempt(s) left."
                    } else {
                        "Incorrect PIN."
                    }
                }

                is PinAttemptResult.LockedOut -> {
                    val seconds = (result.remainingMillis + 999L) / 1000L
                    _lockMessage.value = "Too many attempts. Try again in ${seconds}s."
                }
            }
        }
    }

    fun bypassLockWhenPinDisabled() {
        _isUnlocked.value = true
        _lockMessage.value = null
    }

    fun enablePin(pin: String) {
        viewModelScope.launch {
            runCatching { preferences.setPin(pin) }
                .onSuccess {
                    _isUnlocked.value = true
                    _lockMessage.value = null
                    _events.tryEmit(AppEvent.Message("App PIN lock enabled."))
                }
                .onFailure { e ->
                    _events.tryEmit(AppEvent.Message(e.message ?: "Could not set PIN.", isError = true))
                }
        }
    }

    /**
     * Disables the PIN lock. Requires the current PIN: without this check anyone
     * holding an unlocked phone could remove the lock from Settings in one tap.
     */
    fun disablePinWithPin(pin: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            val disabled = runCatching { preferences.disablePin(pin) }.getOrElse { false }
            if (disabled) {
                _isUnlocked.value = true
                _lockMessage.value = null
                _events.tryEmit(AppEvent.Message("App PIN lock disabled."))
            } else {
                val message = "Incorrect PIN. The lock stays on."
                onError(message)
                _events.tryEmit(AppEvent.Message(message, isError = true))
            }
        }
    }

    /** Records when the app went to the background so short trips do not force a re-lock. */
    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (bundle.value.prefs.pinEnabled) backgroundedAtMillis = nowMillis
    }

    /** Re-locks the app if it was away longer than [RE_LOCK_AFTER_MILLIS]. */
    fun onAppForegrounded(nowMillis: Long = System.currentTimeMillis()) {
        val since = backgroundedAtMillis ?: return
        backgroundedAtMillis = null
        if (!bundle.value.prefs.pinEnabled) return
        if (nowMillis - since >= RE_LOCK_AFTER_MILLIS) {
            _isUnlocked.value = false
            _lockMessage.value = null
        }
    }

    fun setupShop(
        ownerName: String,
        ownerPhone: String,
        ownerEmail: String?,
        shopName: String,
        shopAddress: String?,
        defaultCurrency: CurrencyCode,
        openingUsdCashMinor: Long,
        openingUsdMobileMinor: Long,
        openingZigCashMinor: Long,
        openingZigMobileMinor: Long,
        addStarterProducts: Boolean
    ) {
        viewModelScope.launch {
            runCatching {
                repository.setupShop(
                    ownerName = ownerName,
                    ownerPhone = ownerPhone,
                    ownerEmail = ownerEmail,
                    shopName = shopName,
                    shopAddress = shopAddress,
                    defaultCurrency = defaultCurrency,
                    openingUsdCashMinor = openingUsdCashMinor,
                    openingUsdMobileMinor = openingUsdMobileMinor,
                    openingZigCashMinor = openingZigCashMinor,
                    openingZigMobileMinor = openingZigMobileMinor,
                    addStarterProducts = addStarterProducts
                )
            }.onSuccess {
                _activeSellCurrency.value = defaultCurrency
                _reportCurrency.value = defaultCurrency
                _isUnlocked.value = true
                _events.tryEmit(AppEvent.Message("${it.name} is ready offline."))
            }.onFailure { e ->
                _events.tryEmit(AppEvent.Message(e.message ?: "Failed to create shop.", isError = true))
            }
        }
    }

    fun updateShopProfile(name: String, phone: String, address: String, defaultCurrency: CurrencyCode) {
        val current = bundle.value.shop ?: return
        if (name.isBlank()) {
            _events.tryEmit(AppEvent.Message("Shop name cannot be empty.", isError = true))
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.updateShopProfile(
                    current.copy(
                        name = name.trim(),
                        phone = phone.trim(),
                        address = address.trim().ifBlank { null },
                        defaultCurrency = defaultCurrency.code
                    )
                )
            }.onSuccess {
                _events.tryEmit(AppEvent.Message("Shop settings saved."))
            }.onFailure { e ->
                _events.tryEmit(AppEvent.Message(e.message ?: "Could not save settings.", isError = true))
            }
        }
    }

    fun loadStarterCatalog() {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching { repository.loadStarterCatalog(shopId) }
                .onSuccess { _events.tryEmit(AppEvent.Message("Starter products added to stock.")) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Failed to add starter items.", isError = true)) }
        }
    }

    fun addProduct(
        name: String,
        category: String,
        unit: String,
        currency: CurrencyCode,
        costPriceMinor: Long,
        sellingPriceMinor: Long,
        openingQuantity: Int,
        lowStockLevel: Int
    ) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching {
                repository.addProduct(
                    shopId = shopId,
                    name = name,
                    category = category,
                    unit = unit,
                    currency = currency,
                    costPriceMinor = costPriceMinor,
                    sellingPriceMinor = sellingPriceMinor,
                    openingQuantity = openingQuantity,
                    lowStockLevel = lowStockLevel
                )
            }.onSuccess {
                _events.tryEmit(AppEvent.Message("Added ${it.name}."))
            }.onFailure { e ->
                _events.tryEmit(AppEvent.Message(e.message ?: "Could not add product.", isError = true))
            }
        }
    }

    fun updateProduct(product: ProductEntity) {
        viewModelScope.launch {
            runCatching { repository.updateProduct(product) }
                .onSuccess { _events.tryEmit(AppEvent.Message("Updated ${product.name}. Past sales unchanged.")) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Could not update product.", isError = true)) }
        }
    }

    fun toggleArchiveProduct(product: ProductEntity) {
        viewModelScope.launch {
            runCatching { repository.toggleArchiveProduct(product) }
                .onSuccess {
                    val label = if (product.isActive) "archived" else "restored"
                    _events.tryEmit(AppEvent.Message("${product.name} $label."))
                }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Action failed.", isError = true)) }
        }
    }

    fun recordStockMovement(product: ProductEntity, type: StockMovementType, quantityDelta: Int, reason: String) {
        viewModelScope.launch {
            runCatching { repository.recordStockMovement(product, type, quantityDelta, reason) }
                .onSuccess { _events.tryEmit(AppEvent.Message("Stock updated for ${product.name}.")) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Stock update failed.", isError = true)) }
        }
    }

    fun completeSale(
        payment: CheckoutPaymentInput,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val shopId = currentShopId() ?: return
        val currency = _activeSellCurrency.value
        val productsById = bundle.value.products.associateBy { it.id }
        val lines = _cartQuantities.value.mapNotNull { (id, qty) ->
            productsById[id]
                ?.takeIf { it.isActive && it.currency == currency.code && qty > 0 }
                ?.let { CartLine(it, qty) }
        }
        viewModelScope.launch {
            runCatching { repository.recordIndividualSale(shopId, currency, lines, payment) }
                .onSuccess { sale ->
                    _cartQuantities.value = emptyMap()
                    _events.tryEmit(
                        AppEvent.SaleCompleted(
                            sale.saleNumber,
                            FinancialEngine.formatMoney(sale.totalMinor, currency)
                        )
                    )
                    onSuccess()
                }
                .onFailure { e ->
                    val msg = e.message ?: "Could not record sale."
                    onError(msg)
                    _events.tryEmit(AppEvent.Message(msg, isError = true))
                }
        }
    }

    fun reverseSale(saleId: String, reason: String) {
        viewModelScope.launch {
            runCatching { repository.reverseSale(saleId, reason) }
                .onSuccess { _events.tryEmit(AppEvent.Message("Sale reversed. Stock restored and history preserved.")) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Reversal failed.", isError = true)) }
        }
    }

    fun switchTradingMode(targetMode: SaleMode) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching { repository.closeCurrentSessionAndSwitchMode(shopId, targetMode) }
                .onSuccess {
                    _cartQuantities.value = emptyMap()
                    _events.tryEmit(AppEvent.Message("Switched to ${targetMode.label} mode."))
                }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Could not switch mode.", isError = true)) }
        }
    }

    fun updateStockCount(count: StockCountEntity, closingQty: Int, restockedQty: Int, wastedQty: Int) {
        viewModelScope.launch {
            runCatching { repository.updateStockCountLine(count, closingQty, restockedQty, wastedQty) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Update failed.", isError = true)) }
        }
    }

    fun reconcileStockCount(
        usdCashMinor: Long,
        usdMobileMinor: Long,
        usdCreditCustomerId: String?,
        zigCashMinor: Long,
        zigMobileMinor: Long,
        zigCreditCustomerId: String?,
        onSuccess: () -> Unit
    ) {
        val shopId = currentShopId() ?: return
        val session = bundle.value.openSession ?: return
        viewModelScope.launch {
            runCatching {
                repository.reconcileStockCountSession(
                    shopId = shopId,
                    sessionId = session.id,
                    usdCashMinor = usdCashMinor,
                    usdMobileMinor = usdMobileMinor,
                    usdCreditCustomerId = usdCreditCustomerId,
                    zigCashMinor = zigCashMinor,
                    zigMobileMinor = zigMobileMinor,
                    zigCreditCustomerId = zigCreditCustomerId
                )
            }.onSuccess {
                _events.tryEmit(AppEvent.Message("Stock count reconciled. Estimated sales saved."))
                onSuccess()
            }.onFailure { e ->
                _events.tryEmit(AppEvent.Message(e.message ?: "Could not reconcile stock count.", isError = true))
            }
        }
    }

    fun addCustomer(name: String, phone: String, notes: String?, onCreated: (CustomerEntity) -> Unit = {}) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching { repository.addCustomer(shopId, name, phone, notes) }
                .onSuccess {
                    _events.tryEmit(AppEvent.Message("Customer ${it.name} added."))
                    onCreated(it)
                }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Could not add customer.", isError = true)) }
        }
    }

    fun recordDebtPayment(
        customerId: String,
        currency: CurrencyCode,
        paymentMethod: PaymentMethod,
        amountMinor: Long,
        note: String?,
        allowOverpayment: Boolean = false,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching {
                repository.recordDebtPayment(
                    shopId = shopId,
                    customerId = customerId,
                    currency = currency,
                    paymentMethod = paymentMethod,
                    amountMinor = amountMinor,
                    note = note,
                    allowOverpayment = allowOverpayment
                )
            }.onSuccess {
                _events.tryEmit(AppEvent.Message("Repayment recorded (${FinancialEngine.formatMoney(amountMinor, currency)})."))
                onSuccess()
            }.onFailure { e ->
                val msg = e.message ?: "Could not record repayment."
                onError(msg)
                _events.tryEmit(AppEvent.Message(msg, isError = true))
            }
        }
    }

    fun addExpense(
        category: ExpenseCategory,
        description: String,
        amountMinor: Long,
        currency: CurrencyCode,
        paymentMethod: PaymentMethod,
        receiptUri: String?
    ) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching {
                repository.addExpense(shopId, category, description, amountMinor, currency, paymentMethod, receiptUri)
            }.onSuccess {
                _events.tryEmit(AppEvent.Message("Expense saved."))
            }.onFailure { e ->
                _events.tryEmit(AppEvent.Message(e.message ?: "Could not save expense.", isError = true))
            }
        }
    }

    fun updateOpeningCash(currency: CurrencyCode, method: PaymentMethod, openingMinor: Long) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching { repository.openOrUpdateCashSession(shopId, currency, method, openingMinor) }
                .onSuccess { _events.tryEmit(AppEvent.Message("Updated ${currency.code} ${method.label} opening balance.")) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Update failed.", isError = true)) }
        }
    }

    fun reconcileCashAccount(summary: zw.tuckshopbooks.data.repository.CashAccountSummary, actualClosingMinor: Long) {
        val shopId = currentShopId() ?: return
        viewModelScope.launch {
            runCatching { repository.reconcileCashAccount(shopId, summary, actualClosingMinor) }
                .onSuccess { _events.tryEmit(AppEvent.Message("${summary.currency.code} ${summary.paymentMethod.label} reconciled.")) }
                .onFailure { e -> _events.tryEmit(AppEvent.Message(e.message ?: "Reconciliation failed.", isError = true)) }
        }
    }

    suspend fun generateBackupJson(): Result<String> = runCatching {
        val shopId = currentShopId() ?: error("No active shop.")
        repository.exportBackupJson(shopId)
    }

    /** Parses a backup file without touching the database so the owner can confirm first. */
    suspend fun inspectBackup(json: String): Result<BackupPreview> =
        runCatching { repository.inspectBackupJson(json) }

    fun restoreBackupJson(json: String) {
        viewModelScope.launch {
            runCatching { repository.restoreBackupJson(json) }
                .onSuccess { shop ->
                    val restoredCurrency = CurrencyCode.fromCode(shop.defaultCurrency)
                    _activeSellCurrency.value = restoredCurrency
                    _reportCurrency.value = restoredCurrency
                    _cartQuantities.value = emptyMap()
                    _events.tryEmit(AppEvent.Message("Restored ${shop.name} from backup."))
                }
                .onFailure { e ->
                    _events.tryEmit(AppEvent.Message(e.message ?: "Invalid backup file.", isError = true))
                }
        }
    }

    suspend fun generateSalesCsv(currency: CurrencyCode, filter: DateRangeFilter): String {
        val data = bundle.value
        return withContext(Dispatchers.Default) {
            FinancialEngine.generateSalesReportCsv(
                currency = currency,
                sales = data.sales,
                payments = data.payments,
                customers = data.customers,
                fromMillis = FinancialEngine.startMillisForFilter(filter)
            )
        }
    }

    fun showMessage(text: String, isError: Boolean = false) {
        _events.tryEmit(AppEvent.Message(text, isError))
    }

    companion object {
        /** Background time tolerated before the PIN lock re-arms (SAF pickers need this). */
        const val RE_LOCK_AFTER_MILLIS: Long = 60_000L
    }

    class Factory(
        private val repository: TuckshopRepository,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TuckshopViewModel(repository, preferences) as T
        }
    }
}
