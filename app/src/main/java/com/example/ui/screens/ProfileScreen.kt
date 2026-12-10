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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.FilterChip
import com.example.data.local.UserEntity
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.MonoCodeStyle

@Composable
fun ProfileScreen(
    user: UserEntity?,
    ordersCount: Int,
    wishlistCount: Int,
    isDarkTheme: Boolean,
    currencyCode: String = "USD",
    onCurrencyChange: (String) -> Unit = {},
    onToggleTheme: () -> Unit,
    onOpenWishlist: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenMerchantDashboard: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onOpenSecurityInbox: () -> Unit = {},
    onOpenLegal: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSignUp: () -> Unit,
    onUpdateAddress: (String, String, String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditAddress by remember { mutableStateOf(false) }

    if (user == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = "Guest account",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Text("Sign in to Verve", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Access saved Stripe cards, personalized drops, and real-time order tracking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onOpenLogin,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_login_button")
                ) {
                    Text("Sign In")
                }
                OutlinedButton(
                    onClick = onOpenSignUp,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_signup_button")
                ) {
                    Text("Create Account")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(if (isDarkTheme) "Dark Mode" else "Light Mode")
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleTheme() },
                        modifier = Modifier.testTag("profile_theme_switch")
                    )
                }
                TextButton(onClick = onOpenSettings) {
                    Text("All Settings")
                }
            }
        }
        return
    }

    val initials = remember(user.fullName) {
        user.fullName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("profile_lazy_column"),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials.ifEmpty { "V" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(label = user.tier, color = MaterialTheme.colorScheme.tertiary)
                            StatusPill(label = user.role, color = MaterialTheme.colorScheme.primary)
                            if (user.ownershipVerified) {
                                StatusPill(label = "VERIFIED", color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }

        // Stats Row (Clickable to Orders & Wishlist)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Orders",
                    value = "$ordersCount",
                    onClick = onOpenOrders,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Saved Items",
                    value = "$wishlistCount",
                    onClick = onOpenWishlist,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Loyalty Rewards Balance
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Loyalty, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Verve Loyalty Points", style = MaterialTheme.typography.titleMedium)
                            val rewardAmount = formatCurrency(10.0, currencyCode)
                            Text(
                                text = if (user.loyaltyPoints >= 500) "Use code LOYAL10 in Bag for $rewardAmount off"
                                else "Earn 10 pts per $1 spent (${500 - user.loyaltyPoints} pts to $rewardAmount reward)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(label = "${user.loyaltyPoints} PTS", color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }

        // Quick Display Currency Selector (USD, GHS Cedis, EUR, GBP)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Display Currency", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("USD", "GHS", "EUR", "GBP").forEach { code ->
                            FilterChip(
                                selected = currencyCode == code,
                                onClick = { onCurrencyChange(code) },
                                label = { Text(if (code == "GHS") "GHS (₵)" else code) },
                                modifier = Modifier.testTag("profile_currency_chip_$code")
                            )
                        }
                    }
                }
            }
        }

        // Quick Dark/Light Mode Switch
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleTheme() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = null,
                            tint = if (isDarkTheme) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Dark Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isDarkTheme) "Obsidian slate active" else "Editorial alabaster active",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleTheme() },
                        modifier = Modifier.testTag("profile_theme_switch")
                    )
                }
            }
        }

        // Address & Payment
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Shipping Address", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { showEditAddress = true }) {
                            Text("Edit")
                        }
                    }
                    Text("${user.savedAddress}\n${user.savedCityZip}\n${user.phone}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CreditCard, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Stripe Vault Card", style = MaterialTheme.typography.titleMedium)
                            Text("${user.defaultCardBrand} •••• ${user.defaultCardLast4}", style = MonoCodeStyle)
                        }
                    }
                    StatusPill(label = "DEFAULT", color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column {
                    ProfileNavRow(
                        icon = Icons.Filled.Storefront,
                        title = if (user.tenantId != null) "Merchant Store & Storage" else "Launch a Merchant Store",
                        onClick = onOpenMerchantDashboard,
                        testTag = "profile_merchant_row"
                    )
                    if (user.role == "ADMIN") {
                        ProfileNavRow(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = "Platform Admin Console",
                            onClick = onOpenAdminDashboard,
                            testTag = "profile_admin_row"
                        )
                    }
                    ProfileNavRow(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = "Saved Items & Wishlist ($wishlistCount)",
                        onClick = onOpenWishlist,
                        testTag = "profile_wishlist_row"
                    )
                    ProfileNavRow(
                        icon = Icons.Outlined.LocalShipping,
                        title = "Order Tracking Dashboard",
                        onClick = onOpenOrders,
                        testTag = "profile_orders_row"
                    )
                    ProfileNavRow(
                        icon = Icons.Filled.MarkEmailUnread,
                        title = "Security Inbox & Fraud Shield",
                        onClick = onOpenSecurityInbox,
                        testTag = "profile_security_inbox_row"
                    )
                    ProfileNavRow(
                        icon = Icons.Filled.Gavel,
                        title = "Privacy Policy & Terms (v${user.acceptedTermsVersion})",
                        onClick = onOpenLegal,
                        testTag = "profile_legal_row"
                    )
                    ProfileNavRow(
                        icon = Icons.Filled.Settings,
                        title = "Settings, Theme & Push Alerts",
                        onClick = onOpenSettings,
                        testTag = "profile_settings_row"
                    )
                    ProfileNavRow(
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        title = "Sign Out",
                        onClick = onSignOut,
                        testTag = "profile_signout_row"
                    )
                }
            }
        }
    }

    if (showEditAddress) {
        var street by remember { mutableStateOf(user.savedAddress) }
        var cityZip by remember { mutableStateOf(user.savedCityZip) }
        var phone by remember { mutableStateOf(user.phone) }
        AlertDialog(
            onDismissRequest = { showEditAddress = false },
            title = { Text("Update Shipping Address") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = street, onValueChange = { street = it }, label = { Text("Street & Apt") })
                    OutlinedTextField(value = cityZip, onValueChange = { cityZip = it }, label = { Text("City, State, Zip") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateAddress(street, cityZip, phone)
                    showEditAddress = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditAddress = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}
