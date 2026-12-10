package com.example.data.repository

import com.example.data.local.ActivityDao
import com.example.data.local.AuditLogDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.CartDao
import com.example.data.local.CartItemEntity
import com.example.data.local.EmailOutboxDao
import com.example.data.local.EmailOutboxEntity
import com.example.data.local.LegalPolicies
import com.example.data.local.OrderDao
import com.example.data.local.OrderEntity
import com.example.data.local.OrderTimelineEntity
import com.example.data.local.OtpChallengeDao
import com.example.data.local.OtpChallengeEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ProductDao
import com.example.data.local.ProductEntity
import com.example.data.local.ProductReviewEntity
import com.example.data.local.ReviewDao
import com.example.data.local.SecurityEventDao
import com.example.data.local.SecurityEventEntity
import com.example.data.local.SeedCatalog
import com.example.data.local.SupportChatDao
import com.example.data.local.SupportMessageEntity
import com.example.data.local.TenantDao
import com.example.data.local.TenantEntity
import com.example.data.local.UserActivityEntity
import com.example.data.local.UserDao
import com.example.data.local.UserEntity
import com.example.data.local.UserSettings
import com.example.data.local.VerveDatabase
import com.example.data.local.WishlistEntity
import com.example.data.remote.FirestoreSecurityRepository
import com.example.data.remote.MobileMoneyInput
import com.example.data.remote.SocketConnectionState
import com.example.data.remote.StripeCardInput
import com.example.data.remote.StripePaymentClient
import com.example.data.remote.TrackingSocketClient
import com.example.domain.NotificationHelper
import com.example.domain.RecommendationEngine
import com.example.domain.RecommendedProduct
import com.example.security.EmailTemplateEngine
import com.example.security.FraudDetectionEngine
import com.example.security.GeneratedEmail
import com.example.security.VerifiedGoogleIdentity
import com.example.ui.components.formatCurrency
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class CartLineItem(
    val cartItem: CartItemEntity,
    val product: ProductEntity
) {
    val lineTotal: Double get() = product.price * cartItem.quantity
}

enum class PaymentMethodType {
    STRIPE_CARD,
    MOBILE_MONEY
}

enum class StoragePlan(
    val tierCode: String,
    val title: String,
    val maxSkus: Int,
    val maxUnits: Int,
    val monthlyPriceUsd: Double
) {
    STARTER("STARTER", "Starter Store", 5, 50, 0.0),
    PRO("PRO", "Growth Pro", 25, 500, 29.0),
    ENTERPRISE("ENTERPRISE", "Enterprise Scale", 100, 5000, 99.0)
}

sealed class AuthResult {
    data class Success(
        val user: UserEntity,
        val requiresOwnershipOtp: Boolean = false,
        val demoOtpCode: String? = null,
        val challengeReason: String? = null
    ) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

data class PasswordResetTokenResult(
    val success: Boolean,
    val demoCode: String? = null,
    val message: String
)

class VerveRepository(
    private val db: VerveDatabase,
    val prefs: PreferencesManager,
    val stripeClient: StripePaymentClient,
    val socketClient: TrackingSocketClient,
    val notifications: NotificationHelper,
    private val firestoreSecurity: FirestoreSecurityRepository? = null,
    private val deviceFingerprint: String = "fp_verve_default"
) {
    private val userDao: UserDao = db.userDao()
    private val tenantDao: TenantDao = db.tenantDao()
    private val productDao: ProductDao = db.productDao()
    private val cartDao: CartDao = db.cartDao()
    private val orderDao: OrderDao = db.orderDao()
    private val chatDao: SupportChatDao = db.supportChatDao()
    private val activityDao: ActivityDao = db.activityDao()
    private val reviewDao: ReviewDao = db.reviewDao()
    private val auditLogDao: AuditLogDao = db.auditLogDao()
    private val emailOutboxDao: EmailOutboxDao = db.emailOutboxDao()
    private val securityEventDao: SecurityEventDao = db.securityEventDao()
    private val otpChallengeDao: OtpChallengeDao = db.otpChallengeDao()

    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val socketState: StateFlow<SocketConnectionState> = socketClient.connectionState
    val allProductsFlow: Flow<List<ProductEntity>> = productDao.observeAllProducts()
    val allOrdersFlow: Flow<List<OrderEntity>> = orderDao.observeAllOrders()
    val allTenantsFlow: Flow<List<TenantEntity>> = tenantDao.observeAllTenants()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = auditLogDao.observeAuditLogs()
    val allEmailsFlow: Flow<List<EmailOutboxEntity>> = emailOutboxDao.observeAllEmails()
    val allSecurityEventsFlow: Flow<List<SecurityEventEntity>> = securityEventDao.observeAllEvents()
    val wishlistIdsFlow: Flow<Set<String>> = activityDao.observeWishlist().map { list ->
        list.map { it.productId }.toSet()
    }

    val cartItemsFlow: Flow<List<CartLineItem>> = combine(
        cartDao.observeCartItems(),
        productDao.observeAllProducts()
    ) { items, products ->
        val productMap = products.associateBy { it.id }
        items.mapNotNull { item ->
            productMap[item.productId]?.let { prod -> CartLineItem(item, prod) }
        }
    }

    val recommendationsFlow: Flow<List<RecommendedProduct>> = combine(
        productDao.observeAllProducts(),
        activityDao.observeRecentActivity(),
        cartDao.observeCartItems(),
        settingsFlow
    ) { products, activities, cart, settings ->
        val cartIds = cart.map { it.productId }.toSet()
        if (settings.personalizedRecommendationsEnabled) {
            RecommendationEngine.rankPersonalized(products, activities, cartIds)
        } else {
            products.filter { it.isFeatured }.take(4).map { prod ->
                RecommendedProduct(product = prod, matchScore = 90, reason = "Featured Pick")
            }
        }
    }

    val recentlyViewedProductsFlow: Flow<List<ProductEntity>> = combine(
        activityDao.observeRecentActivity(),
        productDao.observeAllProducts()
    ) { activities, products ->
        val map = products.associateBy { it.id }
        activities
            .filter { it.actionType == "VIEW" }
            .map { it.productId }
            .distinct()
            .take(8)
            .mapNotNull { map[it] }
    }

    fun observeCurrentUser(userId: String?): Flow<UserEntity?> {
        return if (userId == null) {
            kotlinx.coroutines.flow.flowOf(null)
        } else {
            userDao.observeUserById(userId)
        }
    }

    fun observeTenant(tenantId: String?): Flow<TenantEntity?> {
        return if (tenantId == null) kotlinx.coroutines.flow.flowOf(null) else tenantDao.observeTenant(tenantId)
    }

    fun observeProductsForTenant(tenantId: String?): Flow<List<ProductEntity>> {
        return if (tenantId == null) kotlinx.coroutines.flow.flowOf(emptyList()) else productDao.observeProductsForTenant(tenantId)
    }

    fun observeOrdersForTenant(tenantId: String?): Flow<List<OrderEntity>> {
        return if (tenantId == null) kotlinx.coroutines.flow.flowOf(emptyList()) else orderDao.observeOrdersForTenant(tenantId)
    }

    fun observeProduct(productId: String): Flow<ProductEntity?> = productDao.observeProductById(productId)

    fun observeOrder(orderNumber: String): Flow<OrderEntity?> = orderDao.observeOrder(orderNumber)

    fun observeOrderTimeline(orderNumber: String): Flow<List<OrderTimelineEntity>> =
        orderDao.observeTimeline(orderNumber)

    fun observeSupportMessages(orderNumber: String): Flow<List<SupportMessageEntity>> =
        chatDao.observeMessages(orderNumber)

    fun observeReviews(productId: String): Flow<List<ProductReviewEntity>> =
        reviewDao.observeReviewsForProduct(productId)

    fun observeEmailsForUser(userId: String?): Flow<List<EmailOutboxEntity>> =
        if (userId == null) kotlinx.coroutines.flow.flowOf(emptyList()) else emailOutboxDao.observeEmailsForUser(userId)

    fun observeSecurityEventsForUser(userId: String?): Flow<List<SecurityEventEntity>> =
        if (userId == null) kotlinx.coroutines.flow.flowOf(emptyList()) else securityEventDao.observeEventsForUser(userId)

    private suspend fun dispatchEmail(userId: String, generated: GeneratedEmail) {
        val emailId = "eml_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val entity = EmailOutboxEntity(
            id = emailId,
            userId = userId,
            recipientEmail = generated.recipientEmail,
            category = generated.category.name,
            subject = generated.subject,
            previewText = generated.previewText,
            bodyHtml = generated.bodyHtml,
            bodyText = generated.bodyText,
            status = "SENT",
            read = false,
            createdAt = System.currentTimeMillis()
        )
        emailOutboxDao.insertEmail(entity)
        firestoreSecurity?.dispatchEmailRecord(
            emailId = emailId,
            recipientEmail = generated.recipientEmail,
            category = generated.category.name,
            subject = generated.subject,
            previewText = generated.previewText,
            bodyHtml = generated.bodyHtml
        )
    }

