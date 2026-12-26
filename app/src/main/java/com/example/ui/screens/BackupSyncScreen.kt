package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.FinancialEngine
import com.example.ui.components.NoticeBanner
import com.example.ui.components.OfflineStatusPill
import com.example.ui.components.TuckshopPageHeader
import com.example.ui.state.ShopBundle
import com.example.ui.state.TuckshopViewModel
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerTint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PositiveTint
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningTint
import kotlinx.coroutines.launch

@Composable
fun BackupSyncScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pendingCount = bundle.syncQueue.count { it.status == "PENDING" }
    val syncedCount = bundle.syncQueue.count { it.status == "SYNCED" }
    val failedCount = bundle.syncQueue.count { it.status == "FAILED" }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = viewModel.generateBackupJson()
                result.onSuccess { json ->
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }.onSuccess {
                        viewModel.showMessage("Backup saved successfully.")
                    }.onFailure { e ->
                        viewModel.showMessage(e.message ?: "Failed to save backup file.", isError = true)
                    }
                }.onFailure { e ->
                    viewModel.showMessage(e.message ?: "Failed to export data.", isError = true)
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    } ?: error("Could not read file.")
                }.onSuccess { json ->
                    viewModel.restoreBackupJson(json)
                }.onFailure { e ->
                    viewModel.showMessage(e.message ?: "Failed to read backup file.", isError = true)
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = "Backup & Sync",
            subtitle = "Offline SQLite database & manual backups",
            onBack = onBack,
            trailing = { OfflineStatusPill() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    text = "Local-only mode: Cloud sync is disabled because Firebase setup was declined. Use Export Backup regularly to protect your shop records against phone loss or damage.",
                    icon = Icons.Default.CloudOff
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QueueStatCard("Pending", pendingCount, WarningAmber, WarningTint, Modifier.weight(1f))
                    QueueStatCard("Synced", syncedCount, PositiveGreen, PositiveTint, Modifier.weight(1f))
                    QueueStatCard("Failed", failedCount, DangerRed, DangerTint, Modifier.weight(1f))
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Manual Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Export all products, sales, customer debts, expenses, stock movements, and cash sessions as a single JSON file you can store or share.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val fileName = "tuckshop_backup_${System.currentTimeMillis()}.json"
                                exportLauncher.launch(fileName)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("backup_export_button")
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export Backup (JSON)", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("backup_restore_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Restore from Backup File")
                        }
                    }
                }
            }

            item {
                Text("Recent Local Sync Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (bundle.syncQueue.isEmpty()) {
                item {
                    Text(
                        "No pending changes in queue yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(bundle.syncQueue.take(30), key = { it.id }) { entry ->
                    val (statusBg, statusFg) = when (entry.status) {
                        "SYNCED" -> PositiveTint to PositiveGreen
                        "FAILED" -> DangerTint to DangerRed
                        else -> WarningTint to WarningAmber
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.payloadSummary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${entry.entityType} • ${entry.operation} • ${FinancialEngine.formatDateTimeHarare(entry.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = statusBg
                            ) {
                                Text(
                                    entry.status,
                                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusFg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueStatCard(
    label: String,
    count: Int,
    color: Color,
    tint: Color,
    modifier: Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f))
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color)
        }
    }
}
