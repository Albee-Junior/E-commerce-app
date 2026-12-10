package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.OrderEntity
import com.example.data.local.ProductEntity
import com.example.data.local.TenantEntity
import com.example.data.local.UserEntity
import com.example.data.remote.MobileMoneyInput
import com.example.data.remote.MobileMoneyProvider
import com.example.data.remote.StripeCardInput
import com.example.data.repository.PaymentMethodType
import com.example.data.repository.StoragePlan
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoPriceStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MerchantDashboardScreen(
    user: UserEntity?,
    tenant: TenantEntity?,
    products: List<ProductEntity>,
    tenantOrders: List<OrderEntity>,
    currencyCode: String,
    onBack: () -> Unit,
    onCreateStore: (String) -> Unit,
    onAddProduct: (name: String, category: String, price: Double, stock: Int, description: String, onDone: () -> Unit) -> Unit,
    onRestockProduct: (productId: String, addUnits: Int) -> Unit,
    onSubscribeStorage: (
        plan: StoragePlan,
        paymentMethod: PaymentMethodType,
        cardInput: StripeCardInput,
        useSavedCard: Boolean,
        mobileMoneyInput: MobileMoneyInput?
    ) -> Unit
) {
    var showAddProduct by remember { mutableStateOf(false) }
    var selectedPlanForUpgrade by remember { mutableStateOf<StoragePlan?>(null) }
    var newStoreName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tenant?.storeName ?: "Merchant Storefront") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("merchant_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (user == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Sign in to access or launch your Merchant Storefront.")
            }
            return@Scaffold
        }

        if (tenant == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text("Launch Your Multi-Tenant Store", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Get an isolated merchant workspace provisioned immediately with 2 starter products, 5 SKU slots, and 50 inventory units. Upgrade storage anytime via Stripe or Mobile Money.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newStoreName,
                    onValueChange = { newStoreName = it },
                    label = { Text("Storefront Name") },
                    placeholder = { Text("e.g. Studio Solis") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("merchant_create_store_input")
                )
                Button(
                    enabled = newStoreName.trim().length >= 3,
                    onClick = { onCreateStore(newStoreName.trim()) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("merchant_create_store_button")
                ) {
                    Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Provision Starter Store")
                }
            }
            return@Scaffold
        }

        val usedSkus = products.size
        val usedUnits = products.sumOf { it.stockCount }
        val skuProgress = (usedSkus.toFloat() / tenant.maxSkuSlots.coerceAtLeast(1)).coerceIn(0f, 1f)
        val unitProgress = (usedUnits.toFloat() / tenant.maxUnitCapacity.coerceAtLeast(1)).coerceIn(0f, 1f)
        val storeGmv = tenantOrders.filter { it.approvalStatus != "REFUNDED" }.sumOf { it.totalAmount }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (tenant.status != "ACTIVE") {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Store Suspended by Platform Admin. Adding new inventory is locked until reactivated.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Plan & Storage Quota Card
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
                            Column {
                                Text("TENANT WORKSPACE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(tenant.storeName, style = MaterialTheme.typography.headlineSmall)
                            }
                            StatusPill(
                                label = "${tenant.subscriptionTier} PLAN",
                                color = if (tenant.subscriptionTier == "STARTER") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Store Revenue", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatCurrency(storeGmv, currencyCode), style = MonoPriceStyle)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Store Orders", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${tenantOrders.size}", style = MonoPriceStyle)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("SKU Slots", style = MaterialTheme.typography.labelMedium)
                                Text("$usedSkus / ${tenant.maxSkuSlots}", style = MonoCodeStyle)
                            }
                            LinearProgressIndicator(
                                progress = { skuProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Inventory Storage Capacity", style = MaterialTheme.typography.labelMedium)
                                Text("$usedUnits / ${tenant.maxUnitCapacity} units", style = MonoCodeStyle)
                            }
                            LinearProgressIndicator(
                                progress = { unitProgress },
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                            )
                        }
                    }
                }
            }

            // Storage Subscription Plans
            item {
                Text("Subscribe to Expand Inventory Storage", style = MaterialTheme.typography.titleMedium)
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(StoragePlan.PRO, StoragePlan.ENTERPRISE).forEach { plan ->
                        val isCurrent = tenant.subscriptionTier == plan.tierCode
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${plan.maxSkus} SKUs • ${plan.maxUnits} inventory units",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "${formatCurrency(plan.monthlyPriceUsd, currencyCode)} / month",
                                        style = MonoPriceStyle,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (isCurrent) {
                                    StatusPill(label = "ACTIVE", color = MaterialTheme.colorScheme.secondary)
                                } else {
                                    Button(
                                        onClick = { selectedPlanForUpgrade = plan },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("subscribe_plan_${plan.tierCode}")
                                    ) {
                                        Icon(Icons.Filled.Upgrade, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Subscribe")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inventory Header + Add Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Store Inventory ($usedSkus)", style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        enabled = tenant.status == "ACTIVE",
                        onClick = { showAddProduct = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("merchant_add_product_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add SKU")
                    }
                }
            }

            items(products, key = { it.id }) { prod ->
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
                            Text(prod.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${prod.category} • ${formatCurrency(prod.price, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Stock: ${prod.stockCount} units", style = MonoCodeStyle)
                        }
                        OutlinedButton(
                            enabled = tenant.status == "ACTIVE",
                            onClick = { onRestockProduct(prod.id, 10) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("restock_${prod.id}")
                        ) {
                            Text("+10 Units")
                        }
                    }
                }
            }

            if (tenantOrders.isNotEmpty()) {
                item {
                    Text("Store Orders (${tenantOrders.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(tenantOrders, key = { it.orderNumber }) { order ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(order.orderNumber, style = MonoCodeStyle)
                                Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${order.paymentBrand} • ${formatCurrency(order.totalAmount, currencyCode)}", style = MonoPriceStyle)
                            }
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
                }
            }
        }
    }

    if (showAddProduct) {
        var name by remember { mutableStateOf("") }
        var priceText by remember { mutableStateOf("149") }
        var stockText by remember { mutableStateOf("5") }
        var description by remember { mutableStateOf("") }
        val categories = listOf("Audio", "Wearables", "Footwear", "Home Tech")
        var selectedCategory by remember { mutableStateOf(categories[0]) }

        AlertDialog(
            onDismissRequest = { showAddProduct = false },
            title = { Text("Add Store SKU") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Product Name") },
                        singleLine = true,
                        modifier = Modifier.testTag("add_sku_name_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Price ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                            label = { Text("Units") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Short Description") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = priceText.toDoubleOrNull() ?: 99.0
                        val stock = stockText.toIntOrNull() ?: 5
                        onAddProduct(name, selectedCategory, price, stock, description) {
                            showAddProduct = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_add_sku_button")
                ) { Text("Save SKU") }
            },
            dismissButton = {
                TextButton(onClick = { showAddProduct = false }) { Text("Cancel") }
            }
        )
    }

    selectedPlanForUpgrade?.let { plan ->
        var payMethod by remember { mutableStateOf(PaymentMethodType.MOBILE_MONEY) }
        var momoProvider by remember { mutableStateOf(MobileMoneyProvider.MTN_MOMO) }
        var momoPhone by remember { mutableStateOf("024 882 9910") }
        var momoPin by remember { mutableStateOf("2468") }

        AlertDialog(
            onDismissRequest = { selectedPlanForUpgrade = null },
            title = { Text("Subscribe to ${plan.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${plan.maxSkus} SKUs • ${plan.maxUnits} units for ${formatCurrency(plan.monthlyPriceUsd, currencyCode)}/mo",
                        fontWeight = FontWeight.SemiBold
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = payMethod == PaymentMethodType.STRIPE_CARD,
                            onClick = { payMethod = PaymentMethodType.STRIPE_CARD },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Saved Card") }
                        SegmentedButton(
                            selected = payMethod == PaymentMethodType.MOBILE_MONEY,
                            onClick = { payMethod = PaymentMethodType.MOBILE_MONEY },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Mobile Money") }
                    }
                    if (payMethod == PaymentMethodType.MOBILE_MONEY) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MobileMoneyProvider.entries.forEach { provider ->
                                FilterChip(
                                    selected = momoProvider == provider,
                                    onClick = { momoProvider = provider },
                                    label = { Text(provider.displayName) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = momoPhone,
                            onValueChange = { momoPhone = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                            label = { Text("MoMo Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = momoPin,
                            onValueChange = { momoPin = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text("MoMo PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true
                        )
                    } else {
                        Text(
                            "Charges your saved ${user?.defaultCardBrand ?: "Visa"} •••• ${user?.defaultCardLast4 ?: "4242"} via Stripe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubscribeStorage(
                            plan,
                            payMethod,
                            StripeCardInput(user?.fullName ?: "", "", "", ""),
                            payMethod == PaymentMethodType.STRIPE_CARD,
                            if (payMethod == PaymentMethodType.MOBILE_MONEY) MobileMoneyInput(momoProvider, momoPhone, momoPin) else null
                        )
                        selectedPlanForUpgrade = null
                    },
                    modifier = Modifier.testTag("confirm_subscription_button")
                ) { Text("Pay & Upgrade") }
            },
            dismissButton = {
                TextButton(onClick = { selectedPlanForUpgrade = null }) { Text("Cancel") }
            }
        )
    }
}