    private suspend fun recordSecurityEvent(
        userId: String,
        eventType: String,
        severity: String,
        riskScore: Int,
        summary: String,
        resolved: Boolean = false
    ) {
        val eventId = "sec_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        securityEventDao.insertEvent(
            SecurityEventEntity(
                id = eventId,
                userId = userId,
                eventType = eventType,
                severity = severity,
                riskScore = riskScore,
                deviceFingerprint = deviceFingerprint,
                summary = summary,
                resolved = resolved,
                createdAt = System.currentTimeMillis()
            )
        )
        firestoreSecurity?.logSecurityEvent(
            eventId = eventId,
            eventType = eventType,
            severity = severity,
            riskScore = riskScore,
            deviceFingerprint = deviceFingerprint,
            summary = summary,
            resolved = resolved
        )
    }

    suspend fun ensureSeeded() {
        val flagshipTenantId = "tenant_verve_flagship"
        if (tenantDao.getTenant(flagshipTenantId) == null) {
            tenantDao.upsertTenant(
                TenantEntity(
                    id = flagshipTenantId,
                    ownerUserId = "user_admin_01",
                    storeName = "Verve Flagship Atelier",
                    slug = "verve-flagship",
                    subscriptionTier = "ENTERPRISE",
                    maxSkuSlots = 100,
                    maxUnitCapacity = 5000,
                    monthlyFeeUsd = 99.0,
                    status = "ACTIVE"
                )
            )
        }

        if (productDao.count() == 0) {
            productDao.insertAll(SeedCatalog.products)
        }

        if (reviewDao.count() == 0) {
            val now = System.currentTimeMillis()
            reviewDao.insertAll(
                listOf(
                    ProductReviewEntity(
                        productId = "prod_aura_anc",
                        authorName = "Elena R.",
                        rating = 5,
                        comment = "Studio-level planar clarity and the anodized hinges feel indestructible on flights.",
                        createdAt = now - 172_800_000L
                    ),
                    ProductReviewEntity(
                        productId = "prod_aura_anc",
                        authorName = "Marcus K.",
                        rating = 5,
                        comment = "USB-C lossless mode + multipoint Bluetooth switching works effortlessly.",
                        createdAt = now - 86_400_000L
                    ),
                    ProductReviewEntity(
                        productId = "prod_chrono_ti",
                        authorName = "Devon T.",
                        rating = 5,
                        comment = "Week-long battery life even with dual-band GPS runs. Sapphire glass has zero scratches.",
                        createdAt = now - 120_000_000L
                    ),
                    ProductReviewEntity(
                        productId = "prod_aero_knit",
                        authorName = "Sora M.",
                        rating = 5,
                        comment = "Featherlight bounce and breathable merino upper right out of the box.",
                        createdAt = now - 95_000_000L
                    )
                )
            )
        }

        if (userDao.getUserById("user_demo_01") == null) {
            userDao.upsertUser(
                UserEntity(
                    id = "user_demo_01",
                    fullName = "Alex Morgan",
                    email = "alex.morgan@verve.shop",
                    passwordHash = hashPassword("Verve2026!"),
                    role = "CUSTOMER",
                    tenantId = null,
                    tier = "VERVE BLACK",
                    savedAddress = "418 Mercer St, Apt 6B",
                    savedCityZip = "New York, NY 10013",
                    phone = "+1 (212) 555-0194",
                    defaultCardLast4 = "4242",
                    defaultCardBrand = "Visa",
                    emailVerified = true,
                    ownershipVerified = true,
                    trustedDeviceFingerprint = deviceFingerprint
                )
            )
        }

        if (userDao.getUserById("user_merchant_01") == null) {
            val demoMerchantTenantId = "tenant_studio_kuro"
            tenantDao.upsertTenant(
                TenantEntity(
                    id = demoMerchantTenantId,
                    ownerUserId = "user_merchant_01",
                    storeName = "Studio Kuro",
                    slug = "studio-kuro",
                    subscriptionTier = "STARTER",
                    maxSkuSlots = 5,
                    maxUnitCapacity = 50,
                    monthlyFeeUsd = 0.0,
                    status = "ACTIVE"
                )
            )
            userDao.upsertUser(
                UserEntity(
                    id = "user_merchant_01",
                    fullName = "Kenji Sato",
                    email = "merchant@verve.shop",
                    passwordHash = hashPassword("Merchant2026!"),
                    role = "MERCHANT",
                    tenantId = demoMerchantTenantId,
                    tier = "STARTER STORE"
                )
            )
            productDao.insertAll(
                listOf(
                    ProductEntity(
                        id = "prod_kuro_lamp",
                        tenantId = demoMerchantTenantId,
                        name = "Studio Kuro Task Lamp",
                        brand = "Studio Kuro",
                        category = "Home Tech",
                        price = 185.0,
                        originalPrice = 220.0,
                        rating = 4.9,
                        reviewCount = 19,
                        stockCount = 12,
                        description = "CNC-milled aluminum desk lamp with warm-to-daylight dimming.",
                        highlightsCsv = "Anodized Aluminum,CRI 97+,Touch Dimmer",
                        colorsCsv = "Matte Black,Brushed Silver",
                        sizesCsv = "One Size",
                        drawableKey = "hero",
                        accentHex = 0xFF4F7BFF,
                        isFeatured = false,
                        tagsCsv = "home,desk,lighting"
                    ),
                    ProductEntity(
                        id = "prod_kuro_dac",
                        tenantId = demoMerchantTenantId,
                        name = "Kuro Portable Hi-Res DAC",
                        brand = "Studio Kuro",
                        category = "Audio",
                        price = 210.0,
                        originalPrice = null,
                        rating = 4.8,
                        reviewCount = 14,
                        stockCount = 10,
                        description = "Balanced 4.4mm pocket headphone amplifier with dual ESS converters.",
                        highlightsCsv = "32-bit/384kHz,USB-C,14h Battery",
                        colorsCsv = "Obsidian",
                        sizesCsv = "One Size",
                        drawableKey = "audio",
                        accentHex = 0xFF2EE6A6,
                        isFeatured = false,
                        tagsCsv = "audio,dac,hi-res"
                    )
                )
            )
        }

        if (userDao.getUserById("user_admin_01") == null) {
            userDao.upsertUser(
                UserEntity(
                    id = "user_admin_01",
                    fullName = "Platform Admin",
                    email = "admin@verve.shop",
                    passwordHash = hashPassword("VerveAdmin2026!"),
                    role = "ADMIN",
                    tenantId = flagshipTenantId,
                    tier = "PLATFORM ADMIN"
                )
            )
        }

        val seedOrderId = "VRV-88412"
        if (orderDao.getOrder(seedOrderId) == null) {
            val now = System.currentTimeMillis()
            orderDao.insertOrder(
                OrderEntity(
                    orderNumber = seedOrderId,
                    userId = "user_demo_01",
                    tenantId = flagshipTenantId,
                    totalAmount = 564.0,
                    subtotal = 564.0,
                    shippingFee = 0.0,
                    discountAmount = 0.0,
                    status = "IN_TRANSIT",
                    approvalStatus = "APPROVED",
                    approvedByAdminId = "user_admin_01",
                    paymentMethod = "STRIPE_CARD",
                    trackingCode = "1Z999AA1019482716",
                    carrier = "Verve Priority Air",
                    estimatedDelivery = "Tomorrow, 2:00 PM - 5:00 PM",
                    shippingAddress = "418 Mercer St, Apt 6B, New York, NY 10013",
                    paymentLast4 = "4242",
                    paymentBrand = "Visa",
                    stripePaymentIntentId = "pi_3Qx849VerVeSeed92",
                    itemsSummary = "Aura Studio ANC (Obsidian) • Aero Knit Runner (US 10)",
                    createdAt = now - 86_400_000L,
                    updatedAt = now - 7_200_000L
                )
            )
            orderDao.insertTimeline(
                listOf(
                    OrderTimelineEntity(
                        orderNumber = seedOrderId,
                        stage = "PLACED",
                        title = "Order Confirmed",
                        location = "Stripe Verified • NYC",
                        description = "Payment authorized via Visa •••• 4242",
                        timestamp = now - 86_400_000L,
                        isCompleted = true
                    ),
                    OrderTimelineEntity(
                        orderNumber = seedOrderId,
                        stage = "PACKED",
                        title = "Packed at Fulfillment Hub",
                        location = "Newark Automated Depot, NJ",
                        description = "Quality checked and sealed in recyclable protective box",
                        timestamp = now - 54_000_000L,
                        isCompleted = true
                    ),
                    OrderTimelineEntity(
                        orderNumber = seedOrderId,
                        stage = "IN_TRANSIT",
                        title = "In Transit to Local Hub",
                        location = "Manhattan West Distribution, NY",
                        description = "Priority courier linehaul arrived at sorting facility",
                        timestamp = now - 7_200_000L,
                        isCompleted = true
                    ),
                    OrderTimelineEntity(
                        orderNumber = seedOrderId,
                        stage = "OUT_FOR_DELIVERY",
                        title = "Out for Delivery",
                        location = "SoHo Courier Fleet",
                        description = "Courier en route with live GPS telemetry",
                        timestamp = now,
                        isCompleted = false
                    ),
                    OrderTimelineEntity(
                        orderNumber = seedOrderId,
                        stage = "DELIVERED",
                        title = "Delivered",
                        location = "418 Mercer St, Apt 6B",
                        description = "Signed at concierge desk",
                        timestamp = now,
                        isCompleted = false
                    )
                )
            )
            chatDao.insertMessage(
                SupportMessageEntity(
                    orderNumber = seedOrderId,
                    sender = "AGENT",
                    message = "Hi Alex! I'm Maya from Verve Concierge. Your shipment $seedOrderId is on schedule in Manhattan. Ask me anything about delivery or returns!",
                    timestamp = now - 3_600_000L
                )
            )
        }

        val pendingSeedOrderId = "VRV-88509"
        if (orderDao.getOrder(pendingSeedOrderId) == null) {
            val now = System.currentTimeMillis()
            orderDao.insertOrder(
                OrderEntity(
                    orderNumber = pendingSeedOrderId,
                    userId = "user_demo_01",
                    tenantId = flagshipTenantId,
                    totalAmount = 429.0,
                    subtotal = 429.0,
                    shippingFee = 0.0,
                    discountAmount = 0.0,
                    status = "PLACED",
                    approvalStatus = "PENDING_APPROVAL",
                    paymentMethod = "MOBILE_MONEY",
                    trackingCode = "1Z999MM20941283",
                    carrier = "Verve Priority Air",
                    estimatedDelivery = "Pending Admin Approval",
                    shippingAddress = "418 Mercer St, Apt 6B, New York, NY 10013",
                    paymentLast4 = "8819",
                    paymentBrand = "MTN MoMo",
                    stripePaymentIntentId = "momo_seed_88509",
                    itemsSummary = "Chrono S4 Titanium (Brushed Slate)",
                    createdAt = now - 1_800_000L,
                    updatedAt = now - 1_800_000L
                )
            )
            orderDao.insertTimeline(
                listOf(
                    OrderTimelineEntity(
                        orderNumber = pendingSeedOrderId,
                        stage = "PLACED",
                        title = "Mobile Money Authorized",
                        location = "MTN MoMo Gateway",
                        description = "Awaiting platform admin settlement approval",
                        timestamp = now - 1_800_000L,
                        isCompleted = true
                    ),
                    OrderTimelineEntity(
                        orderNumber = pendingSeedOrderId,
                        stage = "PACKED",
                        title = "Fulfillment Packing",
                        location = "Newark Automated Depot, NJ",
                        description = "Unlocks once admin approves transaction",
                        timestamp = now,
                        isCompleted = false
                    )
                )
            )
        }
    }

    suspend fun logProductView(product: ProductEntity) {
        activityDao.logActivity(
            UserActivityEntity(
                productId = product.id,
                category = product.category,
                actionType = "VIEW",
                weight = 2
            )
        )
    }

    suspend fun toggleWishlist(product: ProductEntity): Boolean {
        val exists = activityDao.isWishlisted(product.id)
        if (exists) {
            activityDao.removeFromWishlist(product.id)
            return false
        } else {
            activityDao.addToWishlist(WishlistEntity(product.id))
            activityDao.logActivity(
                UserActivityEntity(
                    productId = product.id,
                    category = product.category,
                    actionType = "FAVORITE",
                    weight = 3
                )
            )
            return true
        }
    }

    suspend fun addToCart(
        product: ProductEntity,
        selectedColor: String,
        selectedSize: String,
        quantity: Int = 1
    ) {
        // Security: enforce positive bounded quantity against actual product stock
        if (product.stockCount <= 0) return
        val safeQty = quantity.coerceIn(1, product.stockCount)
        val existing = cartDao.findMatchingItem(product.id, selectedColor, selectedSize)
        if (existing != null) {
            val combined = (existing.quantity + safeQty).coerceIn(1, product.stockCount)
            cartDao.updateQuantity(existing.id, combined)
        } else {
            cartDao.upsert(
                CartItemEntity(
                    productId = product.id,
                    selectedColor = selectedColor.take(40),
                    selectedSize = selectedSize.take(24),
                    quantity = safeQty
                )
            )
        }
        activityDao.logActivity(
            UserActivityEntity(
                productId = product.id,
                category = product.category,
                actionType = "ADD_TO_CART",
                weight = 4
            )
        )
    }

    suspend fun updateCartQuantity(cartItemId: Long, newQuantity: Int) {
        if (newQuantity <= 0) {
            cartDao.deleteById(cartItemId)
        } else {
            val currentItems = cartDao.getCartItems()
            val item = currentItems.firstOrNull { it.id == cartItemId } ?: return
            val product = productDao.getProductById(item.productId) ?: return
            val clamped = newQuantity.coerceIn(1, product.stockCount.coerceAtLeast(1))
            cartDao.updateQuantity(cartItemId, clamped)
        }
    }

    suspend fun removeCartItem(cartItemId: Long) {
        cartDao.deleteById(cartItemId)
    }

    suspend fun saveCartItemForLater(line: CartLineItem) {
        if (!activityDao.isWishlisted(line.product.id)) {
            activityDao.addToWishlist(WishlistEntity(line.product.id))
        }
        cartDao.deleteById(line.cartItem.id)
    }

    suspend fun submitReview(productId: String, authorName: String, rating: Int, comment: String) {
        val cleanComment = comment.trim().take(500)
        if (cleanComment.isEmpty()) return
        reviewDao.insertReview(
            ProductReviewEntity(
                productId = productId,
                authorName = authorName.trim().take(48).ifBlank { "Verve Member" },
                rating = rating.coerceIn(1, 5),
                comment = cleanComment
            )
        )
    }

    suspend fun reorderOrder(order: OrderEntity): Int {
        val allProducts = productDao.getAllProducts()
        val matched = allProducts.filter { order.itemsSummary.contains(it.name, ignoreCase = true) }
        val toAdd = matched.ifEmpty { listOfNotNull(allProducts.firstOrNull()) }
        toAdd.forEach { prod ->
            val defaultColor = prod.colorsCsv.split(",").firstOrNull()?.trim() ?: "Default"
            val defaultSize = prod.sizesCsv.split(",").firstOrNull()?.trim() ?: "One Size"
            addToCart(prod, defaultColor, defaultSize, 1)
        }
        return toAdd.size
    }

    /**
     * Authoritative checkout calculation: recomputes subtotal, promo discount, and shipping fee
     * strictly from persisted Room product prices and validated promo codes (never trusts client totals).
     */
    suspend fun placeOrder(
        shippingAddress: String,
        deliverySpeed: String,
        promoCode: String,
        paymentMethod: PaymentMethodType,
        cardInput: StripeCardInput,
        useSavedCard: Boolean,
        mobileMoneyInput: MobileMoneyInput?
    ): Result<OrderEntity> {
        val cleanAddress = shippingAddress.trim()
        if (cleanAddress.length < 6 || cleanAddress.length > 240) {
            return Result.failure(IllegalArgumentException("Enter a valid shipping address"))
        }
        val settings = settingsFlow.first()
        val userId = settings.loggedInUserId ?: return Result.failure(SecurityException("Sign in required to place an order"))
        val user = userDao.getUserById(userId) ?: return Result.failure(SecurityException("Account not found"))
        if (user.accountLocked || (user.lockedUntil > System.currentTimeMillis())) {
            return Result.failure(SecurityException("Account is locked by Fraud Shield. Verify account ownership to continue."))
        }
        val cartLines = cartItemsFlow.first()
        if (cartLines.isEmpty()) {
            return Result.failure(IllegalStateException("Your bag is empty"))
        }

        // Verify stock availability and active tenant status for every cart item
        for (line in cartLines) {
            if (line.cartItem.quantity <= 0 || line.cartItem.quantity > line.product.stockCount) {
                return Result.failure(IllegalStateException("Insufficient stock for ${line.product.name}"))
            }
            val tenant = tenantDao.getTenant(line.product.tenantId)
            if (tenant != null && tenant.status != "ACTIVE") {
                return Result.failure(IllegalStateException("Store ${tenant.storeName} is currently suspended"))
            }
        }

        val subtotal = cartLines.sumOf { it.product.price * it.cartItem.quantity }
        val upperPromo = promoCode.trim().uppercase()
        val isLoyalRedeem = upperPromo == "LOYAL10" && user.loyaltyPoints >= 500
        val discountAmount = when {
            isLoyalRedeem -> 10.0.coerceAtMost(subtotal)
            upperPromo == "VERVE15" -> (subtotal * 0.15).coerceIn(0.0, subtotal)
            upperPromo == "WELCOME10" -> (subtotal * 0.10).coerceIn(0.0, subtotal)
            else -> 0.0
        }
        val shippingFee = when (deliverySpeed) {
            "Same-Day Courier" -> 24.0
            "Express Air" -> if (subtotal >= 200.0) 0.0 else 14.0
            else -> 0.0
        }
        val total = (subtotal - discountAmount + shippingFee).coerceAtLeast(1.0)

        val paymentBrand: String
        val paymentLast4: String
        val paymentRefId: String

        when (paymentMethod) {
            PaymentMethodType.STRIPE_CARD -> {
                val res = stripeClient.confirmPaymentIntent(
                    amountUsd = total,
                    input = cardInput,
                    useSavedCard = useSavedCard,
                    savedLast4 = user.defaultCardLast4,
                    savedBrand = user.defaultCardBrand
                )
                if (!res.success) {
                    return Result.failure(IllegalArgumentException(res.errorMessage ?: "Card payment declined"))
                }
                if (!useSavedCard) {
                    userDao.updateDefaultCard(user.id, res.last4, res.brand.displayName)
                }
                paymentBrand = res.brand.displayName
                paymentLast4 = res.last4
                paymentRefId = res.paymentIntentId
            }
            PaymentMethodType.MOBILE_MONEY -> {
                val input = mobileMoneyInput
                    ?: return Result.failure(IllegalArgumentException("Enter Mobile Money details"))
                val res = stripeClient.authorizeMobileMoney(amountUsd = total, input = input)
                if (!res.success) {
                    return Result.failure(IllegalArgumentException(res.errorMessage ?: "Mobile Money authorization failed"))
                }
                paymentBrand = res.provider.displayName
                paymentLast4 = res.maskedPhoneLast4
                paymentRefId = res.referenceId
            }
        }

        // Decrement product inventory safely
        cartLines.forEach { line ->
            val newStock = (line.product.stockCount - line.cartItem.quantity).coerceAtLeast(0)
            productDao.updateStockForTenant(line.product.id, line.product.tenantId, newStock)
        }

        val now = System.currentTimeMillis()
        val recentOrders = allOrdersFlow.first().count {
            it.userId == userId && (now - it.createdAt) <= 10 * 60 * 1000L
        }
        val checkoutFraud = FraudDetectionEngine.evaluateCheckoutOrder(
            orderAmountUsd = total,
            recentOrdersLast10Min = recentOrders,
            ownershipVerified = user.ownershipVerified
        )
        if (checkoutFraud != null) {
            userDao.updateSecurityState(
                userId = user.id,
                attempts = user.failedLoginAttempts,
                lockedUntil = user.lockedUntil,
                accountLocked = user.accountLocked,
                riskScore = checkoutFraud.riskScore
            )
            recordSecurityEvent(
                userId = user.id,
                eventType = checkoutFraud.eventType,
                severity = checkoutFraud.severity,
                riskScore = checkoutFraud.riskScore,
                summary = checkoutFraud.summary,
                resolved = false
            )
            dispatchEmail(
                user.id,
                EmailTemplateEngine.buildFraudAlertEmail(
                    fullName = user.fullName,
                    recipientEmail = user.email,
                    reason = checkoutFraud.summary,
                    riskScore = checkoutFraud.riskScore,
                    deviceFingerprint = deviceFingerprint,
                    accountLocked = false
                )
            )
            if (checkoutFraud.eventType == "VELOCITY_ANOMALY") {
                return Result.failure(SecurityException("High checkout velocity flagged by Fraud Shield. Please wait a few minutes."))
            }
        }

        val orderNum = "VRV-${10000 + secureRandom.nextInt(90000)}"
        val tracking = "1Z999VRV${10000000 + secureRandom.nextInt(90000000)}"
        val eta = when (deliverySpeed) {
            "Same-Day Courier" -> "Today by 8:30 PM"
            "Express Air" -> "Tomorrow by 2:00 PM"
            else -> "In 2–3 business days"
        }
        val primaryTenantId = cartLines.first().product.tenantId
        val summary = cartLines.joinToString(" • ") { "${it.product.name} (${it.cartItem.quantity}x)" }

        val order = OrderEntity(
            orderNumber = orderNum,
            userId = userId,
            tenantId = primaryTenantId,
            totalAmount = total,
            subtotal = subtotal,
            shippingFee = shippingFee,
            discountAmount = discountAmount,
            status = "PLACED",
            approvalStatus = "PENDING_APPROVAL",
            paymentMethod = paymentMethod.name,
            trackingCode = tracking,
            carrier = if (deliverySpeed == "Standard Ground") "Verve Ground" else "Verve Priority Air",
            estimatedDelivery = eta,
            shippingAddress = cleanAddress,
            paymentLast4 = paymentLast4,
            paymentBrand = paymentBrand,
            stripePaymentIntentId = paymentRefId,
            itemsSummary = summary,
            createdAt = now,
            updatedAt = now
        )

        orderDao.insertOrder(order)
        orderDao.insertTimeline(
            listOf(
                OrderTimelineEntity(
                    orderNumber = orderNum,
                    stage = "PLACED",
                    title = if (paymentMethod == PaymentMethodType.MOBILE_MONEY) "Mobile Money Authorized" else "Stripe Payment Authorized",
                    location = "$paymentBrand •••• $paymentLast4",
                    description = "Awaiting platform admin verification before dispatch",
                    timestamp = now,
                    isCompleted = true
                ),
                OrderTimelineEntity(
                    orderNumber = orderNum,
                    stage = "PACKED",
                    title = "Packing at Fulfillment Hub",
                    location = "Newark Automated Depot, NJ",
                    description = "Preparing items for dispatch",
                    timestamp = now,
                    isCompleted = false
                ),
                OrderTimelineEntity(
                    orderNumber = orderNum,
                    stage = "IN_TRANSIT",
                    title = "In Transit",
                    location = "Regional Sorting Facility",
                    description = "Awaiting carrier scan",
                    timestamp = now,
                    isCompleted = false
                ),
                OrderTimelineEntity(
                    orderNumber = orderNum,
                    stage = "OUT_FOR_DELIVERY",
                    title = "Out for Delivery",
                    location = "Local Courier Fleet",
                    description = "Courier dispatch pending",
                    timestamp = now,
                    isCompleted = false
                ),
                OrderTimelineEntity(
                    orderNumber = orderNum,
                    stage = "DELIVERED",
                    title = "Delivered",
                    location = cleanAddress,
                    description = "Delivery confirmation pending",
                    timestamp = now,
                    isCompleted = false
                )
            )
        )

        chatDao.insertMessage(
            SupportMessageEntity(
                orderNumber = orderNum,
                sender = "AGENT",
                message = "Order $orderNum received via $paymentBrand (•••• $paymentLast4). Platform approval is queued and tracking $tracking is active!",
                timestamp = now
            )
        )

        cartLines.forEach { line ->
            activityDao.logActivity(
                UserActivityEntity(
                    productId = line.product.id,
                    category = line.product.category,
                    actionType = "PURCHASE",
                    weight = 5
                )
            )
        }
        cartDao.clearCart()

        // Update member loyalty points (10 pts per $1 spent; deduct 500 if LOYAL10 redeemed)
        val earnedPoints = (total * 10.0).toInt().coerceAtLeast(10)
        val deductedPoints = if (isLoyalRedeem) 500 else 0
        val updatedPoints = (user.loyaltyPoints - deductedPoints + earnedPoints).coerceAtLeast(0)
        userDao.updateLoyaltyPoints(user.id, updatedPoints)

        // Dispatch custom Verve Order Confirmation email & sync order snapshot
        val totalFormatted = formatCurrency(total, settings.currencyCode)
        dispatchEmail(
            user.id,
            EmailTemplateEngine.buildOrderConfirmationEmail(
                fullName = user.fullName,
                recipientEmail = user.email,
                orderNumber = orderNum,
                totalFormatted = totalFormatted,
                itemsSummary = summary,
                paymentBrand = paymentBrand,
                last4 = paymentLast4,
                shippingAddress = cleanAddress
            )
        )
        firestoreSecurity?.syncOrderSnapshot(
            orderNumber = orderNum,
            totalAmount = total,
            currencyCode = settings.currencyCode,
            status = order.status,
            approvalStatus = order.approvalStatus
        )

        if (settings.pushShipmentsEnabled) {
            notifications.sendShipmentNotification(
                title = "Order $orderNum Authorized",
                body = "Paid $totalFormatted via $paymentBrand •••• $paymentLast4 (+$earnedPoints pts)."
            )
        }
        return Result.success(order)
    }

    // --- MULTI-TENANT MERCHANT OPERATIONS (STRICT TENANT OWNERSHIP + QUOTA ENFORCED) ---

    suspend fun createMerchantStoreForCurrentUser(storeName: String): Result<TenantEntity> {
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: return Result.failure(SecurityException("Sign in required"))
        val user = userDao.getUserById(uid) ?: return Result.failure(SecurityException("User not found"))
        val cleanStore = storeName.trim()
        if (cleanStore.length < 3 || cleanStore.length > 48) {
            return Result.failure(IllegalArgumentException("Store name must be 3-48 characters"))
        }
        user.tenantId?.let { existingId ->
            tenantDao.getTenant(existingId)?.let { return Result.success(it) }
        }
        val tenant = provisionInitialTenantForUser(user, cleanStore)
        return Result.success(tenant)
    }

    private suspend fun provisionInitialTenantForUser(user: UserEntity, storeName: String): TenantEntity {
        val tenantId = "tenant_${UUID.randomUUID().toString().take(8)}"
        val slug = storeName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val tenant = TenantEntity(
            id = tenantId,
            ownerUserId = user.id,
            storeName = storeName,
            slug = slug.ifEmpty { tenantId },
            subscriptionTier = StoragePlan.STARTER.tierCode,
            maxSkuSlots = StoragePlan.STARTER.maxSkus,
            maxUnitCapacity = StoragePlan.STARTER.maxUnits,
            monthlyFeeUsd = 0.0,
            status = "ACTIVE"
        )
        tenantDao.upsertTenant(tenant)
        userDao.upsertUser(
            user.copy(
                role = if (user.role == "ADMIN") "ADMIN" else "MERCHANT",
                tenantId = tenantId,
                tier = "STARTER STORE"
            )
        )
        // Initial inventory seeded inside the new tenant's Starter quota (2 SKUs / 18 units out of 5 SKUs / 50 units)
        val initialProducts = listOf(
            ProductEntity(
                id = "prod_${tenantId}_01",
                tenantId = tenantId,
                name = "$storeName Desk Hub",
                brand = storeName,
                category = "Home Tech",
                price = 129.0,
                originalPrice = 159.0,
                rating = 4.8,
                reviewCount = 12,
                stockCount = 10,
                description = "Initial flagship item provisioned with $storeName Starter inventory.",
                highlightsCsv = "Anodized Alloy,USB-C PD,2-Year Warranty",
                colorsCsv = "Obsidian,Silver",
                sizesCsv = "One Size",
                drawableKey = "hero",
                accentHex = 0xFF4F7BFF,
                isFeatured = false,
                tagsCsv = "home,desk,minimal"
            ),
            ProductEntity(
                id = "prod_${tenantId}_02",
                tenantId = tenantId,
                name = "$storeName Edition Earphones",
                brand = storeName,
                category = "Audio",
                price = 165.0,
                originalPrice = null,
                rating = 4.9,
                reviewCount = 8,
                stockCount = 8,
                description = "Custom-tuned wireless acoustic monitors included in your starter store catalog.",
                highlightsCsv = "Hybrid ANC,30h Battery,Lossless Mode",
                colorsCsv = "Matte Black,Slate",
                sizesCsv = "One Size",
                drawableKey = "audio",
                accentHex = 0xFF2EE6A6,
                isFeatured = false,
                tagsCsv = "audio,wireless,anc"
            )
        )
        productDao.insertAll(initialProducts)
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = user.id,
                action = "TENANT_PROVISIONED",
                targetId = tenantId,
                details = "Created store '$storeName' on STARTER plan (5 SKUs / 50 units)"
            )
        )
        return tenant
    }

    suspend fun addMerchantProduct(
        tenantId: String,
        name: String,
        category: String,
        price: Double,
        stockCount: Int,
        description: String
    ): Result<ProductEntity> {
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: return Result.failure(SecurityException("Sign in required"))
        val actor = userDao.getUserById(uid) ?: return Result.failure(SecurityException("User not found"))
        val tenant = tenantDao.getTenant(tenantId) ?: return Result.failure(IllegalArgumentException("Store not found"))

        // Strict RBAC + Tenant Ownership check (prevents cross-tenant IDOR)
        if (actor.role != "ADMIN" && (tenant.ownerUserId != actor.id || actor.tenantId != tenantId)) {
            return Result.failure(SecurityException("Forbidden: you do not own this store"))
        }
        if (tenant.status != "ACTIVE") {
            return Result.failure(IllegalStateException("Store is suspended. Contact platform admin."))
        }
        val cleanName = name.trim()
        if (cleanName.length < 2 || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Product name must be 2-80 characters"))
        }
        if (price <= 0.0 || price > 100_000.0 || price.isNaN()) {
            return Result.failure(IllegalArgumentException("Price must be between $1 and $100,000"))
        }
        if (stockCount <= 0 || stockCount > 10_000) {
            return Result.failure(IllegalArgumentException("Initial stock must be at least 1 unit"))
        }

        // Strict Storage Quota Check
        val existing = productDao.getProductsForTenant(tenantId)
        val usedSkus = existing.size
        val usedUnits = existing.sumOf { it.stockCount }
        if (usedSkus + 1 > tenant.maxSkuSlots) {
            return Result.failure(IllegalStateException("SKU storage limit reached (${tenant.maxSkuSlots} SKUs). Subscribe to upgrade storage."))
        }
        if (usedUnits + stockCount > tenant.maxUnitCapacity) {
            return Result.failure(IllegalStateException("Unit storage limit exceeded (${usedUnits + stockCount}/${tenant.maxUnitCapacity}). Upgrade subscription."))
        }

        val drawableKey = when (category) {
            "Audio" -> "audio"
            "Wearables" -> "watch"
            "Footwear" -> "sneaker"
            else -> "hero"
        }
        val product = ProductEntity(
            id = "prod_${tenantId}_${UUID.randomUUID().toString().take(6)}",
            tenantId = tenantId,
            name = cleanName,
            brand = tenant.storeName,
            category = category,
            price = price,
            originalPrice = null,
            rating = 5.0,
            reviewCount = 1,
            stockCount = stockCount,
            description = description.trim().ifBlank { "Curated product offered by ${tenant.storeName}." },
            highlightsCsv = "Merchant Verified,Warranty Included,Fast Dispatch",
            colorsCsv = "Obsidian,Slate",
            sizesCsv = "One Size",
            drawableKey = drawableKey,
            accentHex = 0xFF4F7BFF,
            isFeatured = false,
            tagsCsv = "${category.lowercase()},merchant,${tenant.slug}"
        )
        productDao.upsertProduct(product)
        return Result.success(product)
    }

    suspend fun restockMerchantProduct(tenantId: String, productId: String, addUnits: Int): Result<Unit> {
        if (addUnits <= 0) return Result.failure(IllegalArgumentException("Restock amount must be positive"))
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: return Result.failure(SecurityException("Sign in required"))
        val actor = userDao.getUserById(uid) ?: return Result.failure(SecurityException("User not found"))
        val tenant = tenantDao.getTenant(tenantId) ?: return Result.failure(IllegalArgumentException("Store not found"))

        if (actor.role != "ADMIN" && (tenant.ownerUserId != actor.id || actor.tenantId != tenantId)) {
            return Result.failure(SecurityException("Forbidden: cross-tenant stock modification blocked"))
        }
        val product = productDao.getProductById(productId) ?: return Result.failure(IllegalArgumentException("Product not found"))
        if (product.tenantId != tenantId) {
            return Result.failure(SecurityException("Forbidden: product belongs to another store"))
        }
        val currentUnits = productDao.getProductsForTenant(tenantId).sumOf { it.stockCount }
        if (currentUnits + addUnits > tenant.maxUnitCapacity) {
            return Result.failure(IllegalStateException("Storage capacity full (${currentUnits + addUnits}/${tenant.maxUnitCapacity}). Upgrade subscription."))
        }
        productDao.updateStockForTenant(productId, tenantId, product.stockCount + addUnits)
        return Result.success(Unit)
    }

    suspend fun subscribeTenantStorage(
        tenantId: String,
        plan: StoragePlan,
        paymentMethod: PaymentMethodType,
        cardInput: StripeCardInput,
        useSavedCard: Boolean,
        mobileMoneyInput: MobileMoneyInput?
    ): Result<TenantEntity> {
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: return Result.failure(SecurityException("Sign in required"))
        val actor = userDao.getUserById(uid) ?: return Result.failure(SecurityException("User not found"))
        val tenant = tenantDao.getTenant(tenantId) ?: return Result.failure(IllegalArgumentException("Store not found"))

        if (actor.role != "ADMIN" && tenant.ownerUserId != actor.id) {
            return Result.failure(SecurityException("Forbidden: cannot modify another store's subscription"))
        }

        if (plan.monthlyPriceUsd > 0.0) {
            when (paymentMethod) {
                PaymentMethodType.STRIPE_CARD -> {
                    val res = stripeClient.confirmPaymentIntent(
                        amountUsd = plan.monthlyPriceUsd,
                        input = cardInput,
                        useSavedCard = useSavedCard,
                        savedLast4 = actor.defaultCardLast4,
                        savedBrand = actor.defaultCardBrand
                    )
                    if (!res.success) return Result.failure(IllegalArgumentException(res.errorMessage ?: "Payment declined"))
                }
                PaymentMethodType.MOBILE_MONEY -> {
                    val input = mobileMoneyInput ?: return Result.failure(IllegalArgumentException("Enter Mobile Money details"))
                    val res = stripeClient.authorizeMobileMoney(plan.monthlyPriceUsd, input)
                    if (!res.success) return Result.failure(IllegalArgumentException(res.errorMessage ?: "Mobile Money declined"))
                }
            }
        }

        tenantDao.updateSubscription(tenantId, plan.tierCode, plan.maxSkus, plan.maxUnits, plan.monthlyPriceUsd)
        userDao.upsertUser(actor.copy(tier = "${plan.tierCode} STORE"))
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = actor.id,
                action = "SUBSCRIPTION_UPGRADED",
                targetId = tenantId,
                details = "Upgraded '${tenant.storeName}' to ${plan.tierCode} (${plan.maxSkus} SKUs / ${plan.maxUnits} units)"
            )
        )
        return Result.success(tenantDao.getTenant(tenantId)!!)
    }

    // --- PLATFORM ADMIN OPERATIONS (STRICT ADMIN RBAC ENFORCED) ---

    private suspend fun requireAdminActor(): UserEntity {
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: throw SecurityException("Authentication required")
        val actor = userDao.getUserById(uid) ?: throw SecurityException("User not found")
        if (actor.role != "ADMIN") {
            throw SecurityException("Admin privileges required for this action")
        }
        return actor
    }

    suspend fun approveTransaction(orderNumber: String): Result<OrderEntity> {
        val admin = runCatching { requireAdminActor() }.getOrElse { return Result.failure(it) }
        val order = orderDao.getOrder(orderNumber) ?: return Result.failure(IllegalArgumentException("Order not found"))
        if (order.approvalStatus == "REFUNDED") {
            return Result.failure(IllegalStateException("Cannot approve a refunded transaction"))
        }
        if (order.approvalStatus == "APPROVED") {
            return Result.success(order)
        }
        val now = System.currentTimeMillis()
        val updated = order.copy(
            approvalStatus = "APPROVED",
            approvedByAdminId = admin.id,
            status = if (order.status == "PLACED") "PACKED" else order.status,
            estimatedDelivery = if (order.estimatedDelivery.contains("Pending")) "Tomorrow, 2:00 PM - 5:00 PM" else order.estimatedDelivery,
            updatedAt = now
        )
        orderDao.updateOrder(updated)
        orderDao.getTimeline(orderNumber).firstOrNull { it.stage == "PACKED" && !it.isCompleted }?.let { stage ->
            orderDao.markStageCompleted(stage.id, now)
        }
        chatDao.insertMessage(
            SupportMessageEntity(
                orderNumber = orderNumber,
                sender = "SYSTEM",
                message = "Admin Approved: Transaction settled & shipment released for fulfillment.",
                timestamp = now
            )
        )
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = admin.id,
                action = "TRANSACTION_APPROVED",
                targetId = orderNumber,
                details = "Approved ${order.paymentBrand} payment of $${"%.2f".format(order.totalAmount)}"
            )
        )
        notifications.sendShipmentNotification(
            title = "Order $orderNumber Approved",
            body = "Your ${order.paymentBrand} payment was verified and fulfillment has started."
        )
        return Result.success(updated)
    }

    suspend fun refundTransaction(orderNumber: String, reason: String): Result<OrderEntity> {
        val admin = runCatching { requireAdminActor() }.getOrElse { return Result.failure(it) }
        val order = orderDao.getOrder(orderNumber) ?: return Result.failure(IllegalArgumentException("Order not found"))

        // Idempotency guard: block double-refunds
        if (order.approvalStatus == "REFUNDED") {
            return Result.failure(IllegalStateException("Transaction $orderNumber was already refunded"))
        }
        val cleanReason = reason.trim().take(200).ifBlank { "Admin platform refund" }
        val now = System.currentTimeMillis()
        val updated = order.copy(
            approvalStatus = "REFUNDED",
            status = "REFUNDED",
            approvedByAdminId = admin.id,
            refundReason = cleanReason,
            refundedAt = now,
            estimatedDelivery = "Refunded",
            updatedAt = now
        )
        orderDao.updateOrder(updated)

        // Restore stock for matched products
        productDao.getAllProducts()
            .filter { order.itemsSummary.contains(it.name, ignoreCase = true) }
            .forEach { prod ->
                productDao.updateStockForTenant(prod.id, prod.tenantId, prod.stockCount + 1)
            }

        chatDao.insertMessage(
            SupportMessageEntity(
                orderNumber = orderNumber,
                sender = "SYSTEM",
                message = "Refund Issued ($${"%.2f".format(order.totalAmount)}): $cleanReason",
                timestamp = now
            )
        )
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = admin.id,
                action = "TRANSACTION_REFUNDED",
                targetId = orderNumber,
                details = "Refunded $${"%.2f".format(order.totalAmount)} to ${order.paymentBrand} •••• ${order.paymentLast4}: $cleanReason"
            )
        )
        notifications.sendShipmentNotification(
            title = "Refund Issued for $orderNumber",
            body = "$${"%.2f".format(order.totalAmount)} returned to ${order.paymentBrand} •••• ${order.paymentLast4}."
        )
        return Result.success(updated)
    }

    suspend fun setTenantStatus(tenantId: String, newStatus: String): Result<Unit> {
        val admin = runCatching { requireAdminActor() }.getOrElse { return Result.failure(it) }
        if (newStatus !in setOf("ACTIVE", "SUSPENDED")) {
            return Result.failure(IllegalArgumentException("Invalid tenant status"))
        }
        val tenant = tenantDao.getTenant(tenantId) ?: return Result.failure(IllegalArgumentException("Tenant not found"))
        tenantDao.updateStatus(tenantId, newStatus)
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = admin.id,
                action = if (newStatus == "SUSPENDED") "TENANT_SUSPENDED" else "TENANT_ACTIVATED",
                targetId = tenantId,
                details = "${tenant.storeName} status set to $newStatus"
            )
        )
        return Result.success(Unit)
    }

    suspend fun advanceShipmentStage(orderNumber: String): String? {
        val order = orderDao.getOrder(orderNumber) ?: return null
        if (order.approvalStatus == "REFUNDED") return "Order refunded"
        if (order.approvalStatus == "PENDING_APPROVAL") return "Awaiting admin transaction approval"
        val timeline = orderDao.getTimeline(orderNumber)
        val nextStage = timeline.firstOrNull { !it.isCompleted } ?: return "Already delivered"
        val now = System.currentTimeMillis()
        orderDao.markStageCompleted(nextStage.id, now)
        orderDao.updateOrder(order.copy(status = nextStage.stage, updatedAt = now))

        chatDao.insertMessage(
            SupportMessageEntity(
                orderNumber = orderNumber,
                sender = "SYSTEM",
                message = "Live Socket Update: ${nextStage.title} — ${nextStage.location}",
                timestamp = now
            )
        )

        val settings = settingsFlow.first()
        if (nextStage.stage in setOf("OUT_FOR_DELIVERY", "DELIVERED")) {
            val owner = userDao.getUserById(order.userId)
            if (owner != null) {
                dispatchEmail(
                    owner.id,
                    EmailTemplateEngine.buildOrderArrivalEmail(
                        fullName = owner.fullName,
                        recipientEmail = owner.email,
                        orderNumber = orderNumber,
                        stageTitle = nextStage.title,
                        location = nextStage.location,
                        itemsSummary = order.itemsSummary
                    )
                )
            }
        }
        if (settings.pushShipmentsEnabled) {
            notifications.sendShipmentNotification(
                title = "Shipment $orderNumber: ${nextStage.title}",
                body = "${nextStage.location} — ${nextStage.description}"
            )
        }
        return nextStage.title
    }

    suspend fun sendSupportMessage(orderNumber: String, text: String) {
        val trimmed = text.trim().take(1000)
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        chatDao.insertMessage(
            SupportMessageEntity(
                orderNumber = orderNumber,
                sender = "USER",
                message = trimmed,
                timestamp = now
            )
        )
        socketClient.sendSupportMessage(orderNumber, trimmed)

        val lower = trimmed.lowercase()
        val reply = when {
            "where" in lower || "track" in lower || "eta" in lower || "when" in lower ->
                "Your package is monitored via live telemetry. Tap 'Sync Update' above to pull the latest courier scan."
            "return" in lower || "refund" in lower || "exchange" in lower ->
                "Refund requests are reviewed by Platform Admin in real time and returned directly to your Stripe card or Mobile Money wallet."
            "address" in lower || "change" in lower ->
                "I've flagged a delivery instruction update for order $orderNumber with local dispatch."
            else ->
                "Got it! I've attached your note to order $orderNumber and our fulfillment concierge is monitoring it live."
        }
        chatDao.insertMessage(
            SupportMessageEntity(
                orderNumber = orderNumber,
                sender = "AGENT",
                message = reply,
                timestamp = now + 450L
            )
        )
    }

    suspend fun login(email: String, password: String): AuthResult {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return AuthResult.Error("No Verve account found for $cleanEmail")
        val now = System.currentTimeMillis()
        if (user.accountLocked || user.lockedUntil > now) {
            return AuthResult.Error("Account locked by Verve Fraud Shield. Verify account ownership via Google Sign-In or OTP.")
        }
        if (!verifyPassword(password, user.passwordHash)) {
            val attempts = user.failedLoginAttempts + 1
            val assessment = FraudDetectionEngine.evaluateLoginFailure(attempts)
            val lockUntil = if (assessment.shouldLockAccount) now + FraudDetectionEngine.LOCKOUT_DURATION_MS else 0L
            userDao.updateSecurityState(
                userId = user.id,
                attempts = attempts,
                lockedUntil = lockUntil,
                accountLocked = assessment.shouldLockAccount,
                riskScore = assessment.riskScore
            )
            recordSecurityEvent(
                userId = user.id,
                eventType = assessment.eventType,
                severity = assessment.severity,
                riskScore = assessment.riskScore,
                summary = assessment.summary,
                resolved = false
            )
            if (assessment.shouldLockAccount || attempts >= 3) {
                dispatchEmail(
                    user.id,
                    EmailTemplateEngine.buildFraudAlertEmail(
                        fullName = user.fullName,
                        recipientEmail = user.email,
                        reason = assessment.summary,
                        riskScore = assessment.riskScore,
                        deviceFingerprint = deviceFingerprint,
                        accountLocked = assessment.shouldLockAccount
                    )
                )
            }
            return AuthResult.Error(
                if (assessment.shouldLockAccount) {
                    "Too many failed attempts. Account locked for 15 minutes and a Fraud Alert email was sent."
                } else {
                    "Incorrect password ($attempts/${FraudDetectionEngine.MAX_FAILED_LOGIN_ATTEMPTS} attempts before lock)."
                }
            )
        }

        val deviceChanged = !user.trustedDeviceFingerprint.isNullOrBlank() &&
            user.trustedDeviceFingerprint != deviceFingerprint
        userDao.updateSecurityState(
            userId = user.id,
            attempts = 0,
            lockedUntil = 0L,
            accountLocked = false,
            riskScore = if (deviceChanged) 40 else 5
        )
        prefs.setLoggedInUserId(user.id)

        val refreshed = userDao.getUserById(user.id) ?: user
        dispatchEmail(
            refreshed.id,
            EmailTemplateEngine.buildSigninEmail(
                fullName = refreshed.fullName,
                recipientEmail = refreshed.email,
                deviceFingerprint = deviceFingerprint,
                ownershipVerified = refreshed.ownershipVerified && !deviceChanged
            )
        )
        recordSecurityEvent(
            userId = refreshed.id,
            eventType = if (deviceChanged) "UNRECOGNIZED_DEVICE" else "SIGNIN_VERIFIED",
            severity = if (deviceChanged) "MEDIUM" else "LOW",
            riskScore = if (deviceChanged) 45 else 5,
            summary = if (deviceChanged) {
                "Sign-in from unrecognized device (${deviceFingerprint.take(12)}); OTP verification suggested."
            } else {
                "Password sign-in verified on trusted device."
            },
            resolved = !deviceChanged
        )
        var otpCode: String? = null
        if (deviceChanged) {
            otpCode = issueOtpChallenge(refreshed, "DEVICE_CHALLENGE", "New Device Ownership Verification")
        }
        return AuthResult.Success(
            user = refreshed,
            requiresOwnershipOtp = deviceChanged,
            demoOtpCode = otpCode,
            challengeReason = if (deviceChanged) "Unrecognized device detected — enter 6-digit code sent to ${refreshed.email}" else null
        )
    }

    suspend fun signUp(
        fullName: String,
        email: String,
        password: String,
        registerAsMerchant: Boolean = false,
        storeName: String = "",
        acceptedLegal: Boolean = false,
        marketingOptIn: Boolean = false
    ): AuthResult {
        val cleanEmail = email.trim().lowercase()
        val cleanName = fullName.trim()
        if (!acceptedLegal) {
            return AuthResult.Error("You must accept the Privacy Policy and Terms of Service to register")
        }
        if (cleanName.length < 2) return AuthResult.Error("Enter your full name")
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return AuthResult.Error("Enter a valid email address")
        }
        if (password.length < 6) return AuthResult.Error("Password must be at least 6 characters")
        if (registerAsMerchant && storeName.trim().length < 3) {
            return AuthResult.Error("Enter a store name (at least 3 characters)")
        }
        if (userDao.getUserByEmail(cleanEmail) != null) {
            return AuthResult.Error("An account already exists with this email")
        }

        val now = System.currentTimeMillis()
        // Security: self-registration NEVER grants ADMIN role; only CUSTOMER or MERCHANT
        val newUser = UserEntity(
            id = "usr_${UUID.randomUUID().toString().take(8)}",
            fullName = cleanName,
            email = cleanEmail,
            passwordHash = hashPassword(password),
            role = if (registerAsMerchant) "MERCHANT" else "CUSTOMER",
            tier = if (registerAsMerchant) "STARTER STORE" else "VERVE MEMBER",
            loyaltyPoints = 250,
            acceptedTermsVersion = LegalPolicies.TERMS_VERSION,
            acceptedPrivacyVersion = LegalPolicies.PRIVACY_VERSION,
            consentAcceptedAt = now,
            marketingOptIn = marketingOptIn,
            emailVerified = false,
            ownershipVerified = false,
            trustedDeviceFingerprint = deviceFingerprint
        )
        userDao.upsertUser(newUser)
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = newUser.id,
                action = "LEGAL_CONSENT_ACCEPTED",
                targetId = newUser.email,
                details = "Accepted Privacy v${LegalPolicies.PRIVACY_VERSION} & Terms v${LegalPolicies.TERMS_VERSION}"
            )
        )
        val finalUser = if (registerAsMerchant) {
            val tenant = provisionInitialTenantForUser(newUser, storeName.trim())
            userDao.getUserById(newUser.id) ?: newUser.copy(tenantId = tenant.id)
        } else {
            newUser
        }
        prefs.setLoggedInUserId(finalUser.id)
        dispatchEmail(
            finalUser.id,
            EmailTemplateEngine.buildSignupEmail(
                fullName = finalUser.fullName,
                recipientEmail = finalUser.email,
                isMerchant = registerAsMerchant,
                storeName = storeName.trim().ifBlank { null },
                ownershipVerified = false
            )
        )
        val otpCode = issueOtpChallenge(finalUser, "SIGNUP_OWNERSHIP", "Email Ownership Verification")
        recordSecurityEvent(
            userId = finalUser.id,
            eventType = "OTP_CHALLENGE",
            severity = "LOW",
            riskScore = 15,
            summary = "New account created; 6-digit ownership OTP sent to ${finalUser.email}.",
            resolved = false
        )
        return AuthResult.Success(
            user = finalUser,
            requiresOwnershipOtp = true,
            demoOtpCode = otpCode,
            challengeReason = "Enter the 6-digit code sent to ${finalUser.email} to confirm ownership."
        )
    }

    suspend fun authenticateWithGoogle(
        identity: VerifiedGoogleIdentity,
        isSignUpMode: Boolean,
        acceptedLegal: Boolean = true,
        registerAsMerchant: Boolean = false,
        storeName: String = "",
        marketingOptIn: Boolean = false
    ): AuthResult {
        val cleanEmail = identity.email.trim().lowercase()
        if (!cleanEmail.contains("@")) {
            return AuthResult.Error("Invalid Google email returned by identity provider")
        }
        val existing = userDao.getUserByEmail(cleanEmail)
        val now = System.currentTimeMillis()

        if (existing != null) {
            val assessment = FraudDetectionEngine.evaluateGoogleOwnership(
                existingGoogleSubjectId = existing.googleSubjectId,
                incomingGoogleSubjectId = identity.googleSubjectId,
                emailVerified = identity.emailVerified,
                trustedDeviceFingerprint = existing.trustedDeviceFingerprint,
                currentDeviceFingerprint = deviceFingerprint
            )
            if (!identity.emailVerified || assessment.eventType == "GOOGLE_SUB_MISMATCH") {
                userDao.updateSecurityState(
                    userId = existing.id,
                    attempts = existing.failedLoginAttempts,
                    lockedUntil = if (assessment.shouldLockAccount) now + FraudDetectionEngine.LOCKOUT_DURATION_MS else existing.lockedUntil,
                    accountLocked = assessment.shouldLockAccount || existing.accountLocked,
                    riskScore = assessment.riskScore
                )
                recordSecurityEvent(
                    userId = existing.id,
                    eventType = assessment.eventType,
                    severity = assessment.severity,
                    riskScore = assessment.riskScore,
                    summary = assessment.summary,
                    resolved = false
                )
                dispatchEmail(
                    existing.id,
                    EmailTemplateEngine.buildFraudAlertEmail(
                        fullName = existing.fullName,
                        recipientEmail = existing.email,
                        reason = assessment.summary,
                        riskScore = assessment.riskScore,
                        deviceFingerprint = deviceFingerprint,
                        accountLocked = assessment.shouldLockAccount
                    )
                )
                return AuthResult.Error("Security block: ${assessment.summary}")
            }

            if (existing.accountLocked || existing.lockedUntil > now) {
                return AuthResult.Error("This account is locked by Fraud Shield. Complete ownership OTP verification to unlock.")
            }

            val needOtp = assessment.requiresOtpChallenge || !existing.ownershipVerified
            userDao.markOwnershipVerified(
                userId = existing.id,
                verified = !needOtp,
                emailVerified = identity.emailVerified,
                deviceFingerprint = if (!needOtp) deviceFingerprint else existing.trustedDeviceFingerprint,
                googleSubjectId = identity.googleSubjectId
            )
            prefs.setLoggedInUserId(existing.id)
            val updated = userDao.getUserById(existing.id) ?: existing
            dispatchEmail(
                updated.id,
                EmailTemplateEngine.buildSigninEmail(
                    fullName = updated.fullName,
                    recipientEmail = updated.email,
                    deviceFingerprint = deviceFingerprint,
                    ownershipVerified = !needOtp
                )
            )
            recordSecurityEvent(
                userId = updated.id,
                eventType = assessment.eventType,
                severity = assessment.severity,
                riskScore = assessment.riskScore,
                summary = assessment.summary,
                resolved = !needOtp
            )
            firestoreSecurity?.syncSecurityProfile(
                email = updated.email,
                googleSubjectId = identity.googleSubjectId,
                emailVerified = identity.emailVerified,
                ownershipVerified = !needOtp,
                deviceFingerprint = deviceFingerprint,
                termsVersion = updated.acceptedTermsVersion,
                privacyVersion = updated.acceptedPrivacyVersion,
                fraudRiskScore = assessment.riskScore,
                accountLocked = false
            )
            val otp = if (needOtp) issueOtpChallenge(updated, "DEVICE_CHALLENGE", "Google Account Ownership Verification") else null
            return AuthResult.Success(
                user = updated,
                requiresOwnershipOtp = needOtp,
                demoOtpCode = otp,
                challengeReason = if (needOtp) assessment.summary else null
            )
        } else {
            if (isSignUpMode && !acceptedLegal) {
                return AuthResult.Error("Please accept the Privacy Policy and Terms of Service before Google Sign-Up")
            }
            if (!identity.emailVerified) {
                return AuthResult.Error("Your Google email must be verified before creating a Verve account.")
            }
            val cleanStore = storeName.trim()
            if (isSignUpMode && registerAsMerchant && cleanStore.length < 3) {
                return AuthResult.Error("Enter a store name (at least 3 characters)")
            }
            val newUser = UserEntity(
                id = "usr_${UUID.randomUUID().toString().take(8)}",
                fullName = identity.displayName.ifBlank { cleanEmail.substringBefore("@") },
                email = cleanEmail,
                passwordHash = hashPassword(UUID.randomUUID().toString()),
                role = if (isSignUpMode && registerAsMerchant) "MERCHANT" else "CUSTOMER",
                tier = if (isSignUpMode && registerAsMerchant) "STARTER STORE" else "VERVE MEMBER",
                loyaltyPoints = 250,
                acceptedTermsVersion = LegalPolicies.TERMS_VERSION,
                acceptedPrivacyVersion = LegalPolicies.PRIVACY_VERSION,
                consentAcceptedAt = now,
                marketingOptIn = marketingOptIn,
                googleSubjectId = identity.googleSubjectId,
                emailVerified = true,
                ownershipVerified = false,
                trustedDeviceFingerprint = deviceFingerprint
            )
            userDao.upsertUser(newUser)
            val finalUser = if (isSignUpMode && registerAsMerchant) {
                val tenant = provisionInitialTenantForUser(newUser, cleanStore)
                userDao.getUserById(newUser.id) ?: newUser.copy(tenantId = tenant.id)
            } else {
                newUser
            }
            prefs.setLoggedInUserId(finalUser.id)
            dispatchEmail(
                finalUser.id,
                EmailTemplateEngine.buildSignupEmail(
                    fullName = finalUser.fullName,
                    recipientEmail = finalUser.email,
                    isMerchant = isSignUpMode && registerAsMerchant,
                    storeName = cleanStore.ifBlank { null },
                    ownershipVerified = false
                )
            )
            val otp = issueOtpChallenge(finalUser, "SIGNUP_OWNERSHIP", "Google Account Ownership Verification")
            recordSecurityEvent(
                userId = finalUser.id,
                eventType = "OTP_CHALLENGE",
                severity = "LOW",
                riskScore = 10,
                summary = "Google Sign-Up linked subject ${identity.googleSubjectId.take(10)}; OTP ownership verification issued.",
                resolved = false
            )
            firestoreSecurity?.syncSecurityProfile(
                email = finalUser.email,
                googleSubjectId = identity.googleSubjectId,
                emailVerified = true,
                ownershipVerified = false,
                deviceFingerprint = deviceFingerprint,
                termsVersion = finalUser.acceptedTermsVersion,
                privacyVersion = finalUser.acceptedPrivacyVersion,
                fraudRiskScore = 0,
                accountLocked = false
            )
            return AuthResult.Success(
                user = finalUser,
                requiresOwnershipOtp = true,
                demoOtpCode = otp,
                challengeReason = "Confirm Google account ownership with the 6-digit code sent to ${finalUser.email}"
            )
        }
    }

    private suspend fun issueOtpChallenge(user: UserEntity, purpose: String, purposeLabel: String): String {
        val code = FraudDetectionEngine.generateSecureOtp()
        val salt = FraudDetectionEngine.generateSaltHex()
        val hash = FraudDetectionEngine.hashOtp(user.email, code, salt)
        val now = System.currentTimeMillis()
        otpChallengeDao.upsertChallenge(
            OtpChallengeEntity(
                email = user.email.trim().lowercase(),
                purpose = purpose,
                codeHash = hash,
                salt = salt,
                expiresAt = now + FraudDetectionEngine.OTP_TTL_MS,
                attempts = 0,
                maxAttempts = FraudDetectionEngine.MAX_FAILED_OTP_ATTEMPTS,
                createdAt = now
            )
        )
        dispatchEmail(
            user.id,
            EmailTemplateEngine.buildOtpEmail(
                fullName = user.fullName,
                recipientEmail = user.email,
                otpCode = code,
                purposeLabel = purposeLabel
            )
        )
        notifications.sendShipmentNotification(
            title = "Verve Security Code: $code",
            body = "Use 6-digit code $code for $purposeLabel (expires in 5m)."
        )
        return code
    }

    suspend fun requestOwnershipOtp(email: String, purpose: String = "SIGNUP_OWNERSHIP"): PasswordResetTokenResult {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return PasswordResetTokenResult(false, message = "No Verve account found for $cleanEmail")
        val code = issueOtpChallenge(user, purpose, "Account Ownership Verification")
        return PasswordResetTokenResult(
            success = true,
            demoCode = code,
            message = "6-digit ownership verification code sent to ${user.email}"
        )
    }

    suspend fun verifyOwnershipOtp(email: String, code: String): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Account not found"))
        val challenge = otpChallengeDao.getChallenge(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("No active verification challenge found. Request a new code."))
        val now = System.currentTimeMillis()
        if (now > challenge.expiresAt) {
            otpChallengeDao.deleteChallenge(cleanEmail)
            return Result.failure(IllegalArgumentException("Verification code expired. Please request a fresh code."))
        }
        val matched = FraudDetectionEngine.verifyOtpConstantTime(
            email = cleanEmail,
            candidateCode = code,
            salt = challenge.salt,
            expectedHash = challenge.codeHash
        )
        if (!matched) {
            val attempts = challenge.attempts + 1
            val assessment = FraudDetectionEngine.evaluateOtpFailure(attempts)
            if (assessment.shouldLockAccount) {
                otpChallengeDao.deleteChallenge(cleanEmail)
                userDao.updateSecurityState(
                    userId = user.id,
                    attempts = attempts,
                    lockedUntil = now + FraudDetectionEngine.LOCKOUT_DURATION_MS,
                    accountLocked = true,
                    riskScore = assessment.riskScore
                )
                dispatchEmail(
                    user.id,
                    EmailTemplateEngine.buildFraudAlertEmail(
                        fullName = user.fullName,
                        recipientEmail = user.email,
                        reason = assessment.summary,
                        riskScore = assessment.riskScore,
                        deviceFingerprint = deviceFingerprint,
                        accountLocked = true
                    )
                )
            } else {
                otpChallengeDao.updateAttempts(cleanEmail, attempts)
            }
            recordSecurityEvent(
                userId = user.id,
                eventType = assessment.eventType,
                severity = assessment.severity,
                riskScore = assessment.riskScore,
                summary = assessment.summary,
                resolved = false
            )
            return Result.failure(
                SecurityException(
                    if (assessment.shouldLockAccount) {
                        "OTP locked after too many invalid attempts. Account flagged for security review."
                    } else {
                        "Incorrect 6-digit code ($attempts/${challenge.maxAttempts} attempts)."
                    }
                )
            )
        }

        otpChallengeDao.deleteChallenge(cleanEmail)
        userDao.markOwnershipVerified(
            userId = user.id,
            verified = true,
            emailVerified = true,
            deviceFingerprint = deviceFingerprint,
            googleSubjectId = user.googleSubjectId
        )
        val verifiedUser = userDao.getUserById(user.id) ?: user.copy(
            ownershipVerified = true,
            emailVerified = true,
            trustedDeviceFingerprint = deviceFingerprint,
            accountLocked = false,
            failedLoginAttempts = 0,
            lockedUntil = 0L
        )
        recordSecurityEvent(
            userId = verifiedUser.id,
            eventType = "SIGNUP_VERIFIED",
            severity = "LOW",
            riskScore = 0,
            summary = "Account ownership confirmed via 6-digit OTP on device ${deviceFingerprint.take(12)}.",
            resolved = true
        )
        firestoreSecurity?.syncSecurityProfile(
            email = verifiedUser.email,
            googleSubjectId = verifiedUser.googleSubjectId ?: verifiedUser.id,
            emailVerified = true,
            ownershipVerified = true,
            deviceFingerprint = deviceFingerprint,
            termsVersion = verifiedUser.acceptedTermsVersion,
            privacyVersion = verifiedUser.acceptedPrivacyVersion,
            fraudRiskScore = 0,
            accountLocked = false
        )
        return Result.success(verifiedUser)
    }

    suspend fun acceptLegalConsent(marketingOptIn: Boolean): Result<Unit> {
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: return Result.success(Unit)
        val now = System.currentTimeMillis()
        userDao.updateLegalConsent(
            userId = uid,
            termsVer = LegalPolicies.TERMS_VERSION,
            privacyVer = LegalPolicies.PRIVACY_VERSION,
            acceptedAt = now,
            marketingOptIn = marketingOptIn
        )
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = uid,
                action = "LEGAL_CONSENT_UPDATED",
                targetId = uid,
                details = "Confirmed Privacy v${LegalPolicies.PRIVACY_VERSION} & Terms v${LegalPolicies.TERMS_VERSION} (marketing=$marketingOptIn)"
            )
        )
        return Result.success(Unit)
    }

    suspend fun requestPasswordReset(email: String): PasswordResetTokenResult {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return PasswordResetTokenResult(false, message = "No account found for $cleanEmail")
        val code = issueOtpChallenge(user, "PASSWORD_RESET", "Password Reset Verification")
        return PasswordResetTokenResult(
            success = true,
            demoCode = code,
            message = "6-digit verification code sent to ${user.email}"
        )
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Account not found"))
        val challenge = otpChallengeDao.getChallenge(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Invalid or expired 6-digit verification code"))
        val now = System.currentTimeMillis()
        if (now > challenge.expiresAt) {
            otpChallengeDao.deleteChallenge(cleanEmail)
            return Result.failure(IllegalArgumentException("Verification code expired"))
        }
        val matched = FraudDetectionEngine.verifyOtpConstantTime(
            email = cleanEmail,
            candidateCode = code,
            salt = challenge.salt,
            expectedHash = challenge.codeHash
        )
        if (!matched) {
            val attempts = challenge.attempts + 1
            if (attempts >= challenge.maxAttempts) {
                otpChallengeDao.deleteChallenge(cleanEmail)
                userDao.updateSecurityState(
                    userId = user.id,
                    attempts = attempts,
                    lockedUntil = now + FraudDetectionEngine.LOCKOUT_DURATION_MS,
                    accountLocked = true,
                    riskScore = 90
                )
            } else {
                otpChallengeDao.updateAttempts(cleanEmail, attempts)
            }
            return Result.failure(IllegalArgumentException("Invalid or expired 6-digit verification code"))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters"))
        }
        val updated = userDao.updatePasswordByEmail(cleanEmail, hashPassword(newPassword))
        if (updated == 0) {
            return Result.failure(IllegalArgumentException("Account not found"))
        }
        userDao.updateSecurityState(user.id, 0, 0L, false, 10)
        otpChallengeDao.deleteChallenge(cleanEmail)
        recordSecurityEvent(
            userId = user.id,
            eventType = "SIGNIN_VERIFIED",
            severity = "LOW",
            riskScore = 10,
            summary = "Password reset completed with OTP verification.",
            resolved = true
        )
        return Result.success(Unit)
    }

    suspend fun markEmailRead(emailId: String) {
        emailOutboxDao.markAsRead(emailId)
        firestoreSecurity?.markEmailRead(emailId)
    }

    suspend fun resolveSecurityEvent(eventId: String) {
        securityEventDao.markResolved(eventId)
    }

    suspend fun lockCurrentAccountEmergency(): Result<Unit> {
        val settings = settingsFlow.first()
        val uid = settings.loggedInUserId ?: return Result.failure(SecurityException("Not signed in"))
        val user = userDao.getUserById(uid) ?: return Result.failure(SecurityException("User not found"))
        userDao.updateSecurityState(
            userId = uid,
            attempts = user.failedLoginAttempts,
            lockedUntil = System.currentTimeMillis() + FraudDetectionEngine.LOCKOUT_DURATION_MS,
            accountLocked = true,
            riskScore = 95
        )
        recordSecurityEvent(
            userId = uid,
            eventType = "ACCOUNT_LOCKED",
            severity = "CRITICAL",
            riskScore = 95,
            summary = "User triggered emergency account lock from Verve Security Center.",
            resolved = false
        )
        dispatchEmail(
            uid,
            EmailTemplateEngine.buildFraudAlertEmail(
                fullName = user.fullName,
                recipientEmail = user.email,
                reason = "Emergency self-lock activated on device ${deviceFingerprint.take(12)}.",
                riskScore = 95,
                deviceFingerprint = deviceFingerprint,
                accountLocked = true
            )
        )
        return Result.success(Unit)
    }

    suspend fun adminUnlockUser(targetUserId: String): Result<Unit> {
        val admin = runCatching { requireAdminActor() }.getOrElse { return Result.failure(it) }
        val target = userDao.getUserById(targetUserId) ?: return Result.failure(IllegalArgumentException("User not found"))
        userDao.updateSecurityState(
            userId = target.id,
            attempts = 0,
            lockedUntil = 0L,
            accountLocked = false,
            riskScore = 10
        )
        auditLogDao.insert(
            AuditLogEntity(
                actorUserId = admin.id,
                action = "FRAUD_LOCK_CLEARED",
                targetId = target.email,
                details = "Admin cleared fraud lock for ${target.email}"
            )
        )
        recordSecurityEvent(
            userId = target.id,
            eventType = "SIGNIN_VERIFIED",
            severity = "LOW",
            riskScore = 10,
            summary = "Fraud lock cleared by Platform Admin (${admin.email}).",
            resolved = true
        )
        return Result.success(Unit)
    }

    suspend fun updateShippingAddress(userId: String, address: String, cityZip: String, phone: String) {
        userDao.updateAddress(userId, address.trim().take(120), cityZip.trim().take(80), phone.trim().take(24))
    }

    suspend fun signOut() {
        prefs.setLoggedInUserId(null)
    }

    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)
    suspend fun setPushShipments(enabled: Boolean) = prefs.setPushShipmentsEnabled(enabled)
    suspend fun setPriceDrops(enabled: Boolean) = prefs.setPriceDropAlertsEnabled(enabled)
    suspend fun setBiometricCheckout(enabled: Boolean) = prefs.setBiometricCheckoutEnabled(enabled)
    suspend fun setPersonalizedRecommendations(enabled: Boolean) = prefs.setPersonalizedRecommendationsEnabled(enabled)
    suspend fun setCurrency(code: String) = prefs.setCurrencyCode(code)

    fun connectTelemetry(baseUrl: String) {
        val wsUrl = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        socketClient.connect("$wsUrl/ws/tracking") {}
    }

    companion object {
        private val secureRandom = SecureRandom()
        private const val PBKDF2_ITERATIONS = 120_000

        fun hashPassword(raw: String): String {
            val salt = ByteArray(16)
            secureRandom.nextBytes(salt)
            val hash = pbkdf2(raw, salt, PBKDF2_ITERATIONS)
            return "pbkdf2\$$PBKDF2_ITERATIONS\$${salt.toHex()}\$${hash.toHex()}"
        }

        fun verifyPassword(raw: String, stored: String): Boolean {
            return when {
                stored.startsWith("pbkdf2$") -> {
                    val parts = stored.split("$")
                    if (parts.size != 4) return false
                    val iterations = parts[1].toIntOrNull() ?: return false
                    val salt = parts[2].hexToBytes() ?: return false
                    val expected = parts[3].hexToBytes() ?: return false
                    val actual = pbkdf2(raw, salt, iterations)
                    MessageDigest.isEqual(expected, actual)
                }
                stored.contains(":") -> {
                    val parts = stored.split(":")
                    if (parts.size != 2) return false
                    val salt = parts[0].hexToBytes() ?: return false
                    val expected = parts[1].hexToBytes() ?: return false
                    val actual = pbkdf2(raw, salt, 65_536)
                    MessageDigest.isEqual(expected, actual)
                }
                else -> {
                    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
                    val legacyHex = digest.joinToString("") { "%02x".format(it) }
                    MessageDigest.isEqual(legacyHex.toByteArray(), stored.toByteArray())
                }
            }
        }

        private fun pbkdf2(raw: String, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(raw.toCharArray(), salt, iterations, 256)
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        }

        private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

        private fun String.hexToBytes(): ByteArray? {
            if (length % 2 != 0) return null
            return runCatching {
                chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            }.getOrNull()
        }
    }
}
