package zw.tuckshopbooks.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import zw.tuckshopbooks.data.local.CustomerEntity
import zw.tuckshopbooks.data.local.ProductEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.repository.CartLine
import zw.tuckshopbooks.data.repository.CheckoutPaymentInput
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.CurrencySegmentedToggle
import zw.tuckshopbooks.ui.components.EmptyShelfCard
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.NoticeBanner
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.PositiveGreen
import zw.tuckshopbooks.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onOpenStockCount: () -> Unit,
    onOpenStock: () -> Unit,
    onOpenHistory: () -> Unit = {}
) {
    val activeCurrency by viewModel.activeSellCurrency.collectAsStateWithLifecycle()
    val cartQuantities by viewModel.cartQuantities.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCheckoutSheet by remember { mutableStateOf(false) }

    val openMode = bundle.openSession?.let { SaleMode.fromName(it.mode) } ?: SaleMode.INDIVIDUAL
    val isStockCountActive = openMode == SaleMode.STOCK_COUNT

    val categories = remember(bundle.products, activeCurrency) {
        val cats = bundle.products
            .filter { it.isActive && it.currency == activeCurrency.code }
            .map { it.category }
            .distinct()
            .sorted()
        listOf("All") + cats
    }

    val currencyProducts = remember(bundle.products, activeCurrency, searchQuery, selectedCategory) {
        bundle.products.filter { p ->
            p.isActive &&
                p.currency == activeCurrency.code &&
                (selectedCategory == "All" || p.category == selectedCategory) &&
                (searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true) || p.category.contains(searchQuery, ignoreCase = true))
        }
    }

    val cartLines = remember(bundle.products, cartQuantities) {
        val byId = bundle.products.associateBy { it.id }
        cartQuantities.mapNotNull { (id, qty) -> byId[id]?.let { CartLine(it, qty) } }
    }
    val basketTotalMinor = cartLines.sumOf { it.lineTotalMinor }
    val basketItemCount = cartLines.sumOf { it.quantity }

    Column(modifier = Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = "Sell",
            subtitle = if (isStockCountActive) "Stock Count session open" else "Tap items to add to basket",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        IconButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("sell_history_button")
                        ) {
                            Icon(Icons.Default.History, contentDescription = "Sales history", modifier = Modifier.size(20.dp))
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenStockCount,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sell_stock_count_button")
                    ) {
                        Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Count")
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isStockCountActive) {
                NoticeBanner(
                    text = "Individual sales are paused while an End-of-Day Stock Count session is open to prevent double counting.",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Default.Checklist
                )
            }

            CurrencySegmentedToggle(
                selected = activeCurrency,
                onSelect = {
                    viewModel.setSellCurrency(it)
                    selectedCategory = "All"
                }
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search ${activeCurrency.code} products...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sell_search_input")
            )
        }

        if (categories.size > 2) {
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (currencyProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                EmptyShelfCard(
                    title = "No ${activeCurrency.code} products found",
                    description = if (searchQuery.isNotBlank()) {
                        "Try clearing your search or switching category."
                    } else {
                        "Add products priced in ${activeCurrency.code} under Stock so you can ring up sales fast."
                    },
                    ctaLabel = if (searchQuery.isNotBlank()) "Clear Search" else "Go to Stock",
                    onCta = if (searchQuery.isNotBlank()) {
                        { searchQuery = ""; selectedCategory = "All" }
                    } else onOpenStock
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(currencyProducts, key = { it.id }) { product ->
                    val inCart = cartQuantities[product.id] ?: 0
                    ProductTapCard(
                        product = product,
                        currency = activeCurrency,
                        quantityInCart = inCart,
                        enabled = !isStockCountActive,
                        onAdd = { viewModel.addToCart(product) },
                        onDecrement = { viewModel.updateCartQuantity(product.id, inCart - 1) }
                    )
                }
            }
        }

        // Crisp floating Basket Checkout Bar (total always visible!)
        AnimatedVisibility(
            visible = basketItemCount > 0 && !isStockCountActive,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            val barBg = if (activeCurrency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(20.dp),
                color = barBg,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = basketItemCount.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 16.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeCurrency.code} Basket Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        MoneyText(
                            minorUnits = basketTotalMinor,
                            currency = activeCurrency,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = { viewModel.clearCart() }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear basket", tint = Color.White)
                    }
                    Button(
                        onClick = { showCheckoutSheet = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = barBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sell_checkout_button")
                    ) {
                        Text("Pay Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showCheckoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCheckoutSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CheckoutPaymentSheetContent(
                currency = activeCurrency,
                cartLines = cartLines,
                customers = bundle.customers,
                onQuickAddCustomer = { name, phone, onCreated ->
                    viewModel.addCustomer(name, phone, null, onCreated)
                },
                onConfirmSale = { payment, onError ->
                    viewModel.completeSale(
                        payment = payment,
                        onError = onError,
                        onSuccess = { showCheckoutSheet = false }
                    )
                }
            )
        }
    }
}

@Composable
private fun ProductTapCard(
    product: ProductEntity,
    currency: CurrencyCode,
    quantityInCart: Int,
    enabled: Boolean,
    onAdd: () -> Unit,
    onDecrement: () -> Unit
) {
    val isOut = product.quantity <= 0
    val isLow = product.quantity in 1..product.lowStockLevel
    val stockColor = when {
        isOut -> DangerRed
        isLow -> WarningAmber
        else -> PositiveGreen
    }
    val selectedAccent = if (currency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
    val borderColor = if (quantityInCart > 0) selectedAccent else MaterialTheme.colorScheme.outline

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 132.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onAdd)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (quantityInCart > 0) {
                selectedAccent.copy(alpha = 0.06f)
            } else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(if (quantityInCart > 0) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (quantityInCart > 0) {
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(selectedAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = quantityInCart.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            MoneyText(
                minorUnits = product.sellingPriceMinor,
                currency = currency,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = selectedAccent
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(stockColor)
                    )
                    Text(
                        text = if (isOut) "Out (0)" else "${product.quantity} ${product.unit}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = stockColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (quantityInCart > 0) {
                    IconButton(
                        onClick = onDecrement,
                        modifier = Modifier.testTag("product_dec_${product.id}")
                    ) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = "Remove one",
                            modifier = Modifier.size(18.dp),
                            tint = selectedAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckoutPaymentSheetContent(
    currency: CurrencyCode,
    cartLines: List<CartLine>,
    customers: List<CustomerEntity>,
    onQuickAddCustomer: (String, String, (CustomerEntity) -> Unit) -> Unit,
    onConfirmSale: (CheckoutPaymentInput, onError: (String) -> Unit) -> Unit
) {
    val subtotal = cartLines.sumOf { it.lineTotalMinor }
    var discountText by remember { mutableStateOf("0") }
    val rawDiscountMinor = if (discountText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(discountText)
    val invalidDiscount = rawDiscountMinor == null || rawDiscountMinor > subtotal
    val discountMinor = (rawDiscountMinor ?: 0L).coerceIn(0L, subtotal)
    val totalMinor = subtotal - discountMinor

    var cashText by remember { mutableStateOf(FinancialEngine.formatMinorPlain(totalMinor)) }
    var mobileText by remember { mutableStateOf("0") }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var allowStockOverride by remember { mutableStateOf(false) }
    var showAddCustomer by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val rawCashMinor = if (cashText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(cashText)
    val rawMobileMinor = if (mobileText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(mobileText)
    val invalidCash = rawCashMinor == null
    val invalidMobile = rawMobileMinor == null
    val cashMinor = rawCashMinor ?: 0L
    val mobileMinor = rawMobileMinor ?: 0L
    val paidTotal = cashMinor + mobileMinor
    val creditPortion = (totalMinor - paidTotal).coerceAtLeast(0L)
    // Cash handed over above the total is change, not overpayment. Mobile money cannot
    // be over-tendered because there is no way to hand physical change back through it.
    val changeDue = (paidTotal - totalMinor).coerceAtLeast(0L)
    val mobileExceedsTotal = mobileMinor > totalMinor
    val halfMobileMinor = totalMinor / 2L
    val halfCashMinor = totalMinor - halfMobileMinor
    val shortStockLines = remember(cartLines) {
        cartLines.filter { it.quantity > it.product.quantity }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Payment", style = MaterialTheme.typography.headlineMedium)
                CurrencyBadge(currency)
            }
            MoneyText(
                totalMinor,
                currency,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (currency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
            )
        }

        // Basket summary
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                cartLines.forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${line.quantity}× ${line.product.name}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            FinancialEngine.formatMoney(line.lineTotalMinor, currency),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Clear payment summary pill (Cash / Mobile / Credit)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaymentSummaryBadge("Cash", cashMinor, currency, PositiveGreen, Modifier.weight(1f))
            PaymentSummaryBadge("Mobile", mobileMinor, currency, MobileBlue, Modifier.weight(1f))
            PaymentSummaryBadge("Credit", creditPortion, currency, AmberAccent, Modifier.weight(1f))
        }

        // Quick preset chips (including 50/50 mixed split)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = cashMinor == totalMinor && mobileMinor == 0L,
                    onClick = {
                        cashText = FinancialEngine.formatMinorPlain(totalMinor)
                        mobileText = "0"
                        errorMsg = null
                    },
                    label = { Text("All Cash") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_preset_cash")
                )
            }
            item {
                FilterChip(
                    selected = mobileMinor == totalMinor && cashMinor == 0L,
                    onClick = {
                        cashText = "0"
                        mobileText = FinancialEngine.formatMinorPlain(totalMinor)
                        errorMsg = null
                    },
                    label = { Text("All Mobile") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_preset_mobile")
                )
            }
            item {
                FilterChip(
                    selected = totalMinor > 0L && cashMinor == halfCashMinor && mobileMinor == halfMobileMinor,
                    onClick = {
                        cashText = FinancialEngine.formatMinorPlain(halfCashMinor)
                        mobileText = FinancialEngine.formatMinorPlain(halfMobileMinor)
                        errorMsg = null
                    },
                    label = { Text("50/50 Split") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_preset_split")
                )
            }
            item {
                FilterChip(
                    selected = creditPortion == totalMinor && totalMinor > 0L,
                    onClick = {
                        cashText = "0"
                        mobileText = "0"
                        errorMsg = null
                    },
                    label = { Text("All Credit") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_preset_credit")
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = cashText,
                onValueChange = { cashText = it; errorMsg = null },
                label = { Text("Cash (${currency.code})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = invalidCash,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("checkout_cash_input")
            )
            OutlinedTextField(
                value = mobileText,
                onValueChange = { mobileText = it; errorMsg = null },
                label = { Text("Mobile (${currency.code})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = invalidMobile,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("checkout_mobile_input")
            )
        }

        if (creditPortion > 0L && paidTotal > 0L) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        cashText = FinancialEngine.formatMinorPlain(cashMinor + creditPortion)
                        errorMsg = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(
                        "Rest → Cash",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = {
                        mobileText = FinancialEngine.formatMinorPlain(mobileMinor + creditPortion)
                        errorMsg = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(
                        "Rest → Mobile",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        OutlinedTextField(
            value = discountText,
            onValueChange = { discountText = it; errorMsg = null },
            label = { Text("Discount (${currency.code}, optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            isError = invalidDiscount,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (invalidDiscount) {
            NoticeBanner(
                text = if (rawDiscountMinor == null) {
                    "Enter a valid non-negative discount amount."
                } else {
                    "Discount cannot exceed subtotal (${FinancialEngine.formatMoney(subtotal, currency)})."
                },
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }

        if (mobileExceedsTotal) {
            NoticeBanner(
                text = "Mobile money cannot exceed the sale total. Reduce it to ${FinancialEngine.formatMoney(totalMinor, currency)} and hand back any difference as cash change.",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        } else if (changeDue > 0L) {
            NoticeBanner(
                text = "Change to give: ${FinancialEngine.formatMoney(changeDue, currency)}. Only ${FinancialEngine.formatMoney(totalMinor, currency)} is recorded as the sale.",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
        } else if (creditPortion > 0L) {
            NoticeBanner(
                text = "${FinancialEngine.formatMoney(creditPortion, currency)} will be recorded as customer debt. Pick or add the customer below.",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Customer *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(
                    onClick = { showAddCustomer = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Customer")
                }
            }
            if (customers.isEmpty()) {
                Text(
                    "No customers registered yet. Tap New Customer above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customers.forEach { customer ->
                        val selected = selectedCustomerId == customer.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedCustomerId = customer.id; errorMsg = null },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(customer.name, fontWeight = FontWeight.SemiBold)
                                Text(customer.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (shortStockLines.isNotEmpty()) {
            val shortDetails = shortStockLines.joinToString(", ") {
                "${it.product.name} (${it.product.quantity.coerceAtLeast(0)} left, need ${it.quantity})"
            }
            NoticeBanner(
                text = "Stock shortage: $shortDetails.",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (allowStockOverride) WarningAmber.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (allowStockOverride) WarningAmber else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        allowStockOverride = !allowStockOverride
                        errorMsg = null
                    }
                    .testTag("checkout_stock_override_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = allowStockOverride,
                        onCheckedChange = {
                            allowStockOverride = it
                            errorMsg = null
                        }
                    )
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "Owner override: allow negative stock",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Recorded in stock movement history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        errorMsg?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            enabled = !isSubmitting,
            onClick = {
                when {
                    invalidCash || invalidMobile -> errorMsg = "Enter valid non-negative Cash and Mobile amounts."
                    invalidDiscount -> errorMsg = if (rawDiscountMinor == null) {
                        "Enter a valid non-negative discount amount."
                    } else {
                        "Discount cannot exceed sale subtotal."
                    }
                    mobileExceedsTotal -> errorMsg = "Mobile money cannot exceed the sale total. Give cash change instead."
                    shortStockLines.isNotEmpty() && !allowStockOverride -> {
                        errorMsg = "Reduce short-stock quantities or enable owner override above."
                    }
                    creditPortion > 0L && selectedCustomerId.isNullOrBlank() -> {
                        errorMsg = "Please select or add a customer for the credit balance."
                    }
                    else -> {
                        isSubmitting = true
                        errorMsg = null
                        onConfirmSale(
                            CheckoutPaymentInput(
                                cashPaidMinor = cashMinor,
                                mobilePaidMinor = mobileMinor,
                                customerId = selectedCustomerId,
                                discountMinor = discountMinor,
                                allowStockOverride = allowStockOverride
                            )
                        ) { err ->
                            isSubmitting = false
                            errorMsg = err
                        }
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("checkout_confirm_button")
        ) {
            Text(
                text = "Confirm Sale • ${FinancialEngine.formatMoney(totalMinor, currency)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showAddCustomer) {
        QuickAddCustomerDialog(
            onDismiss = { showAddCustomer = false },
            onSave = { name, phone ->
                onQuickAddCustomer(name, phone) { created ->
                    selectedCustomerId = created.id
                    showAddCustomer = false
                }
            }
        )
    }
}

@Composable
private fun PaymentSummaryBadge(
    label: String,
    minor: Long,
    currency: CurrencyCode,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
            Text(
                text = FinancialEngine.formatMoney(minor, currency),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuickAddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("quick_customer_name")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (for WhatsApp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("quick_customer_phone")
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) error = "Enter customer name."
                else onSave(name.trim(), phone.trim())
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
