package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUserById(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")
    suspend fun countAdmins(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("UPDATE users SET passwordHash = :newPasswordHash WHERE email = :email")
    suspend fun updatePasswordByEmail(email: String, newPasswordHash: String): Int

    @Query("UPDATE users SET savedAddress = :address, savedCityZip = :cityZip, phone = :phone WHERE id = :userId")
    suspend fun updateAddress(userId: String, address: String, cityZip: String, phone: String)

    @Query("UPDATE users SET defaultCardLast4 = :last4, defaultCardBrand = :brand WHERE id = :userId")
    suspend fun updateDefaultCard(userId: String, last4: String, brand: String)

    @Query("UPDATE users SET acceptedTermsVersion = :termsVer, acceptedPrivacyVersion = :privacyVer, consentAcceptedAt = :acceptedAt, marketingOptIn = :marketingOptIn WHERE id = :userId")
    suspend fun updateLegalConsent(userId: String, termsVer: String, privacyVer: String, acceptedAt: Long, marketingOptIn: Boolean)

    @Query("UPDATE users SET loyaltyPoints = :points WHERE id = :userId")
    suspend fun updateLoyaltyPoints(userId: String, points: Int)

    @Query("UPDATE users SET failedLoginAttempts = :attempts, lockedUntil = :lockedUntil, accountLocked = :accountLocked, fraudRiskScore = :riskScore WHERE id = :userId")
    suspend fun updateSecurityState(
        userId: String,
        attempts: Int,
        lockedUntil: Long,
        accountLocked: Boolean,
        riskScore: Int
    )

    @Query("UPDATE users SET ownershipVerified = :verified, emailVerified = :emailVerified, trustedDeviceFingerprint = :deviceFingerprint, googleSubjectId = :googleSubjectId, failedLoginAttempts = 0, lockedUntil = 0, accountLocked = 0 WHERE id = :userId")
    suspend fun markOwnershipVerified(
        userId: String,
        verified: Boolean,
        emailVerified: Boolean,
        deviceFingerprint: String?,
        googleSubjectId: String?
    )
}

@Dao
interface TenantDao {
    @Query("SELECT * FROM tenants ORDER BY createdAt DESC")
    fun observeAllTenants(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE id = :tenantId LIMIT 1")
    fun observeTenant(tenantId: String): Flow<TenantEntity?>

    @Query("SELECT * FROM tenants WHERE id = :tenantId LIMIT 1")
    suspend fun getTenant(tenantId: String): TenantEntity?

    @Query("SELECT * FROM tenants WHERE ownerUserId = :userId LIMIT 1")
    suspend fun getTenantByOwner(userId: String): TenantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTenant(tenant: TenantEntity)

    @Query("UPDATE tenants SET subscriptionTier = :tier, maxSkuSlots = :maxSkus, maxUnitCapacity = :maxUnits, monthlyFeeUsd = :fee WHERE id = :tenantId")
    suspend fun updateSubscription(tenantId: String, tier: String, maxSkus: Int, maxUnits: Int, fee: Double)

    @Query("UPDATE tenants SET status = :status WHERE id = :tenantId")
    suspend fun updateStatus(tenantId: String, status: String)
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY isFeatured DESC, rating DESC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE tenantId = :tenantId ORDER BY id DESC")
    fun observeProductsForTenant(tenantId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE tenantId = :tenantId")
    suspend fun getProductsForTenant(tenantId: String): List<ProductEntity>

    @Query("SELECT * FROM products")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    fun observeProductById(productId: String): Flow<ProductEntity?>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Query("UPDATE products SET stockCount = :stockCount WHERE id = :productId AND tenantId = :tenantId")
    suspend fun updateStockForTenant(productId: String, tenantId: String, stockCount: Int): Int

    @Query("SELECT COUNT(*) FROM products")
    suspend fun count(): Int
}

@Dao
interface CartDao {
    @Query("SELECT * FROM cart_items ORDER BY addedAt DESC")
    fun observeCartItems(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items")
    suspend fun getCartItems(): List<CartItemEntity>

    @Query("SELECT * FROM cart_items WHERE productId = :productId AND selectedColor = :color AND selectedSize = :size LIMIT 1")
    suspend fun findMatchingItem(productId: String, color: String, size: String): CartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CartItemEntity)

    @Query("UPDATE cart_items SET quantity = :quantity WHERE id = :id")
    suspend fun updateQuantity(id: Long, quantity: Int)

    @Query("DELETE FROM cart_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cart_items")
    suspend fun clearCart()
}

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE tenantId = :tenantId ORDER BY createdAt DESC")
    fun observeOrdersForTenant(tenantId: String): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE orderNumber = :orderNumber LIMIT 1")
    fun observeOrder(orderNumber: String): Flow<OrderEntity?>

    @Query("SELECT * FROM orders WHERE orderNumber = :orderNumber LIMIT 1")
    suspend fun getOrder(orderNumber: String): OrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("SELECT * FROM order_timeline WHERE orderNumber = :orderNumber ORDER BY id ASC")
    fun observeTimeline(orderNumber: String): Flow<List<OrderTimelineEntity>>

    @Query("SELECT * FROM order_timeline WHERE orderNumber = :orderNumber ORDER BY id ASC")
    suspend fun getTimeline(orderNumber: String): List<OrderTimelineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeline(events: List<OrderTimelineEntity>)

    @Query("UPDATE order_timeline SET isCompleted = 1, timestamp = :timestamp WHERE id = :id")
    suspend fun markStageCompleted(id: Long, timestamp: Long)
}

@Dao
interface SupportChatDao {
    @Query("SELECT * FROM support_messages WHERE orderNumber = :orderNumber ORDER BY timestamp ASC")
    fun observeMessages(orderNumber: String): Flow<List<SupportMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: SupportMessageEntity)

    @Query("SELECT COUNT(*) FROM support_messages WHERE orderNumber = :orderNumber")
    suspend fun countForOrder(orderNumber: String): Int
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM user_activity ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentActivity(): Flow<List<UserActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun logActivity(activity: UserActivityEntity)

    @Query("SELECT * FROM wishlist")
    fun observeWishlist(): Flow<List<WishlistEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM wishlist WHERE productId = :productId)")
    suspend fun isWishlisted(productId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToWishlist(entity: WishlistEntity)

    @Query("DELETE FROM wishlist WHERE productId = :productId")
    suspend fun removeFromWishlist(productId: String)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM product_reviews WHERE productId = :productId ORDER BY createdAt DESC")
    fun observeReviewsForProduct(productId: String): Flow<List<ProductReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reviews: List<ProductReviewEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: ProductReviewEntity)

    @Query("SELECT COUNT(*) FROM product_reviews")
    suspend fun count(): Int
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AuditLogEntity)
}

