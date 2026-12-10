package com.example.ui.navigation

object VerveRoutes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val PRODUCT_DETAIL = "product_detail/{productId}"
    const val CART = "cart"
    const val CHECKOUT = "checkout"
    const val ORDER_TRACKING = "order_tracking?orderNumber={orderNumber}"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val WISHLIST = "wishlist"
    const val MERCHANT_DASHBOARD = "merchant_dashboard"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val FORGOT_PASSWORD = "forgot_password"
    const val PASSWORD_RESET = "password_reset"
    const val LEGAL = "legal?tab={tab}"
    const val EMAIL_INBOX = "email_inbox"
    const val OTP_VERIFICATION = "otp_verification?email={email}&purpose={purpose}"

    fun productDetail(productId: String) = "product_detail/$productId"
    fun orderTracking(orderNumber: String? = null): String =
        if (orderNumber.isNullOrBlank()) "order_tracking" else "order_tracking?orderNumber=$orderNumber"
    fun legal(tab: String = "privacy"): String = "legal?tab=$tab"
    fun otpVerification(email: String, purpose: String = "SIGNUP_OWNERSHIP"): String =
        "otp_verification?email=${android.net.Uri.encode(email)}&purpose=${android.net.Uri.encode(purpose)}"
}
