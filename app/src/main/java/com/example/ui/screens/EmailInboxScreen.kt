package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EmailOutboxEntity
import com.example.data.local.SecurityEventEntity
import com.example.data.local.UserEntity
import com.example.ui.components.SecureScreenEffect
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoCodeStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmailInboxScreen(
    user: UserEntity?,
    emails: List<EmailOutboxEntity>,
    securityEvents: List<SecurityEventEntity>,
    onBack: () -> Unit,
    onMarkEmailRead: (String) -> Unit,
    onRequestOwnershipOtp: (String) -> Unit,
    onResolveSecurityEvent: (String) -> Unit,
    onEmergencyLock: () -> Unit
) {
    SecureScreenEffect()
    var selectedCategory by remember { mutableStateOf("ALL") }
    var expandedEmailId by remember { mutableStateOf<String?>(null) }

    val filteredEmails = remember(emails, selectedCategory) {
        when (selectedCategory) {
            "ORDERS" -> emails.filter { it.category in setOf("ORDER_CONFIRMATION", "ORDER_ARRIVAL") }
            "AUTH" -> emails.filter { it.category in setOf("SIGNUP", "SIGNIN", "OTP") }
            "FRAUD" -> emails.filter { it.category == "FRAUD_ALERT" }
            else -> emails
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Security Inbox & Fraud Shield") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("inbox_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (user != null) {
                item {
                    val riskFraction = (user.fraudRiskScore.coerceIn(0, 100)) / 100f
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (user.accountLocked) Icons.Filled.Warning else Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = if (user.accountLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Account Ownership & Risk", style = MaterialTheme.typography.titleMedium)
                                }
                                StatusPill(
                                    label = when {
                                        user.accountLocked -> "LOCKED"
                                        user.ownershipVerified -> "OWNERSHIP VERIFIED"
                                        else -> "OTP REQUIRED"
                                    },
                                    color = when {
                                        user.accountLocked -> MaterialTheme.colorScheme.error
                                        user.ownershipVerified -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                )
                            }
                            Text(
                                text = "Fraud Risk Score: ${user.fraudRiskScore}/100 • Trusted Device: ${user.trustedDeviceFingerprint?.take(14) ?: "Unbound"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LinearProgressIndicator(
                                progress = { riskFraction.coerceAtLeast(0.05f) },
                                color = when {
                                    user.fraudRiskScore >= 70 -> MaterialTheme.colorScheme.error
                                    user.fraudRiskScore >= 35 -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!user.ownershipVerified || user.accountLocked) {
                                    Button(
                                        onClick = { onRequestOwnershipOtp(user.email) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inbox_verify_ownership_button")
                                    ) {
                                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Verify Ownership OTP")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onEmergencyLock,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inbox_emergency_lock_button")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Lock Account")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom Verve Email Dispatches (${emails.size})", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "ALL" to "All",
                            "ORDERS" to "Orders & Arrival",
                            "AUTH" to "Signup / Sign-In / OTP",
                            "FRAUD" to "Fraud Alerts"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = selectedCategory == key,
                                onClick = { selectedCategory = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("inbox_filter_$key")
                            )
                        }
                    }
                }
            }

            if (filteredEmails.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No emails in this filter yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Custom Verve HTML emails are automatically dispatched on sign-up, sign-in, OTP verification, order checkout, courier arrival, and fraud detections.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredEmails, key = { it.id }) { email ->
                    val expanded = expandedEmailId == email.id
                    val pillColor = when (email.category) {
                        "FRAUD_ALERT" -> MaterialTheme.colorScheme.error
                        "OTP" -> MaterialTheme.colorScheme.tertiary
                        "ORDER_CONFIRMATION", "ORDER_ARRIVAL" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedEmailId = if (expanded) null else email.id
                                if (!email.read) onMarkEmailRead(email.id)
                            }
                            .testTag("inbox_email_card_${email.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(label = email.category.replace("_", " "), color = pillColor)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(formatTimestamp(email.createdAt), style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!email.read) {
                                        StatusPill(label = "NEW", color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(Icons.Filled.MarkEmailRead, contentDescription = "Read", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Text(email.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(email.previewText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            AnimatedVisibility(visible = expanded) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("To: ${email.recipientEmail}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                                        Text(email.bodyText, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Fraud Detection Telemetry (${securityEvents.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (securityEvents.isEmpty()) {
                item {
                    Text(
                        "No security events recorded yet for this account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(securityEvents, key = { it.id }) { event ->
                    val sevColor = when (event.severity) {
                        "CRITICAL", "HIGH" -> MaterialTheme.colorScheme.error
                        "MEDIUM" -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = sevColor, modifier = Modifier.size(16.dp))
                                    Text(event.eventType, style = MonoCodeStyle, fontWeight = FontWeight.Bold)
                                }
                                StatusPill(label = "${event.severity} • ${event.riskScore}", color = sevColor)
                            }
                            Text(event.summary, style = MaterialTheme.typography.bodySmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Device ${event.deviceFingerprint.take(12)} • ${formatTimestamp(event.createdAt)}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!event.resolved) {
                                    OutlinedButton(onClick = { onResolveSecurityEvent(event.id) }) {
                                        Text("Acknowledge")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(ms: Long): String {
    return runCatching {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
    }.getOrDefault("")
}
