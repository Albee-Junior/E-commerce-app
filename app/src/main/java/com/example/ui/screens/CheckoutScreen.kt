package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.OrderEntity
import com.example.data.local.UserEntity
import com.example.data.remote.MobileMoneyInput
import com.example.data.remote.MobileMoneyProvider
import com.example.data.remote.StripeCardInput
import com.example.data.remote.StripePaymentClient
import com.example.data.repository.CartLineItem
import com.example.data.repository.PaymentMethodType
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoPriceStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckoutScreen(
    user: UserEntity?,
    cartLines: List<CartLineItem>,
    promoDiscountRate: Double,
    currencyCode: String,
    stripeClient: StripePaymentClient,
    onBack: () -> Unit,
    onPlaceOrder: (
        shippingAddress: String,
        deliverySpeed: String,
        paymentMethod: PaymentMethodType,
        cardInput: StripeCardInput,
        useSavedCard: Boolean,
        mobileMoneyInput: MobileMoneyInput?,
        onDone: (OrderEntity) -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    com.example.ui.components.SecureScreenEffect()
    var address by remember(user?.id) {
        mutableStateOf(
            if (user != null) "${user.savedAddress}, ${user.savedCityZip}" else "418 Mercer St, Apt 6B, New York, NY 10013"
        )
    }
    val deliveryOptions = listOf(
        Triple("Standard Ground", "2–3 business days", 0.0),
        Triple("Express Air", "Tomorrow by 2:00 PM", 14.0),
        Triple("Same-Day Courier", "Today by 8:30 PM", 24.0)
    )
    var selectedDelivery by remember { mutableStateOf(deliveryOptions[1]) }

    var paymentMethod by remember { mutableStateOf(PaymentMethodType.STRIPE_CARD) }
    var useSavedCard by remember { mutableStateOf(true) }
    var holderName by remember(user?.id) { mutableStateOf(user?.fullName ?: "Alex Morgan") }
    var cardNumber by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }
    var cvc by remember { mutableStateOf("") }

    var momoProvider by remember { mutableStateOf(MobileMoneyProvider.MTN_MOMO) }
    var momoPhone by remember { mutableStateOf("024 882 9910") }
    var momoPin by remember { mutableStateOf("") }

    var isProcessing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val subtotal = cartLines.sumOf { it.lineTotal }
    val discount = subtotal * promoDiscountRate
    val shippingFee = if (subtotal >= 200.0 && selectedDelivery.first == "Express Air") 0.0 else selectedDelivery.third
    val total = (subtotal - discount + shippingFee).coerceAtLeast(1.0)
    val detectedBrand = stripeClient.detectBrand(cardNumber)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Express Checkout") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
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
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Delivery Destination", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Full Shipping Address") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_address_input")
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Courier Speed", style = MaterialTheme.typography.titleMedium)
                        deliveryOptions.forEach { option ->
                            val isSelected = selectedDelivery.first == option.first
                            val effectiveFee = if (subtotal >= 200.0 && option.first == "Express Air") 0.0 else option.third
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedDelivery = option }
                                    .padding(12.dp)
                                    .testTag("delivery_option_${option.first}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = isSelected, onClick = { selectedDelivery = option })
                                    Column {
                                        Text(option.first, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            option.second,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = if (effectiveFee == 0.0) "FREE" else formatCurrency(effectiveFee, currencyCode),
                                    style = MonoPriceStyle,
                                    color = if (effectiveFee == 0.0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Encrypted",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Payment Method", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                label = if (paymentMethod == PaymentMethodType.STRIPE_CARD) "STRIPE TLS" else "MOMO PAY",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = paymentMethod == PaymentMethodType.STRIPE_CARD,
                                onClick = {
                                    paymentMethod = PaymentMethodType.STRIPE_CARD
                                    errorText = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                modifier = Modifier.testTag("payment_method_stripe")
                            ) {
                                Text("Card (Stripe)")
                            }
                            SegmentedButton(
                                selected = paymentMethod == PaymentMethodType.MOBILE_MONEY,
                                onClick = {
                                    paymentMethod = PaymentMethodType.MOBILE_MONEY
                                    errorText = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                modifier = Modifier.testTag("payment_method_momo")
                            ) {
                                Text("Mobile Money")
                            }
                        }

                        if (paymentMethod == PaymentMethodType.STRIPE_CARD) {
                            val savedBrand = user?.defaultCardBrand ?: "Visa"
                            val savedLast4 = user?.defaultCardLast4 ?: "4242"
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.5.dp,
                                        if (useSavedCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { useSavedCard = true }
                                    .testTag("checkout_saved_card_option"),
                                color = if (useSavedCard) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = useSavedCard, onClick = { useSavedCard = true })
                                        Icon(Icons.Filled.CreditCard, contentDescription = null)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text("$savedBrand •••• $savedLast4", style = MonoCodeStyle)
                                            Text(
                                                "One-tap Stripe Vault",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Filled.VerifiedUser,
                                        contentDescription = "Verified",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.5.dp,
                                        if (!useSavedCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { useSavedCard = false }
                                    .testTag("checkout_new_card_option"),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = !useSavedCard, onClick = { useSavedCard = false })
                                    Text("Pay with a different card", style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            if (!useSavedCard) {
                                OutlinedTextField(
                                    value = holderName,
                                    onValueChange = { holderName = it },
                                    label = { Text("Cardholder Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = cardNumber,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(16)
                                        cardNumber = digits.chunked(4).joinToString(" ")
                                    },
                                    label = { Text("Card Number (${detectedBrand.displayName})") },
                                    placeholder = { Text("4242 4242 4242 4242") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stripe_card_number_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = expiry,
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(4)
                                            expiry = if (digits.length > 2) "${digits.take(2)}/${digits.drop(2)}" else digits
                                        },
                                        label = { Text("MM/YY") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stripe_expiry_input")
                                    )
                                    OutlinedTextField(
                                        value = cvc,
                                        onValueChange = { cvc = it.filter { c -> c.isDigit() }.take(4) },
                                        label = { Text("CVC") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stripe_cvc_input")
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Select Mobile Money Network",
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MobileMoneyProvider.entries.forEach { provider ->
                                    FilterChip(
                                        selected = momoProvider == provider,
                                        onClick = { momoProvider = provider },
                                        label = { Text(provider.displayName) },
                                        modifier = Modifier.testTag("momo_provider_${provider.name}")
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = momoPhone,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() || it == '+' }.take(15)
                                    momoPhone = digits
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.PhoneAndroid, contentDescription = null)
                                },
                                label = { Text("${momoProvider.displayName} Wallet Number") },
                                supportingText = { Text("Prefixes: ${momoProvider.prefixHint}") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("momo_phone_input")
                            )
                            OutlinedTextField(
                                value = momoPin,
                                onValueChange = { momoPin = it.filter { c -> c.isDigit() }.take(6) },
                                label = { Text("4–6 Digit Wallet PIN / OTP") },
                                placeholder = { Text("Enter authorization PIN") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("momo_pin_input")
                            )
                            Text(
                                text = "Orders are queued for Platform Admin verification before dispatch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (errorText != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                Button(
                    enabled = !isProcessing && cartLines.isNotEmpty(),
                    onClick = {
                        if (address.trim().length < 6) {
                            errorText = "Enter a valid delivery address"
                            return@Button
                        }
                        isProcessing = true
                        errorText = null
                        val momo = if (paymentMethod == PaymentMethodType.MOBILE_MONEY) {
                            MobileMoneyInput(momoProvider, momoPhone, momoPin)
                        } else null

                        onPlaceOrder(
                            address.trim(),
                            selectedDelivery.first,
                            paymentMethod,
                            StripeCardInput(holderName, cardNumber, expiry, cvc),
                            useSavedCard,
                            momo,
                            { _ -> isProcessing = false },
                            { err ->
                                isProcessing = false
                                errorText = err
                            }
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("confirm_stripe_payment_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (paymentMethod == PaymentMethodType.MOBILE_MONEY) "Authorizing Mobile Money..."
                            else "Authorizing with Stripe..."
                        )
                    } else {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (paymentMethod == PaymentMethodType.MOBILE_MONEY) {
                                "Pay ${formatCurrency(total, currencyCode)} via ${momoProvider.displayName}"
                            } else {
                                "Pay ${formatCurrency(total, currencyCode)} Now"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
