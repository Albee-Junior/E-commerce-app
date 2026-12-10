package com.example.security

enum class EmailCategory(val label: String) {
    SIGNUP("Signup"),
    SIGNIN("Sign-In"),
    OTP("Security OTP"),
    ORDER_CONFIRMATION("Order Placed"),
    ORDER_ARRIVAL("Order Arrival"),
    FRAUD_ALERT("Fraud Alert")
}

data class GeneratedEmail(
    val category: EmailCategory,
    val recipientEmail: String,
    val subject: String,
    val previewText: String,
    val bodyHtml: String,
    val bodyText: String
)

object EmailTemplateEngine {

    fun escapeHtml(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun buildSignupEmail(
        fullName: String,
        recipientEmail: String,
        isMerchant: Boolean,
        storeName: String?,
        ownershipVerified: Boolean
    ): GeneratedEmail {
        val safeName = escapeHtml(fullName.ifBlank { "Member" })
        val safeStore = storeName?.takeIf { it.isNotBlank() }?.let { escapeHtml(it) }
        val statusBadge = if (ownershipVerified) "Ownership Verified" else "Pending Ownership OTP"
        val accountTypeText = if (isMerchant && safeStore != null) {
            "Merchant Storefront ($safeStore • Starter 5 SKUs / 50 Units)"
        } else {
            "Verve Member Account"
        }
        val subject = "Welcome to Verve, ${fullName.ifBlank { "Member" }} — Account Created"
        val preview = "Your $accountTypeText is ready ($statusBadge)."
        val bodyText = buildString {
            appendLine("Hi ${fullName.ifBlank { "Member" }},")
            appendLine("Welcome to Verve. Your $accountTypeText has been created.")
            appendLine("Account Status: $statusBadge")
            appendLine("If you did not initiate this signup, open the Verve Security Inbox immediately to lock your account.")
        }
        val bodyHtml = wrapLuxuryTemplate(
            title = "Welcome to Verve",
            badge = "ACCOUNT CREATED • $statusBadge",
            badgeColor = "#2EE6A6",
            lead = "Hello $safeName, your Verve luxury commerce identity is active.",
            details = listOf(
                "Email" to escapeHtml(recipientEmail),
                "Account Tier" to accountTypeText,
                "Ownership Status" to statusBadge
            ),
            footerNote = "You are protected by Verve Google subject binding, OTP ownership checks, and real-time fraud monitoring."
        )
        return GeneratedEmail(EmailCategory.SIGNUP, recipientEmail, subject, preview, bodyHtml, bodyText)
    }

    fun buildSigninEmail(
        fullName: String,
        recipientEmail: String,
        deviceFingerprint: String,
        ownershipVerified: Boolean
    ): GeneratedEmail {
        val shortFp = deviceFingerprint.take(12)
        val status = if (ownershipVerified) "Trusted Device Verified" else "OTP Challenge Issued"
        val subject = "New Sign-In to Your Verve Account ($shortFp)"
        val preview = "Sign-in detected on device $shortFp • $status."
        val bodyText = buildString {
            appendLine("Hi ${fullName.ifBlank { "Member" }},")
            appendLine("A sign-in to $recipientEmail completed on device $shortFp.")
            appendLine("Verification State: $status")
            appendLine("If this wasn't you, lock your account from the Verve Security Center immediately.")
        }
        val bodyHtml = wrapLuxuryTemplate(
            title = "New Sign-In Detected",
            badge = "SIGN-IN ALERT",
            badgeColor = "#4F7BFF",
            lead = "Hello ${escapeHtml(fullName.ifBlank { "Member" })}, we recorded a sign-in to your Verve account.",
            details = listOf(
                "Account" to escapeHtml(recipientEmail),
                "Device Fingerprint" to escapeHtml(shortFp),
                "Ownership Check" to escapeHtml(status)
            ),
            footerNote = "Didn't recognize this session? Trigger an emergency account lock inside Security Inbox."
        )
        return GeneratedEmail(EmailCategory.SIGNIN, recipientEmail, subject, preview, bodyHtml, bodyText)
    }

    fun buildOtpEmail(
        fullName: String,
        recipientEmail: String,
        otpCode: String,
        purposeLabel: String,
        expiresMinutes: Int = 5
    ): GeneratedEmail {
        val safeCode = escapeHtml(otpCode)
        val safePurpose = escapeHtml(purposeLabel)
        val subject = "Your Verve Ownership Code: $otpCode"
        val preview = "Expires in $expiresMinutes minutes • $purposeLabel"
        val bodyText = buildString {
            appendLine("Hi ${fullName.ifBlank { "Member" }},")
            appendLine("Use this 6-digit Verve security code to verify ownership ($purposeLabel):")
            appendLine("CODE: $otpCode")
            appendLine("This code expires in $expiresMinutes minutes and locks after 5 failed attempts. Never share it with anyone.")
        }
        val bodyHtml = wrapLuxuryTemplate(
            title = "Verify Account Ownership",
            badge = "ONE-TIME SECURITY CODE",
            badgeColor = "#FFB84D",
            lead = "Enter the 6-digit code below to confirm $safePurpose for ${escapeHtml(recipientEmail)}.",
            details = listOf(
                "6-Digit OTP" to safeCode,
                "Purpose" to safePurpose,
                "Valid Window" to "$expiresMinutes minutes (max 5 attempts)"
            ),
            footerNote = "Verve staff will never ask for this code. If you did not request it, ignore this email and review Security Alerts."
        )
        return GeneratedEmail(EmailCategory.OTP, recipientEmail, subject, preview, bodyHtml, bodyText)
    }

    fun buildOrderConfirmationEmail(
        fullName: String,
        recipientEmail: String,
        orderNumber: String,
        totalFormatted: String,
        itemsSummary: String,
        paymentBrand: String,
        last4: String,
        shippingAddress: String
    ): GeneratedEmail {
        val subject = "Order $orderNumber Confirmed — $totalFormatted"
        val preview = "Paid via $paymentBrand •••• $last4 • $itemsSummary"
        val bodyText = buildString {
            appendLine("Hi ${fullName.ifBlank { "Member" }},")
            appendLine("Thank you for shopping with Verve! Your order $orderNumber has been received.")
            appendLine("Total: $totalFormatted via $paymentBrand •••• $last4")
            appendLine("Items: $itemsSummary")
            appendLine("Destination: $shippingAddress")
        }
        val bodyHtml = wrapLuxuryTemplate(
            title = "Order Confirmed",
            badge = "RECEIPT • ${escapeHtml(orderNumber)}",
            badgeColor = "#2EE6A6",
            lead = "Thank you, ${escapeHtml(fullName.ifBlank { "Member" })}. Your order is queued for verification and priority dispatch.",
            details = listOf(
                "Order Number" to escapeHtml(orderNumber),
                "Amount" to escapeHtml(totalFormatted),
                "Payment" to "${escapeHtml(paymentBrand)} •••• ${escapeHtml(last4)}",
                "Items" to escapeHtml(itemsSummary),
                "Delivery Address" to escapeHtml(shippingAddress)
            ),
            footerNote = "Track live courier telemetry anytime in the Orders tab."
        )
        return GeneratedEmail(EmailCategory.ORDER_CONFIRMATION, recipientEmail, subject, preview, bodyHtml, bodyText)
    }

    fun buildOrderArrivalEmail(
        fullName: String,
        recipientEmail: String,
        orderNumber: String,
        stageTitle: String,
        location: String,
        itemsSummary: String
    ): GeneratedEmail {
        val subject = "Arrival Update: Order $orderNumber — $stageTitle"
        val preview = "$location • $itemsSummary"
        val bodyText = buildString {
            appendLine("Hi ${fullName.ifBlank { "Member" }},")
            appendLine("Your Verve order $orderNumber has reached a delivery milestone: $stageTitle")
            appendLine("Location: $location")
            appendLine("Items: $itemsSummary")
        }
        val bodyHtml = wrapLuxuryTemplate(
            title = "Your Package Is Arriving",
            badge = "ARRIVAL TELEMETRY • ${escapeHtml(stageTitle).uppercase()}",
            badgeColor = "#2EE6A6",
            lead = "Great news, ${escapeHtml(fullName.ifBlank { "Member" })}! Order ${escapeHtml(orderNumber)} update:",
            details = listOf(
                "Milestone" to escapeHtml(stageTitle),
                "Courier Location" to escapeHtml(location),
                "Contents" to escapeHtml(itemsSummary)
            ),
            footerNote = "Open Verve Order Tracking to message your concierge or view live proof of delivery."
        )
        return GeneratedEmail(EmailCategory.ORDER_ARRIVAL, recipientEmail, subject, preview, bodyHtml, bodyText)
    }

    fun buildFraudAlertEmail(
        fullName: String,
        recipientEmail: String,
        reason: String,
        riskScore: Int,
        deviceFingerprint: String,
        accountLocked: Boolean
    ): GeneratedEmail {
        val actionLabel = if (accountLocked) "ACCOUNT LOCKED FOR SAFETY" else "SUSPICIOUS ACTIVITY FLAGGED"
        val subject = "URGENT Verve Security Alert: $actionLabel (Risk $riskScore/100)"
        val preview = "$reason • Device ${deviceFingerprint.take(12)}"
        val bodyText = buildString {
            appendLine("URGENT SECURITY NOTICE for ${fullName.ifBlank { "Member" }},")
            appendLine("Status: $actionLabel (Fraud Risk Score: $riskScore/100)")
            appendLine("Reason: $reason")
            appendLine("Device Fingerprint: ${deviceFingerprint.take(16)}")
            appendLine("Review Security Inbox & verify account ownership via Google Sign-In + OTP to restore access.")
        }
        val bodyHtml = wrapLuxuryTemplate(
            title = "Fraud Protection Triggered",
            badge = actionLabel,
            badgeColor = "#FF5A6E",
            lead = "Verve Fraud Shield detected anomalous activity on ${escapeHtml(recipientEmail)}.",
            details = listOf(
                "Risk Score" to "$riskScore / 100",
                "Finding" to escapeHtml(reason),
                "Device Fingerprint" to escapeHtml(deviceFingerprint.take(16)),
                "Account State" to if (accountLocked) "Locked until verified" else "Challenge required"
            ),
            footerNote = "No funds leave a locked account without ownership verification and admin review."
        )
        return GeneratedEmail(EmailCategory.FRAUD_ALERT, recipientEmail, subject, preview, bodyHtml, bodyText)
    }

    private fun wrapLuxuryTemplate(
        title: String,
        badge: String,
        badgeColor: String,
        lead: String,
        details: List<Pair<String, String>>,
        footerNote: String
    ): String {
        val rows = details.joinToString("\n") { (k, v) ->
            """<tr><td style="padding:8px 0;color:#9BA1B2;font-size:13px;">$k</td><td style="padding:8px 0;color:#F5F7FA;font-size:13px;font-weight:600;text-align:right;">$v</td></tr>"""
        }
        return """
            <!DOCTYPE html>
            <html>
            <body style="margin:0;padding:24px;background:#0F1117;font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif;color:#F5F7FA;">
              <div style="max-width:560px;margin:0 auto;background:#181C26;border:1px solid #2A3040;border-radius:16px;padding:24px;">
                <div style="font-size:11px;letter-spacing:1.4px;font-weight:700;color:$badgeColor;margin-bottom:8px;">VERVE • $badge</div>
                <h2 style="margin:0 0 10px 0;font-size:22px;color:#FFFFFF;">$title</h2>
                <p style="margin:0 0 18px 0;font-size:14px;line-height:1.5;color:#C8CEDC;">$lead</p>
                <table style="width:100%;border-collapse:collapse;border-top:1px solid #2A3040;border-bottom:1px solid #2A3040;">
                  $rows
                </table>
                <p style="margin:18px 0 0 0;font-size:12px;line-height:1.5;color:#8A92A6;">$footerNote</p>
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
