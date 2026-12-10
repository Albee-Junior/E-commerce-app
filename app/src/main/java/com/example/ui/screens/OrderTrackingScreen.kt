package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.OrderEntity
import com.example.data.local.OrderTimelineEntity
import com.example.data.local.SupportMessageEntity
import com.example.data.remote.SocketConnectionState
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoPriceStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrderTrackingScreen(
    orders: List<OrderEntity>,
    selectedOrder: OrderEntity?,
    timeline: List<OrderTimelineEntity>,
    messages: List<SupportMessageEntity>,
    socketState: SocketConnectionState,
    currencyCode: String,
    onSelectOrder: (String) -> Unit,
    onAdvanceStage: (String) -> Unit,
    onReorder: (OrderEntity) -> Unit,
    onSendMessage: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var chatInput by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    var showReceiptDialog by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    val filteredOrders = remember(orders, statusFilter) {
        when (statusFilter) {
            "Active" -> orders.filter { it.status != "DELIVERED" }
            "Delivered" -> orders.filter { it.status == "DELIVERED" }
            else -> orders
        }
    }

    if (orders.isEmpty() || selectedOrder == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.LocalShipping,
                    contentDescription = "No orders",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("No Active Shipments", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Placed orders will appear here with real-time socket telemetry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "REAL-TIME TELEMETRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text("Order Tracking", style = MaterialTheme.typography.headlineMedium)
                }
                StatusPill(
                    label = if (socketState == SocketConnectionState.LIVE_SYNCED) "SOCKET LIVE" else "LIVE SYNC",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Order Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Active", "Delivered").forEach { filter ->
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = {
                            statusFilter = filter
                            val match = when (filter) {
                                "Active" -> orders.firstOrNull { it.status != "DELIVERED" }
                                "Delivered" -> orders.firstOrNull { it.status == "DELIVERED" }
                                else -> orders.firstOrNull()
                            }
                            if (match != null) onSelectOrder(match.orderNumber)
                        },
                        label = { Text(filter) }
                    )
                }
            }
        }

        // Order Switcher
        if (filteredOrders.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredOrders, key = { it.orderNumber }) { order ->
                        FilterChip(
                            selected = order.orderNumber == selectedOrder.orderNumber,
                            onClick = { onSelectOrder(order.orderNumber) },
                            label = { Text(order.orderNumber, style = MonoCodeStyle) }
                        )
                    }
                }
            }
        }

        // Order Telemetry Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selectedOrder.orderNumber, style = MonoPriceStyle)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val approvalColor = when (selectedOrder.approvalStatus) {
                                "APPROVED" -> MaterialTheme.colorScheme.secondary
                                "REFUNDED" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.tertiary
                            }
                            StatusPill(
                                label = selectedOrder.approvalStatus.replace("_", " "),
                                color = approvalColor
                            )
                            StatusPill(
                                label = selectedOrder.status.replace("_", " "),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = selectedOrder.itemsSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!selectedOrder.refundReason.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Refunded: ${selectedOrder.refundReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Tracking ID", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(selectedOrder.trackingCode, style = MonoCodeStyle)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${selectedOrder.paymentBrand} •••• ${selectedOrder.paymentLast4}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatCurrency(selectedOrder.totalAmount, currencyCode), style = MonoPriceStyle)
                        }
                    }
                    Text(
                        text = "ETA: ${selectedOrder.estimatedDelivery} • ${selectedOrder.carrier}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (selectedOrder.status != "DELIVERED" && selectedOrder.approvalStatus == "APPROVED") {
                            Button(
                                onClick = { onAdvanceStage(selectedOrder.orderNumber) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_live_telemetry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Update")
                            }
                        }
                        OutlinedButton(
                            onClick = { onReorder(selectedOrder) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reorder_items_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reorder")
                        }
                        OutlinedButton(
                            onClick = { showReceiptDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("view_receipt_button")
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Receipt")
                        }
                    }
                }
            }
        }

        // Shipment Timeline
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Shipment Milestones", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    timeline.forEachIndexed { idx, event ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (event.isCompleted) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (event.isCompleted) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Completed",
                                            tint = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                if (idx < timeline.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(44.dp)
                                            .background(
                                                if (event.isCompleted) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                            )
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (event.isCompleted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (event.isCompleted) {
                                        Text(
                                            text = timeFormatter.format(Date(event.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = event.location,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = event.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real-Time Support Chat
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = "Concierge chat",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Live Support Chat", style = MaterialTheme.typography.titleMedium)
                    }

                    messages.forEach { msg ->
                        val isUser = msg.sender == "USER"
                        val isSystem = msg.sender == "SYSTEM"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = when {
                                isUser -> Arrangement.End
                                isSystem -> Arrangement.Center
                                else -> Arrangement.Start
                            }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isUser -> MaterialTheme.colorScheme.primary
                                    isSystem -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = msg.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        isUser -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val quickPrompts = listOf("Where is my package?", "Update delivery note", "Return policy")
                        items(quickPrompts) { prompt ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSendMessage(selectedOrder.orderNumber, prompt) }
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text("Message Verve Concierge...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("support_chat_input")
                        )
                        IconButton(
                            onClick = {
                                if (chatInput.isNotBlank()) {
                                    onSendMessage(selectedOrder.orderNumber, chatInput)
                                    chatInput = ""
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("support_chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send support message",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReceiptDialog) {
        val dateText = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(Date(selectedOrder.createdAt))
        AlertDialog(
            onDismissRequest = { showReceiptDialog = false },
            title = { Text("Digital Receipt • ${selectedOrder.orderNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dateText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(selectedOrder.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal")
                        Text(formatCurrency(selectedOrder.subtotal, currencyCode), style = MonoCodeStyle)
                    }
                    if (selectedOrder.discountAmount > 0.0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Discount")
                            Text("-${formatCurrency(selectedOrder.discountAmount, currencyCode)}", style = MonoCodeStyle)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Shipping")
                        Text(if (selectedOrder.shippingFee == 0.0) "FREE" else formatCurrency(selectedOrder.shippingFee, currencyCode), style = MonoCodeStyle)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Paid")
                        Text(formatCurrency(selectedOrder.totalAmount, currencyCode), style = MonoPriceStyle)
                    }
                    HorizontalDivider()
                    Text("Payment: ${selectedOrder.paymentBrand} •••• ${selectedOrder.paymentLast4}", style = MaterialTheme.typography.bodySmall)
                    Text("Gateway Ref: ${selectedOrder.stripePaymentIntentId}", style = MonoCodeStyle)
                    Text("Approval: ${selectedOrder.approvalStatus}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val receiptText = buildString {
                        appendLine("Verve Digital Receipt - ${selectedOrder.orderNumber}")
                        appendLine("Date: $dateText")
                        appendLine("Items: ${selectedOrder.itemsSummary}")
                        appendLine("Total: ${formatCurrency(selectedOrder.totalAmount, currencyCode)}")
                        appendLine("Payment: ${selectedOrder.paymentBrand} •••• ${selectedOrder.paymentLast4}")
                        appendLine("Reference: ${selectedOrder.stripePaymentIntentId}")
                        appendLine("Status: ${selectedOrder.approvalStatus} / ${selectedOrder.status}")
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Verve Receipt ${selectedOrder.orderNumber}")
                        putExtra(Intent.EXTRA_TEXT, receiptText)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Receipt"))
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReceiptDialog = false }) { Text("Close") }
            }
        )
    }
}
