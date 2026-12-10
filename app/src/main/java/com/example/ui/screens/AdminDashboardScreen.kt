package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.AuditLogEntity
import com.example.data.local.OrderEntity
import com.example.data.local.SecurityEventEntity
import com.example.data.local.TenantEntity
import com.example.data.local.UserEntity
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoPriceStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    user: UserEntity?,
    orders: List<OrderEntity>,
    tenants: List<TenantEntity>,
    auditLogs: List<AuditLogEntity>,
    securityEvents: List<SecurityEventEntity> = emptyList(),
    currencyCode: String,
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onApproveTransaction: (String) -> Unit,
    onRefundTransaction: (String, String) -> Unit,
    onSetTenantStatus: (String, String) -> Unit,
    onUnlockAccount: (String) -> Unit = {}
) {
    var txFilter by remember { mutableStateOf("All") }
    var refundTargetOrder by remember { mutableStateOf<OrderEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Platform Admin Console") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (user?.role != "ADMIN") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(56.dp)
                    )
                    Text("Admin Access Required", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Only verified Platform Admin accounts can approve settlements, issue refunds, or suspend tenant stores.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onOpenLogin) {
                        Text("Switch to Admin Account")
                    }
                }
            }
            return@Scaffold
        }

        val pendingOrders = orders.filter { it.approvalStatus == "PENDING_APPROVAL" }
        val approvedGmv = orders.filter { it.approvalStatus == "APPROVED" }.sumOf { it.totalAmount }
        val refundedVolume = orders.filter { it.approvalStatus == "REFUNDED" }.sumOf { it.totalAmount }
        val filteredOrders = remember(orders, txFilter) {
            when (txFilter) {
                "Pending" -> orders.filter { it.approvalStatus == "PENDING_APPROVAL" }
                "Approved" -> orders.filter { it.approvalStatus == "APPROVED" }
                "Refunded" -> orders.filter { it.approvalStatus == "REFUNDED" }
                else -> orders
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Platform Health & Metrics
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.GppGood, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Text("Platform Health: Nominal", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(label = "${tenants.count { it.status == "ACTIVE" }} ACTIVE STORES", color = MaterialTheme.colorScheme.secondary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Approved GMV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatCurrency(approvedGmv, currencyCode), style = MonoPriceStyle)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Pending Queue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${pendingOrders.size}", style = MonoPriceStyle, color = MaterialTheme.colorScheme.tertiary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Refunded", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatCurrency(refundedVolume, currencyCode), style = MonoPriceStyle, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Transactions Approval & Refund Queue
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Transaction Approvals & Refunds", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Pending", "Approved", "Refunded").forEach { filter ->
                            FilterChip(
                                selected = txFilter == filter,
                                onClick = { txFilter = filter },
                                label = { Text(filter) }
                            )
                        }
                    }
                }
            }

            items(filteredOrders, key = { it.orderNumber }) { order ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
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
                            Column {
                                Text(order.orderNumber, style = MonoCodeStyle, fontWeight = FontWeight.Bold)
                                Text("${order.paymentBrand} •••• ${order.paymentLast4}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatCurrency(order.totalAmount, currencyCode), style = MonoPriceStyle)
                                StatusPill(
                                    label = order.approvalStatus.replace("_", " "),
                                    color = when (order.approvalStatus) {
                                        "APPROVED" -> MaterialTheme.colorScheme.secondary
                                        "REFUNDED" -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                )
                            }
                        }
                        Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        if (order.approvalStatus != "REFUNDED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (order.approvalStatus == "PENDING_APPROVAL") {
                                    Button(
                                        onClick = { onApproveTransaction(order.orderNumber) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_approve_${order.orderNumber}")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Approve")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { refundTargetOrder = order },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_refund_${order.orderNumber}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Refund")
                                }
                            }
                        } else if (!order.refundReason.isNullOrBlank()) {
                            Text(
                                text = "Refund Reason: ${order.refundReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Tenant Stores Governance
            item {
                Text("Multi-Tenant Stores (${tenants.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(tenants, key = { it.id }) { tenant ->
                val isActive = tenant.status == "ACTIVE"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tenant.storeName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${tenant.subscriptionTier} • ${tenant.maxSkuSlots} SKUs / ${tenant.maxUnitCapacity} units",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusPill(
                                label = tenant.status,
                                color = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                        if (tenant.id != "tenant_verve_flagship") {
                            OutlinedButton(
                                onClick = {
                                    onSetTenantStatus(tenant.id, if (isActive) "SUSPENDED" else "ACTIVE")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("admin_toggle_tenant_${tenant.id}")
                            ) {
                                Text(if (isActive) "Suspend" else "Reactivate")
                            }
                        }
                    }
                }
            }

            if (securityEvents.isNotEmpty()) {
                item {
                    Text("Account Fraud Shield Alerts (${securityEvents.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(securityEvents.take(15), key = { it.id }) { event ->
                    val isSevere = event.severity in setOf("HIGH", "CRITICAL")
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                Text(event.eventType, style = MonoCodeStyle, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    label = "${event.severity} (${event.riskScore})",
                                    color = if (isSevere) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                            }
                            Text(event.summary, style = MaterialTheme.typography.bodySmall)
                            if (isSevere && !event.resolved) {
                                OutlinedButton(
                                    onClick = { onUnlockAccount(event.userId) },
                                    modifier = Modifier.testTag("admin_unlock_${event.userId}")
                                ) {
                                    Text("Clear Fraud Lock")
                                }
                            }
                        }
                    }
                }
            }

            if (auditLogs.isNotEmpty()) {
                item {
                    Text("Security & Operations Audit Log", style = MaterialTheme.typography.titleMedium)
                }
                items(auditLogs.take(15), key = { it.id }) { log ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.action, style = MonoCodeStyle, fontWeight = FontWeight.Bold)
                                Text(log.targetId, style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    refundTargetOrder?.let { target ->
        var reason by remember { mutableStateOf("Customer requested cancellation") }
        AlertDialog(
            onDismissRequest = { refundTargetOrder = null },
            title = { Text("Refund ${target.orderNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Returns ${formatCurrency(target.totalAmount, currencyCode)} to ${target.paymentBrand} •••• ${target.paymentLast4} and restores stock.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Refund Reason") },
                        modifier = Modifier.testTag("admin_refund_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onRefundTransaction(target.orderNumber, reason)
                        refundTargetOrder = null
                    },
                    modifier = Modifier.testTag("confirm_admin_refund_button")
                ) { Text("Issue Refund") }
            },
            dismissButton = {
                TextButton(onClick = { refundTargetOrder = null }) { Text("Cancel") }
            }
        )
    }
}
