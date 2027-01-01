package zw.tuckshopbooks.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.DateRangeFilter
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencySegmentedToggle
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.NoticeBanner
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.EmeraldPrimary
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.PositiveGreen
import kotlinx.coroutines.launch

@Composable
fun ReportsScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val reportScope = rememberCoroutineScope()
    val filter by viewModel.reportFilter.collectAsStateWithLifecycle()
    val currency by viewModel.reportCurrency.collectAsStateWithLifecycle()

    val fromMillis = remember(filter) { FinancialEngine.startMillisForFilter(filter) }
    val summary = remember(currency, fromMillis, bundle.sales, bundle.saleItems, bundle.payments, bundle.debtPayments, bundle.expenses) {
        FinancialEngine.computeCurrencySummary(
            currency = currency,
            sales = bundle.sales,
            saleItems = bundle.saleItems,
            payments = bundle.payments,
            debtPayments = bundle.debtPayments,
            expenses = bundle.expenses,
            fromMillis = fromMillis
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TuckshopPageHeader(
                title = "Reports",
                subtitle = "${filter.label} • ${currency.code} ledger only",
                onBack = onBack,
                trailing = {
                    OutlinedButton(
                        onClick = {
                            reportScope.launch {
                                val csvResult = runCatching { viewModel.generateSalesCsv(currency, filter) }
                                if (csvResult.isFailure) {
                                    viewModel.showMessage(
                                        csvResult.exceptionOrNull()?.message ?: "Could not build CSV.",
                                        isError = true
                                    )
                                    return@launch
                                }
                                val csv = csvResult.getOrThrow()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_SUBJECT, "Tuckshop Books ${currency.code} Sales (${filter.label})")
                                    putExtra(Intent.EXTRA_TEXT, csv)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Export CSV report"))
                                }.onFailure {
                                    viewModel.showMessage("Could not open share menu.", isError = true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("reports_export_csv_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV")
                    }
                }
            )
        }

        item {
            CurrencySegmentedToggle(
                selected = currency,
                onSelect = { viewModel.setReportCurrency(it) }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateRangeFilter.entries) { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { viewModel.setReportFilter(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("report_filter_${option.name.lowercase()}")
                    )
                }
            }
        }

        if (summary.hasEstimatedSales) {
            item {
                NoticeBanner(
                    text = "Includes ${FinancialEngine.formatMoney(summary.estimatedSalesMinor, currency)} of estimated sales from End-of-Day Stock Counts.",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Profit Summary Chart Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${currency.code} Profit Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ProfitBarChart(
                        salesMinor = summary.totalSalesMinor,
                        cogsMinor = summary.cogsMinor,
                        expensesMinor = summary.operatingExpensesMinor,
                        netProfitMinor = summary.netProfitMinor
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ChartLegend("Sales", EmeraldPrimary)
                        ChartLegend("COGS", AmberAccent)
                        ChartLegend("Expenses", DangerRed)
                        ChartLegend(if (summary.netProfitMinor >= 0L) "Net" else "Loss", if (summary.netProfitMinor >= 0L) PositiveGreen else DangerRed)
                    }
                }
            }
        }

        // Detailed Profit & Loss Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sales & Profit (${filter.label})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ReportRow("Total sales (${summary.saleCount})", summary.totalSalesMinor, currency)
                    ReportRow("Less: Cost of goods sold", -summary.cogsMinor, currency)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportRow("Gross profit", summary.grossProfitMinor, currency, bold = true, color = MaterialTheme.colorScheme.primary)
                    ReportRow("Less: Operating expenses", -summary.operatingExpensesMinor, currency)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportRow(
                        "Net profit",
                        summary.netProfitMinor,
                        currency,
                        bold = true,
                        color = if (summary.netProfitMinor >= 0L) PositiveGreen else DangerRed
                    )
                    if (summary.stockPurchasesMinor > 0L) {
                        Spacer(Modifier.height(2.dp))
                        ReportRow("Stock purchases (inventory, excl.)", summary.stockPurchasesMinor, currency, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Cash Flow & Credit Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Receipts & Credit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ReportRow("Cash received (incl. repayments)", summary.cashReceivedMinor, currency, color = PositiveGreen)
                    ReportRow("Mobile money received", summary.mobileMoneyMinor, currency, color = MobileBlue)
                    ReportRow("Debt repayments (not new sales)", summary.debtRepaymentsMinor, currency)
                    ReportRow("Credit issued in period", summary.creditIssuedMinor, currency, color = AmberAccent)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportRow("All-time outstanding debt", summary.totalOutstandingDebtMinor, currency, bold = true, color = DangerRed)
                }
            }
        }
    }
}

@Composable
private fun ProfitBarChart(
    salesMinor: Long,
    cogsMinor: Long,
    expensesMinor: Long,
    netProfitMinor: Long
) {
    val values = listOf(
        salesMinor.toFloat().coerceAtLeast(0f),
        cogsMinor.toFloat().coerceAtLeast(0f),
        expensesMinor.toFloat().coerceAtLeast(0f),
        kotlin.math.abs(netProfitMinor.toFloat())
    )
    val colors = listOf(
        EmeraldPrimary,
        AmberAccent,
        DangerRed,
        if (netProfitMinor >= 0L) PositiveGreen else DangerRed
    )
    val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(vertical = 4.dp)
    ) {
        val count = values.size
        val slotWidth = size.width / count
        val barWidth = slotWidth * 0.52f
        val maxHeight = size.height - 12f
        values.forEachIndexed { idx, v ->
            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, 6f),
                size = Size(barWidth, maxHeight),
                cornerRadius = CornerRadius(14f, 14f)
            )
            val barHeight = (v / maxVal) * maxHeight
            if (barHeight > 0f) {
                drawRoundRect(
                    color = colors[idx],
                    topLeft = Offset(left, 6f + (maxHeight - barHeight)),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(14f, 14f)
                )
            }
        }
    }
}

@Composable
private fun ChartLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(Modifier.size(9.dp)) { drawCircle(color = color) }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReportRow(
    label: String,
    amountMinor: Long,
    currency: CurrencyCode,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        MoneyText(
            minorUnits = amountMinor,
            currency = currency,
            fontSize = if (bold) 16.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = color
        )
    }
}
