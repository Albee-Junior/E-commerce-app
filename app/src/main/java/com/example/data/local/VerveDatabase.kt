package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        TenantEntity::class,
        ProductEntity::class,
        CartItemEntity::class,
        OrderEntity::class,
        OrderTimelineEntity::class,
        SupportMessageEntity::class,
        UserActivityEntity::class,
        WishlistEntity::class,
        ProductReviewEntity::class,
        AuditLogEntity::class,
        EmailOutboxEntity::class,
        SecurityEventEntity::class,
        OtpChallengeEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class VerveDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun tenantDao(): TenantDao
    abstract fun productDao(): ProductDao
    abstract fun cartDao(): CartDao
    abstract fun orderDao(): OrderDao
    abstract fun supportChatDao(): SupportChatDao
    abstract fun activityDao(): ActivityDao
    abstract fun reviewDao(): ReviewDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun emailOutboxDao(): EmailOutboxDao
    abstract fun securityEventDao(): SecurityEventDao
    abstract fun otpChallengeDao(): OtpChallengeDao

    companion object {
        @Volatile
        private var INSTANCE: VerveDatabase? = null

        fun getInstance(context: Context): VerveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VerveDatabase::class.java,
                    "verve_store.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
