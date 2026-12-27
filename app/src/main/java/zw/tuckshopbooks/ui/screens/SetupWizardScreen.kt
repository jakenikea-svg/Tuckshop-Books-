package zw.tuckshopbooks.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import zw.tuckshopbooks.R
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.CurrencySegmentedToggle
import zw.tuckshopbooks.ui.components.NoticeBanner
import zw.tuckshopbooks.ui.theme.UsdAccent
import zw.tuckshopbooks.ui.theme.UsdTint
import zw.tuckshopbooks.ui.theme.ZigAccent
import zw.tuckshopbooks.ui.theme.ZigTint

@Composable
fun SetupWizardScreen(
    onComplete: (
        ownerName: String,
        ownerPhone: String,
        ownerEmail: String?,
        shopName: String,
        shopAddress: String?,
        defaultCurrency: CurrencyCode,
        openingUsdCashMinor: Long,
        openingUsdMobileMinor: Long,
        openingZigCashMinor: Long,
        openingZigMobileMinor: Long,
        addStarterProducts: Boolean
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var ownerName by remember { mutableStateOf("") }
    var ownerPhone by remember { mutableStateOf("") }
    var ownerEmail by remember { mutableStateOf("") }
    var shopName by remember { mutableStateOf("") }
    var shopAddress by remember { mutableStateOf("") }
    var defaultCurrency by remember { mutableStateOf(CurrencyCode.USD) }

    var usdCash by remember { mutableStateOf("0") }
    var usdMobile by remember { mutableStateOf("0") }
    var zigCash by remember { mutableStateOf("0") }
    var zigMobile by remember { mutableStateOf("0") }
    var addStarterProducts by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = step > 0) { step -= 1 }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { (step + 1) / 3f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Spacer(Modifier.height(16.dp))

                AnimatedContent(targetState = step, label = "setup_step") { currentStep ->
                    when (currentStep) {
                        0 -> {
                            Column {
                                val previewPainter = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_shop_welcome)
                                } else null
                                AsyncImage(
                                    model = R.drawable.img_shop_welcome,
                                    contentDescription = "Modern neighborhood tuckshop illustration",
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(22.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(20.dp))
                                Text(
                                    text = "Tuckshop Books",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Fast sales, separate USD & ZiG ledgers, customer debts, stock alerts, and daily profit — built for your shop.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(18.dp))

                                FeaturePillRow(
                                    icon = Icons.Default.CloudOff,
                                    title = "Works 100% offline",
                                    subtitle = "Saved in your device SQLite database. Manual JSON backups included."
                                )
                                Spacer(Modifier.height(10.dp))
                                FeaturePillRow(
                                    icon = Icons.Default.Storefront,
                                    title = "Separate USD & ZiG books",
                                    subtitle = "No accidental currency mixing across sales, debts, expenses, or cash."
                                )
                                Spacer(Modifier.height(10.dp))
                                FeaturePillRow(
                                    icon = Icons.Default.Inventory2,
                                    title = "Individual & End-of-Day counts",
                                    subtitle = "Tap items as you sell, or reconcile opening and closing stock later."
                                )

                                Spacer(Modifier.height(16.dp))
                                NoticeBanner(
                                    text = "Cloud sync is currently turned off because Firebase setup was declined. All records stay safely on this phone, and you can export backups anytime from More > Backup & Sync.",
                                    icon = Icons.Default.CloudOff
                                )

                                Spacer(Modifier.height(24.dp))
                                Button(
                                    onClick = { step = 1 },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("setup_get_started_button")
                                ) {
                                    Text("Set Up My Tuckshop", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        1 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Your Shop Details",
                                    style = MaterialTheme.typography.headlineLarge
                                )
                                Text(
                                    text = "Step 2 of 3 • Create your local shop profile (Africa/Harare timezone).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = shopName,
                                    onValueChange = { shopName = it; formError = null },
                                    label = { Text("Shop Name *") },
                                    placeholder = { Text("e.g. Moyo Corner Tuckshop") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("setup_shop_name_input")
                                )
                                OutlinedTextField(
                                    value = ownerName,
                                    onValueChange = { ownerName = it; formError = null },
                                    label = { Text("Owner's Name *") },
                                    placeholder = { Text("e.g. Tatenda Moyo") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("setup_owner_name_input")
                                )
                                OutlinedTextField(
                                    value = ownerPhone,
                                    onValueChange = { ownerPhone = it; formError = null },
                                    label = { Text("Phone Number *") },
                                    placeholder = { Text("e.g. 077 123 4567") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("setup_phone_input")
                                )
                                OutlinedTextField(
                                    value = ownerEmail,
                                    onValueChange = { ownerEmail = it },
                                    label = { Text("Email (optional)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = shopAddress,
                                    onValueChange = { shopAddress = it },
                                    label = { Text("Location / Address (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Default Display Currency",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                CurrencySegmentedToggle(
                                    selected = defaultCurrency,
                                    onSelect = { defaultCurrency = it }
                                )
                                formError?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(
                                        onClick = { step = 0 },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                                    ) { Text("Back") }
                                    Button(
                                        onClick = {
                                            when {
                                                shopName.isBlank() -> formError = "Enter your shop name."
                                                ownerName.isBlank() -> formError = "Enter the owner's name."
                                                ownerPhone.isBlank() -> formError = "Enter a phone number."
                                                else -> {
                                                    formError = null
                                                    step = 2
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .testTag("setup_next_button")
                                    ) { Text("Next", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }

                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Opening Balances",
                                    style = MaterialTheme.typography.headlineLarge
                                )
                                Text(
                                    text = "Step 3 of 3 • Enter starting cash and mobile money separately for USD and ZiG. You can update these anytime.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = UsdTint.copy(alpha = 0.5f)),
                                    border = BorderStroke(1.dp, UsdAccent.copy(alpha = 0.25f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CurrencyBadge(CurrencyCode.USD)
                                            Text("USD Accounts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = UsdAccent)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = usdCash,
                                                onValueChange = { usdCash = it },
                                                label = { Text("USD Cash") },
                                                prefix = { Text("$") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = usdMobile,
                                                onValueChange = { usdMobile = it },
                                                label = { Text("USD Mobile") },
                                                prefix = { Text("$") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = ZigTint.copy(alpha = 0.55f)),
                                    border = BorderStroke(1.dp, ZigAccent.copy(alpha = 0.25f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CurrencyBadge(CurrencyCode.ZIG)
                                            Text("ZiG Accounts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ZigAccent)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = zigCash,
                                                onValueChange = { zigCash = it },
                                                label = { Text("ZiG Cash") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = zigMobile,
                                                onValueChange = { zigMobile = it },
                                                label = { Text("ZiG Mobile") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = addStarterProducts,
                                            onCheckedChange = { addStarterProducts = it }
                                        )
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                "Add 8 sample tuckshop products",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "Optional starter catalog (bread, milk, sugar, drinks, biscuits). Leave unchecked to start blank.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(
                                        onClick = { step = 1 },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                                    ) { Text("Back") }
                                    Button(
                                        onClick = {
                                            onComplete(
                                                ownerName,
                                                ownerPhone,
                                                ownerEmail.ifBlank { null },
                                                shopName,
                                                shopAddress.ifBlank { null },
                                                defaultCurrency,
                                                FinancialEngine.parseMoneyToMinor(usdCash) ?: 0L,
                                                FinancialEngine.parseMoneyToMinor(usdMobile) ?: 0L,
                                                FinancialEngine.parseMoneyToMinor(zigCash) ?: 0L,
                                                FinancialEngine.parseMoneyToMinor(zigMobile) ?: 0L,
                                                addStarterProducts
                                            )
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .testTag("setup_finish_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Start Trading", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturePillRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(UsdTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = UsdAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
