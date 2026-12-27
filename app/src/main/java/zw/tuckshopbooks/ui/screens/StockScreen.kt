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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Unarchive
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import zw.tuckshopbooks.data.local.ProductEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.ProductCatalogDefaults
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.data.repository.FinancialEngine
import zw.tuckshopbooks.ui.components.CurrencyBadge
import zw.tuckshopbooks.ui.components.CurrencySegmentedToggle
import zw.tuckshopbooks.ui.components.EmptyShelfCard
import zw.tuckshopbooks.ui.components.MoneyText
import zw.tuckshopbooks.ui.components.TuckshopPageHeader
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.AmberAccent
import zw.tuckshopbooks.ui.theme.DangerRed
import zw.tuckshopbooks.ui.theme.JetBrainsMonoFontFamily
import zw.tuckshopbooks.ui.theme.PositiveGreen
import zw.tuckshopbooks.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockScreen(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel
) {
    var filterTab by remember { mutableStateOf("ACTIVE") } // ACTIVE, LOW, OUT, ARCHIVED
    var searchQuery by remember { mutableStateOf("") }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var detailProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var adjustProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showMovementsSheet by remember { mutableStateOf(false) }

    val health = remember(bundle.products) { FinancialEngine.computeStockHealth(bundle.products) }
    val filtered = remember(bundle.products, filterTab, searchQuery) {
        bundle.products.filter { p ->
            val matchFilter = when (filterTab) {
                "LOW" -> p.isActive && p.quantity in 1..p.lowStockLevel
                "OUT" -> p.isActive && p.quantity <= 0
                "ARCHIVED" -> !p.isActive
                else -> p.isActive
            }
            val matchSearch = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.category.contains(searchQuery, ignoreCase = true)
            matchFilter && matchSearch
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingProduct = null; showAddEditDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("stock_add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add product")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TuckshopPageHeader(
                title = "Stock",
                subtitle = "Products, stock value & movements",
                trailing = {
                    OutlinedButton(
                        onClick = { showMovementsSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stock_movements_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("History")
                    }
                }
            )

            // Compact Stock Health Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockStatTile("Active", health.totalActive, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StockStatTile("In Stock", health.inStock, PositiveGreen, Modifier.weight(1f))
                StockStatTile("Low", health.lowStock, WarningAmber, Modifier.weight(1f))
                StockStatTile("Out", health.outOfStock, DangerRed, Modifier.weight(1f))
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search products or categories...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(8.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    "ACTIVE" to "All Active",
                    "LOW" to "Low (${health.lowStock})",
                    "OUT" to "Out (${health.outOfStock})",
                    "ARCHIVED" to "Archived"
                )
                items(tabs) { (key, label) ->
                    FilterChip(
                        selected = filterTab == key,
                        onClick = { filterTab = key },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            if (filtered.isEmpty()) {
                Column(Modifier.padding(16.dp)) {
                    EmptyShelfCard(
                        title = if (filterTab == "ACTIVE" && searchQuery.isBlank()) "Your shelf is empty" else "No matching products",
                        description = if (filterTab == "ACTIVE" && searchQuery.isBlank()) {
                            "Add your first product to track quantities, profit margins, and low-stock alerts."
                        } else {
                            "Try clearing search or selecting another stock filter."
                        },
                        ctaLabel = if (filterTab == "ACTIVE" && searchQuery.isBlank()) "Add Product" else null,
                        onCta = if (filterTab == "ACTIVE" && searchQuery.isBlank()) {
                            { editingProduct = null; showAddEditDialog = true }
                        } else null
                    )
                    if (filterTab == "ACTIVE" && bundle.products.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.loadStarterCatalog() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Or Load 8 Starter Tuckshop Items")
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        val currency = CurrencyCode.fromCode(product.currency)
                        val isOut = product.quantity <= 0
                        val isLow = product.quantity in 1..product.lowStockLevel
                        val statusColor = when {
                            !product.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
                            isOut -> DangerRed
                            isLow -> WarningAmber
                            else -> PositiveGreen
                        }
                        val priceColor = if (currency == CurrencyCode.USD) MaterialTheme.colorScheme.primary else AmberAccent
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { detailProduct = product },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            product.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        CurrencyBadge(currency)
                                    }
                                    Text(
                                        "${product.category} • " + if (isOut) "Out of stock" else "${product.quantity} ${product.unit}" + if (isLow) " • Low" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isOut || isLow) statusColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    MoneyText(
                                        product.sellingPriceMinor,
                                        currency,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = priceColor
                                    )
                                    Text(
                                        "Cost ${FinancialEngine.formatMoney(product.costPriceMinor, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(76.dp)) }
                }
            }
        }
    }

    // Product Detail Bottom Sheet (margin, stock value, recent movements, Edit/Adjust/Archive)
    detailProduct?.let { prod ->
        val latest = bundle.products.firstOrNull { it.id == prod.id } ?: prod
        val currency = CurrencyCode.fromCode(latest.currency)
        val unitProfit = latest.sellingPriceMinor - latest.costPriceMinor
        val marginPct = if (latest.sellingPriceMinor > 0L) (unitProfit * 100) / latest.sellingPriceMinor else 0L
        val stockValue = latest.costPriceMinor * latest.quantity.coerceAtLeast(0).toLong()
        val recentMovements = bundle.stockMovements.filter { it.productId == latest.id }.take(5)

        ModalBottomSheet(
            onDismissRequest = { detailProduct = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(latest.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("${latest.category} • ${latest.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    CurrencyBadge(currency)
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailMiniStat("Selling", FinancialEngine.formatMoney(latest.sellingPriceMinor, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    DetailMiniStat("Unit Profit", FinancialEngine.formatMoney(unitProfit, currency), if (unitProfit >= 0) PositiveGreen else DangerRed, Modifier.weight(1f))
                    DetailMiniStat("Margin", "$marginPct%", MaterialTheme.colorScheme.onSurface, Modifier.weight(0.75f))
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Current Stock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${latest.quantity} ${latest.unit}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Cost Value on Hand", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(stockValue, currency, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { detailProduct = null; adjustProduct = latest },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Adjust Stock")
                    }
                    OutlinedButton(
                        onClick = { detailProduct = null; editingProduct = latest; showAddEditDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.toggleArchiveProduct(latest); detailProduct = null },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(
                        if (latest.isActive) Icons.Default.Archive else Icons.Default.Unarchive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (latest.isActive) "Archive Product" else "Restore Product")
                }

                if (recentMovements.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Recent Stock Movements", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    recentMovements.forEach { m ->
                        val deltaColor = if (m.quantityChange >= 0) PositiveGreen else DangerRed
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(StockMovementType.fromName(m.movementType).label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(m.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (m.quantityChange >= 0) "+${m.quantityChange}" else "${m.quantityChange}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = deltaColor
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAddEditDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            defaultCurrency = CurrencyCode.fromCode(bundle.shop?.defaultCurrency ?: "USD"),
            onDismiss = { showAddEditDialog = false },
            onSave = { name, cat, unit, currency, costMinor, sellMinor, qty, lowLevel ->
                val target = editingProduct
                if (target == null) {
                    viewModel.addProduct(name, cat, unit, currency, costMinor, sellMinor, qty, lowLevel)
                } else {
                    viewModel.updateProduct(
                        target.copy(
                            name = name,
                            category = cat,
                            unit = unit,
                            currency = currency.code,
                            costPriceMinor = costMinor,
                            sellingPriceMinor = sellMinor,
                            quantity = qty,
                            lowStockLevel = lowLevel
                        )
                    )
                }
                showAddEditDialog = false
            }
        )
    }

    adjustProduct?.let { prod ->
        StockAdjustmentDialog(
            product = prod,
            onDismiss = { adjustProduct = null },
            onSubmit = { type, signedDelta, reason ->
                viewModel.recordStockMovement(prod, type, signedDelta, reason)
                adjustProduct = null
            }
        )
    }

    if (showMovementsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMovementsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Stock Movement History", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                if (bundle.stockMovements.isEmpty()) {
                    Text(
                        "No stock movements recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(bundle.stockMovements, key = { it.id }) { m ->
                            val deltaColor = if (m.quantityChange >= 0) PositiveGreen else DangerRed
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(m.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${StockMovementType.fromName(m.movementType).label} • ${m.reason}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            FinancialEngine.formatDateTimeHarare(m.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (m.quantityChange >= 0) "+${m.quantityChange}" else "${m.quantityChange}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = deltaColor
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StockStatTile(label: String, value: Int, color: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = color
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailMiniStat(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(
                value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (String, String, String, CurrencyCode, Long, Long, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ProductCatalogDefaults.categories.first()) }
    var unit by remember { mutableStateOf(initial?.unit ?: ProductCatalogDefaults.units.first()) }
    var currency by remember { mutableStateOf(initial?.let { CurrencyCode.fromCode(it.currency) } ?: defaultCurrency) }
    var costText by remember { mutableStateOf(initial?.let { FinancialEngine.formatMinorPlain(it.costPriceMinor) } ?: "") }
    var sellText by remember { mutableStateOf(initial?.let { FinancialEngine.formatMinorPlain(it.sellingPriceMinor) } ?: "") }
    var qtyText by remember { mutableStateOf(initial?.quantity?.toString() ?: "0") }
    var lowText by remember { mutableStateOf(initial?.lowStockLevel?.toString() ?: "5") }
    var catExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Product" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                CurrencySegmentedToggle(selected = currency, onSelect = { currency = it })

                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        ProductCatalogDefaults.categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; catExpanded = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit (Piece, Bottle, Loaf...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it; error = null },
                        label = { Text("Cost (${currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("product_cost_input")
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it; error = null },
                        label = { Text("Sell (${currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("product_sell_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text(if (initial == null) "Opening Qty" else "Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("product_qty_input")
                    )
                    OutlinedTextField(
                        value = lowText,
                        onValueChange = { lowText = it },
                        label = { Text("Low-stock alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (initial != null) {
                    Text(
                        "Price edits only affect future sales. Past sales keep their original prices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = if (costText.isBlank()) 0L else FinancialEngine.parseMoneyToMinor(costText)
                    val sell = FinancialEngine.parseMoneyToMinor(sellText)
                    val qty = if (qtyText.isBlank()) 0 else qtyText.trim().toIntOrNull()
                    val low = if (lowText.isBlank()) 5 else lowText.trim().toIntOrNull()
                    when {
                        name.isBlank() -> error = "Enter product name."
                        cost == null || cost < 0L -> error = "Enter a valid non-negative cost price."
                        sell == null || sell <= 0L -> error = "Enter a valid selling price."
                        qty == null || qty < 0 -> error = "Enter a valid non-negative quantity."
                        low == null || low < 0 -> error = "Enter a valid non-negative low-stock level."
                        else -> onSave(name, category, unit.ifBlank { "Piece" }, currency, cost, sell, qty, low)
                    }
                },
                modifier = Modifier.testTag("product_save_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onSubmit: (StockMovementType, Int, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(StockMovementType.RESTOCK) }
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val allowed = listOf(
        StockMovementType.RESTOCK,
        StockMovementType.DAMAGED,
        StockMovementType.EXPIRED,
        StockMovementType.RETURN,
        StockMovementType.ADJUSTMENT
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current stock: ${product.quantity} ${product.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowed) { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = { Text(if (selectedType == StockMovementType.ADJUSTMENT) "Change (+/-)" else "Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (recorded in audit log)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val raw = qtyText.trim().toIntOrNull()
                if (raw == null || raw == 0) {
                    error = "Enter a valid non-zero whole number."
                } else {
                    val signed = when (selectedType) {
                        StockMovementType.DAMAGED, StockMovementType.EXPIRED -> -kotlin.math.abs(raw)
                        StockMovementType.RESTOCK, StockMovementType.RETURN -> kotlin.math.abs(raw)
                        else -> raw
                    }
                    onSubmit(selectedType, signed, reason)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
