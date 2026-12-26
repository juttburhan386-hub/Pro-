package com.example.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.Sale
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.theme.CobaltDark
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.ShopManagerTheme
import com.example.util.ImageUtils
import com.example.viewmodel.ShopData
import com.example.viewmodel.ShopViewModel
import com.example.viewmodel.UiEvent
import kotlinx.coroutines.launch

enum class ShopDestination(
    val route: String,
    val title: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", "Home", Icons.Rounded.Dashboard),
    PRODUCTS("products", "Products", "Products", Icons.Rounded.Inventory2),
    INVENTORY("inventory", "Inventory", "Inventory", Icons.Rounded.Inventory),
    SALES("sales", "Sales & POS", "Sales", Icons.Rounded.PointOfSale),
    EXPENSES("expenses", "Expenses", "Expenses", Icons.Rounded.MoneyOff),
    CUSTOMERS("customers", "Customers", "Customers", Icons.Rounded.Groups),
    SUPPLIERS("suppliers", "Suppliers", "Suppliers", Icons.Rounded.LocalShipping),
    PAYMENTS("payments", "Payments & Debt", "Payments", Icons.Rounded.AccountBalanceWallet),
    REPORTS("reports", "Reports & P&L", "Reports", Icons.Rounded.Assessment),
    SEARCH("search", "Global Search", "Search", Icons.Rounded.Search),
    SETTINGS("settings", "Settings", "Settings", Icons.Rounded.Settings),
    MORE("more", "More Tools", "More", Icons.Rounded.MoreHoriz)
}

private const val ROUTE_INVOICE_DETAIL = "invoice/{saleId}"