@Dao
interface EmailOutboxDao {
    @Query("SELECT * FROM email_outbox WHERE userId = :userId ORDER BY createdAt DESC LIMIT 100")
    fun observeEmailsForUser(userId: String): Flow<List<EmailOutboxEntity>>

    @Query("SELECT * FROM email_outbox ORDER BY createdAt DESC LIMIT 100")
    fun observeAllEmails(): Flow<List<EmailOutboxEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmail(email: EmailOutboxEntity)

    @Query("UPDATE email_outbox SET read = 1 WHERE id = :emailId")
    suspend fun markAsRead(emailId: String)
}

@Dao
interface SecurityEventDao {
    @Query("SELECT * FROM security_events WHERE userId = :userId ORDER BY createdAt DESC LIMIT 100")
    fun observeEventsForUser(userId: String): Flow<List<SecurityEventEntity>>

    @Query("SELECT * FROM security_events ORDER BY createdAt DESC LIMIT 100")
    fun observeAllEvents(): Flow<List<SecurityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: SecurityEventEntity)

    @Query("UPDATE security_events SET resolved = 1 WHERE id = :eventId")
    suspend fun markResolved(eventId: String)
}

@Dao
interface OtpChallengeDao {
    @Query("SELECT * FROM otp_challenges WHERE email = :email LIMIT 1")
    suspend fun getChallenge(email: String): OtpChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: OtpChallengeEntity)

    @Query("UPDATE otp_challenges SET attempts = :attempts WHERE email = :email")
    suspend fun updateAttempts(email: String, attempts: Int)

    @Query("DELETE FROM otp_challenges WHERE email = :email")
    suspend fun deleteChallenge(email: String)
}
