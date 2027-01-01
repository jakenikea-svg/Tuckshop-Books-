package zw.tuckshopbooks.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.local.SaleEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.repository.CurrencySummary
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.CurrencySegmentedToggle
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.NoticeBanner
import zw.tuckshopbooks.ui.components.OfflineStatusPill
import zw.tuckshopbooks.ui.components.SectionTitle
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.EmeraldPrimaryDark
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.PositiveGreen
import zw.tuckshopbooks.ui.theme.UsdHeroEnd
import zw.tuckshopbooks.ui.theme.UsdHeroStart
import zw.tuckshopbooks.ui.theme.WarningAmber
import zw.tuckshopbooks.ui.theme.ZigHeroEnd
import zw.tuckshopbooks.ui.theme.ZigHeroStart
import java.util.Calendar
import java.util.TimeZone

@Composable
fun HomeScreen(
    bundle: ShopBundle,
    onSellClick: () -> Unit,
    onDebtsClick: () -> Unit,
    onStockClick: () -> Unit,
    onReportsClick: () -> Unit,
    onStockCountClick: () -> Unit,
    onExpensesClick: () -> Unit,
    onCashClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    val defaultCurrency = remember(bundle.shop?.defaultCurrency) {
        CurrencyCode.fromCode(bundle.shop?.defaultCurrency ?: "USD")
    }
    var selectedCurrency by remember(defaultCurrency) { mutableStateOf(defaultCurrency) }

    val todayStart = remember(bundle.sales.size, bundle.expenses.size, bundle.debtPayments.size) {
        FinancialEngine.startOfTodayHarareMillis()
    }
    val usdSummary = remember(bundle.sales, bundle.saleItems, bundle.payments, bundle.debtPayments, bundle.expenses, todayStart) {
        FinancialEngine.computeCurrencySummary(
            CurrencyCode.USD, bundle.sales, bundle.saleItems, bundle.payments, bundle.debtPayments, bundle.expenses, todayStart
        )
    }
    val zigSummary = remember(bundle.sales, bundle.saleItems, bundle.payments, bundle.debtPayments, bundle.expenses, todayStart) {
        FinancialEngine.computeCurrencySummary(
            CurrencyCode.ZIG, bundle.sales, bundle.saleItems, bundle.payments, bundle.debtPayments, bundle.expenses, todayStart
        )
    }
    val activeSummary = if (selectedCurrency == CurrencyCode.USD) usdSummary else zigSummary
    val otherCurrency = if (selectedCurrency == CurrencyCode.USD) CurrencyCode.ZIG else CurrencyCode.USD
    val otherSummary = if (selectedCurrency == CurrencyCode.USD) zigSummary else usdSummary

    val stockHealth = remember(bundle.products) { FinancialEngine.computeStockHealth(bundle.products) }
    val debts = remember(bundle.customers, bundle.sales, bundle.payments, bundle.debtPayments) {
        FinancialEngine.computeCustomerDebts(bundle.customers, bundle.sales, bundle.payments, bundle.debtPayments)
    }
    val overdueCount = debts.count { it.isOverdue }
    val activeCurrencyOverdueCount = debts.count {
        if (selectedCurrency == CurrencyCode.USD) it.usdOverdue else it.zigOverdue
    }
    val isStockCountOpen = bundle.openSession?.let { SaleMode.fromName(it.mode) == SaleMode.STOCK_COUNT } == true

    val last7Days = remember(bundle.sales, selectedCurrency, todayStart) {
        computeLast7DaysSales(bundle.sales, selectedCurrency, todayStart)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimal executive header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bundle.shop?.name ?: "Tuckshop Books",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = FinancialEngine.formatDateHarare(System.currentTimeMillis()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OfflineStatusPill()
            }
        }

        // Strict USD / ZiG ledger selector — balances are NEVER combined
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencySegmentedToggle(
                    selected = selectedCurrency,
                    onSelect = { selectedCurrency = it }
                )
                // Compact glance pill for the inactive currency so owners can monitor both effortlessly
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedCurrency = otherCurrency },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CurrencyBadge(otherCurrency)
                            Text(
                                text = "Other ledger today",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            MoneyText(
                                minorUnits = otherSummary.totalSalesMinor,
                                currency = otherCurrency,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (otherCurrency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Switch to ${otherCurrency.code}",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (isStockCountOpen) {
            item {
                NoticeBanner(
                    text = "End-of-day stock count is open. Reconcile it to return to individual sales.",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Default.Checklist,
                    modifier = Modifier.clickable { onStockCountClick() }
                )
            }
        }

        // Single focused Hero Financial Card
        item {
            AnimatedContent(
                targetState = activeSummary,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "hero_currency_card"
            ) { summary ->
                DashboardHeroCard(
                    summary = summary,
                    onSellClick = onSellClick
                )
            }
        }

        // Payment Split Breakdown + Profit Strip
        item {
            PaymentBreakdownCard(
                summary = activeSummary,
                onViewReports = onReportsClick
            )
        }

        // Profit & Outstanding Debt Duo
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onReportsClick),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = if (activeSummary.netProfitMinor >= 0L) PositiveGreen else DangerRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Net Profit",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        MoneyText(
                            minorUnits = activeSummary.netProfitMinor,
                            currency = activeSummary.currency,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeSummary.netProfitMinor >= 0L) PositiveGreen else DangerRed
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Gross ${FinancialEngine.formatMoney(activeSummary.grossProfitMinor, activeSummary.currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onDebtsClick),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CreditScore,
                                contentDescription = null,
                                tint = if (activeSummary.totalOutstandingDebtMinor > 0L) AmberAccent else PositiveGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Debts Owed",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        MoneyText(
                            minorUnits = activeSummary.totalOutstandingDebtMinor,
                            currency = activeSummary.currency,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeSummary.totalOutstandingDebtMinor > 0L) MaterialTheme.colorScheme.onSurface else PositiveGreen
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (activeCurrencyOverdueCount > 0) "$activeCurrencyOverdueCount overdue" else "All-time ${activeSummary.currency.code}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCurrencyOverdueCount > 0) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Quick Actions (clean, uncluttered 4-column bar)
        item {
            SectionTitle("Quick Actions")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = "Stock Count",
                    icon = Icons.Default.Checklist,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onStockCountClick,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_stock_count"
                )
                QuickActionTile(
                    label = "Expenses",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    tint = DangerRed,
                    onClick = onExpensesClick,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_expenses"
                )
                QuickActionTile(
                    label = "Cash",
                    icon = Icons.Default.AccountBalanceWallet,
                    tint = MobileBlue,
                    onClick = onCashClick,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_cash"
                )
                QuickActionTile(
                    label = "Reports",
                    icon = Icons.Default.BarChart,
                    tint = AmberAccent,
                    onClick = onReportsClick,
                    modifier = Modifier.weight(1f),
                    testTag = "home_quick_reports"
                )
            }
        }

        // 7-day sales chart (real data, crisp rounded bars)
        item {
            SevenDaySalesCard(
                currency = selectedCurrency,
                points = last7Days,
                onTapReports = onReportsClick
            )
        }

        // Actionable Alerts (only shown when attention is needed)
        if (stockHealth.outOfStock > 0 || stockHealth.lowStock > 0 || overdueCount > 0) {
            item {
                SectionTitle("Needs Attention")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stockHealth.outOfStock > 0) {
                        AlertStrip(
                            title = "${stockHealth.outOfStock} out of stock",
                            subtitle = "Tap to restock products before losing sales",
                            color = DangerRed,
                            icon = Icons.Default.Inventory2,
                            onClick = onStockClick
                        )
                    }
                    if (stockHealth.lowStock > 0) {
                        AlertStrip(
                            title = "${stockHealth.lowStock} running low on stock",
                            subtitle = "At or below low-stock warning level",
                            color = WarningAmber,
                            icon = Icons.Default.Warning,
                            onClick = onStockClick
                        )
                    }
                    if (overdueCount > 0) {
                        AlertStrip(
                            title = "$overdueCount customer(s) overdue",
                            subtitle = "Open Debts to record payments or remind",
                            color = DangerRed,
                            icon = Icons.Default.CreditScore,
                            onClick = onDebtsClick
                        )
                    }
                }
            }
        }

        // Recent History shortcut
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onHistoryClick)
                    .testTag("home_quick_history"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "View all sales & reversals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${bundle.sales.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(6.dp)) }
    }
}

