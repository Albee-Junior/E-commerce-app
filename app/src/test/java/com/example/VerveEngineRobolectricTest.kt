package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesManager
import com.example.data.local.SeedCatalog
import com.example.data.local.UserActivityEntity
import com.example.data.local.VerveDatabase
import com.example.data.remote.CardBrand
import com.example.data.remote.MobileMoneyInput
import com.example.data.remote.MobileMoneyProvider
import com.example.data.remote.StripeCardInput
import com.example.data.remote.StripePaymentClient
import com.example.data.remote.TrackingSocketClient
import com.example.data.repository.AuthResult
import com.example.data.repository.PaymentMethodType
import com.example.data.repository.StoragePlan
import com.example.data.repository.VerveRepository
import com.example.domain.NotificationHelper
import com.example.domain.RecommendationEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VerveEngineRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: VerveDatabase
    private lateinit var repository: VerveRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val prefs = PreferencesManager(context)
        runBlocking { prefs.setLoggedInUserId("user_demo_01") }
        db = Room.inMemoryDatabaseBuilder(context, VerveDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = VerveRepository(
            db = db,
            prefs = prefs,
            stripeClient = StripePaymentClient(),
            socketClient = TrackingSocketClient(),
            notifications = NotificationHelper(context)
        )
    }

    @After
    fun tearDown() {
        runBlocking { PreferencesManager(context).setLoggedInUserId("user_demo_01") }
        db.close()
    }

    @Test
    fun `recommendation engine prioritizes user affinity and complements`() {
        val activities = listOf(
            UserActivityEntity(productId = "prod_aura_anc", category = "Audio", actionType = "VIEW", weight = 2),
            UserActivityEntity(productId = "prod_pulse_buds", category = "Audio", actionType = "FAVORITE", weight = 3)
        )
        val ranked = RecommendationEngine.rankPersonalized(
            products = SeedCatalog.products,
            activities = activities,
            cartProductIds = setOf("prod_aura_anc")
        )
        assertTrue(ranked.isNotEmpty())
        assertEquals("Audio", ranked.first().product.category)
        assertTrue(ranked.first().matchScore in 76..99)
    }

    @Test
    fun `stripe and mobile money clients validate inputs and reject malformed payloads`() = runTest {
        val client = StripePaymentClient()
        assertEquals(CardBrand.VISA, client.detectBrand("4242424242424242"))
        assertEquals(CardBrand.MASTERCARD, client.detectBrand("5555555555554444"))
        assertEquals(CardBrand.AMEX, client.detectBrand("378282246310005"))
        assertTrue(client.isValidLuhn("4242424242424242"))
        assertFalse(client.isValidLuhn("4242424242424241"))

        val stripeResult = client.confirmPaymentIntent(
            amountUsd = 349.0,
            input = StripeCardInput("Alex Morgan", "4242 4242 4242 4242", "12/28", "424"),
            useSavedCard = false
        )
        assertTrue(stripeResult.success)
        assertEquals("4242", stripeResult.last4)

        val badMomo = client.authorizeMobileMoney(
            amountUsd = 100.0,
            input = MobileMoneyInput(MobileMoneyProvider.MTN_MOMO, "123", "1")
        )
        assertFalse(badMomo.success)

        val goodMomo = client.authorizeMobileMoney(
            amountUsd = 100.0,
            input = MobileMoneyInput(MobileMoneyProvider.MTN_MOMO, "024 882 9910", "2468")
        )
        assertTrue(goodMomo.success)
        assertEquals("9910", goodMomo.maskedPhoneLast4)
        assertTrue(goodMomo.referenceId.startsWith("momo_"))
    }

    @Test
    fun `auth signup login password reset mobile money checkout and admin approval flow`() = runTest {
        repository.ensureSeeded()

        val signUp = repository.signUp(
            fullName = "Jordan Lee",
            email = "jordan@verve.shop",
            password = "Secure99!",
            acceptedLegal = true
        )
        assertTrue(signUp is AuthResult.Success)
        val login = repository.login("jordan@verve.shop", "Secure99!")
        assertTrue(login is AuthResult.Success)

        val tokenRes = repository.requestPasswordReset("jordan@verve.shop")
        assertTrue(tokenRes.success)
        val resetRes = repository.resetPassword("jordan@verve.shop", tokenRes.demoCode!!, "NewPass2026!")
        assertTrue(resetRes.isSuccess)
        assertTrue(repository.login("jordan@verve.shop", "NewPass2026!") is AuthResult.Success)

        // Add item and checkout via Mobile Money
        val aura = SeedCatalog.products.first { it.id == "prod_aura_anc" }
        repository.addToCart(aura, "Obsidian", "One Size", 1)

        val orderResult = repository.placeOrder(
            shippingAddress = "418 Mercer St, New York, NY 10013",
            deliverySpeed = "Express Air",
            promoCode = "VERVE15",
            paymentMethod = PaymentMethodType.MOBILE_MONEY,
            cardInput = StripeCardInput("", "", "", ""),
            useSavedCard = false,
            mobileMoneyInput = MobileMoneyInput(MobileMoneyProvider.MTN_MOMO, "024 882 9910", "2468")
        )
        assertTrue(orderResult.isSuccess)
        val order = orderResult.getOrThrow()
        assertEquals("PENDING_APPROVAL", order.approvalStatus)
        assertEquals("MTN MoMo", order.paymentBrand)
        assertEquals(296.65, order.totalAmount, 0.01)

        // Cannot advance shipment before Admin approval
        assertEquals("Awaiting admin transaction approval", repository.advanceShipmentStage(order.orderNumber))

        // Admin logs in, approves, and later refunds
        assertTrue(repository.login("admin@verve.shop", "VerveAdmin2026!") is AuthResult.Success)
        val approved = repository.approveTransaction(order.orderNumber)
        assertTrue(approved.isSuccess)
        assertEquals("APPROVED", approved.getOrThrow().approvalStatus)
        assertEquals("PACKED", approved.getOrThrow().status)

        val refunded = repository.refundTransaction(order.orderNumber, "Damaged box")
        assertTrue(refunded.isSuccess)
        assertEquals("REFUNDED", refunded.getOrThrow().approvalStatus)
    }

    @Test
    fun `multi tenant merchant onboarding starter inventory quota cap and storage subscription upgrade`() = runTest {
        repository.ensureSeeded()
        val merchantRes = repository.signUp(
            fullName = "Kai Tanaka",
            email = "kai@studiok.shop",
            password = "MerchantPass99!",
            registerAsMerchant = true,
            storeName = "Atelier Kai",
            acceptedLegal = true
        )
        assertTrue(merchantRes is AuthResult.Success)
        val merchant = (merchantRes as AuthResult.Success).user
        assertEquals("MERCHANT", merchant.role)
        val tenantId = merchant.tenantId!!

        // Starter store starts with 2 SKUs / 18 units (limit: 5 SKUs / 50 units)
        val initialProducts = db.productDao().getProductsForTenant(tenantId)
        assertEquals(2, initialProducts.size)

        // Add 3 more SKUs -> reaches Starter 5-SKU cap
        for (i in 3..5) {
            val res = repository.addMerchantProduct(tenantId, "Kai Lamp $i", "Home Tech", 99.0, 4, "Minimal lamp")
            assertTrue(res.isSuccess)
        }

        // 6th SKU must be blocked by Starter storage quota
        val quotaBlocked = repository.addMerchantProduct(tenantId, "Overflow Item", "Audio", 59.0, 2, "Should fail")
        assertTrue(quotaBlocked.isFailure)

        // Upgrade via Mobile Money subscription to Growth Pro (25 SKUs / 500 units)
        val subRes = repository.subscribeTenantStorage(
            tenantId = tenantId,
            plan = StoragePlan.PRO,
            paymentMethod = PaymentMethodType.MOBILE_MONEY,
            cardInput = StripeCardInput("", "", "", ""),
            useSavedCard = false,
            mobileMoneyInput = MobileMoneyInput(MobileMoneyProvider.TELECEL_CASH, "020 555 1234", "4321")
        )
        assertTrue(subRes.isSuccess)
        assertEquals(25, subRes.getOrThrow().maxSkuSlots)

        // 6th SKU now succeeds
        val afterUpgrade = repository.addMerchantProduct(tenantId, "Studio Monitor", "Audio", 349.0, 5, "Unlocked")
        assertTrue(afterUpgrade.isSuccess)
    }

    @Test
    fun `security audit poc checks prevent rbac bypass cross tenant idor double refund and json injection`() = runTest {
        repository.ensureSeeded()

        // PoC 1: Self-signup cannot create an ADMIN account
        val signup = repository.signUp(
            fullName = "Attacker",
            email = "attacker@evil.test",
            password = "Attack2026!",
            registerAsMerchant = false,
            acceptedLegal = true
        )
        assertTrue(signup is AuthResult.Success)
        assertNotEquals("ADMIN", (signup as AuthResult.Success).user.role)
        assertEquals("CUSTOMER", signup.user.role)

        // PoC 2: Non-admin (Customer / Merchant) calling admin endpoints fails with SecurityException
        val unauthApprove = repository.approveTransaction("VRV-88509")
        assertTrue(unauthApprove.isFailure)
        assertTrue(unauthApprove.exceptionOrNull() is SecurityException)

        val unauthRefund = repository.refundTransaction("VRV-88412", "Free refund exploit")
        assertTrue(unauthRefund.isFailure)
        assertTrue(unauthRefund.exceptionOrNull() is SecurityException)

        val unauthSuspend = repository.setTenantStatus("tenant_studio_kuro", "SUSPENDED")
        assertTrue(unauthSuspend.isFailure)
        assertTrue(unauthSuspend.exceptionOrNull() is SecurityException)

        // PoC 3: Cross-tenant IDOR attack (Merchant A attempting to add/restock SKU in Merchant B's tenant)
        repository.signUp(
            fullName = "Rival Merchant",
            email = "rival@store.test",
            password = "RivalPass99!",
            registerAsMerchant = true,
            storeName = "Rival Store",
            acceptedLegal = true
        )
        val idorAdd = repository.addMerchantProduct("tenant_studio_kuro", "Malicious SKU", "Audio", 1.0, 1, "IDOR")
        assertTrue(idorAdd.isFailure)
        assertTrue(idorAdd.exceptionOrNull() is SecurityException)

        val kuroProd = db.productDao().getProductsForTenant("tenant_studio_kuro").first()
        val idorRestock = repository.restockMerchantProduct("tenant_studio_kuro", kuroProd.id, 10)
        assertTrue(idorRestock.isFailure)
        assertTrue(idorRestock.exceptionOrNull() is SecurityException)

        // PoC 4: Double-refund attack blocked by idempotency guard
        assertTrue(repository.login("admin@verve.shop", "VerveAdmin2026!") is AuthResult.Success)
        assertTrue(repository.refundTransaction("VRV-88412", "First valid refund").isSuccess)
        val secondRefund = repository.refundTransaction("VRV-88412", "Duplicate refund exploit")
        assertTrue(secondRefund.isFailure)

        // PoC 5: Cart negative quantity clamping & unknown promo cannot produce $0 order
        val item = SeedCatalog.products.first()
        repository.addToCart(item, "Obsidian", "One Size", -99)
        val line = repository.cartItemsFlow.first().first()
        assertEquals(1, line.cartItem.quantity)

        val tamperedCheckout = repository.placeOrder(
            shippingAddress = "418 Mercer St, New York, NY 10013",
            deliverySpeed = "Express Air",
            promoCode = "FREE100",
            paymentMethod = PaymentMethodType.STRIPE_CARD,
            cardInput = StripeCardInput("", "", "", ""),
            useSavedCard = true,
            mobileMoneyInput = null
        )
        assertTrue(tamperedCheckout.isSuccess)
        assertEquals(item.price, tamperedCheckout.getOrThrow().totalAmount, 0.01)

        // PoC 6: WebSocket JSON injection & insecure ws:// remote host rejection
        val socketClient = TrackingSocketClient()
        val payload = socketClient.buildSupportPayload("VRV-88412", """hello","admin":true,"x":"""")!!
        val parsed = org.json.JSONObject(payload)
        assertEquals("support_chat", parsed.getString("type"))
        assertFalse(parsed.has("admin"))

        socketClient.connect("ws://remote.verve.shop/ws/tracking") {}
        assertEquals(
            com.example.data.remote.SocketConnectionState.LOCAL_FALLBACK,
            socketClient.connectionState.value
        )
    }

    @Test
    fun `signup enforces privacy policy and terms acceptance and saves consent preferences`() = runTest {
        repository.ensureSeeded()

        val blocked = repository.signUp(
            fullName = "Taylor Reed",
            email = "taylor@verve.shop",
            password = "Taylor2026!",
            acceptedLegal = false
        )
        assertTrue(blocked is AuthResult.Error)

        val accepted = repository.signUp(
            fullName = "Taylor Reed",
            email = "taylor@verve.shop",
            password = "Taylor2026!",
            acceptedLegal = true,
            marketingOptIn = true
        )
        assertTrue(accepted is AuthResult.Success)
        val user = (accepted as AuthResult.Success).user
        assertEquals("2026.1", user.acceptedTermsVersion)
        assertEquals("2026.1", user.acceptedPrivacyVersion)
        assertTrue(user.marketingOptIn)
        assertEquals(250, user.loyaltyPoints)

        val consentUpdate = repository.acceptLegalConsent(marketingOptIn = false)
        assertTrue(consentUpdate.isSuccess)
        val updatedUser = db.userDao().getUserById(user.id)!!
        assertFalse(updatedUser.marketingOptIn)
    }

    @Test
    fun `loyalty points redeem LOYAL10 for $10 off and earn points after checkout`() = runTest {
        repository.ensureSeeded()
        assertTrue(repository.login("alex.morgan@verve.shop", "Verve2026!") is AuthResult.Success)
        val uid = repository.settingsFlow.first().loggedInUserId!!
        val demoBefore = db.userDao().getUserById(uid)!!
        assertEquals(650, demoBefore.loyaltyPoints)

        val lamp = SeedCatalog.products.first { it.id == "prod_aura_anc" }
        repository.addToCart(lamp, "Obsidian", "One Size", 1)

        val orderRes = repository.placeOrder(
            shippingAddress = "418 Mercer St, New York, NY 10013",
            deliverySpeed = "Express Air",
            promoCode = "LOYAL10",
            paymentMethod = PaymentMethodType.STRIPE_CARD,
            cardInput = StripeCardInput("", "", "", ""),
            useSavedCard = true,
            mobileMoneyInput = null
        )
        assertTrue(orderRes.isSuccess)
        val order = orderRes.getOrThrow()
        assertEquals(10.0, order.discountAmount, 0.01)
        assertEquals(lamp.price - 10.0, order.totalAmount, 0.01)

        val demoAfter = db.userDao().getUserById(demoBefore.id)!!
        val expectedEarned = (order.totalAmount * 10.0).toInt()
        assertEquals(650 - 500 + expectedEarned, demoAfter.loyaltyPoints)
    }

    @Test
    fun `currency formatter converts prices to Ghanaian Cedis (GHS)`() {
        assertEquals("GH₵1550", com.example.ui.components.formatCurrency(100.0, "GHS"))
        assertEquals("GH₵162.75", com.example.ui.components.formatCurrency(10.5, "GHS"))
    }

    @Test
    fun `google ownership verification custom emails across all 6 events and fraud lockouts work`() = runTest {
        repository.ensureSeeded()

        // 1. Google Sign-Up dispatches SIGNUP + OTP emails and requires 6-digit ownership confirmation
        val googleIdentity = com.example.security.VerifiedGoogleIdentity(
            firebaseUid = "fb_uid_ama_01",
            email = "ama.mensah@gmail.com",
            displayName = "<script>Ama</script> Mensah",
            emailVerified = true,
            googleSubjectId = "google_sub_ama_991"
        )
        val gSignup = repository.authenticateWithGoogle(
            identity = googleIdentity,
            isSignUpMode = true,
            acceptedLegal = true
        )
        assertTrue(gSignup is AuthResult.Success)
        val gRes = gSignup as AuthResult.Success
        assertTrue(gRes.requiresOwnershipOtp)
        assertFalse(gRes.user.ownershipVerified)
        assertTrue(gRes.demoOtpCode != null && gRes.demoOtpCode!!.length == 6)

        // HTML injection check in custom email engine
        val emailsAfterSignup = repository.observeEmailsForUser(gRes.user.id).first()
        assertTrue(emailsAfterSignup.any { it.category == "SIGNUP" })
        assertTrue(emailsAfterSignup.any { it.category == "OTP" })
        val signupEmail = emailsAfterSignup.first { it.category == "SIGNUP" }
        assertFalse(signupEmail.bodyHtml.contains("<script>Ama</script>"))
        assertTrue(signupEmail.bodyHtml.contains("&lt;script&gt;Ama&lt;/script&gt;"))

        // Verify ownership with OTP
        val verified = repository.verifyOwnershipOtp("ama.mensah@gmail.com", gRes.demoOtpCode!!)
        assertTrue(verified.isSuccess)
        assertTrue(verified.getOrThrow().ownershipVerified)

        // 2. Place order -> ORDER_CONFIRMATION email; Admin approve + advance to OUT_FOR_DELIVERY -> ORDER_ARRIVAL email
        val aura = SeedCatalog.products.first { it.id == "prod_aura_anc" }
        repository.addToCart(aura, "Obsidian", "One Size", 1)
        val orderRes = repository.placeOrder(
            shippingAddress = "12 Independence Ave, Accra",
            deliverySpeed = "Express Air",
            promoCode = "",
            paymentMethod = PaymentMethodType.STRIPE_CARD,
            cardInput = StripeCardInput("", "", "", ""),
            useSavedCard = true,
            mobileMoneyInput = null
        )
        assertTrue(orderRes.isSuccess)
        val order = orderRes.getOrThrow()

        val afterOrderEmails = repository.observeEmailsForUser(gRes.user.id).first()
        assertTrue(afterOrderEmails.any { it.category == "ORDER_CONFIRMATION" })

        assertTrue(repository.login("admin@verve.shop", "VerveAdmin2026!") is AuthResult.Success)
        assertTrue(repository.approveTransaction(order.orderNumber).isSuccess)
        repository.advanceShipmentStage(order.orderNumber) // IN_TRANSIT
        repository.advanceShipmentStage(order.orderNumber) // OUT_FOR_DELIVERY -> ORDER_ARRIVAL email
        val afterArrivalEmails = repository.observeEmailsForUser(gRes.user.id).first()
        assertTrue(afterArrivalEmails.any { it.category == "ORDER_ARRIVAL" })

        // 3. Google Subject Mismatch spoofing attack locks account and sends FRAUD_ALERT email
        val spoofedGoogle = googleIdentity.copy(googleSubjectId = "evil_attacker_sub_000")
        val spoofAttempt = repository.authenticateWithGoogle(spoofedGoogle, isSignUpMode = false)
        assertTrue(spoofAttempt is AuthResult.Error)
        val lockedAma = db.userDao().getUserById(gRes.user.id)!!
        assertTrue(lockedAma.accountLocked)
        val fraudEmails = repository.observeEmailsForUser(gRes.user.id).first()
        assertTrue(fraudEmails.any { it.category == "FRAUD_ALERT" })

        // 4. Non-admin cannot unlock fraud lock; Admin can unlock
        repository.login("alex.morgan@verve.shop", "Verve2026!")
        assertTrue(repository.adminUnlockUser(gRes.user.id).isFailure)
        repository.login("admin@verve.shop", "VerveAdmin2026!")
        assertTrue(repository.adminUnlockUser(gRes.user.id).isSuccess)
        assertFalse(db.userDao().getUserById(gRes.user.id)!!.accountLocked)

        // 5. Brute-force password attack (>= 5 failures) triggers account lock
        for (i in 1..5) {
            val bad = repository.login("ama.mensah@gmail.com", "WrongPass$i")
            assertTrue(bad is AuthResult.Error)
        }
        assertTrue(db.userDao().getUserById(gRes.user.id)!!.accountLocked)
    }
}
