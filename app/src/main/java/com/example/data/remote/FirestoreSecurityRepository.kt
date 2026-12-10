package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserSecurityProfileFs(
    val userId: String = "",
    val email: String = "",
    val googleSubjectId: String = "",
    val emailVerified: Boolean = false,
    val ownershipVerified: Boolean = false,
    val deviceFingerprint: String = "",
    val acceptedTermsVersion: String = "2026.1",
    val acceptedPrivacyVersion: String = "2026.1",
    val fraudRiskScore: Int = 0,
    val accountLocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmailDispatchRecordFs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val recipientEmail: String = "",
    val category: String = "SIGNIN",
    val subject: String = "",
    val previewText: String = "",
    val bodyHtml: String = "",
    val status: String = "SENT",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityFraudEventFs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "SIGNIN_VERIFIED",
    val severity: String = "LOW",
    val riskScore: Int = 0,
    val deviceFingerprint: String = "",
    val summary: String = "",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreSecurityRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun currentUidOrNull(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun observeEmailOutbox(uid: String): Flow<List<EmailDispatchRecordFs>> = flow {
        if (uid.isBlank() || currentUidOrNull() != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/email_outbox"
        emitAll(
            db.collection("users").document(uid).collection("email_outbox")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        EmailDispatchRecordFs::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSecurityEvents(uid: String): Flow<List<SecurityFraudEventFs>> = flow {
        if (uid.isBlank() || currentUidOrNull() != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/security_events"
        emitAll(
            db.collection("users").document(uid).collection("security_events")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SecurityFraudEventFs::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncSecurityProfile(
        email: String,
        googleSubjectId: String,
        emailVerified: Boolean,
        ownershipVerified: Boolean,
        deviceFingerprint: String,
        termsVersion: String,
        privacyVersion: String,
        fraudRiskScore: Int,
        accountLocked: Boolean
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.success(Unit)
        val path = "users/$uid/private/profile"
        return try {
            val docRef = db.collection("users").document(uid).collection("private").document("profile")
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email.take(120),
                    "googleSubjectId" to googleSubjectId.take(128),
                    "emailVerified" to emailVerified,
                    "ownershipVerified" to ownershipVerified,
                    "deviceFingerprint" to deviceFingerprint.take(128),
                    "acceptedTermsVersion" to termsVersion.take(24),
                    "acceptedPrivacyVersion" to privacyVersion.take(24),
                    "fraudRiskScore" to 0,
                    "accountLocked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "deviceFingerprint" to deviceFingerprint.take(128),
                    "ownershipVerified" to ownershipVerified,
                    "acceptedTermsVersion" to termsVersion.take(24),
                    "acceptedPrivacyVersion" to privacyVersion.take(24),
                    "fraudRiskScore" to fraudRiskScore.coerceIn(0, 100),
                    "accountLocked" to accountLocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun dispatchEmailRecord(
        emailId: String,
        recipientEmail: String,
        category: String,
        subject: String,
        previewText: String,
        bodyHtml: String
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.success(Unit)
        val safeId = emailId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/email_outbox/$safeId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "recipientEmail" to recipientEmail.take(120),
                "category" to category,
                "subject" to subject.take(160),
                "previewText" to previewText.take(280),
                "bodyHtml" to bodyHtml.take(12000),
                "status" to "SENT",
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("email_outbox").document(safeId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markEmailRead(emailId: String): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.success(Unit)
        val safeId = emailId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/email_outbox/$safeId"
        return try {
            db.collection("users").document(uid).collection("email_outbox").document(safeId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logSecurityEvent(
        eventId: String,
        eventType: String,
        severity: String,
        riskScore: Int,
        deviceFingerprint: String,
        summary: String,
        resolved: Boolean
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.success(Unit)
        val safeId = eventId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/security_events/$safeId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "eventType" to eventType,
                "severity" to severity,
                "riskScore" to riskScore.coerceIn(0, 100),
                "deviceFingerprint" to deviceFingerprint.take(128),
                "summary" to summary.take(300),
                "resolved" to resolved,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("security_events").document(safeId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncOrderSnapshot(
        orderNumber: String,
        totalAmount: Double,
        currencyCode: String,
        status: String,
        approvalStatus: String
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.success(Unit)
        val safeOrderId = orderNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/orders/$safeOrderId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "orderNumber" to orderNumber.take(32),
                "totalAmount" to totalAmount.coerceAtLeast(1.0),
                "currency" to currencyCode.take(3).uppercase(),
                "status" to status,
                "approvalStatus" to approvalStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("orders").document(safeOrderId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
