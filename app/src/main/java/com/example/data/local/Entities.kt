package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val role: String = "CUSTOMER", // CUSTOMER, MERCHANT, ADMIN
    val tenantId: String? = null,
    val tier: String = "VERVE BLACK",
    val loyaltyPoints: Int = 650,
    val acceptedTermsVersion: String = LegalPolicies.TERMS_VERSION,
    val acceptedPrivacyVersion: String = LegalPolicies.PRIVACY_VERSION,
    val consentAcceptedAt: Long = System.currentTimeMillis(),
    val marketingOptIn: Boolean = false,
    val savedAddress: String = "418 Mercer St, Apt 6B",
    val savedCityZip: String = "New York, NY 10013",
    val phone: String = "+1 (212) 555-0194",
    val defaultCardLast4: String = "4242",
    val defaultCardBrand: String = "Visa",
    val googleSubjectId: String? = null,
    val emailVerified: Boolean = false,
    val ownershipVerified: Boolean = false,
    val trustedDeviceFingerprint: String? = null,
    val fraudRiskScore: Int = 0,
    val accountLocked: Boolean = false,
    val failedLoginAttempts: Int = 0,
    val lockedUntil: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
    val storeName: String,
    val slug: String,
    val subscriptionTier: String = "STARTER", // STARTER, PRO, ENTERPRISE
    val maxSkuSlots: Int = 5,
    val maxUnitCapacity: Int = 50,
    val monthlyFeeUsd: Double = 0.0,
    val status: String = "ACTIVE", // ACTIVE, SUSPENDED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val tenantId: String = "tenant_verve_flagship",
    val name: String,
    val brand: String,
    val category: String,
    val price: Double,
    val originalPrice: Double?,
    val rating: Double,
    val reviewCount: Int,
    val stockCount: Int,
    val description: String,
    val highlightsCsv: String,
    val colorsCsv: String,
    val sizesCsv: String,
    val drawableKey: String,
    val accentHex: Long,
    val isFeatured: Boolean,
    val tagsCsv: String
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: String,
    val selectedColor: String,
    val selectedSize: String,
    val quantity: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val orderNumber: String,
    val userId: String,
    val tenantId: String = "tenant_verve_flagship",
    val totalAmount: Double,
    val subtotal: Double,
    val shippingFee: Double,
    val discountAmount: Double,
    val status: String, // PLACED, PACKED, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED, REFUNDED
    val approvalStatus: String = "PENDING_APPROVAL", // PENDING_APPROVAL, APPROVED, REFUNDED, REJECTED
    val approvedByAdminId: String? = null,
    val refundReason: String? = null,
    val refundedAt: Long? = null,
    val paymentMethod: String = "STRIPE_CARD", // STRIPE_CARD, MOBILE_MONEY
    val trackingCode: String,
    val carrier: String,
    val estimatedDelivery: String,
    val shippingAddress: String,
    val paymentLast4: String,
    val paymentBrand: String,
    val stripePaymentIntentId: String,
    val itemsSummary: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "order_timeline")
data class OrderTimelineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String,
    val stage: String,
    val title: String,
    val location: String,
    val description: String,
    val timestamp: Long,
    val isCompleted: Boolean
)

@Entity(tableName = "support_messages")
data class SupportMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String,
    val sender: String, // USER, AGENT, SYSTEM
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_activity")
data class UserActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: String,
    val category: String,
    val actionType: String, // VIEW, FAVORITE, ADD_TO_CART, PURCHASE
    val weight: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "wishlist")
data class WishlistEntity(
    @PrimaryKey val productId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "product_reviews")
data class ProductReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: String,
    val authorName: String,
    val rating: Int,
    val comment: String,
    val isVerifiedPurchase: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorUserId: String,
    val action: String,
    val targetId: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "email_outbox")
data class EmailOutboxEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val recipientEmail: String,
    val category: String, // SIGNUP, SIGNIN, OTP, ORDER_CONFIRMATION, ORDER_ARRIVAL, FRAUD_ALERT
    val subject: String,
    val previewText: String,
    val bodyHtml: String,
    val bodyText: String,
    val status: String = "SENT",
    val read: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val eventType: String,
    val severity: String, // LOW, MEDIUM, HIGH, CRITICAL
    val riskScore: Int,
    val deviceFingerprint: String,
    val summary: String,
    val resolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "otp_challenges")
data class OtpChallengeEntity(
    @PrimaryKey val email: String,
    val purpose: String, // SIGNUP_OWNERSHIP, DEVICE_CHALLENGE, PASSWORD_RESET
    val codeHash: String,
    val salt: String,
    val expiresAt: Long,
    val attempts: Int = 0,
    val maxAttempts: Int = 5,
    val createdAt: Long = System.currentTimeMillis()
)
