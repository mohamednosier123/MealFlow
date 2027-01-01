package com.app.mealflow.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.app.mealflow.AppContainer
import com.app.mealflow.DeepLink
import com.app.mealflow.R
import com.app.mealflow.core.network.Session
import com.app.mealflow.feature.admin.AdminAllowanceScreen
import com.app.mealflow.feature.admin.AdminCatalogScreen
import com.app.mealflow.feature.admin.AdminCompanyScreen
import com.app.mealflow.feature.admin.AdminDepartmentsScreen
import com.app.mealflow.feature.admin.AdminEmployeeDetailScreen
import com.app.mealflow.feature.admin.AdminDepartmentDetailScreen
import com.app.mealflow.feature.admin.AdminEmployeesScreen
import com.app.mealflow.feature.admin.AdminHubScreen
import com.app.mealflow.feature.admin.AdminMenuScreen
import com.app.mealflow.feature.admin.AdminOrdersScreen
import com.app.mealflow.feature.admin.AdminInventoryScreen
import com.app.mealflow.feature.admin.AdminBuffetsScreen
import com.app.mealflow.feature.admin.AdminDeliveriesScreen
import com.app.mealflow.feature.admin.AdminPaymentsScreen
import com.app.mealflow.feature.admin.AdminVendorSettlementsScreen
import com.app.mealflow.feature.admin.AdminAuditScreen
import com.app.mealflow.feature.admin.AdminReportsScreen
import com.app.mealflow.feature.admin.TeamAutomationScreen
import com.app.mealflow.feature.delivery.DriverDeliveriesScreen
import com.app.mealflow.feature.assistant.AssistantScreen
import com.app.mealflow.feature.quick.QuickOrderScreen
import com.app.mealflow.feature.buffet.BuffetSessionsScreen
import com.app.mealflow.feature.buffet.BuffetSessionScreen
import com.app.mealflow.feature.auth.LoginScreen
import com.app.mealflow.feature.cart.CartScreen
import com.app.mealflow.feature.home.HomeScreen
import com.app.mealflow.feature.notifications.LocalAlerts
import com.app.mealflow.feature.notifications.NotificationsScreen
import com.app.mealflow.feature.orders.GroupChatScreen
import com.app.mealflow.feature.orders.GroupItemsScreen
import com.app.mealflow.feature.orders.GroupOrderScreen
import com.app.mealflow.feature.orders.OrderDetailScreen
import com.app.mealflow.feature.orders.OrdersScreen
import com.app.mealflow.feature.profile.ProfileScreen
import com.app.mealflow.feature.restaurants.MenuScreen
import com.app.mealflow.feature.restaurants.RestaurantsScreen
import com.app.mealflow.feature.wallet.WalletScreen

private sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val session: Session) : AuthState
}

