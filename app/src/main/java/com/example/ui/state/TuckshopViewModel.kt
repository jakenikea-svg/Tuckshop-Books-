package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AuditLogEntity
import com.example.data.local.CashSessionEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.ShopEntity
import com.example.data.local.StockCountEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockSessionEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.UserEntity
import com.example.data.model.CurrencyCode
import com.example.data.model.DateRangeFilter
import com.example.data.model.ExpenseCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.SaleMode
import com.example.data.model.StockMovementType
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppPrefsSnapshot
import com.example.data.repository.CartLine
import com.example.data.repository.CheckoutPaymentInput
import com.example.data.repository.FinancialEngine
import com.example.data.repository.TuckshopRepository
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

    fun unlockWithPin(pin: String): Boolean {
        val ok = preferences.verifyPin(pin, bundle.value.prefs)
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun bypassLockWhenPinDisabled() {
        _isUnlocked.value = true
    }

    fun enablePin(pin: String) {
        viewModelScope.launch {
            preferences.setPin(pin)
            _isUnlocked.value = true
            _events.tryEmit(AppEvent.Message("App PIN lock enabled."))
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            preferences.disablePin()
            _isUnlocked.value = true
            _events.tryEmit(AppEvent.Message("App PIN lock disabled."))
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

    fun reconcileCashAccount(summary: com.example.data.repository.CashAccountSummary, actualClosingMinor: Long) {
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

    fun generateSalesCsv(currency: CurrencyCode, filter: DateRangeFilter): String {
        val data = bundle.value
        return FinancialEngine.generateSalesReportCsv(
            currency = currency,
            sales = data.sales,
            payments = data.payments,
            customers = data.customers,
            fromMillis = FinancialEngine.startMillisForFilter(filter)
        )
    }

    fun showMessage(text: String, isError: Boolean = false) {
        _events.tryEmit(AppEvent.Message(text, isError))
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
