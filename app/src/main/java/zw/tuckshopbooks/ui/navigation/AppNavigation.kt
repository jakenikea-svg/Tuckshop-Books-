package zw.tuckshopbooks.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import zw.tuckshopbooks.ui.screens.BackupSyncScreen
import zw.tuckshopbooks.ui.screens.CashManagementScreen
import zw.tuckshopbooks.ui.screens.CustomerLedgerScreen
import zw.tuckshopbooks.ui.screens.DebtsScreen
import zw.tuckshopbooks.ui.screens.ExpensesScreen
import zw.tuckshopbooks.ui.screens.HomeScreen
import zw.tuckshopbooks.ui.screens.MoreScreen
import zw.tuckshopbooks.ui.screens.ReportsScreen
import zw.tuckshopbooks.ui.screens.SellScreen
import zw.tuckshopbooks.ui.screens.SettingsScreen
import zw.tuckshopbooks.ui.screens.StockCountScreen
import zw.tuckshopbooks.ui.screens.StockScreen
import zw.tuckshopbooks.ui.screens.TransactionHistoryScreen
import zw.tuckshopbooks.ui.state.AppEvent
import zw.tuckshopbooks.ui.state.ShopBundle
import zw.tuckshopbooks.ui.state.TuckshopViewModel

object Routes {
    const val HOME = "home"
    const val SELL = "sell"
    const val STOCK_COUNT = "stock_count"
    const val DEBTS = "debts"
    const val CUSTOMER_LEDGER = "customer_ledger/{customerId}"
    const val STOCK = "stock"
    const val REPORTS = "reports"
    const val MORE = "more"
    const val EXPENSES = "expenses"
    const val CASH = "cash"
    const val HISTORY = "history"
    const val BACKUP = "backup"
    const val SETTINGS = "settings"

    fun customerLedger(customerId: String) = "customer_ledger/$customerId"
}

private data class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isPrimaryAction: Boolean = false
)

// Exact navigation requested: Home, Sell, Stock, Debts, More (Sell highlighted for instant access)
private val mainTabs = listOf(
    MainTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    MainTab(Routes.SELL, "Sell", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale, isPrimaryAction = true),
    MainTab(Routes.STOCK, "Stock", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    MainTab(Routes.DEBTS, "Debts", Icons.Filled.CreditScore, Icons.Outlined.CreditScore),
    MainTab(Routes.MORE, "More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz)
)

@Composable
fun MainAppScaffold(
    bundle: ShopBundle,
    viewModel: TuckshopViewModel
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val mainRoutes = remember { mainTabs.map { it.route }.toSet() }
    val showChrome = currentDestination?.route in mainRoutes

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AppEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is AppEvent.SaleCompleted -> snackbarHostState.showSnackbar(
                    "Sale ${event.saleNumber} saved (${event.totalText})"
                )
            }
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (showChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(Modifier.height(12.dp))
                        mainTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)
                ) { innerPadding ->
                    AppNavHost(
                        navController = navController,
                        bundle = bundle,
                        viewModel = viewModel,
                        onNavigateTab = ::navigateTab,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showChrome) {
                        TuckshopBottomNavBar(
                            currentRoute = currentDestination?.route,
                            onSelect = ::navigateTab
                        )
                    }
                }
            ) { innerPadding ->
                AppNavHost(
                    navController = navController,
                    bundle = bundle,
                    viewModel = viewModel,
                    onNavigateTab = ::navigateTab,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun TuckshopBottomNavBar(
    currentRoute: String?,
    onSelect: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                mainTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    if (tab.isPrimaryAction) {
                        // Fast-access highlighted Sell pill
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelect(tab.route) }
                                .testTag("nav_tab_${tab.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primaryContainer) else null
                            ) {
                                Box(
                                    modifier = Modifier.size(width = 50.dp, height = 34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tab.selectedIcon,
                                        contentDescription = tab.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val contentColor = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(tab.route) }
                                .testTag("nav_tab_${tab.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(
    navController: androidx.navigation.NavHostController,
    bundle: ShopBundle,
    viewModel: TuckshopViewModel,
    onNavigateTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                bundle = bundle,
                onSellClick = { onNavigateTab(Routes.SELL) },
                onDebtsClick = { onNavigateTab(Routes.DEBTS) },
                onStockClick = { onNavigateTab(Routes.STOCK) },
                onReportsClick = { navController.navigate(Routes.REPORTS) },
                onStockCountClick = { navController.navigate(Routes.STOCK_COUNT) },
                onExpensesClick = { navController.navigate(Routes.EXPENSES) },
                onCashClick = { navController.navigate(Routes.CASH) },
                onHistoryClick = { navController.navigate(Routes.HISTORY) }
            )
        }
        composable(Routes.SELL) {
            SellScreen(
                bundle = bundle,
                viewModel = viewModel,
                onOpenStockCount = { navController.navigate(Routes.STOCK_COUNT) },
                onOpenStock = { onNavigateTab(Routes.STOCK) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) }
            )
        }
        composable(Routes.STOCK_COUNT) {
            StockCountScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.DEBTS) {
            DebtsScreen(
                bundle = bundle,
                viewModel = viewModel,
                onOpenCustomer = { customerId ->
                    navController.navigate(Routes.customerLedger(customerId))
                }
            )
        }
        composable(
            route = Routes.CUSTOMER_LEDGER,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
        ) { entry ->
            val customerId = entry.arguments?.getString("customerId").orEmpty()
            CustomerLedgerScreen(
                customerId = customerId,
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.STOCK) {
            StockScreen(bundle = bundle, viewModel = viewModel)
        }
        composable(Routes.REPORTS) {
            ReportsScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.MORE) {
            MoreScreen(
                bundle = bundle,
                onNavigateReports = { navController.navigate(Routes.REPORTS) },
                onNavigateExpenses = { navController.navigate(Routes.EXPENSES) },
                onNavigateCustomers = { onNavigateTab(Routes.DEBTS) },
                onNavigateCash = { navController.navigate(Routes.CASH) },
                onNavigateHistory = { navController.navigate(Routes.HISTORY) },
                onNavigateStockCount = { navController.navigate(Routes.STOCK_COUNT) },
                onNavigateBackup = { navController.navigate(Routes.BACKUP) },
                onNavigateSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.EXPENSES) {
            ExpensesScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.CASH) {
            CashManagementScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.HISTORY) {
            TransactionHistoryScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.BACKUP) {
            BackupSyncScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                bundle = bundle,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