@Composable
private fun DashboardHeroCard(
    summary: CurrencySummary,
    onSellClick: () -> Unit
) {
    val start = if (summary.currency == CurrencyCode.USD) UsdHeroStart else ZigHeroStart
    val end = if (summary.currency == CurrencyCode.USD) UsdHeroEnd else ZigHeroEnd
    val accentGlow = if (summary.currency == CurrencyCode.USD) Color(0xFF34D399) else Color(0xFFFBBF24)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(start, end)))
        ) {
            // Subtle ambient highlight in top-right corner
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentGlow.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.1f),
                        radius = size.width * 0.55f
                    )
                )
            }
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyBadge(summary.currency, inverted = true)
                        Text(
                            text = if (summary.hasEstimatedSales) "Today's sales (incl. est.)" else "Today's sales",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${summary.saleCount} sale${if (summary.saleCount == 1) "" else "s"}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                MoneyText(
                    minorUnits = summary.totalSalesMinor,
                    currency = summary.currency,
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Gross Profit",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = FinancialEngine.formatMoney(summary.grossProfitMinor, summary.currency),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                    Button(
                        onClick = onSellClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = EmeraldPrimaryDark
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("hero_cta_${summary.currency.code.lowercase()}")
                    ) {
                        Icon(
                            Icons.Default.PointOfSale,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("New Sale", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentBreakdownCard(
    summary: CurrencySummary,
    onViewReports: () -> Unit
) {
    val cash = summary.cashReceivedMinor.coerceAtLeast(0L)
    val mobile = summary.mobileMoneyMinor.coerceAtLeast(0L)
    val credit = summary.creditIssuedMinor.coerceAtLeast(0L)
    val total = (cash + mobile + credit).toFloat()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Received Today (${summary.currency.code})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewReports)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            // Proportional horizontal stacked bar
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
            ) {
                drawRect(color = trackColor)
                if (total > 0f) {
                    val cashW = (cash / total) * size.width
                    val mobileW = (mobile / total) * size.width
                    val creditW = (credit / total) * size.width
                    var x = 0f
                    if (cashW > 0f) {
                        drawRect(color = PositiveGreen, topLeft = Offset(x, 0f), size = Size(cashW, size.height))
                        x += cashW
                    }
                    if (mobileW > 0f) {
                        drawRect(color = MobileBlue, topLeft = Offset(x, 0f), size = Size(mobileW, size.height))
                        x += mobileW
                    }
                    if (creditW > 0f) {
                        drawRect(color = AmberAccent, topLeft = Offset(x, 0f), size = Size(creditW, size.height))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BreakdownLegendItem(
                    label = "Cash",
                    amount = FinancialEngine.formatMoney(summary.cashReceivedMinor, summary.currency),
                    dotColor = PositiveGreen,
                    modifier = Modifier.weight(1f)
                )
                BreakdownLegendItem(
                    label = "Mobile",
                    amount = FinancialEngine.formatMoney(summary.mobileMoneyMinor, summary.currency),
                    dotColor = MobileBlue,
                    modifier = Modifier.weight(1f)
                )
                BreakdownLegendItem(
                    label = "Credit",
                    amount = FinancialEngine.formatMoney(summary.creditIssuedMinor, summary.currency),
                    dotColor = AmberAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BreakdownLegendItem(
    label: String,
    amount: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = amount,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class DaySalesPoint(
    val dayLabel: String,
    val totalMinor: Long
)

private fun computeLast7DaysSales(
    sales: List<SaleEntity>,
    currency: CurrencyCode,
    todayStartMillis: Long
): List<DaySalesPoint> {
    val tz = TimeZone.getTimeZone("Africa/Harare")
    val dayMs = 86_400_000L
    val labels = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val cal = Calendar.getInstance(tz)

    return (6 downTo 0).map { offset ->
        val start = todayStartMillis - offset * dayMs
        val end = start + dayMs
        cal.timeInMillis = start
        val label = if (offset == 0) "Today" else labels[(cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
        val sum = sales.filter {
            it.currency == currency.code &&
                SaleStatus.fromName(it.status) == SaleStatus.COMPLETED &&
                it.createdAt in start until end
        }.sumOf { it.totalMinor }
        DaySalesPoint(label, sum)
    }
}

@Composable
private fun SevenDaySalesCard(
    currency: CurrencyCode,
    points: List<DaySalesPoint>,
    onTapReports: () -> Unit
) {
    val maxVal = (points.maxOfOrNull { it.totalMinor } ?: 0L).coerceAtLeast(1L).toFloat()
    val hasData = points.any { it.totalMinor > 0L }
    val barColor = if (currency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onTapReports),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "7-Day Sales (${currency.code})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Open Reports",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(14.dp))
            if (!hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No ${currency.code} sales in the last 7 days yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val count = points.size
                    val slot = size.width / count
                    val barW = (slot * 0.48f).coerceAtMost(36f)
                    points.forEachIndexed { idx, pt ->
                        val left = idx * slot + (slot - barW) / 2f
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        val h = (pt.totalMinor / maxVal) * size.height
                        if (h > 0f) {
                            val color = if (idx == points.lastIndex) barColor else barColor.copy(alpha = 0.55f)
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    points.forEachIndexed { idx, pt ->
                        Text(
                            text = pt.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == points.lastIndex) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == points.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        modifier = modifier
            .heightIn(min = 82.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AlertStrip(
    title: String,
    subtitle: String,
    color: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = color
            )
        }
    }
}
