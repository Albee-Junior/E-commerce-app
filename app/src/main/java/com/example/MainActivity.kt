package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.remote.FirestoreSecurityRepository
import com.example.security.GoogleAuthManager
import com.example.ui.VerveViewModel
import com.example.ui.navigation.VerveRoutes
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.EmailInboxScreen
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalPolicyScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MerchantDashboardScreen
import com.example.ui.screens.OrderTrackingScreen
import com.example.ui.screens.OtpVerificationScreen
import com.example.ui.screens.PasswordResetScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VerveTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: VerveViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            VerveTheme(themeMode = settings.themeMode) {
                VerveAppShell(viewModel = viewModel)
            }
        }
    }
}

private data class TopTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun VerveAppShell(viewModel: VerveViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val context = LocalContext.current
    var firebaseUser by remember {
        mutableStateOf<FirebaseUser?>(runCatching { Firebase.auth.currentUser }.getOrNull())
    }
    DisposableEffect(Unit) {
        val firebaseAuth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { auth -> firebaseUser = auth.currentUser }
        firebaseAuth?.addAuthStateListener(listener)
        onDispose { firebaseAuth?.removeAuthStateListener(listener) }
    }
    LaunchedEffect(Unit) {
        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
        if (cm != null && runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            GoogleAuthManager.attemptAutoSignIn(
                context = context,
                credentialManager = cm,
                scope = this,
                onAuthenticated = { /* Ready for Firebase-authenticated sync */ },
                onUnauthenticated = { }
            )
        }
    }
    if (firebaseUser != null) {
        val uid = firebaseUser!!.uid
        key(uid) {
            val fsRepo = remember(uid) { runCatching { FirestoreSecurityRepository(context) }.getOrNull() }
            LaunchedEffect(uid) {
                fsRepo?.observeEmailOutbox(uid)?.collect {}
            }
        }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val userEmails by viewModel.userEmails.collectAsStateWithLifecycle()
    val userSecurityEvents by viewModel.userSecurityEvents.collectAsStateWithLifecycle()
    val allSecurityEvents by viewModel.allSecurityEvents.collectAsStateWithLifecycle()
    val currentTenant by viewModel.currentTenant.collectAsStateWithLifecycle()
    val tenantProducts by viewModel.tenantProducts.collectAsStateWithLifecycle()
    val tenantOrders by viewModel.tenantOrders.collectAsStateWithLifecycle()
    val allTenants by viewModel.allTenants.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()
    val recentlyViewedProducts by viewModel.recentlyViewedProducts.collectAsStateWithLifecycle()
    val cartLines by viewModel.cartLines.collectAsStateWithLifecycle()
    val cartCount by viewModel.cartCount.collectAsStateWithLifecycle()
    val wishlistIds by viewModel.wishlistIds.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val socketState by viewModel.socketState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedTenantFilter by viewModel.selectedTenantFilter.collectAsStateWithLifecycle()
    val selectedPriceRange by viewModel.selectedPriceRange.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val promoCode by viewModel.appliedPromoCode.collectAsStateWithLifecycle()
    val promoDiscountRate by viewModel.promoDiscountRate.collectAsStateWithLifecycle()
    val pendingLegalConsent by viewModel.pendingLegalConsent.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val resetEmail by viewModel.resetEmail.collectAsStateWithLifecycle()
    val resetDemoOtp by viewModel.resetDemoOtp.collectAsStateWithLifecycle()
    val pendingOtpEmail by viewModel.pendingOtpEmail.collectAsStateWithLifecycle()
    val pendingOtpDemoCode by viewModel.pendingOtpDemoCode.collectAsStateWithLifecycle()
    val pendingOtpReason by viewModel.pendingOtpReason.collectAsStateWithLifecycle()

    val isDarkTheme = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val topTabs = listOf(
        TopTabItem(VerveRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
        TopTabItem(VerveRoutes.CATEGORIES, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
        TopTabItem(VerveRoutes.CART, "Bag", Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag),
        TopTabItem("order_tracking", "Orders", Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping),
        TopTabItem(VerveRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
    )

    val navigateToTopTab: (String) -> Unit = { tabRoute ->
        val target = if (tabRoute == "order_tracking") VerveRoutes.orderTracking() else tabRoute
        navController.navigate(target) {
            popUpTo(VerveRoutes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    val showChrome = currentRoute in setOf(
        VerveRoutes.HOME,
        VerveRoutes.CATEGORIES,
        VerveRoutes.CART,
        VerveRoutes.ORDER_TRACKING,
        VerveRoutes.PROFILE
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showChrome) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topTabs.forEach { tab ->
                        val selected = isTabSelected(currentRoute, tab.route)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTopTab(tab.route) },
                            icon = {
                                TabIconWithBadge(
                                    tab = tab,
                                    selected = selected,
                                    cartCount = cartCount
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail && showChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            topTabs.forEach { tab ->
                                val selected = isTabSelected(currentRoute, tab.route)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTopTab(tab.route) },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            cartCount = cartCount
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.label.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = VerveRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(VerveRoutes.HOME) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            HomeScreen(
                                user = user,
                                products = products,
                                recommendations = recommendations,
                                recentlyViewed = recentlyViewedProducts,
                                activeOrder = orders.firstOrNull { it.status != "DELIVERED" } ?: orders.firstOrNull(),
                                wishlistIds = wishlistIds,
                                currencyCode = settings.currencyCode,
                                isDarkTheme = isDarkTheme,
                                onToggleTheme = { viewModel.toggleDarkLightMode(isDarkTheme) },
                                onOpenWishlist = { navController.navigate(VerveRoutes.WISHLIST) },
                                onSearchClick = { navigateToTopTab(VerveRoutes.CATEGORIES) },
                                onCategoryClick = { cat ->
                                    viewModel.setCategory(cat)
                                    navigateToTopTab(VerveRoutes.CATEGORIES)
                                },
                                onProductClick = { id -> navController.navigate(VerveRoutes.productDetail(id)) },
                                onToggleWishlist = { viewModel.toggleWishlist(it) },
                                onQuickAdd = { prod ->
                                    val c = prod.colorsCsv.split(",").firstOrNull()?.trim() ?: "Default"
                                    val s = prod.sizesCsv.split(",").firstOrNull()?.trim() ?: "One Size"
                                    viewModel.addToCart(prod, c, s, 1)
                                },
                                onTrackOrderClick = { orderNum ->
                                    navController.navigate(VerveRoutes.orderTracking(orderNum))
                                },
                                onSettingsClick = { navController.navigate(VerveRoutes.SETTINGS) },
                                modifier = Modifier.widthIn(max = 840.dp)
                            )
                        }
                    }

                    composable(VerveRoutes.CATEGORIES) {
                        CategoriesScreen(
                            products = products,
                            tenants = allTenants,
                            selectedCategory = selectedCategory,
                            selectedTenantId = selectedTenantFilter,
                            selectedPriceRange = selectedPriceRange,
                            searchQuery = searchQuery,
                            sortOption = sortOption,
                            wishlistIds = wishlistIds,
                            currencyCode = settings.currencyCode,
                            onCategorySelected = viewModel::setCategory,
                            onTenantSelected = viewModel::setTenantFilter,
                            onPriceRangeSelected = viewModel::setPriceRange,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onSortChange = viewModel::setSortOption,
                            onProductClick = { id -> navController.navigate(VerveRoutes.productDetail(id)) },
                            onToggleWishlist = { viewModel.toggleWishlist(it) },
                            onQuickAdd = { prod ->
                                val c = prod.colorsCsv.split(",").firstOrNull()?.trim() ?: "Default"
                                val s = prod.sizesCsv.split(",").firstOrNull()?.trim() ?: "One Size"
                                viewModel.addToCart(prod, c, s, 1)
                            }
                        )
                    }

                    composable(
                        route = VerveRoutes.PRODUCT_DETAIL,
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { backStack ->
                        val productId = backStack.arguments?.getString("productId") ?: ""
                        val product by viewModel.observeProduct(productId).collectAsStateWithLifecycle(initialValue = null)
                        val reviews by viewModel.observeReviews(productId).collectAsStateWithLifecycle(initialValue = emptyList())
                        ProductDetailScreen(
                            product = product,
                            reviews = reviews,
                            relatedRecommendations = recommendations,
                            isWishlisted = productId in wishlistIds,
                            wishlistIds = wishlistIds,
                            currencyCode = settings.currencyCode,
                            onBack = { navController.popBackStack() },
                            onLoggedView = viewModel::logProductView,
                            onToggleWishlist = viewModel::toggleWishlist,
                            onSubmitReview = viewModel::submitReview,
                            onAddToCart = { prod, color, size, qty ->
                                viewModel.addToCart(prod, color, size, qty)
                            },
                            onBuyNow = { prod, color, size, qty ->
                                viewModel.addToCart(prod, color, size, qty)
                                navController.navigate(VerveRoutes.CHECKOUT)
                            },
                            onProductClick = { id -> navController.navigate(VerveRoutes.productDetail(id)) }
                        )
                    }

                    composable(VerveRoutes.CART) {
                        CartScreen(
                            cartLines = cartLines,
                            recommendations = recommendations,
                            appliedPromoCode = promoCode,
                            promoDiscountRate = promoDiscountRate,
                            loyaltyPoints = user?.loyaltyPoints ?: 0,
                            currencyCode = settings.currencyCode,
                            onUpdateQuantity = viewModel::updateCartQuantity,
                            onRemoveItem = viewModel::removeCartItem,
                            onSaveForLater = viewModel::saveForLater,
                            onQuickAddProduct = { prod ->
                                val c = prod.colorsCsv.split(",").firstOrNull()?.trim() ?: "Default"
                                val s = prod.sizesCsv.split(",").firstOrNull()?.trim() ?: "One Size"
                                viewModel.addToCart(prod, c, s, 1)
                            },
                            onProductClick = { id -> navController.navigate(VerveRoutes.productDetail(id)) },
                            onApplyPromo = viewModel::applyPromoCode,
                            onClearPromo = viewModel::clearPromoCode,
                            onExploreClick = { navigateToTopTab(VerveRoutes.CATEGORIES) },
                            onCheckoutClick = { navController.navigate(VerveRoutes.CHECKOUT) }
                        )
                    }

                    composable(VerveRoutes.WISHLIST) {
                        val wishlistedProducts = remember(products, wishlistIds) {
                            products.filter { it.id in wishlistIds }
                        }
                        WishlistScreen(
                            wishlistedProducts = wishlistedProducts,
                            currencyCode = settings.currencyCode,
                            onBack = { navController.popBackStack() },
                            onProductClick = { id -> navController.navigate(VerveRoutes.productDetail(id)) },
                            onMoveToBag = { prod ->
                                val c = prod.colorsCsv.split(",").firstOrNull()?.trim() ?: "Default"
                                val s = prod.sizesCsv.split(",").firstOrNull()?.trim() ?: "One Size"
                                viewModel.addToCart(prod, c, s, 1)
                            },
                            onRemoveFromWishlist = viewModel::toggleWishlist,
                            onExploreClick = { navigateToTopTab(VerveRoutes.CATEGORIES) }
                        )
                    }

                    composable(VerveRoutes.CHECKOUT) {
                        CheckoutScreen(
                            user = user,
                            cartLines = cartLines,
                            promoDiscountRate = promoDiscountRate,
                            currencyCode = settings.currencyCode,
                            stripeClient = viewModel.repository.stripeClient,
                            onBack = { navController.popBackStack() },
                            onPlaceOrder = { address, speed, method, card, saved, momo, onDone, onErr ->
                                viewModel.placeOrder(
                                    shippingAddress = address,
                                    deliverySpeed = speed,
                                    paymentMethod = method,
                                    cardInput = card,
                                    useSavedCard = saved,
                                    mobileMoneyInput = momo,
                                    onSuccess = { createdOrder ->
                                        onDone(createdOrder)
                                        navController.navigate(VerveRoutes.orderTracking(createdOrder.orderNumber)) {
                                            popUpTo(VerveRoutes.HOME)
                                        }
                                    },
                                    onError = onErr
                                )
                            }
                        )
                    }

                    composable(
                        route = VerveRoutes.ORDER_TRACKING,
                        arguments = listOf(navArgument("orderNumber") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        })
                    ) { backStack ->
                        val initialOrderNum = backStack.arguments?.getString("orderNumber")
                        var selectedOrderNum by remember(initialOrderNum, orders) {
                            mutableStateOf(initialOrderNum ?: orders.firstOrNull()?.orderNumber ?: "VRV-88412")
                        }
                        val activeOrderNum = if (orders.any { it.orderNumber == selectedOrderNum }) {
                            selectedOrderNum
                        } else {
                            orders.firstOrNull()?.orderNumber ?: selectedOrderNum
                        }
                        val selectedOrder by viewModel.observeOrder(activeOrderNum).collectAsStateWithLifecycle(initialValue = orders.firstOrNull())
                        val timeline by viewModel.observeOrderTimeline(activeOrderNum).collectAsStateWithLifecycle(initialValue = emptyList())
                        val messages by viewModel.observeSupportMessages(activeOrderNum).collectAsStateWithLifecycle(initialValue = emptyList())

                        OrderTrackingScreen(
                            orders = orders,
                            selectedOrder = selectedOrder,
                            timeline = timeline,
                            messages = messages,
                            socketState = socketState,
                            currencyCode = settings.currencyCode,
                            onSelectOrder = { selectedOrderNum = it },
                            onAdvanceStage = viewModel::advanceShipmentStage,
                            onReorder = { order ->
                                viewModel.reorderOrder(order) {
                                    navigateToTopTab(VerveRoutes.CART)
                                }
                            },
                            onSendMessage = viewModel::sendSupportMessage
                        )
                    }

                    composable(VerveRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onThemeModeChange = viewModel::setThemeMode,
                            onPushShipmentsChange = viewModel::setPushShipments,
                            onPriceDropsChange = viewModel::setPriceDrops,
                            onBiometricChange = viewModel::setBiometricCheckout,
                            onPersonalizedRecsChange = viewModel::setPersonalizedRecommendations,
                            onCurrencyChange = viewModel::setCurrency,
                            onOpenLegal = { navController.navigate(VerveRoutes.legal("privacy")) }
                        )
                    }

                    composable(VerveRoutes.PROFILE) {
                        ProfileScreen(
                            user = user,
                            ordersCount = orders.size,
                            wishlistCount = wishlistIds.size,
                            isDarkTheme = isDarkTheme,
                            currencyCode = settings.currencyCode,
                            onCurrencyChange = viewModel::setCurrency,
                            onToggleTheme = { viewModel.toggleDarkLightMode(isDarkTheme) },
                            onOpenWishlist = { navController.navigate(VerveRoutes.WISHLIST) },
                            onOpenSettings = { navController.navigate(VerveRoutes.SETTINGS) },
                            onOpenOrders = { navigateToTopTab("order_tracking") },
                            onOpenMerchantDashboard = { navController.navigate(VerveRoutes.MERCHANT_DASHBOARD) },
                            onOpenAdminDashboard = { navController.navigate(VerveRoutes.ADMIN_DASHBOARD) },
                            onOpenSecurityInbox = { navController.navigate(VerveRoutes.EMAIL_INBOX) },
                            onOpenLegal = { navController.navigate(VerveRoutes.legal("privacy")) },
                            onOpenLogin = {
                                viewModel.clearAuthError()
                                navController.navigate(VerveRoutes.LOGIN)
                            },
                            onOpenSignUp = {
                                viewModel.clearAuthError()
                                navController.navigate(VerveRoutes.SIGNUP)
                            },
                            onUpdateAddress = viewModel::updateAddress,
                            onSignOut = {
                                viewModel.signOut {
                                    navController.navigate(VerveRoutes.LOGIN)
                                }
                            }
                        )
                    }

                    composable(VerveRoutes.MERCHANT_DASHBOARD) {
                        MerchantDashboardScreen(
                            user = user,
                            tenant = currentTenant,
                            products = tenantProducts,
                            tenantOrders = tenantOrders,
                            currencyCode = settings.currencyCode,
                            onBack = { navController.popBackStack() },
                            onCreateStore = { name -> viewModel.createMerchantStore(name) },
                            onAddProduct = { name, category, price, stock, desc, onDone ->
                                val tid = currentTenant?.id ?: return@MerchantDashboardScreen
                                viewModel.addMerchantProduct(tid, name, category, price, stock, desc, onDone)
                            },
                            onRestockProduct = { prodId, addUnits ->
                                val tid = currentTenant?.id ?: return@MerchantDashboardScreen
                                viewModel.restockMerchantProduct(tid, prodId, addUnits)
                            },
                            onSubscribeStorage = { plan, payMethod, card, useSaved, momo ->
                                val tid = currentTenant?.id ?: return@MerchantDashboardScreen
                                viewModel.subscribeTenantStorage(tid, plan, payMethod, card, useSaved, momo)
                            }
                        )
                    }

                    composable(VerveRoutes.ADMIN_DASHBOARD) {
                        AdminDashboardScreen(
                            user = user,
                            orders = orders,
                            tenants = allTenants,
                            auditLogs = auditLogs,
                            securityEvents = allSecurityEvents,
                            currencyCode = settings.currencyCode,
                            onBack = { navController.popBackStack() },
                            onOpenLogin = {
                                viewModel.clearAuthError()
                                navController.navigate(VerveRoutes.LOGIN)
                            },
                            onApproveTransaction = viewModel::approveTransaction,
                            onRefundTransaction = viewModel::refundTransaction,
                            onSetTenantStatus = viewModel::setTenantStatus,
                            onUnlockAccount = viewModel::adminUnlockUser
                        )
                    }

                    composable(VerveRoutes.EMAIL_INBOX) {
                        EmailInboxScreen(
                            user = user,
                            emails = userEmails,
                            securityEvents = userSecurityEvents,
                            onBack = { navController.popBackStack() },
                            onMarkEmailRead = viewModel::markEmailRead,
                            onRequestOwnershipOtp = { email ->
                                viewModel.requestOwnershipOtp(email, "OWNERSHIP_VERIFY") {
                                    navController.navigate(VerveRoutes.otpVerification(email, "OWNERSHIP_VERIFY"))
                                }
                            },
                            onResolveSecurityEvent = viewModel::resolveSecurityEvent,
                            onEmergencyLock = viewModel::lockAccountEmergency
                        )
                    }

                    composable(
                        route = VerveRoutes.OTP_VERIFICATION,
                        arguments = listOf(
                            navArgument("email") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("purpose") {
                                type = NavType.StringType
                                defaultValue = "SIGNUP_OWNERSHIP"
                            }
                        )
                    ) { backStack ->
                        val emailArg = backStack.arguments?.getString("email").orEmpty().ifBlank { pendingOtpEmail }
                        val purposeArg = backStack.arguments?.getString("purpose").orEmpty().ifBlank { "SIGNUP_OWNERSHIP" }
                        OtpVerificationScreen(
                            email = emailArg,
                            purpose = purposeArg,
                            reason = pendingOtpReason,
                            demoOtpHint = pendingOtpDemoCode,
                            errorMessage = authError,
                            onBack = { navController.popBackStack() },
                            onVerifyOtp = { em, code ->
                                viewModel.verifyOwnershipOtp(em, code) {
                                    navController.navigate(VerveRoutes.HOME) {
                                        popUpTo(VerveRoutes.HOME) { inclusive = true }
                                    }
                                }
                            },
                            onResendOtp = { em, purp ->
                                viewModel.requestOwnershipOtp(em, purp)
                            }
                        )
                    }

                    composable(VerveRoutes.LOGIN) {
                        LoginScreen(
                            errorMessage = authError,
                            onBack = { navController.popBackStack() },
                            onLogin = { email, pwd ->
                                viewModel.login(
                                    email = email,
                                    password = pwd,
                                    onOtpRequired = { em, purpose ->
                                        navController.navigate(VerveRoutes.otpVerification(em, purpose))
                                    },
                                    onSuccess = {
                                        navController.navigate(VerveRoutes.HOME) {
                                            popUpTo(VerveRoutes.HOME) { inclusive = true }
                                        }
                                    }
                                )
                            },
                            onGoogleAuthSuccess = { identity ->
                                viewModel.completeGoogleAuth(
                                    identity = identity,
                                    isSignUpMode = false,
                                    onOtpRequired = { em, purpose ->
                                        navController.navigate(VerveRoutes.otpVerification(em, purpose))
                                    },
                                    onSuccess = {
                                        navController.navigate(VerveRoutes.HOME) {
                                            popUpTo(VerveRoutes.HOME) { inclusive = true }
                                        }
                                    }
                                )
                            },
                            onGoogleAuthError = viewModel::setAuthError,
                            onForgotPassword = {
                                viewModel.clearAuthError()
                                navController.navigate(VerveRoutes.FORGOT_PASSWORD)
                            },
                            onNavigateSignUp = {
                                viewModel.clearAuthError()
                                navController.navigate(VerveRoutes.SIGNUP)
                            }
                        )
                    }

                    composable(VerveRoutes.SIGNUP) {
                        SignUpScreen(
                            errorMessage = authError,
                            externalLegalAccepted = pendingLegalConsent,
                            onBack = { navController.popBackStack() },
                            onOpenLegal = { tab -> navController.navigate(VerveRoutes.legal(tab)) },
                            onSignUp = { name, email, pwd, asMerchant, storeName, acceptedLegal, marketingOptIn ->
                                viewModel.signUp(
                                    fullName = name,
                                    email = email,
                                    password = pwd,
                                    registerAsMerchant = asMerchant,
                                    storeName = storeName,
                                    acceptedLegal = acceptedLegal,
                                    marketingOptIn = marketingOptIn,
                                    onOtpRequired = { em, purpose ->
                                        navController.navigate(VerveRoutes.otpVerification(em, purpose))
                                    },
                                    onSuccess = {
                                        val dest = if (asMerchant) VerveRoutes.MERCHANT_DASHBOARD else VerveRoutes.HOME
                                        navController.navigate(dest) {
                                            popUpTo(VerveRoutes.HOME) { inclusive = false }
                                        }
                                    }
                                )
                            },
                            onGoogleSignUp = { identity, asMerchant, storeName, acceptedLegal, marketingOptIn ->
                                viewModel.completeGoogleAuth(
                                    identity = identity,
                                    isSignUpMode = true,
                                    acceptedLegal = acceptedLegal,
                                    registerAsMerchant = asMerchant,
                                    storeName = storeName,
                                    marketingOptIn = marketingOptIn,
                                    onOtpRequired = { em, purpose ->
                                        navController.navigate(VerveRoutes.otpVerification(em, purpose))
                                    },
                                    onSuccess = {
                                        val dest = if (asMerchant) VerveRoutes.MERCHANT_DASHBOARD else VerveRoutes.HOME
                                        navController.navigate(dest) {
                                            popUpTo(VerveRoutes.HOME) { inclusive = false }
                                        }
                                    }
                                )
                            },
                            onGoogleAuthError = viewModel::setAuthError,
                            onNavigateLogin = {
                                viewModel.clearAuthError()
                                navController.navigate(VerveRoutes.LOGIN)
                            }
                        )
                    }

                    composable(
                        route = VerveRoutes.LEGAL,
                        arguments = listOf(navArgument("tab") {
                            type = NavType.StringType
                            defaultValue = "privacy"
                        })
                    ) { backStack ->
                        val tab = backStack.arguments?.getString("tab") ?: "privacy"
                        LegalPolicyScreen(
                            initialTab = tab,
                            user = user,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onPersonalizedRecsChange = viewModel::setPersonalizedRecommendations,
                            onAcceptAndSave = { marketingOptIn ->
                                viewModel.confirmLegalPolicies(marketingOptIn) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable(VerveRoutes.FORGOT_PASSWORD) {
                        ForgotPasswordScreen(
                            errorMessage = authError,
                            onBack = { navController.popBackStack() },
                            onRequestCode = { email ->
                                viewModel.requestPasswordReset(email) {
                                    navController.navigate(VerveRoutes.PASSWORD_RESET)
                                }
                            }
                        )
                    }

                    composable(VerveRoutes.PASSWORD_RESET) {
                        PasswordResetScreen(
                            prefilledEmail = resetEmail,
                            demoOtpHint = resetDemoOtp,
                            errorMessage = authError,
                            onBack = { navController.popBackStack() },
                            onResetPassword = { email, otp, newPwd ->
                                viewModel.resetPassword(email, otp, newPwd) {
                                    navController.navigate(VerveRoutes.LOGIN) {
                                        popUpTo(VerveRoutes.LOGIN) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun isTabSelected(currentRoute: String?, tabRoute: String): Boolean {
    if (currentRoute == null) return false
    return if (tabRoute == "order_tracking") {
        currentRoute.startsWith("order_tracking")
    } else {
        currentRoute == tabRoute
    }
}

@Composable
private fun TabIconWithBadge(
    tab: TopTabItem,
    selected: Boolean,
    cartCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab.route == VerveRoutes.CART && cartCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text("$cartCount") }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
