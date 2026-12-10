package com.example.security

import android.content.Context
import android.os.Build
import java.security.MessageDigest
import java.security.SecureRandom

data class FraudAssessment(
    val riskScore: Int,
    val severity: String, // LOW, MEDIUM, HIGH, CRITICAL
    val eventType: String,
    val shouldLockAccount: Boolean,
    val requiresOtpChallenge: Boolean,
    val summary: String
)

object FraudDetectionEngine {
    const val MAX_FAILED_LOGIN_ATTEMPTS = 5
    const val MAX_FAILED_OTP_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 15 * 60 * 1000L
    const val OTP_TTL_MS = 5 * 60 * 1000L
    const val HIGH_VALUE_ORDER_USD = 2500.0

    private val secureRandom = SecureRandom()

    fun generateSecureOtp(): String {
        val code = 100_000 + secureRandom.nextInt(900_000)
        return code.toString()
    }

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashOtp(email: String, code: String, salt: String): String {
        val input = "${email.trim().lowercase()}|${code.trim()}|$salt"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyOtpConstantTime(email: String, candidateCode: String, salt: String, expectedHash: String): Boolean {
        val actual = hashOtp(email, candidateCode, salt).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun computeDeviceFingerprint(context: Context): String {
        val raw = listOf(
            context.packageName,
            Build.MANUFACTURER ?: "unknown",
            Build.MODEL ?: "unknown",
            Build.BRAND ?: "unknown",
            Build.VERSION.RELEASE ?: "0"
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "fp_${digest.joinToString("") { "%02x".format(it) }.take(20)}"
    }

    fun evaluateGoogleOwnership(
        existingGoogleSubjectId: String?,
        incomingGoogleSubjectId: String,
        emailVerified: Boolean,
        trustedDeviceFingerprint: String?,
        currentDeviceFingerprint: String
    ): FraudAssessment {
        if (!emailVerified) {
            return FraudAssessment(
                riskScore = 85,
                severity = "HIGH",
                eventType = "GOOGLE_SUB_MISMATCH",
                shouldLockAccount = false,
                requiresOtpChallenge = true,
                summary = "Google token email_verified claim is false; blocked direct login."
            )
        }
        if (!existingGoogleSubjectId.isNullOrBlank() && existingGoogleSubjectId != incomingGoogleSubjectId) {
            return FraudAssessment(
                riskScore = 95,
                severity = "CRITICAL",
                eventType = "GOOGLE_SUB_MISMATCH",
                shouldLockAccount = true,
                requiresOtpChallenge = true,
                summary = "Google Subject ID mismatch detected — possible account takeover or email spoofing attempt."
            )
        }
        if (!trustedDeviceFingerprint.isNullOrBlank() && trustedDeviceFingerprint != currentDeviceFingerprint) {
            return FraudAssessment(
                riskScore = 50,
                severity = "MEDIUM",
                eventType = "UNRECOGNIZED_DEVICE",
                shouldLockAccount = false,
                requiresOtpChallenge = true,
                summary = "Google login from unrecognized device (${currentDeviceFingerprint.take(12)}); 6-digit OTP challenge issued."
            )
        }
        return FraudAssessment(
            riskScore = 5,
            severity = "LOW",
            eventType = "SIGNIN_VERIFIED",
            shouldLockAccount = false,
            requiresOtpChallenge = false,
            summary = "Google subject binding and device fingerprint verified cleanly."
        )
    }

    fun evaluateLoginFailure(failedAttemptsAfterIncrement: Int): FraudAssessment {
        val lock = failedAttemptsAfterIncrement >= MAX_FAILED_LOGIN_ATTEMPTS
        return if (lock) {
            FraudAssessment(
                riskScore = 88,
                severity = "CRITICAL",
                eventType = "BRUTE_FORCE_LOGIN",
                shouldLockAccount = true,
                requiresOtpChallenge = true,
                summary = "Account locked for 15 minutes after $failedAttemptsAfterIncrement consecutive failed login attempts."
            )
        } else {
            FraudAssessment(
                riskScore = (failedAttemptsAfterIncrement * 15).coerceAtMost(70),
                severity = if (failedAttemptsAfterIncrement >= 3) "MEDIUM" else "LOW",
                eventType = "BRUTE_FORCE_LOGIN",
                shouldLockAccount = false,
                requiresOtpChallenge = failedAttemptsAfterIncrement >= 3,
                summary = "Failed login attempt $failedAttemptsAfterIncrement of $MAX_FAILED_LOGIN_ATTEMPTS."
            )
        }
    }

    fun evaluateOtpFailure(attemptsAfterIncrement: Int): FraudAssessment {
        val lock = attemptsAfterIncrement >= MAX_FAILED_OTP_ATTEMPTS
        return if (lock) {
            FraudAssessment(
                riskScore = 92,
                severity = "CRITICAL",
                eventType = "OTP_BRUTE_FORCE",
                shouldLockAccount = true,
                requiresOtpChallenge = false,
                summary = "OTP brute-force attempt blocked after $attemptsAfterIncrement invalid verification codes."
            )
        } else {
            FraudAssessment(
                riskScore = (attemptsAfterIncrement * 16).coerceAtMost(75),
                severity = "MEDIUM",
                eventType = "OTP_CHALLENGE",
                shouldLockAccount = false,
                requiresOtpChallenge = true,
                summary = "Invalid OTP code attempt $attemptsAfterIncrement of $MAX_FAILED_OTP_ATTEMPTS."
            )
        }
    }

    fun evaluateCheckoutOrder(
        orderAmountUsd: Double,
        recentOrdersLast10Min: Int,
        ownershipVerified: Boolean
    ): FraudAssessment? {
        if (recentOrdersLast10Min >= 3) {
            return FraudAssessment(
                riskScore = 78,
                severity = "HIGH",
                eventType = "VELOCITY_ANOMALY",
                shouldLockAccount = false,
                requiresOtpChallenge = !ownershipVerified,
                summary = "High checkout velocity detected ($recentOrdersLast10Min orders in 10 minutes)."
            )
        }
        if (orderAmountUsd >= HIGH_VALUE_ORDER_USD && !ownershipVerified) {
            return FraudAssessment(
                riskScore = 72,
                severity = "HIGH",
                eventType = "HIGH_VALUE_ANOMALY",
                shouldLockAccount = false,
                requiresOtpChallenge = true,
                summary = "High-value checkout ($${"%.2f".format(orderAmountUsd)}) on unverified account flagged for ownership review."
            )
        }
        return null
    }
}