/** Root of the app: loading, then sign-in or the main shell. Signing out anywhere returns here automatically. */
@Composable
fun AppRoot(container: AppContainer) {
    val auth by produceState<AuthState>(AuthState.Loading, container) {
        container.auth.session.collect { value = if (it == null) AuthState.SignedOut else AuthState.SignedIn(it) }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // One place owns the way out of a dead end: clearing the session puts the app back on the login screen, where the
    // server address can be changed. Every error view offers it through LocalSessionEscape.
    androidx.compose.runtime.CompositionLocalProvider(
        com.app.mealflow.core.ui.LocalSessionEscape provides {
            scope.launch { container.sessionStore.clear() }
        },
    ) {
        when (val a = auth) {
            AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            AuthState.SignedOut -> LoginScreen(container)
            is AuthState.SignedIn -> MainShell(container, a.session)
        }
    }
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

@Composable
private fun MainShell(container: AppContainer, session: Session) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()

    // The platform administrator has no employee profile, so only the pages that make sense for that account are offered.
    val tabs = buildList {
        if (session.isDriver) {
            add(Tab(Routes.DriverDeliveries, R.string.nav_deliveries, Icons.Default.LocalShipping))
        } else {
            add(Tab(Routes.Home, R.string.nav_home, Icons.Default.Home))
        }
        if (!session.isPlatformAdmin && !session.isDriver) {
            add(Tab(Routes.Restaurants, R.string.nav_restaurants, Icons.Default.Restaurant))
            add(Tab(Routes.Orders, R.string.nav_orders, Icons.Default.Receipt))
            add(Tab(Routes.Assistant, R.string.nav_assistant, Icons.Default.Mic))
            add(Tab(Routes.TeamAutomation, R.string.nav_team, Icons.Default.EventNote))
        }
        if (session.canManage && !session.isDriver) add(Tab(Routes.Admin, R.string.nav_admin, Icons.Default.AdminPanelSettings))
        add(Tab(Routes.Profile, R.string.nav_profile, Icons.Default.Person))
    }
    val showBar = backStack?.destination?.route in tabs.map { it.route }

    // Tell the backend this phone and its language so push messages arrive in that language (does nothing without Firebase).
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(session.token) { if (!session.isPlatformAdmin && !session.isDriver) container.push.register(context) }
    // The words the server uses for a refusal it learned after this build: fetched once per session, in the app's language.
    LaunchedEffect(session.token) { if (session.token.isNotBlank()) container.refreshRefusalCatalogue() }

    // A tapped notification (phone alert or the in-app list) opens the right screen.
    val link by container.deepLink.collectAsStateWithLifecycle()
    val answerFailed = stringResource(R.string.notif_action_failed)
    LaunchedEffect(link) {
        link?.let { l ->
            if (l.type == "CALL") {
                // the vendor answers an app call: join the call room the employee opened
                try {
                    val call = container.calls.answer(l.id)
                    call.roomUrl?.let { url -> context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, answerFailed, android.widget.Toast.LENGTH_LONG).show()
                }
            } else {
                nav.openTarget(l.type, l.id, session)
            }
        }
        if (link != null) container.deepLink.value = null
    }
    // New notifications also appear as phone alerts (with buttons) while the app is running.
    if (!session.isPlatformAdmin && !session.isDriver) LocalAlerts(container)

    Scaffold(
        bottomBar = {
            if (showBar) {
                androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBar(containerColor = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.padding(horizontal = 6.dp)) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = backStack?.destination?.hierarchy?.any { it.route == tab.route } == true,
                            onClick = { nav.goToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                // seven tabs have to share one bar: a hair smaller keeps every word whole
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp)) },
                            colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = if (session.isDriver) Routes.DriverDeliveries else Routes.Home, modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {   // the inner screens must not add the same system-bar space again
            composable(Routes.DriverDeliveries) { DriverDeliveriesScreen(container) }
            composable(Routes.Home) {
                HomeScreen(
                    container, session,
                    onOrderNow = { nav.goToTab(Routes.Restaurants) },
                    onOpenOrders = { nav.goToTab(Routes.Orders) },
                    onOpenWallet = { nav.navigate(Routes.Wallet) },
                    onOpenOrder = { nav.navigate(Routes.order(it)) },
                    onOpenNotifications = { nav.navigate(Routes.Notifications) },
                    onOpenOffice = { nav.navigate(Routes.OfficeHome) },
                    onOpenBuffets = { nav.navigate(Routes.Buffets) },
                    onOpenWork = { nav.goToTab(Routes.Admin) },
                    onOpenQuickOrder = { nav.navigate(Routes.QuickOrder) },
                )
            }
            composable(Routes.QuickOrder) { QuickOrderScreen(container, onBack = { nav.popBackStack() }, onOpenCart = { nav.navigate(Routes.Cart) }) }
            composable(Routes.Buffets) { BuffetSessionsScreen(container, onBack = { nav.popBackStack() }, onOpenSession = { nav.navigate(Routes.buffetSession(it)) }) }
            composable(Routes.BuffetSession, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) { entry ->
                BuffetSessionScreen(entry.arguments?.getString("sessionId").orEmpty(), container, onBack = { nav.popBackStack() }, onBooked = { nav.popBackStack() })
            }
            composable(Routes.MyGifts) {
                com.app.mealflow.feature.gifts.MyGiftsScreen(container, onBack = { nav.popBackStack() })
            }
            composable(Routes.Gifts) {
                com.app.mealflow.feature.gifts.GiftsScreen(
                    container, session,
                    onBack = { nav.popBackStack() },
                    onNew = { nav.navigate(Routes.GiftNew) },
                    onHandouts = { nav.navigate(Routes.giftHandouts(it)) },
                )
            }
            composable(Routes.GiftNew) {
                com.app.mealflow.feature.gifts.GiftNewScreen(container, onBack = { nav.popBackStack() }, onCreated = { nav.popBackStack() })
            }
            composable(Routes.GiftHandouts, arguments = listOf(navArgument("campaignId") { type = NavType.StringType })) { entry ->
                com.app.mealflow.feature.gifts.GiftHandoutsScreen(container, entry.arguments?.getString("campaignId") ?: "", onBack = { nav.popBackStack() })
            }
            composable(Routes.OfficeHome) { com.app.mealflow.feature.office.OfficeHomeScreen(container, session, onNavigate = { nav.navigate(it) }, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeCatalog) { com.app.mealflow.feature.office.OfficeCatalogScreen(container, onBack = { nav.popBackStack() }, onCart = { nav.navigate(Routes.OfficeCheckout) }) }
            composable(Routes.OfficeCheckout) {
                com.app.mealflow.feature.office.OfficeCheckoutScreen(container, onBack = { nav.popBackStack() }, onPlaced = { id -> nav.navigate(Routes.officeOrder(id)) { popUpTo(Routes.OfficeHome) } })
            }
            composable(Routes.OfficeOrders) { com.app.mealflow.feature.office.OfficeOrdersScreen(container, onBack = { nav.popBackStack() }, onOpenOrder = { nav.navigate(Routes.officeOrder(it)) }, onOpenRequest = { nav.navigate(Routes.officeRequest(it)) }, session = session) }
            composable(Routes.OfficeOrder, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                com.app.mealflow.feature.office.OfficeOrderDetailScreen(container, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.OfficeRequestNew) {
                com.app.mealflow.feature.office.OfficeRequestNewScreen(container, onBack = { nav.popBackStack() }, onCreated = { id -> nav.navigate(Routes.officeRequest(id)) { popUpTo(Routes.OfficeHome) } })
            }
            composable(Routes.OfficeRequest, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                com.app.mealflow.feature.office.OfficeRequestDetailScreen(container, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.OfficeAccount) { com.app.mealflow.feature.office.OfficeAccountScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeCredit) { com.app.mealflow.feature.office.OfficeCreditScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeProvider) { com.app.mealflow.feature.office.OfficeProviderScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeAdmin) { com.app.mealflow.feature.office.OfficeAdminScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeReport) { com.app.mealflow.feature.office.OfficeReportScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeAccounts) { com.app.mealflow.feature.office.OfficeAccountsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeSubscriptions) { com.app.mealflow.feature.office.OfficeSubscriptionsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeSubscriptionDeliveries) { com.app.mealflow.feature.office.OfficeSubscriptionDeliveriesScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.Maintenance) { com.app.mealflow.feature.maintenance.MaintenanceScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.OfficeImport) { com.app.mealflow.feature.office.OfficeImportScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.Restaurants) {
                RestaurantsScreen(container, onOpenVendor = { nav.navigate(Routes.menu(it)) }, onOpenCart = { nav.navigate(Routes.Cart) })
            }
            composable(Routes.Menu, arguments = listOf(navArgument("vendorId") { type = NavType.StringType })) {
                MenuScreen(it.arguments?.getString("vendorId").orEmpty(), container, onBack = { nav.popBackStack() }, onOpenCart = { nav.navigate(Routes.Cart) },
                    onOpenGroup = { id -> nav.navigate(Routes.group(id)) })
            }
            composable(Routes.Cart) {
                CartScreen(
                    container, onBack = { nav.popBackStack() }, onBrowse = { nav.goToTab(Routes.Restaurants) },
                    onPlaced = { id -> nav.navigate(Routes.order(id)) { popUpTo(Routes.Cart) { inclusive = true } } },
                )
            }
            composable(Routes.Orders) {
                OrdersScreen(container, onOpenOrder = { nav.navigate(Routes.order(it)) }, onOpenGroup = { nav.navigate(Routes.group(it)) },
                    onBrowse = { nav.goToTab(Routes.Restaurants) })
            }
            composable(Routes.Group, arguments = listOf(navArgument("groupId") { type = NavType.StringType })) {
                val id = it.arguments?.getString("groupId").orEmpty()
                GroupOrderScreen(id, container, onBack = { nav.popBackStack() }, onAddItems = { nav.navigate(Routes.groupItems(id)) },
                    onOpenChat = { nav.navigate(Routes.groupChat(id)) })
            }
            composable(Routes.GroupItems, arguments = listOf(navArgument("groupId") { type = NavType.StringType })) {
                GroupItemsScreen(it.arguments?.getString("groupId").orEmpty(), container, onBack = { nav.popBackStack() })
            }
            composable(Routes.Order, arguments = listOf(navArgument("orderId") { type = NavType.StringType })) {
                OrderDetailScreen(it.arguments?.getString("orderId").orEmpty(), container, onBack = { nav.popBackStack() },
                    onOpenGroup = { id -> nav.navigate(Routes.group(id)) })
            }
            composable(Routes.Wallet) { WalletScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.Assistant) { AssistantScreen(container, onOpenOrder = { nav.navigate(Routes.order(it)) }) }
            composable(Routes.Notifications) {
                NotificationsScreen(container, onBack = { nav.popBackStack() }, onOpenTarget = { type, id ->
                    if (type == "CALL" && id != null) container.deepLink.value = DeepLink("CALL", id) else nav.openTarget(type, id, session)
                })
            }
            composable(Routes.GroupChat, arguments = listOf(navArgument("groupId") { type = NavType.StringType })) {
                GroupChatScreen(it.arguments?.getString("groupId").orEmpty(), container, onBack = { nav.popBackStack() })
            }
            composable(Routes.Profile) { ProfileScreen(container, session) }

            composable(Routes.Admin) { AdminHubScreen(session, onNavigate = { nav.navigate(it) }) }
            composable(Routes.AdminEmployees) { AdminEmployeesScreen(container, onBack = { nav.popBackStack() }, onOpenEmployee = { nav.navigate(Routes.adminEmployee(it)) }) }
            composable(Routes.AdminDepartments) { AdminDepartmentsScreen(container, onBack = { nav.popBackStack() }, onOpenDepartment = { nav.navigate(Routes.adminDepartment(it)) }) }
            composable(Routes.AdminAllowance) { AdminAllowanceScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminBuffetSession, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) { entry ->
                com.app.mealflow.feature.admin.AdminBuffetSessionScreen(container, entry.arguments?.getString("sessionId").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.AdminEmployeeDetail, arguments = listOf(navArgument("employeeId") { type = NavType.StringType })) { entry ->
                AdminEmployeeDetailScreen(container, entry.arguments?.getString("employeeId").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.AdminDepartmentDetail, arguments = listOf(navArgument("departmentId") { type = NavType.StringType })) { entry ->
                AdminDepartmentDetailScreen(
                    container, entry.arguments?.getString("departmentId").orEmpty(),
                    onBack = { nav.popBackStack() }, onOpenEmployee = { nav.navigate(Routes.adminEmployee(it)) },
                )
            }
            composable(Routes.AdminCatalog) {
                AdminCatalogScreen(container, onBack = { nav.popBackStack() }, onOpenVendor = { nav.navigate(Routes.adminMenu(it)) })
            }
            composable(Routes.AdminMenu, arguments = listOf(navArgument("vendorId") { type = NavType.StringType })) {
                AdminMenuScreen(it.arguments?.getString("vendorId").orEmpty(), container, onBack = { nav.popBackStack() })
            }
            composable(Routes.AdminOrders) { AdminOrdersScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminInventory) { AdminInventoryScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.Catering) { com.app.mealflow.feature.catering.CateringEventsScreen(container, onBack = { nav.popBackStack() }, onOpenEvent = { nav.navigate(Routes.cateringEvent(it)) }) }
            composable(Routes.CateringEvent) { entry ->
                com.app.mealflow.feature.catering.CateringEventScreen(entry.arguments?.getString("eventId").orEmpty(), container, onBack = { nav.popBackStack() })
            }
            composable(Routes.AdminBuffets) { AdminBuffetsScreen(container, onBack = { nav.popBackStack() }, onOpenSession = { nav.navigate(Routes.adminBuffetSession(it)) }) }
            composable(Routes.AdminDeliveries) { AdminDeliveriesScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminVendorSettlements) { AdminVendorSettlementsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminPayments) { AdminPaymentsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminAudit) { AdminAuditScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminReports) { AdminReportsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AdminUnifiedReports) { com.app.mealflow.feature.admin.UnifiedReportsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.TeamAutomation) { TeamAutomationScreen(container, onBack = { nav.popBackStack() }, session = session) }
            composable(Routes.AdminCompany) { AdminCompanyScreen(container, onBack = { nav.popBackStack() }) }
        }
    }
}

private fun NavHostController.goToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Opens the screen a notification is about. Types match what the backend sends in targetType. */
private fun NavHostController.openTarget(type: String?, id: String?, session: Session) {
    if (id.isNullOrBlank() && type != "VENDOR_ORDERS" && type != "VENDOR_ORDER" && type != "VENDOR_GROUP") return
    when (type) {
        "GROUP_ORDER" -> navigate(Routes.group(id.orEmpty()))
        "GROUP_CHAT" -> navigate(Routes.groupChat(id.orEmpty()))
        "ORDER" -> navigate(Routes.order(id.orEmpty()))
        // A buffet reminder or a vendor's "the buffet is open" message lands on the buffet itself.
        "BUFFET" -> navigate(Routes.Buffets)
        "BUFFET_SESSION" -> navigate(Routes.buffetSession(id.orEmpty()))
        "VENDOR_ORDERS", "VENDOR_ORDER", "VENDOR_GROUP" -> if (session.isStaff) navigate(Routes.AdminOrders)
    }
}
