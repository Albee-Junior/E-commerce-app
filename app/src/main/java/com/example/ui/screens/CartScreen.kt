package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.repository.CartLineItem
import com.example.domain.RecommendedProduct
import com.example.ui.components.ProductVisual
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.MonoPriceStyle

@Composable
fun CartScreen(
    cartLines: List<CartLineItem>,
    recommendations: List<RecommendedProduct>,
    appliedPromoCode: String,
    promoDiscountRate: Double,
    loyaltyPoints: Int,
    currencyCode: String,
    onUpdateQuantity: (Long, Int) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onSaveForLater: (CartLineItem) -> Unit,
    onQuickAddProduct: (ProductEntity) -> Unit,
    onProductClick: (String) -> Unit,
    onApplyPromo: (String) -> Unit,
    onClearPromo: () -> Unit,
    onExploreClick: () -> Unit,
    onCheckoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var promoInput by remember { mutableStateOf("") }
    val subtotal = cartLines.sumOf { it.lineTotal }
    val discount = if (appliedPromoCode == "LOYAL10") 10.0.coerceAtMost(subtotal) else subtotal * promoDiscountRate
    val freeShippingThreshold = 200.0
    val shippingFee = if (subtotal >= freeShippingThreshold || subtotal == 0.0) 0.0 else 15.0
    val total = (subtotal - discount + shippingFee).coerceAtLeast(0.0)
    val inBagIds = remember(cartLines) { cartLines.map { it.product.id }.toSet() }
    val quickAddSuggestions = remember(recommendations, inBagIds) {
        recommendations.filter { it.product.id !in inBagIds }.take(4)
    }

    if (cartLines.isEmpty()) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 20.dp)
                        .testTag("empty_cart_state"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ShoppingBag,
                        contentDescription = "Empty bag",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Your Bag Is Empty",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Explore curated acoustics, titanium wearables, and minimalist footwear.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onExploreClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("empty_cart_explore_button")
                    ) {
                        Text("Browse Collection")
                    }
                }
            }

            if (quickAddSuggestions.isNotEmpty()) {
                item {
                    QuickAddCarousel(
                        title = "Quick Add From Your Picks",
                        suggestions = quickAddSuggestions,
                        currencyCode = currencyCode,
                        onQuickAdd = onQuickAddProduct,
                        onProductClick = onProductClick
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.testTag("cart_header")) {
                Text(
                    text = "SHOPPING BAG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${cartLines.sumOf { it.cartItem.quantity }} Items Ready",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        // Free shipping progress bar
        item {
            val progress = (subtotal / freeShippingThreshold).toFloat().coerceIn(0f, 1f)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (subtotal >= freeShippingThreshold) {
                            "Unlocked complimentary Express Air shipping"
                        } else {
                            "Add ${formatCurrency(freeShippingThreshold - subtotal, currencyCode)} more for free Express shipping"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (subtotal >= freeShippingThreshold) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }

        items(cartLines, key = { it.cartItem.id }) { line ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("cart_item_${line.product.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProductVisual(
                        product = line.product,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onProductClick(line.product.id) }
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = line.product.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${line.cartItem.selectedColor} • ${line.cartItem.selectedSize}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formatCurrency(line.lineTotal, currencyCode),
                                style = MonoPriceStyle
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            onUpdateQuantity(line.cartItem.id, line.cartItem.quantity - 1)
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) { Text("−") }
                                    Text(
                                        text = "${line.cartItem.quantity}",
                                        style = MonoPriceStyle,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            onUpdateQuantity(line.cartItem.id, line.cartItem.quantity + 1)
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) { Text("+") }
                                }
                            }
                        }
                    }
                    Column {
                        IconButton(
                            onClick = { onSaveForLater(line) },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("save_for_later_${line.product.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save ${line.product.name} for later",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onRemoveItem(line.cartItem.id) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove ${line.product.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Promo code row
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (appliedPromoCode.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "PROMO $appliedPromoCode ACTIVE",
                                color = MaterialTheme.colorScheme.secondary
                            )
                            TextButton(onClick = onClearPromo) {
                                Text("Remove")
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = promoInput,
                                    onValueChange = { promoInput = it },
                                    placeholder = { Text("Promo (try VERVE15)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("promo_code_input")
                                )
                                Button(
                                    onClick = { onApplyPromo(promoInput) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("apply_promo_button")
                                ) {
                                    Text("Apply")
                                }
                            }
                            if (loyaltyPoints >= 500) {
                                FilterChip(
                                    selected = false,
                                    onClick = { onApplyPromo("LOYAL10") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Loyalty, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Redeem 500 pts (${formatCurrency(10.0, currencyCode)} off) • Balance: $loyaltyPoints pts") },
                                    modifier = Modifier.testTag("cart_redeem_loyalty_chip")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (quickAddSuggestions.isNotEmpty()) {
            item {
                QuickAddCarousel(
                    title = "Complete Your Setup",
                    suggestions = quickAddSuggestions,
                    currencyCode = currencyCode,
                    onQuickAdd = onQuickAddProduct,
                    onProductClick = onProductClick,
                    horizontalPadding = 0.dp
                )
            }
        }

        // Summary Card & Checkout Button
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryRow("Subtotal", formatCurrency(subtotal, currencyCode))
                    if (discount > 0) {
                        SummaryRow("Promo Discount", "-${formatCurrency(discount, currencyCode)}")
                    }
                    SummaryRow(
                        "Shipping",
                        if (shippingFee == 0.0) "FREE" else formatCurrency(shippingFee, currencyCode)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Estimated Total", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = formatCurrency(total, currencyCode),
                            style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onCheckoutClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("proceed_to_checkout_button")
                    ) {
                        Text("Proceed to Checkout", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddCarousel(
    title: String,
    suggestions: List<RecommendedProduct>,
    currencyCode: String,
    onQuickAdd: (ProductEntity) -> Unit,
    onProductClick: (String) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(suggestions, key = { it.product.id }) { rec ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .width(196.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onProductClick(rec.product.id) }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        ProductVisual(
                            product = rec.product,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = rec.product.name,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatCurrency(rec.product.price, currencyCode),
                            style = MonoPriceStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onQuickAdd(rec.product) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cart_quick_add_${rec.product.id}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add to Bag")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoPriceStyle)
    }
}
