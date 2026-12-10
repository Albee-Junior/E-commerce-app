package com.example.data.local

data class PolicySection(
    val title: String,
    val body: String
)

object LegalPolicies {
    const val TERMS_VERSION = "2026.1"
    const val PRIVACY_VERSION = "2026.1"
    const val EFFECTIVE_DATE = "December 10, 2026"

    val privacySections = listOf(
        PolicySection(
            title = "1. Information We Collect",
            body = "Verve collects the account details you provide during registration (name, email address, shipping address, and storefront name if registering as a Merchant), order history, tokenized payment metadata (last 4 card digits or Mobile Money wallet suffix—never raw card numbers or PINs), and in-app browsing activity used to personalize product recommendations."
        ),
        PolicySection(
            title = "2. Multi-Tenant Storefront Data",
            body = "When you purchase from an independent Merchant Store on Verve, your shipping destination and order items are shared only with that fulfilling store and platform settlement administrators. Merchants cannot view your credentials, saved payment vault tokens, or purchases from other storefronts."
        ),
        PolicySection(
            title = "3. Payments & Settlement Security",
            body = "Card transactions are tokenized through Stripe TLS gateways and Mobile Money authorizations require per-transaction OTP/PIN confirmation. Platform administrators verify pending settlements before shipment release and maintain immutable audit logs for refunds and dispute resolution."
        ),
        PolicySection(
            title = "4. Your Privacy Controls & Data Rights",
            body = "You may update your delivery address, opt in or out of marketing notifications, toggle personalized recommendations, or review accepted policy versions at any time inside Settings and Profile."
        )
    )

    val termsSections = listOf(
        PolicySection(
            title = "1. Acceptance of Terms",
            body = "By creating a Verve account or launching a merchant storefront, you agree to be bound by these Terms of Service and our Privacy Policy (v$TERMS_VERSION). Accounts cannot be registered without explicit acceptance of both policies."
        ),
        PolicySection(
            title = "2. Orders, Approvals & Refunds",
            body = "All orders placed via Stripe Card or Mobile Money enter a PENDING_APPROVAL verification state prior to carrier dispatch. Platform Administrators may approve eligible transactions or issue full refunds—automatically restoring product inventory—in cases of cancellation, stock discrepancy, or payment dispute."
        ),
        PolicySection(
            title = "3. Merchant Storefronts & Storage Subscriptions",
            body = "Registered Merchants receive a Starter workspace (5 SKU slots / 50 unit capacity) and may subscribe to Growth Pro (25 SKUs / 500 units) or Enterprise Scale (100 SKUs / 5,000 units) tiers. Merchants are responsible for accurate stock counts, authentic product descriptions, and timely fulfillment. Violating stores may be suspended by Platform Admin."
        ),
        PolicySection(
            title = "4. Loyalty Rewards & Promotional Codes",
            body = "Verve members earn 10 loyalty points per $1 USD spent on completed orders. Points have no cash value outside Verve checkout redemptions and may be revoked if the underlying order is refunded."
        )
    )
}
