package zw.tuckshopbooks.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.local.StockCountEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.EmptyShelfCard
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.NoticeBanner
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.UsdAccent
import zw.tuckshopbooks.ui.theme.UsdTint
import zw.tuckshopbooks.ui.theme.ZigAccent
import zw.tuckshopbooks.ui.theme.ZigTint

@Composable
fun StockCountScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: () -> Unit
) {
    val openMode = bundle.openSession?.let { SaleMode.fromName(it.mode) } ?: SaleMode.INDIVIDUAL
    val isCountMode = openMode == SaleMode.STOCK_COUNT

    val estUsdTotal = remember(bundle.stockCounts) {
        bundle.stockCounts.filter { it.currency == CurrencyCode.USD.code }
            .sumOf { it.sellingPriceMinor * it.estimatedSold.toLong() }
    }
    val estZigTotal = remember(bundle.stockCounts) {
        bundle.stockCounts.filter { it.currency == CurrencyCode.ZIG.code }
            .sumOf { it.sellingPriceMinor * it.estimatedSold.toLong() }
    }

    var usdCashText by remember(estUsdTotal) { mutableStateOf(FinancialEngine.formatMinorPlain(estUsdTotal)) }
    var usdMobileText by remember { mutableStateOf("0") }
    var usdCreditCustomerId by remember { mutableStateOf<String?>(null) }

    var zigCashText by remember(estZigTotal) { mutableStateOf(FinancialEngine.formatMinorPlain(estZigTotal)) }
    var zigMobileText by remember { mutableStateOf("0") }
    var zigCreditCustomerId by remember { mutableStateOf<String?>(null) }

    val rawUsdCash = if (usdCashText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(usdCashText)
    val rawUsdMobile = if (usdMobileText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(usdMobileText)
    val usdInvalidInput = estUsdTotal > 0L && (rawUsdCash == null || rawUsdMobile == null)
    val usdCash = rawUsdCash ?: 0L
    val usdMobile = rawUsdMobile ?: 0L
    val usdPaid = usdCash + usdMobile
    val usdOverpaid = estUsdTotal > 0L && usdPaid > estUsdTotal
    val usdCredit = (estUsdTotal - usdPaid).coerceAtLeast(0L)

    val rawZigCash = if (zigCashText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(zigCashText)
    val rawZigMobile = if (zigMobileText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(zigMobileText)
    val zigInvalidInput = estZigTotal > 0L && (rawZigCash == null || rawZigMobile == null)
    val zigCash = rawZigCash ?: 0L
    val zigMobile = rawZigMobile ?: 0L
    val zigPaid = zigCash + zigMobile
    val zigOverpaid = estZigTotal > 0L && zigPaid > estZigTotal
    val zigCredit = (estZigTotal - zigPaid).coerceAtLeast(0L)

    val hasInvalidPaymentInput = usdInvalidInput || zigInvalidInput
    val hasAnyOverpayment = usdOverpaid || zigOverpaid
    var reconcileError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = "End-of-Day Count",
            subtitle = "Opening + Restocked − Closing − Wastage",
            onBack = onBack
        )

        if (!isCountMode) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                NoticeBanner(
                    text = "Only one sales mode can run per trading session to prevent double-counting. Starting a Stock Count will close your current Individual sales session and snapshot opening stock.",
                    icon = Icons.Default.Checklist
                )
                Button(
                    onClick = { viewModel.switchTradingMode(SaleMode.STOCK_COUNT) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("start_stock_count_button")
                ) {
                    Text("Close Session & Start Stock Count", fontWeight = FontWeight.Bold)
                }
            }
        } else if (bundle.stockCounts.isEmpty()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyShelfCard(
                    title = "No active products to count",
                    description = "Add products in Stock first, or switch back to Individual sales mode.",
                    ctaLabel = "Return to Individual Mode",
                    onCta = { viewModel.switchTradingMode(SaleMode.INDIVIDUAL) }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NoticeBanner(
                        text = "Stock-count sales are recorded as ESTIMATES. Any unpaid credit portion must be allocated to an actual customer."
                    )
                }

                items(bundle.stockCounts, key = { it.id }) { count ->
                    StockCountRowCard(
                        count = count,
                        onUpdate = { closing, restocked, wasted ->
                            viewModel.updateStockCount(count, closing, restocked, wasted)
                        }
                    )
                }

                // Payment breakdown card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                "Estimated Sales & Payment Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            if (estUsdTotal > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = UsdTint.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, UsdAccent.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CurrencyBadge(CurrencyCode.USD)
                                            MoneyText(
                                                estUsdTotal,
                                                CurrencyCode.USD,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = UsdAccent
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = usdCashText,
                                                onValueChange = { usdCashText = it; reconcileError = null },
                                                label = { Text("USD Cash") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = usdMobileText,
                                                onValueChange = { usdMobileText = it; reconcileError = null },
                                                label = { Text("USD Mobile") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (usdOverpaid) {
                                            NoticeBanner(
                                                text = "USD Cash + Mobile exceeds estimated sales by ${FinancialEngine.formatMoney(usdPaid - estUsdTotal, CurrencyCode.USD)}. Adjust amounts.",
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        } else if (usdCredit > 0L) {
                                            Text(
                                                "Allocate ${FinancialEngine.formatMoney(usdCredit, CurrencyCode.USD)} credit to customer:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = DangerRed,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(bundle.customers, key = { "usd_${it.id}" }) { cust ->
                                                    FilterChip(
                                                        selected = usdCreditCustomerId == cust.id,
                                                        onClick = { usdCreditCustomerId = cust.id },
                                                        label = { Text(cust.name) },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (estZigTotal > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ZigTint.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, ZigAccent.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CurrencyBadge(CurrencyCode.ZIG)
                                            MoneyText(
                                                estZigTotal,
                                                CurrencyCode.ZIG,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ZigAccent
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = zigCashText,
                                                onValueChange = { zigCashText = it; reconcileError = null },
                                                label = { Text("ZiG Cash") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = zigMobileText,
                                                onValueChange = { zigMobileText = it; reconcileError = null },
                                                label = { Text("ZiG Mobile") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (zigOverpaid) {
                                            NoticeBanner(
                                                text = "ZiG Cash + Mobile exceeds estimated sales by ${FinancialEngine.formatMoney(zigPaid - estZigTotal, CurrencyCode.ZIG)}. Adjust amounts.",
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        } else if (zigCredit > 0L) {
                                            Text(
                                                "Allocate ${FinancialEngine.formatMoney(zigCredit, CurrencyCode.ZIG)} credit to customer:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = DangerRed,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(bundle.customers, key = { "zig_${it.id}" }) { cust ->
                                                    FilterChip(
                                                        selected = zigCreditCustomerId == cust.id,
                                                        onClick = { zigCreditCustomerId = cust.id },
                                                        label = { Text(cust.name) },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (estUsdTotal == 0L && estZigTotal == 0L) {
                                Text(
                                    "Enter closing stock lower than opening stock to calculate estimated sales.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            reconcileError?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Button(
                                onClick = {
                                    when {
                                        hasInvalidPaymentInput -> reconcileError = "Enter valid non-negative Cash and Mobile amounts."
                                        hasAnyOverpayment -> reconcileError = "Payment totals cannot exceed estimated sales."
                                        usdCredit > 0L && usdCreditCustomerId.isNullOrBlank() -> reconcileError = "Select a customer for unpaid USD credit."
                                        zigCredit > 0L && zigCreditCustomerId.isNullOrBlank() -> reconcileError = "Select a customer for unpaid ZiG credit."
                                        else -> {
                                            reconcileError = null
                                            viewModel.reconcileStockCount(
                                                usdCashMinor = usdCash,
                                                usdMobileMinor = usdMobile,
                                                usdCreditCustomerId = usdCreditCustomerId,
                                                zigCashMinor = zigCash,
                                                zigMobileMinor = zigMobile,
                                                zigCreditCustomerId = zigCreditCustomerId,
                                                onSuccess = onBack
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("reconcile_stock_count_button")
                            ) {
                                Text("Reconcile & Close Session", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.switchTradingMode(SaleMode.INDIVIDUAL)
                                    onBack()
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Cancel & Return to Individual Mode")
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun StockCountRowCard(
    count: StockCountEntity,
    onUpdate: (closing: Int, restocked: Int, wasted: Int) -> Unit
) {
    val currency = CurrencyCode.fromCode(count.currency)
    val accent = if (currency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
    var closingText by remember(count.id) { mutableStateOf((count.closingQuantity ?: count.openingQuantity).toString()) }
    var restockedText by remember(count.id) { mutableStateOf(count.restockedQuantity.toString()) }
    var wastedText by remember(count.id) { mutableStateOf(count.wastedQuantity.toString()) }
    val estRevenue = count.sellingPriceMinor * count.estimatedSold.toLong()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(count.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Opening: ${count.openingQuantity} • Unit: ${FinancialEngine.formatMoney(count.sellingPriceMinor, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CurrencyBadge(currency)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = restockedText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        restockedText = digits
                        if (digits.isNotEmpty()) {
                            onUpdate(closingText.toIntOrNull() ?: 0, digits.toIntOrNull() ?: 0, wastedText.toIntOrNull() ?: 0)
                        }
                    },
                    label = { Text("Restock") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = wastedText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        wastedText = digits
                        if (digits.isNotEmpty()) {
                            onUpdate(closingText.toIntOrNull() ?: 0, restockedText.toIntOrNull() ?: 0, digits.toIntOrNull() ?: 0)
                        }
                    },
                    label = { Text("Wastage") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = closingText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        closingText = digits
                        if (digits.isNotEmpty()) {
                            onUpdate(digits.toIntOrNull() ?: 0, restockedText.toIntOrNull() ?: 0, wastedText.toIntOrNull() ?: 0)
                        }
                    },
                    label = { Text("Closing") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Est. sold: ${count.estimatedSold} units",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                    Text(
                        text = FinancialEngine.formatMoney(estRevenue, currency),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
