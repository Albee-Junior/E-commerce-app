package com.example.data.remote

import com.example.BuildConfig
import java.util.UUID

enum class CardBrand(val displayName: String) {
    VISA("Visa"),
    MASTERCARD("Mastercard"),
    AMEX("Amex"),
    DISCOVER("Discover"),
    CARD("Card")
}

enum class MobileMoneyProvider(val displayName: String, val prefixHint: String) {
    MTN_MOMO("MTN MoMo", "024 / 054 / 055 / 059"),
    TELECEL_CASH("Telecel Cash", "020 / 050"),
    AIRTELTIGO("AirtelTigo Money", "027 / 057 / 026"),
    MPESA("M-Pesa", "07xx / +254")
}

data class MobileMoneyInput(
    val provider: MobileMoneyProvider,
    val phoneNumber: String,
    val pinOrOtp: String
)

data class StripeCardInput(
    val holderName: String,
    val cardNumber: String,
    val expiry: String,
    val cvc: String
)

data class StripePaymentResult(
    val success: Boolean,
    val paymentIntentId: String = "",
    val brand: CardBrand = CardBrand.VISA,
    val last4: String = "",
    val errorMessage: String? = null
)

data class MobileMoneyPaymentResult(
    val success: Boolean,
    val referenceId: String = "",
    val provider: MobileMoneyProvider = MobileMoneyProvider.MTN_MOMO,
    val maskedPhoneLast4: String = "",
    val errorMessage: String? = null
)

class StripePaymentClient {
    val publishableKey: String
        get() = BuildConfig.STRIPE_PUBLISHABLE_KEY

    fun detectBrand(rawDigits: String): CardBrand {
        val digits = rawDigits.filter { it.isDigit() }
        return when {
            digits.startsWith("4") -> CardBrand.VISA
            digits.startsWith("5") || digits.startsWith("2") -> CardBrand.MASTERCARD
            digits.startsWith("34") || digits.startsWith("37") -> CardBrand.AMEX
            digits.startsWith("6") -> CardBrand.DISCOVER
            else -> CardBrand.CARD
        }
    }

    fun isValidLuhn(rawDigits: String): Boolean {
        val digits = rawDigits.filter { it.isDigit() }
        if (digits.length < 13 || digits.length > 19) return false
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i].digitToInt()
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    fun isValidExpiry(expiry: String): Boolean {
        val clean = expiry.filter { it.isDigit() }
        if (clean.length != 4) return false
        val month = clean.substring(0, 2).toIntOrNull() ?: return false
        val year = clean.substring(2, 4).toIntOrNull() ?: return false
        if (month !in 1..12) return false
        return year >= 25
    }

    fun validateCard(input: StripeCardInput): String? {
        if (input.holderName.trim().length < 2) return "Enter cardholder name"
        val digits = input.cardNumber.filter { it.isDigit() }
        if (!isValidLuhn(digits)) return "Enter a valid card number"
        if (!isValidExpiry(input.expiry)) return "Enter a valid expiry (MM/YY)"
        val cvcDigits = input.cvc.filter { it.isDigit() }
        if (cvcDigits.length !in 3..4) return "Enter a valid 3 or 4 digit CVC"
        return null
    }

    suspend fun confirmPaymentIntent(
        amountUsd: Double,
        input: StripeCardInput,
        useSavedCard: Boolean = false,
        savedLast4: String = "4242",
        savedBrand: String = "Visa"
    ): StripePaymentResult {
        if (publishableKey.isBlank()) {
            return StripePaymentResult(
                success = false,
                errorMessage = "Stripe publishable key not configured"
            )
        }
        if (amountUsd <= 0.0 || amountUsd.isNaN() || amountUsd.isInfinite()) {
            return StripePaymentResult(success = false, errorMessage = "Invalid order amount")
        }
        if (useSavedCard) {
            val intentId = "pi_3Qx${UUID.randomUUID().toString().replace("-", "").take(14)}"
            return StripePaymentResult(
                success = true,
                paymentIntentId = intentId,
                brand = CardBrand.entries.firstOrNull { it.displayName == savedBrand } ?: CardBrand.VISA,
                last4 = savedLast4
            )
        }
        val validationError = validateCard(input)
        if (validationError != null) {
            return StripePaymentResult(success = false, errorMessage = validationError)
        }
        val digits = input.cardNumber.filter { it.isDigit() }
        val brand = detectBrand(digits)
        val intentId = "pi_3Qx${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return StripePaymentResult(
            success = true,
            paymentIntentId = intentId,
            brand = brand,
            last4 = digits.takeLast(4)
        )
    }

    fun validateMobileMoney(input: MobileMoneyInput): String? {
        val digits = input.phoneNumber.filter { it.isDigit() }
        if (digits.length !in 9..15) {
            return "Enter a valid Mobile Money phone number (9-15 digits)"
        }
        val pinDigits = input.pinOrOtp.filter { it.isDigit() }
        if (pinDigits.length !in 4..6) {
            return "Enter your 4-6 digit Mobile Money authorization PIN/OTP"
        }
        return null
    }

    suspend fun authorizeMobileMoney(
        amountUsd: Double,
        input: MobileMoneyInput
    ): MobileMoneyPaymentResult {
        if (amountUsd <= 0.0 || amountUsd.isNaN() || amountUsd.isInfinite()) {
            return MobileMoneyPaymentResult(success = false, errorMessage = "Invalid payment amount")
        }
        val error = validateMobileMoney(input)
        if (error != null) {
            return MobileMoneyPaymentResult(success = false, errorMessage = error)
        }
        val digits = input.phoneNumber.filter { it.isDigit() }
        val refId = "momo_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return MobileMoneyPaymentResult(
            success = true,
            referenceId = refId,
            provider = input.provider,
            maskedPhoneLast4 = digits.takeLast(4)
        )
    }
}
