package zw.tuckshopbooks.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import zw.tuckshopbooks.ui.components.OfflineStatusPill
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.MobileBlue
import zw.tuckshopbooks.ui.theme.PositiveGreen

@Composable
fun MoreScreen(
    bundle: ShopBundle,
    onNavigateReports: () -> Unit,
    onNavigateExpenses: () -> Unit,
    onNavigateCustomers: () -> Unit,
    onNavigateCash: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateStockCount: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val pendingCount = bundle.syncQueue.count { it.status == "PENDING" }

    Column(Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = "More",
            subtitle = bundle.shop?.name ?: "Tuckshop Books",
            trailing = { OfflineStatusPill() }
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                MenuSection(
                    title = "Business & Finance",
                    items = listOf(
                        MenuRowData("Reports & Profit", "Sales, COGS, net profit & CSV export", Icons.Default.BarChart, PositiveGreen, onNavigateReports, "more_reports"),
                        MenuRowData("Cash Reconciliation", "Expected vs actual USD & ZiG balances", Icons.Default.AccountBalanceWallet, MobileBlue, onNavigateCash, "more_cash"),
                        MenuRowData("Expenses", "Operating costs & inventory purchases", Icons.AutoMirrored.Filled.ReceiptLong, DangerRed, onNavigateExpenses, "more_expenses"),
                        MenuRowData("Stock Count", "End-of-day physical counts & wastage", Icons.Default.Checklist, AmberAccent, onNavigateStockCount, "more_stock_count")
                    )
                )
            }
            item {
                MenuSection(
                    title = "Records",
                    items = listOf(
                        MenuRowData("Sales History", "Review completed sales & reverse mistakes", Icons.Default.History, MaterialTheme.colorScheme.primary, onNavigateHistory, "more_history"),
                        MenuRowData("Customers & Credit", "Customer balances & WhatsApp reminders", Icons.Default.People, MobileBlue, onNavigateCustomers, "more_customers")
                    )
                )
            }
            item {
                MenuSection(
                    title = "System",
                    items = listOf(
                        MenuRowData("Backup & Restore", "$pendingCount changes stored locally • JSON backup", Icons.Default.Backup, PositiveGreen, onNavigateBackup, "more_backup"),
                        MenuRowData("Settings", "Shop profile, default currency & PIN lock", Icons.Default.Settings, MaterialTheme.colorScheme.onSurfaceVariant, onNavigateSettings, "more_settings")
                    )
                )
            }
        }
    }
}

private data class MenuRowData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit,
    val testTag: String
)

@Composable
private fun MenuSection(
    title: String,
    items: List<MenuRowData>
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column {
                items.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable(onClick = row.onClick)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag(row.testTag),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(row.tint.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(row.icon, contentDescription = null, tint = row.tint, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(row.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (idx < items.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 66.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}
