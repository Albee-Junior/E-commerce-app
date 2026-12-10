package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AuditLogEntity
import com.example.data.local.OrderEntity
import com.example.data.local.OrderTimelineEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ProductEntity
import com.example.data.local.ProductReviewEntity
import com.example.data.local.SupportMessageEntity
import com.example.data.local.TenantEntity
import com.example.data.local.UserEntity
import com.example.data.local.UserSettings
import com.example.data.local.VerveDatabase
import com.example.data.remote.MobileMoneyInput
import com.example.data.remote.SocketConnectionState
import com.example.data.remote.StripeCardInput
import com.example.data.remote.StripePaymentClient
import com.example.data.remote.TrackingSocketClient
import com.example.data.repository.AuthResult
import com.example.data.repository.CartLineItem
import com.example.data.repository.PaymentMethodType
import com.example.data.repository.StoragePlan
import com.example.data.repository.VerveRepository
import com.example.domain.NotificationHelper
import com.example.domain.RecommendedProduct
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CatalogSort(val label: String) {
    RECOMMENDED("Recommended"),
    PRICE_ASC("Price: Low to High"),
    PRICE_DESC("Price: High to Low"),
    TOP_RATED("Top Rated")
}

enum class PriceRangeFilter(val label: String) {
    ALL("Any Price"),
    UNDER_150("Under $150"),
    MID_150_350("$150–$350"),
    LUXURY_350_PLUS("$350+")
}

@OptIn(ExperimentalCoroutinesApi::class)
class VerveViewModel(application: Application) : AndroidViewModel(application) {

