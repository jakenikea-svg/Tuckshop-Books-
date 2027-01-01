package zw.tuckshopbooks.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.CurrencySegmentedToggle
import zw.tuckshopbooks.ui.components.EmptyShelfCard
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.NoticeBanner
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.DangerTint
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.MobileBlueTint
import zw.tuckshopbooks.ui.theme.UsdAccent
import zw.tuckshopbooks.ui.theme.UsdTint
import zw.tuckshopbooks.ui.theme.ZigAccent
import zw.tuckshopbooks.ui.theme.ZigTint

@Composable
fun ExpensesScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val usdOperatingMinor = remember(bundle.expenses) {
        bundle.expenses
            .filter { it.currency == CurrencyCode.USD.code && ExpenseCategory.fromName(it.category).isOperatingExpense }
            .sumOf { it.amountMinor }
    }
    val zigOperatingMinor = remember(bundle.expenses) {
        bundle.expenses
            .filter { it.currency == CurrencyCode.ZIG.code && ExpenseCategory.fromName(it.category).isOperatingExpense }
            .sumOf { it.amountMinor }
    }
    val usdStockPurchaseMinor = remember(bundle.expenses) {
        bundle.expenses
            .filter { it.currency == CurrencyCode.USD.code && !ExpenseCategory.fromName(it.category).isOperatingExpense }
            .sumOf { it.amountMinor }
    }
    val zigStockPurchaseMinor = remember(bundle.expenses) {
        bundle.expenses
            .filter { it.currency == CurrencyCode.ZIG.code && !ExpenseCategory.fromName(it.category).isOperatingExpense }
            .sumOf { it.amountMinor }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("expenses_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add expense")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TuckshopPageHeader(
                title = "Expenses",
                subtitle = "Operating costs & stock purchases",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Separate USD / ZiG summary strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpenseSummaryCard(
                            currency = CurrencyCode.USD,
                            operatingMinor = usdOperatingMinor,
                            stockMinor = usdStockPurchaseMinor,
                            modifier = Modifier.weight(1f)
                        )
                        ExpenseSummaryCard(
                            currency = CurrencyCode.ZIG,
                            operatingMinor = zigOperatingMinor,
                            stockMinor = zigStockPurchaseMinor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    NoticeBanner(
                        text = "Accounting rule: Stock Purchases increase inventory and are NOT counted as operating expenses in profit calculations (COGS is counted when items sell).",
                        icon = Icons.Default.Info
                    )
                }

                if (bundle.expenses.isEmpty()) {
                    item {
                        EmptyShelfCard(
                            title = "No expenses recorded",
                            description = "Track rent, transport, electricity, wages, repairs, and stock purchases in USD or ZiG.",
                            ctaLabel = "Add Expense",
                            onCta = { showAddDialog = true },
                            showIllustration = false
                        )
                    }
                } else {
                    items(bundle.expenses, key = { it.id }) { exp ->
                        val cat = ExpenseCategory.fromName(exp.category)
                        val currency = CurrencyCode.fromCode(exp.currency)
                        val isStock = !cat.isOperatingExpense
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isStock) MobileBlueTint else DangerTint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isStock) Icons.Default.Inventory2 else Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = null,
                                        tint = if (isStock) MobileBlue else DangerRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            cat.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        CurrencyBadge(currency)
                                    }
                                    Text(
                                        exp.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${PaymentMethod.fromName(exp.paymentMethod).label} • ${FinancialEngine.formatDateTimeHarare(exp.createdAt)}" +
                                            if (isStock) " • Inventory" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MoneyText(
                                    exp.amountMinor,
                                    currency,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isStock) MobileBlue else DangerRed
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(76.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddExpenseDialog(
            defaultCurrency = CurrencyCode.fromCode(bundle.shop?.defaultCurrency ?: "USD"),
            onDismiss = { showAddDialog = false },
            onSave = { cat, desc, amount, currency, method, uri ->
                viewModel.addExpense(cat, desc, amount, currency, method, uri)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ExpenseSummaryCard(
    currency: CurrencyCode,
    operatingMinor: Long,
    stockMinor: Long,
    modifier: Modifier = Modifier
) {
    val bg = if (currency == CurrencyCode.USD) UsdTint else ZigTint
    val accent = if (currency == CurrencyCode.USD) UsdAccent else ZigAccent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = bg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CurrencyBadge(currency)
                Text(
                    "Operating",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
            Text(
                FinancialEngine.formatMoney(operatingMinor, currency),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Stock: ${FinancialEngine.formatMoney(stockMinor, currency)}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExpenseDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory, String, Long, CurrencyCode, PaymentMethod, String?) -> Unit
) {
    var category by remember { mutableStateOf(ExpenseCategory.TRANSPORT) }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        receiptUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Add Expense", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        ExpenseCategory.entries.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat.label) }, onClick = { category = cat; expanded = false })
                        }
                    }
                }
                CurrencySegmentedToggle(selected = currency, onSelect = { currency = it })
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount (${currency.code}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (receiptUri == null) "Attach Receipt Photo (optional)" else "Receipt Attached")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val minor = FinancialEngine.parseMoneyToMinor(amountText)
                    if (minor == null || minor <= 0L) error = "Enter a valid amount."
                    else onSave(category, description, minor, currency, method, receiptUri?.toString())
                }
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
