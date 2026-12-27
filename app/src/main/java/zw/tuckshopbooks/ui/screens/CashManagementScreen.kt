package zw.tuckshopbooks.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.repository.CashAccountSummary
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.DangerTint
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.MobileBlueTint
import zw.tuckshopbooks.ui.theme.PositiveGreen
import zw.tuckshopbooks.ui.theme.PositiveTint

@Composable
fun CashManagementScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: () -> Unit
) {
    val accounts = remember(bundle.cashSessions, bundle.sales, bundle.payments, bundle.debtPayments, bundle.expenses) {
        listOf(
            CurrencyCode.USD to PaymentMethod.CASH,
            CurrencyCode.USD to PaymentMethod.MOBILE_MONEY,
            CurrencyCode.ZIG to PaymentMethod.CASH,
            CurrencyCode.ZIG to PaymentMethod.MOBILE_MONEY
        ).map { (c, m) ->
            FinancialEngine.computeCashAccountSummary(
                c, m, bundle.cashSessions, bundle.sales, bundle.payments, bundle.debtPayments, bundle.expenses
            )
        }
    }

    var editingOpening by remember { mutableStateOf<CashAccountSummary?>(null) }
    var reconciling by remember { mutableStateOf<CashAccountSummary?>(null) }

    Column(Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = "Cash Management",
            subtitle = "Expected = Opening + Receipts − Payments",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(accounts, key = { "${it.currency.code}_${it.paymentMethod.name}" }) { acc ->
                val isCash = acc.paymentMethod == PaymentMethod.CASH
                val balanceColor = if (acc.currency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
                val iconBg = if (isCash) PositiveTint else MobileBlueTint
                val iconFg = if (isCash) PositiveGreen else MobileBlue

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(iconBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isCash) Icons.Default.Payments else Icons.Default.PhoneAndroid,
                                        contentDescription = null,
                                        tint = iconFg,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CurrencyBadge(acc.currency)
                                        Text(
                                            acc.paymentMethod.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        "Expected balance",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            MoneyText(
                                acc.expectedClosingMinor,
                                acc.currency,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = balanceColor
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        LedgerLine("Opening balance", FinancialEngine.formatMoney(acc.openingBalanceMinor, acc.currency))
                        LedgerLine("Sales receipts", FinancialEngine.formatMoney(acc.saleReceiptsMinor, acc.currency, showPlus = true))
                        LedgerLine("Debt repayments (not sales)", FinancialEngine.formatMoney(acc.debtRepaymentsMinor, acc.currency, showPlus = true))
                        LedgerLine("Expenses paid", FinancialEngine.formatMoney(-acc.expensePaymentsMinor, acc.currency))
                        if (acc.lastClosedVarianceMinor != null) {
                            val lastVariance = acc.lastClosedVarianceMinor
                            val isBalanced = lastVariance == 0L
                            val diffBg = if (isBalanced) PositiveTint else DangerTint
                            val diffColor = if (isBalanced) PositiveGreen else DangerRed
                            val dateHint = acc.lastClosedAt?.let { " • ${FinancialEngine.formatDateHarare(it)}" } ?: ""
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = diffBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (isBalanced) "Last variance • Balanced$dateHint" else "Last variance$dateHint",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = diffColor
                                    )
                                    Text(
                                        FinancialEngine.formatMoney(lastVariance, acc.currency, showPlus = true),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = diffColor
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { editingOpening = acc },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Set Opening") }
                            Button(
                                onClick = { reconciling = acc },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("cash_reconcile_${acc.currency.code.lowercase()}_${acc.paymentMethod.name.lowercase()}")
                            ) { Text("Reconcile", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    editingOpening?.let { acc ->
        var text by remember { mutableStateOf(FinancialEngine.formatMinorPlain(acc.openingBalanceMinor)) }
        var inputError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editingOpening = null },
            shape = RoundedCornerShape(22.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Opening Balance", fontWeight = FontWeight.Bold)
                    CurrencyBadge(acc.currency)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        acc.paymentMethod.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it; inputError = null },
                        label = { Text("Opening Balance (${acc.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = inputError != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    inputError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        val minor = FinancialEngine.parseMoneyToMinor(text)
                        if (minor == null) {
                            inputError = "Enter a valid non-negative amount."
                        } else {
                            viewModel.updateOpeningCash(acc.currency, acc.paymentMethod, minor)
                            editingOpening = null
                        }
                    }
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingOpening = null }) { Text("Cancel") } }
        )
    }

    reconciling?.let { acc ->
        var countedText by remember { mutableStateOf(FinancialEngine.formatMinorPlain(acc.expectedClosingMinor)) }
        var inputError by remember { mutableStateOf<String?>(null) }
        val parsedCountedMinor = FinancialEngine.parseMoneyToMinor(countedText)
        val countedMinor = parsedCountedMinor ?: 0L
        val variance = countedMinor - acc.expectedClosingMinor
        val isBalanced = parsedCountedMinor != null && variance == 0L
        AlertDialog(
            onDismissRequest = { reconciling = null },
            shape = RoundedCornerShape(22.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reconcile ${acc.paymentMethod.label}", fontWeight = FontWeight.Bold)
                    CurrencyBadge(acc.currency)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Expected balance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                FinancialEngine.formatMoney(acc.expectedClosingMinor, acc.currency),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    OutlinedTextField(
                        value = countedText,
                        onValueChange = { countedText = it; inputError = null },
                        label = { Text("Actual counted balance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = inputError != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (parsedCountedMinor != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isBalanced) PositiveTint else DangerTint,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isBalanced) "Balanced" else "Difference",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isBalanced) PositiveGreen else DangerRed
                                )
                                Text(
                                    FinancialEngine.formatMoney(variance, acc.currency, showPlus = true),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isBalanced) PositiveGreen else DangerRed
                                )
                            }
                        }
                    }
                    inputError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        if (parsedCountedMinor == null) {
                            inputError = "Enter a valid non-negative counted balance."
                        } else {
                            viewModel.reconcileCashAccount(acc, parsedCountedMinor)
                            reconciling = null
                        }
                    }
                ) { Text("Close & Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { reconciling = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LedgerLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