    val repository: VerveRepository by lazy {
        VerveRepository(
            db = VerveDatabase.getInstance(application),
            prefs = PreferencesManager(application),
            stripeClient = StripePaymentClient(),
            socketClient = TrackingSocketClient(),
            notifications = NotificationHelper(application)
        )
    }

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val currentUser: StateFlow<UserEntity?> = settings
        .flatMapLatest { repository.observeCurrentUser(it.loggedInUserId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentTenant: StateFlow<TenantEntity?> = currentUser
        .flatMapLatest { repository.observeTenant(it?.tenantId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val tenantProducts: StateFlow<List<ProductEntity>> = currentUser
        .flatMapLatest { repository.observeProductsForTenant(it?.tenantId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tenantOrders: StateFlow<List<OrderEntity>> = currentUser
        .flatMapLatest { repository.observeOrdersForTenant(it?.tenantId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTenants: StateFlow<List<TenantEntity>> = repository.allTenantsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val products: StateFlow<List<ProductEntity>> = repository.allProductsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recommendations: StateFlow<List<RecommendedProduct>> = repository.recommendationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyViewedProducts: StateFlow<List<ProductEntity>> = repository.recentlyViewedProductsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cartLines: StateFlow<List<CartLineItem>> = repository.cartItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cartCount: StateFlow<Int> = cartLines
        .map { lines -> lines.sumOf { it.cartItem.quantity } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val wishlistIds: StateFlow<Set<String>> = repository.wishlistIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val orders: StateFlow<List<OrderEntity>> = repository.allOrdersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val socketState: StateFlow<SocketConnectionState> = repository.socketState

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedTenantFilter = MutableStateFlow("ALL")
    val selectedTenantFilter: StateFlow<String> = _selectedTenantFilter.asStateFlow()

    private val _selectedPriceRange = MutableStateFlow(PriceRangeFilter.ALL)
    val selectedPriceRange: StateFlow<PriceRangeFilter> = _selectedPriceRange.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(CatalogSort.RECOMMENDED)
    val sortOption: StateFlow<CatalogSort> = _sortOption.asStateFlow()

    private val _appliedPromoCode = MutableStateFlow("")
    val appliedPromoCode: StateFlow<String> = _appliedPromoCode.asStateFlow()

    private val _promoDiscountRate = MutableStateFlow(0.0)
    val promoDiscountRate: StateFlow<Double> = _promoDiscountRate.asStateFlow()

    private val _pendingLegalConsent = MutableStateFlow(false)
    val pendingLegalConsent: StateFlow<Boolean> = _pendingLegalConsent.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _resetEmail = MutableStateFlow("")
    val resetEmail: StateFlow<String> = _resetEmail.asStateFlow()

    private val _resetDemoOtp = MutableStateFlow<String?>(null)
    val resetDemoOtp: StateFlow<String?> = _resetDemoOtp.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setTenantFilter(tenantId: String) {
        _selectedTenantFilter.value = tenantId
    }

    fun setPriceRange(range: PriceRangeFilter) {
        _selectedPriceRange.value = range
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(sort: CatalogSort) {
        _sortOption.value = sort
    }

    fun setPendingLegalConsent(accepted: Boolean) {
        _pendingLegalConsent.value = accepted
    }

    fun observeProduct(productId: String): Flow<ProductEntity?> = repository.observeProduct(productId)

    fun observeOrder(orderNumber: String): Flow<OrderEntity?> = repository.observeOrder(orderNumber)

    fun observeOrderTimeline(orderNumber: String): Flow<List<OrderTimelineEntity>> =
        repository.observeOrderTimeline(orderNumber)

    fun observeSupportMessages(orderNumber: String): Flow<List<SupportMessageEntity>> =
        repository.observeSupportMessages(orderNumber)

    fun observeReviews(productId: String): Flow<List<ProductReviewEntity>> =
        repository.observeReviews(productId)

    fun logProductView(product: ProductEntity) {
        viewModelScope.launch {
            repository.logProductView(product)
        }
    }

    fun toggleWishlist(product: ProductEntity) {
        viewModelScope.launch {
            val added = repository.toggleWishlist(product)
            _snackbarMessage.value = if (added) {
                "Saved ${product.name} to wishlist"
            } else {
                "Removed ${product.name} from wishlist"
            }
        }
    }

    fun addToCart(product: ProductEntity, color: String, size: String, quantity: Int = 1) {
        viewModelScope.launch {
            repository.addToCart(product, color, size, quantity)
            _snackbarMessage.value = "Added ${product.name} to bag"
        }
    }

    fun updateCartQuantity(cartItemId: Long, quantity: Int) {
        viewModelScope.launch {
            repository.updateCartQuantity(cartItemId, quantity)
        }
    }

    fun removeCartItem(cartItemId: Long) {
        viewModelScope.launch {
            repository.removeCartItem(cartItemId)
            _snackbarMessage.value = "Removed item from bag"
        }
    }

    fun saveForLater(line: CartLineItem) {
        viewModelScope.launch {
            repository.saveCartItemForLater(line)
            _snackbarMessage.value = "Saved ${line.product.name} to wishlist"
        }
    }

    fun submitReview(productId: String, rating: Int, comment: String) {
        viewModelScope.launch {
            val author = currentUser.value?.fullName ?: "Verve Member"
            repository.submitReview(productId, author, rating, comment)
            _snackbarMessage.value = "Thanks! Your review is live."
        }
    }

    fun reorderOrder(order: OrderEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            val count = repository.reorderOrder(order)
            _snackbarMessage.value = "Added $count item(s) from ${order.orderNumber} to your bag"
            onDone()
        }
    }

    fun toggleDarkLightMode(isCurrentlyDark: Boolean) {
        viewModelScope.launch {
            val next = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
            repository.setThemeMode(next)
            _snackbarMessage.value = if (next == ThemeMode.DARK) "Switched to Dark Mode" else "Switched to Light Mode"
        }
    }

    fun applyPromoCode(code: String) {
        val clean = code.trim().uppercase()
        when (clean) {
            "VERVE15" -> {
                _appliedPromoCode.value = clean
                _promoDiscountRate.value = 0.15
                _snackbarMessage.value = "VERVE15 applied: 15% off your bag"
            }
            "WELCOME10" -> {
                _appliedPromoCode.value = clean
                _promoDiscountRate.value = 0.10
                _snackbarMessage.value = "WELCOME10 applied: 10% off your bag"
            }
            "LOYAL10" -> {
                val pts = currentUser.value?.loyaltyPoints ?: 0
                if (pts >= 500) {
                    _appliedPromoCode.value = clean
                    _promoDiscountRate.value = 0.05
                    _snackbarMessage.value = "LOYAL10 unlocked ($pts pts): $10 loyalty credit applied at checkout"
                } else {
                    _snackbarMessage.value = "Need 500 loyalty points to redeem LOYAL10 (current: $pts)"
                }
            }
            else -> {
                _snackbarMessage.value = "Invalid code. Try VERVE15, WELCOME10, or LOYAL10"
            }
        }
    }

    fun clearPromoCode() {
        _appliedPromoCode.value = ""
        _promoDiscountRate.value = 0.0
    }

    fun placeOrder(
        shippingAddress: String,
        deliverySpeed: String,
        paymentMethod: PaymentMethodType,
        cardInput: StripeCardInput,
        useSavedCard: Boolean,
        mobileMoneyInput: MobileMoneyInput?,
        onSuccess: (OrderEntity) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.placeOrder(
                shippingAddress = shippingAddress,
                deliverySpeed = deliverySpeed,
                promoCode = _appliedPromoCode.value,
                paymentMethod = paymentMethod,
                cardInput = cardInput,
                useSavedCard = useSavedCard,
                mobileMoneyInput = mobileMoneyInput
            )
            result.fold(
                onSuccess = { order ->
                    clearPromoCode()
                    _snackbarMessage.value = "Order ${order.orderNumber} authorized via ${order.paymentBrand}"
                    onSuccess(order)
                },
                onFailure = { err ->
                    onError(err.message ?: "Checkout failed")
                }
            )
        }
    }

    fun createMerchantStore(storeName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.createMerchantStoreForCurrentUser(storeName).fold(
                onSuccess = { tenant ->
                    _snackbarMessage.value = "Store '${tenant.storeName}' launched with Starter inventory!"
                    onDone()
                },
                onFailure = { _snackbarMessage.value = it.message ?: "Failed to create store" }
            )
        }
    }

    fun addMerchantProduct(
        tenantId: String,
        name: String,
        category: String,
        price: Double,
        stockCount: Int,
        description: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addMerchantProduct(tenantId, name, category, price, stockCount, description).fold(
                onSuccess = { prod ->
                    _snackbarMessage.value = "Added ${prod.name} to your store inventory"
                    onDone()
                },
                onFailure = { _snackbarMessage.value = it.message ?: "Could not add product" }
            )
        }
    }

    fun restockMerchantProduct(tenantId: String, productId: String, addUnits: Int) {
        viewModelScope.launch {
            repository.restockMerchantProduct(tenantId, productId, addUnits).fold(
                onSuccess = { _snackbarMessage.value = "Restocked +$addUnits units" },
                onFailure = { _snackbarMessage.value = it.message ?: "Restock failed" }
            )
        }
    }

    fun subscribeTenantStorage(
        tenantId: String,
        plan: StoragePlan,
        paymentMethod: PaymentMethodType,
        cardInput: StripeCardInput,
        useSavedCard: Boolean,
        mobileMoneyInput: MobileMoneyInput?
    ) {
        viewModelScope.launch {
            repository.subscribeTenantStorage(
                tenantId = tenantId,
                plan = plan,
                paymentMethod = paymentMethod,
                cardInput = cardInput,
                useSavedCard = useSavedCard,
                mobileMoneyInput = mobileMoneyInput
            ).fold(
                onSuccess = { tenant ->
                    _snackbarMessage.value = "Subscribed to ${tenant.subscriptionTier} (${tenant.maxSkuSlots} SKUs / ${tenant.maxUnitCapacity} units)"
                },
                onFailure = { _snackbarMessage.value = it.message ?: "Subscription payment failed" }
            )
        }
    }

    fun approveTransaction(orderNumber: String) {
        viewModelScope.launch {
            repository.approveTransaction(orderNumber).fold(
                onSuccess = { _snackbarMessage.value = "Approved transaction $orderNumber" },
                onFailure = { _snackbarMessage.value = it.message ?: "Approval failed" }
            )
        }
    }

    fun refundTransaction(orderNumber: String, reason: String) {
        viewModelScope.launch {
            repository.refundTransaction(orderNumber, reason).fold(
                onSuccess = { _snackbarMessage.value = "Refunded transaction $orderNumber" },
                onFailure = { _snackbarMessage.value = it.message ?: "Refund failed" }
            )
        }
    }

    fun setTenantStatus(tenantId: String, status: String) {
        viewModelScope.launch {
            repository.setTenantStatus(tenantId, status).fold(
                onSuccess = { _snackbarMessage.value = "Tenant updated to $status" },
                onFailure = { _snackbarMessage.value = it.message ?: "Action denied" }
            )
        }
    }

    fun advanceShipmentStage(orderNumber: String) {
        viewModelScope.launch {
            val updatedStage = repository.advanceShipmentStage(orderNumber)
            if (updatedStage != null) {
                _snackbarMessage.value = "Live telemetry: $updatedStage"
            }
        }
    }

    fun sendSupportMessage(orderNumber: String, message: String) {
        viewModelScope.launch {
            repository.sendSupportMessage(orderNumber, message)
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = repository.login(email, password)) {
                is AuthResult.Success -> {
                    _snackbarMessage.value = "Welcome back, ${res.user.fullName}"
                    onSuccess()
                }
                is AuthResult.Error -> _authError.value = res.message
            }
        }
    }

    fun signUp(
        fullName: String,
        email: String,
        password: String,
        registerAsMerchant: Boolean = false,
        storeName: String = "",
        acceptedLegal: Boolean = false,
        marketingOptIn: Boolean = false,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = repository.signUp(
                fullName = fullName,
                email = email,
                password = password,
                registerAsMerchant = registerAsMerchant,
                storeName = storeName,
                acceptedLegal = acceptedLegal,
                marketingOptIn = marketingOptIn
            )) {
                is AuthResult.Success -> {
                    _pendingLegalConsent.value = false
                    _snackbarMessage.value = if (registerAsMerchant) {
                        "Store '$storeName' created with Starter inventory!"
                    } else {
                        "Account created for ${res.user.fullName}"
                    }
                    onSuccess()
                }
                is AuthResult.Error -> _authError.value = res.message
            }
        }
    }

    fun confirmLegalPolicies(marketingOptIn: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _pendingLegalConsent.value = true
            repository.acceptLegalConsent(marketingOptIn)
            _snackbarMessage.value = "Privacy Policy & Terms preferences saved"
            onDone()
        }
    }

    fun requestPasswordReset(email: String, onCodeSent: () -> Unit) {
        viewModelScope.launch {
            _authError.value = null
            val res = repository.requestPasswordReset(email)
            if (res.success) {
                _resetEmail.value = email.trim().lowercase()
                _resetDemoOtp.value = res.demoCode
                _snackbarMessage.value = res.message
                onCodeSent()
            } else {
                _authError.value = res.message
            }
        }
    }

    fun resetPassword(email: String, otp: String, newPassword: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authError.value = null
            val res = repository.resetPassword(email, otp, newPassword)
            res.fold(
                onSuccess = {
                    _resetDemoOtp.value = null
                    _snackbarMessage.value = "Password updated. You can now sign in."
                    onSuccess()
                },
                onFailure = { err ->
                    _authError.value = err.message ?: "Reset failed"
                }
            )
        }
    }

    fun updateAddress(address: String, cityZip: String, phone: String) {
        viewModelScope.launch {
            val uid = currentUser.value?.id ?: return@launch
            repository.updateShippingAddress(uid, address, cityZip, phone)
            _snackbarMessage.value = "Shipping address updated"
        }
    }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.signOut()
            _snackbarMessage.value = "Signed out of Verve"
            onDone()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setPushShipments(enabled: Boolean) {
        viewModelScope.launch { repository.setPushShipments(enabled) }
    }

    fun setPriceDrops(enabled: Boolean) {
        viewModelScope.launch { repository.setPriceDrops(enabled) }
    }

    fun setBiometricCheckout(enabled: Boolean) {
        viewModelScope.launch { repository.setBiometricCheckout(enabled) }
    }

    fun setPersonalizedRecommendations(enabled: Boolean) {
        viewModelScope.launch { repository.setPersonalizedRecommendations(enabled) }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { repository.setCurrency(code) }
    }
}
