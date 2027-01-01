package zw.tuckshopbooks.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.model.CurrencyCode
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
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.DangerTint
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.PositiveGreen
import zw.tuckshopbooks.ui.theme.PositiveTint
import zw.tuckshopbooks.ui.theme.UsdHeroEnd
import zw.tuckshopbooks.ui.theme.UsdHeroStart
import zw.tuckshopbooks.ui.theme.WarningAmber
import zw.tuckshopbooks.ui.theme.ZigHeroEnd
import zw.tuckshopbooks.ui.theme.ZigHeroStart

@Composable
fun CustomerLedgerScreen(
    customerId: String,
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val customer = bundle.customers.firstOrNull { it.id == customerId }
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.USD) }
    var showPayDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }

    if (customer == null) {
        Column(Modifier.fillMaxSize()) {
            TuckshopPageHeader("Customer Ledger", onBack = onBack)
            Text("Customer not found.", Modifier.padding(16.dp))
        }
        return
    }

    val summary = remember(customer, bundle.sales, bundle.payments, bundle.debtPayments) {
        FinancialEngine.computeCustomerDebts(listOf(customer), bundle.sales, bundle.payments, bundle.debtPayments).first()
    }
    val ledgerEntries = remember(customerId, selectedCurrency, bundle.sales, bundle.payments, bundle.debtPayments) {
        FinancialEngine.buildCustomerLedger(customerId, selectedCurrency, bundle.sales, bundle.payments, bundle.debtPayments)
    }
    val activeBalance = if (selectedCurrency == CurrencyCode.USD) summary.usdBalanceMinor else summary.zigBalanceMinor
    val totalCreditMinor = remember(ledgerEntries) {
        ledgerEntries.filter { !it.isRepayment }.sumOf { it.amountDeltaMinor }
    }
    val totalRepaidMinor = remember(ledgerEntries) {
        ledgerEntries.filter { it.isRepayment }.sumOf { kotlin.math.abs(it.amountDeltaMinor) }
    }
    val heroStart = if (selectedCurrency == CurrencyCode.USD) UsdHeroStart else ZigHeroStart
    val heroEnd = if (selectedCurrency == CurrencyCode.USD) UsdHeroEnd else ZigHeroEnd

    Column(modifier = Modifier.fillMaxSize()) {
        TuckshopPageHeader(
            title = customer.name,
            subtitle = customer.phone.ifBlank { "No phone number" },
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                CurrencySegmentedToggle(
                    selected = selectedCurrency,
                    onSelect = { selectedCurrency = it }
                )
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 2.dp,
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${selectedCurrency.code} Balance",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    CurrencyBadge(selectedCurrency)
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (activeBalance == 0L) {
                                        Color(0xFF10B981).copy(alpha = 0.25f)
                                    } else if (summary.isOverdue) {
                                        Color(0xFFEF4444).copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.16f)
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            activeBalance == 0L -> "Settled"
                                            summary.isOverdue -> "Overdue"
                                            else -> "Owes"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            MoneyText(
                                minorUnits = activeBalance,
                                currency = selectedCurrency,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            "Total Credit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            FinancialEngine.formatMoney(totalCreditMinor, selectedCurrency),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            "Repaid",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            FinancialEngine.formatMoney(totalRepaidMinor, selectedCurrency),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { showPayDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = heroStart
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("ledger_record_payment_button")
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Payment", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showReminderDialog = true },
                                    enabled = summary.usdBalanceMinor > 0L || summary.zigBalanceMinor > 0L,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Color.White,
                                        disabledContentColor = Color.White.copy(alpha = 0.4f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("ledger_whatsapp_reminder_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remind", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedCurrency.code} Ledger History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${ledgerEntries.size} entries",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (ledgerEntries.isEmpty()) {
                item {
                    EmptyShelfCard(
                        title = "No ${selectedCurrency.code} transactions",
                        description = "Credit sales and repayments for ${customer.name} in ${selectedCurrency.code} will appear here.",
                        ctaLabel = "Record Payment",
                        onCta = { showPayDialog = true },
                        showIllustration = false
                    )
                }
            } else {
                items(ledgerEntries, key = { it.id }) { entry ->
                    val badgeBg = if (entry.isRepayment) PositiveTint else DangerTint
                    val badgeFg = if (entry.isRepayment) PositiveGreen else DangerRed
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
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (entry.isRepayment) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    FinancialEngine.formatDateTimeHarare(entry.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FinancialEngine.formatMoney(entry.amountDeltaMinor, entry.currency, showPlus = true),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = badgeFg
                                )
                                Text(
                                    text = "Bal ${FinancialEngine.formatMoney(entry.runningBalanceMinor, entry.currency)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showPayDialog) {
        var amountText by remember { mutableStateOf(if (activeBalance > 0L) FinancialEngine.formatMinorPlain(activeBalance) else "") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var note by remember { mutableStateOf("") }
        var allowOverpayment by remember { mutableStateOf(false) }
        var isSubmitting by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }

        val enteredMinor = FinancialEngine.parseMoneyToMinor(amountText) ?: 0L
        val isOverpayment = enteredMinor > activeBalance

        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showPayDialog = false },
            shape = RoundedCornerShape(22.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Record Repayment", fontWeight = FontWeight.Bold)
                    CurrencyBadge(selectedCurrency)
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
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Balance owed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                FinancialEngine.formatMoney(activeBalance, selectedCurrency),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (activeBalance > 0L) DangerRed else PositiveGreen
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; error = null },
                        label = { Text("Amount (${selectedCurrency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("repayment_amount_input")
                    )

                    if (activeBalance > 0L) {
                        OutlinedButton(
                            onClick = {
                                amountText = FinancialEngine.formatMinorPlain(activeBalance)
                                allowOverpayment = false
                                error = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Pay Full Balance (${FinancialEngine.formatMoney(activeBalance, selectedCurrency)})")
                        }
                    }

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

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isOverpayment && enteredMinor > 0L) {
                        NoticeBanner(
                            text = "Amount exceeds balance owed by ${FinancialEngine.formatMoney(enteredMinor - activeBalance, selectedCurrency)}.",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (allowOverpayment) WarningAmber.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (allowOverpayment) WarningAmber else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { allowOverpayment = !allowOverpayment; error = null }
                                .testTag("repayment_overpayment_override")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = allowOverpayment,
                                    onCheckedChange = { allowOverpayment = it; error = null }
                                )
                                Text(
                                    "Owner override: allow overpayment",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                        }
                    }

                    error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        val minor = FinancialEngine.parseMoneyToMinor(amountText)
                        when {
                            minor == null || minor <= 0L -> {
                                error = "Enter a valid amount greater than 0."
                            }
                            minor > activeBalance && !allowOverpayment -> {
                                error = "Overpayment blocked. Adjust amount or enable owner override."
                            }
                            else -> {
                                isSubmitting = true
                                error = null
                                viewModel.recordDebtPayment(
                                    customerId = customerId,
                                    currency = selectedCurrency,
                                    paymentMethod = method,
                                    amountMinor = minor,
                                    note = note,
                                    allowOverpayment = allowOverpayment,
                                    onError = { msg ->
                                        isSubmitting = false
                                        error = msg
                                    },
                                    onSuccess = {
                                        isSubmitting = false
                                        showPayDialog = false
                                    }
                                )
                            }
                        }
                    }
                ) { Text("Save Payment", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = { showPayDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showReminderDialog) {
        val message = FinancialEngine.buildWhatsAppReminderMessage(
            customerName = customer.name,
            shopName = bundle.shop?.name ?: "our",
            usdBalanceMinor = summary.usdBalanceMinor,
            zigBalanceMinor = summary.zigBalanceMinor
        )
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("WhatsApp Reminder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Review message before opening WhatsApp or sharing:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        val normalized = FinancialEngine.normalizeZimbabwePhoneForWhatsApp(customer.phone)
                        val encoded = Uri.encode(message)
                        val intent = if (normalized.isNotBlank()) {
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized?text=$encoded"))
                        } else {
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, message)
                            }
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, "Send reminder")) }
                            .onFailure { viewModel.showMessage("Could not open sharing app.", isError = true) }
                        showReminderDialog = false
                    }
                ) { Text("Open & Review", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showReminderDialog = false }) { Text("Close") } }
        )
    }
}