@Composable
fun ShopApp(
    viewModel: ShopViewModel,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    var lastErrorStatus by remember { mutableStateOf(false) }

    val darkTheme = when (val state = uiState) {
        is UiState.Success -> state.data.settings.darkMode
        else -> false
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    lastErrorStatus = event.isError
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.OpenInvoice -> {
                    navController.navigate("invoice/${event.saleId}") {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    ShopManagerTheme(darkTheme = darkTheme) {
        when (val state = uiState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            "Loading your shop workspace...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.Storefront,
                            title = "Unable to Sync Shop Data",
                            subtitle = state.message
                        )
                        Button(onClick = onSignOut) {
                            Text("Sign Out & Retry")
                        }
                    }
                }
            }
            is UiState.Success -> {
                ShopWorkspaceShell(
                    data = state.data,
                    isBusy = isBusy,
                    viewModel = viewModel,
                    navController = navController,
                    snackbarHostState = snackbarHostState,
                    isErrorSnackbar = lastErrorStatus,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopWorkspaceShell(
    data: ShopData,
    isBusy: Boolean,
    viewModel: ShopViewModel,
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
    isErrorSnackbar: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ShopDestination.DASHBOARD.route
    val isInvoiceDetail = currentRoute == ROUTE_INVOICE_DETAIL
    val currentDestination = ShopDestination.entries.firstOrNull { it.route == currentRoute }
        ?: ShopDestination.DASHBOARD

    var salesInitialTab by remember { mutableIntStateOf(0) }
    var saleToPay by remember { mutableStateOf<Sale?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTopLevel(destination: ShopDestination) {
        if (destination == ShopDestination.SALES) {
            salesInitialTab = 0
        }
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openInvoice(saleId: String) {
        navController.navigate("invoice/$saleId") {
            launchSingleTop = true
        }
    }

    val drawerItems = listOf(
        ShopDestination.DASHBOARD,
        ShopDestination.PRODUCTS,
        ShopDestination.INVENTORY,
        ShopDestination.SALES,
        ShopDestination.EXPENSES,
        ShopDestination.CUSTOMERS,
        ShopDestination.SUPPLIERS,
        ShopDestination.PAYMENTS,
        ShopDestination.REPORTS,
        ShopDestination.SEARCH,
        ShopDestination.SETTINGS
    )

    val bottomItems = listOf(
        ShopDestination.DASHBOARD,
        ShopDestination.PRODUCTS,
        ShopDestination.SALES,
        ShopDestination.REPORTS,
        ShopDestination.MORE
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val isMedium = maxWidth in 600.dp..839.dp

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { snackbarData ->
                        Snackbar(
                            snackbarData = snackbarData,
                            containerColor = if (isErrorSnackbar) {
                                MaterialTheme.colorScheme.error
                            } else {
                                DeepNavy
                            },
                            contentColor = Color.White,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                topBar = {
                    if (!isInvoiceDetail) {
                        val isDash = currentDestination == ShopDestination.DASHBOARD
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = if (isDash) DeepNavy else MaterialTheme.colorScheme.surface,
                                titleContentColor = if (isDash) Color.White else MaterialTheme.colorScheme.onSurface,
                                navigationIconContentColor = if (isDash) Color.White else MaterialTheme.colorScheme.onSurface,
                                actionIconContentColor = if (isDash) Color.White else MaterialTheme.colorScheme.onSurface
                            ),
                            navigationIcon = {
                                if (!isExpanded) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_sidebar_button")
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open Sidebar Menu")
                                    }
                                }
                            },
                            title = {
                                Text(
                                    text = if (isDash) data.settings.shopName else currentDestination.title,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            actions = {
                                if (currentDestination != ShopDestination.SEARCH) {
                                    IconButton(
                                        onClick = { navigateTopLevel(ShopDestination.SEARCH) },
                                        modifier = Modifier.testTag("topbar_search_button")
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                                    }
                                }
                                if (currentDestination != ShopDestination.SETTINGS) {
                                    IconButton(
                                        onClick = { navigateTopLevel(ShopDestination.SETTINGS) },
                                        modifier = Modifier.testTag("topbar_settings_button")
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                                    }
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && !isMedium && !isInvoiceDetail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 6.dp
                        ) {
                            bottomItems.forEach { dest ->
                                val selected = currentDestination == dest ||
                                    (dest == ShopDestination.MORE && currentDestination in listOf(
                                        ShopDestination.INVENTORY,
                                        ShopDestination.EXPENSES,
                                        ShopDestination.CUSTOMERS,
                                        ShopDestination.SUPPLIERS,
                                        ShopDestination.PAYMENTS,
                                        ShopDestination.SEARCH,
                                        ShopDestination.SETTINGS
                                    ))
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest) },
                                    icon = {
                                        if (dest == ShopDestination.MORE && data.metrics.lowStockCount > 0) {
                                            BadgedBox(badge = { Badge { Text("${data.metrics.lowStockCount}") } }) {
                                                Icon(dest.icon, contentDescription = dest.shortLabel)
                                            }
                                        } else {
                                            Icon(dest.icon, contentDescription = dest.shortLabel)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = dest.shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isMedium && !isInvoiceDetail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            bottomItems.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest) },
                                    icon = { Icon(dest.icon, contentDescription = dest.shortLabel) },
                                    label = { Text(dest.shortLabel, maxLines = 1) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ShopDestination.DASHBOARD.route,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        composable(ShopDestination.DASHBOARD.route) {
                            DashboardScreen(
                                data = data,
                                userDisplayName = userDisplayName,
                                onNewSale = {
                                    salesInitialTab = 0
                                    navigateTopLevel(ShopDestination.SALES)
                                },
                                onOpenProducts = { navigateTopLevel(ShopDestination.PRODUCTS) },
                                onOpenInventory = { navigateTopLevel(ShopDestination.INVENTORY) },
                                onOpenExpenses = { navigateTopLevel(ShopDestination.EXPENSES) },
                                onOpenCustomers = { navigateTopLevel(ShopDestination.CUSTOMERS) },
                                onOpenPayments = { navigateTopLevel(ShopDestination.PAYMENTS) },
                                onOpenReports = { navigateTopLevel(ShopDestination.REPORTS) },
                                onOpenSearch = { navigateTopLevel(ShopDestination.SEARCH) },
                                onOpenInvoice = ::openInvoice
                            )
                        }

                        composable(ShopDestination.PRODUCTS.route) {
                            ProductsScreen(
                                data = data,
                                isBusy = isBusy,
                                onSaveProduct = { prod, onSaved ->
                                    viewModel.saveProduct(prod, onSaved)
                                },
                                onDeleteProduct = { id ->
                                    viewModel.deleteProduct(id)
                                }
                            )
                        }

                        composable(ShopDestination.INVENTORY.route) {
                            InventoryScreen(
                                data = data,
                                isBusy = isBusy,
                                onAdjustStock = { productId, type, qty, reason, cost, onDone ->
                                    viewModel.adjustStock(productId, type, qty, reason, cost, onDone)
                                }
                            )
                        }

                        composable(ShopDestination.SALES.route) {
                            SalesScreen(
                                data = data,
                                isBusy = isBusy,
                                initialTab = salesInitialTab,
                                onCreateSale = { customer, newCustomer, cart, discount, applyTax, taxRate, paid, method, paymentType, notes, clientSaleId, onSuccess ->
                                    viewModel.createSale(
                                        customer = customer,
                                        newCustomer = newCustomer,
                                        cartLines = cart,
                                        discount = discount,
                                        applyTax = applyTax,
                                        taxRatePercent = taxRate,
                                        paidAmount = paid,
                                        paymentMethod = method,
                                        paymentType = paymentType,
                                        notes = notes,
                                        clientSaleId = clientSaleId,
                                        onSuccess = onSuccess
                                    )
                                },
                                onUpdateSale = { original, lines, discount, paid, method, notes, onDone ->
                                    viewModel.updateSale(
                                        originalSale = original,
                                        updatedLines = lines,
                                        discount = discount,
                                        paidAmount = paid,
                                        paymentMethod = method,
                                        notes = notes,
                                        onDone = onDone
                                    )
                                },
                                onDeleteSale = { sale ->
                                    viewModel.deleteSale(sale)
                                },
                                onRecordCustomerPayment = { cust, sale, amt, method, notes, onDone ->
                                    viewModel.recordCustomerPayment(cust, sale, amt, method, notes, onDone)
                                },
                                onOpenInvoice = ::openInvoice
                            )
                        }

                        composable(ShopDestination.EXPENSES.route) {
                            ExpensesScreen(
                                data = data,
                                isBusy = isBusy,
                                onSaveExpense = { expense, onDone ->
                                    viewModel.saveExpense(expense, onDone)
                                },
                                onDeleteExpense = { id ->
                                    viewModel.deleteExpense(id)
                                }
                            )
                        }

                        composable(ShopDestination.CUSTOMERS.route) {
                            CustomersScreen(
                                data = data,
                                isBusy = isBusy,
                                onSaveCustomer = { cust, onDone ->
                                    viewModel.saveCustomer(cust, onDone)
                                },
                                onDeleteCustomer = { id ->
                                    viewModel.deleteCustomer(id)
                                },
                                onRecordPayment = { cust, sale, amt, method, notes, onDone ->
                                    viewModel.recordCustomerPayment(cust, sale, amt, method, notes, onDone)
                                },
                                onOpenInvoice = ::openInvoice
                            )
                        }

                        composable(ShopDestination.SUPPLIERS.route) {
                            SuppliersScreen(
                                data = data,
                                isBusy = isBusy,
                                onSaveSupplier = { sup, onDone ->
                                    viewModel.saveSupplier(sup, onDone)
                                },
                                onDeleteSupplier = { id ->
                                    viewModel.deleteSupplier(id)
                                },
                                onCreatePurchase = { sup, lines, paid, method, notes, onDone ->
                                    viewModel.createSupplierPurchase(sup, lines, paid, method, notes, onDone)
                                },
                                onRecordSupplierPayment = { sup, purchase, amt, method, notes, onDone ->
                                    viewModel.recordSupplierPayment(sup, purchase, amt, method, notes, onDone)
                                }
                            )
                        }

                        composable(ShopDestination.PAYMENTS.route) {
                            PaymentsScreen(
                                data = data,
                                isBusy = isBusy,
                                initialSaleToPay = saleToPay,
                                onClearInitialSale = { saleToPay = null },
                                onRecordCustomerPayment = { cust, sale, amt, method, notes, onDone ->
                                    viewModel.recordCustomerPayment(cust, sale, amt, method, notes, onDone)
                                },
                                onRecordSupplierPayment = { sup, purchase, amt, method, notes, onDone ->
                                    viewModel.recordSupplierPayment(sup, purchase, amt, method, notes, onDone)
                                }
                            )
                        }

                        composable(ShopDestination.REPORTS.route) {
                            ReportsScreen(
                                data = data,
                                onNotify = { msg, err -> viewModel.emitMessage(msg, err) }
                            )
                        }

                        composable(ShopDestination.SEARCH.route) {
                            GlobalSearchScreen(
                                data = data,
                                onBack = { navController.popBackStack() },
                                onOpenInvoice = ::openInvoice,
                                onNavigateProducts = { navigateTopLevel(ShopDestination.PRODUCTS) },
                                onNavigateCustomers = { navigateTopLevel(ShopDestination.CUSTOMERS) },
                                onNavigateSuppliers = { navigateTopLevel(ShopDestination.SUPPLIERS) },
                                onNavigateExpenses = { navigateTopLevel(ShopDestination.EXPENSES) }
                            )
                        }

                        composable(ShopDestination.SETTINGS.route) {
                            SettingsScreen(
                                data = data,
                                userEmail = userEmail,
                                userName = userDisplayName,
                                isBusy = isBusy,
                                onSaveSettings = { updated, silent ->
                                    viewModel.saveSettings(updated, silent)
                                },
                                onBuildBackupJson = { viewModel.buildBackupJson(data) },
                                onRestoreBackupJson = { json -> viewModel.restoreFromBackupJson(json) },
                                onNotify = { msg, err -> viewModel.emitMessage(msg, err) },
                                onSignOut = onSignOut
                            )
                        }

                        composable(ShopDestination.MORE.route) {
                            MoreScreen(
                                data = data,
                                onOpenInventory = { navigateTopLevel(ShopDestination.INVENTORY) },
                                onOpenExpenses = { navigateTopLevel(ShopDestination.EXPENSES) },
                                onOpenCustomers = { navigateTopLevel(ShopDestination.CUSTOMERS) },
                                onOpenSuppliers = { navigateTopLevel(ShopDestination.SUPPLIERS) },
                                onOpenPayments = { navigateTopLevel(ShopDestination.PAYMENTS) },
                                onOpenSearch = { navigateTopLevel(ShopDestination.SEARCH) },
                                onOpenSettings = { navigateTopLevel(ShopDestination.SETTINGS) },
                                onSignOut = onSignOut
                            )
                        }

                        composable(
                            route = ROUTE_INVOICE_DETAIL,
                            arguments = listOf(navArgument("saleId") { type = NavType.StringType })
                        ) { entry ->
                            val saleId = entry.arguments?.getString("saleId") ?: ""
                            val sale = data.sales.firstOrNull { it.id == saleId }
                            if (sale != null) {
                                val linkedCustomer = data.customers.firstOrNull { it.id == sale.customerId }
                                InvoiceDetailScreen(
                                    sale = sale,
                                    customer = linkedCustomer,
                                    payments = data.payments,
                                    settings = data.settings,
                                    isBusy = isBusy,
                                    onBack = { navController.popBackStack() },
                                    onRecordPayment = { target ->
                                        saleToPay = target
                                        navigateTopLevel(ShopDestination.PAYMENTS)
                                    },
                                    onSubmitPayment = { cust, targetSale, amt, method, notes, onDone ->
                                        viewModel.recordCustomerPayment(cust, targetSale, amt, method, notes, onDone)
                                    },
                                    onNotify = { msg, err -> viewModel.emitMessage(msg, err) }
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateView(
                                        icon = Icons.Rounded.Storefront,
                                        title = "Invoice Not Found",
                                        subtitle = "This invoice may have been deleted.",
                                        actionLabel = "Go Back",
                                        onAction = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(272.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        SidebarDrawerContent(
                            data = data,
                            userName = userDisplayName,
                            currentDestination = currentDestination,
                            items = drawerItems,
                            onSelect = { navigateTopLevel(it) },
                            onSignOut = onSignOut
                        )
                    }
                },
                content = mainScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !isInvoiceDetail,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(288.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        SidebarDrawerContent(
                            data = data,
                            userName = userDisplayName,
                            currentDestination = currentDestination,
                            items = drawerItems,
                            onSelect = { dest ->
                                scope.launch { drawerState.close() }
                                navigateTopLevel(dest)
                            },
                            onSignOut = {
                                scope.launch { drawerState.close() }
                                onSignOut()
                            }
                        )
                    }
                },
                content = mainScaffold
            )
        }
    }
}

@Composable
private fun SidebarDrawerContent(
    data: ShopData,
    userName: String?,
    currentDestination: ShopDestination,
    items: List<ShopDestination>,
    onSelect: (ShopDestination) -> Unit,
    onSignOut: () -> Unit
) {
    val logoBitmap = remember(data.settings.shopLogoBase64) {
        ImageUtils.decodeBase64ToImageBitmap(data.settings.shopLogoBase64)
    }
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(DeepNavy, CobaltDark, RoyalBlue)))
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (logoBitmap != null) {
                        Image(
                            bitmap = logoBitmap,
                            contentDescription = "Shop Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Color.White)
                        }
                    }
                }
                Column {
                    Text(
                        text = data.settings.shopName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = userName?.takeIf { it.isNotBlank() } ?: "Shop Owner",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        items.forEach { dest ->
            val selected = currentDestination == dest
            NavigationDrawerItem(
                selected = selected,
                onClick = { onSelect(dest) },
                icon = { Icon(dest.icon, contentDescription = null) },
                label = { Text(dest.title, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                badge = if (dest == ShopDestination.INVENTORY && data.metrics.lowStockCount > 0) {
                    { Text("${data.metrics.lowStockCount} low", color = MaterialTheme.colorScheme.error) }
                } else null,
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .testTag("drawer_item_${dest.route}")
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

        NavigationDrawerItem(
            selected = false,
            onClick = onSignOut,
            icon = {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            label = {
                Text(
                    "Sign Out",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            },
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 24.dp)
                .testTag("drawer_sign_out")
        )
    }
}
