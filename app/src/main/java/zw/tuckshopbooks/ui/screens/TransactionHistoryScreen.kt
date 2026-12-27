package zw.tuckshopbooks.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.local.SaleEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.EmptyShelfCard
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.PositiveGreen

@Composable
fun TransactionHistoryScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: () -> Unit
) {
    var reversingSale by remember { mutableStateOf<SaleEntity?>(null) }
    var search by remember { mutableStateOf("") }
    var currencyFilter by remember { mutableStateOf("ALL") } // ALL, USD, ZIG
    val customersById = remember(bundle.customers) { bundle.customers.associateBy { it.id } }
    val itemsBySale = remember(bundle.saleItems) { bundle.saleItems.groupBy { it.saleId } }
    val paymentsBySale = remember(bundle.payments) { bundle.payments.groupBy { it.saleId } }

    val filteredSales = remember(bundle.sales, search, currencyFilter, customersById) {
        bundle.sales.filter { s ->
            val matchCurr = currencyFilter == "ALL" || s.currency == currencyFilter
            val custName = s.customerId?.let { customersById[it]?.name }.orEmpty()
            val matchSearch = search.isBlank() ||
                s.saleNumber.contains(search, ignoreCase = true) ||
                custName.contains(search, ignoreCase = true)
            matchCurr && matchSearch
        }
    }

    Column(Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = "Sales History",
            subtitle = "Completed sales & audit-safe reversals",
            onBack = onBack
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search receipt # or customer...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) { Icon(Icons.Default.Clear, contentDescription = "Clear") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL" to "All (${bundle.sales.size})", "USD" to "USD", "ZIG" to "ZiG")) { (k, label) ->
                    FilterChip(
                        selected = currencyFilter == k,
                        onClick = { currencyFilter = k },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filteredSales.isEmpty()) {
            Column(Modifier.padding(16.dp)) {
                EmptyShelfCard(
                    title = "No matching sales",
                    description = "Completed individual sales and reconciled end-of-day counts will appear here with full payment breakdowns.",
                    showIllustration = false,
                    icon = Icons.Default.History
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredSales, key = { it.id }) { sale ->
                    val currency = CurrencyCode.fromCode(sale.currency)
                    val isReversed = SaleStatus.fromName(sale.status) == SaleStatus.REVERSED
                    val customerName = sale.customerId?.let { customersById[it]?.name }
                    val lines = itemsBySale[sale.id].orEmpty()
                    val salePayments = paymentsBySale[sale.id].orEmpty()
                    val paidMinor = salePayments.sumOf { it.amountMinor }
                    val creditMinor = (sale.totalMinor - paidMinor).coerceAtLeast(0L)

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isReversed) DangerRed.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = sale.saleNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (isReversed) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    CurrencyBadge(currency)
                                    if (sale.isEstimate) {
                                        Surface(shape = RoundedCornerShape(999.dp), color = AmberAccent.copy(alpha = 0.14f)) {
                                            Text("ESTIMATE", Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = AmberAccent, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (isReversed) {
                                        Surface(shape = RoundedCornerShape(999.dp), color = DangerRed.copy(alpha = 0.14f)) {
                                            Text("REVERSED", Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = DangerRed, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                MoneyText(
                                    sale.totalMinor,
                                    currency,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isReversed) DangerRed else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = buildString {
                                    append(FinancialEngine.formatDateTimeHarare(sale.createdAt))
                                    if (customerName != null) append(" • $customerName")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (lines.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                lines.forEach { line ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${line.quantity}× ${line.productName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(FinancialEngine.formatMoney(line.lineTotalMinor, currency), fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                salePayments.forEach { p ->
                                    val pm = PaymentMethod.fromName(p.paymentMethod)
                                    val color = if (pm == PaymentMethod.CASH) PositiveGreen else MobileBlue
                                    Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.1f)) {
                                        Text(
                                            "${pm.label}: ${FinancialEngine.formatMoney(p.amountMinor, currency)}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = color,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (creditMinor > 0L) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = AmberAccent.copy(alpha = 0.12f)) {
                                        Text(
                                            "Credit: ${FinancialEngine.formatMoney(creditMinor, currency)}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberAccent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            if (isReversed && !sale.voidReason.isNullOrBlank()) {
                                Text("Reason: ${sale.voidReason}", style = MaterialTheme.typography.bodySmall, color = DangerRed)
                            } else if (!isReversed) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(
                                        onClick = { reversingSale = sale },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Void / Reverse")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reversingSale?.let { sale ->
        var reason by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { reversingSale = null },
            title = { Text("Reverse ${sale.saleNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This restores sold quantities back to stock and excludes this sale from totals while keeping the audit record visible.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; error = null },
                        label = { Text("Reason for reversal *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    onClick = {
                        if (reason.isBlank()) error = "Provide a reason for the audit trail."
                        else {
                            viewModel.reverseSale(sale.id, reason)
                            reversingSale = null
                        }
                    }
                ) { Text("Reverse Sale") }
            },
            dismissButton = { TextButton(onClick = { reversingSale = null }) { Text("Cancel") } }
        )
    }
}
