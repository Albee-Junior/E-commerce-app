package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.security.GoogleAuthManager
import com.example.security.VerifiedGoogleIdentity
import com.example.ui.components.SecureScreenEffect
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    errorMessage: String?,
    onBack: () -> Unit,
    onLogin: (String, String) -> Unit,
    onGoogleAuthSuccess: (VerifiedGoogleIdentity) -> Unit = {},
    onGoogleAuthError: (String) -> Unit = {},
    onForgotPassword: () -> Unit,
    onNavigateSignUp: () -> Unit
) {
    SecureScreenEffect()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign In") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Welcome Back", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Sign in to manage orders, open your merchant storefront, or access platform admin controls.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input")
            )

            if (errorMessage != null) {
                ErrorBanner(errorMessage)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onForgotPassword, modifier = Modifier.testTag("login_forgot_password_button")) {
                    Text("Forgot Password?")
                }
            }

            Button(
                onClick = { onLogin(email, password) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("login_submit_button")
            ) {
                Text("Sign In", fontWeight = FontWeight.SemiBold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text("OR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(modifier = Modifier.weight(1f))
            }

            GoogleAuthActionButton(
                label = "Continue with Google",
                testTag = "login_google_button",
                onAuthSuccess = onGoogleAuthSuccess,
                onAuthError = onGoogleAuthError
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick-Fill Role Accounts",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = email == "alex.morgan@verve.shop",
                        onClick = {
                            email = "alex.morgan@verve.shop"
                            password = "Verve2026!"
                        },
                        label = { Text("Customer") },
                        modifier = Modifier.testTag("login_demo_fill_button")
                    )
                    FilterChip(
                        selected = email == "merchant@verve.shop",
                        onClick = {
                            email = "merchant@verve.shop"
                            password = "Merchant2026!"
                        },
                        label = { Text("Merchant") },
                        modifier = Modifier.testTag("login_demo_merchant_button")
                    )
                    FilterChip(
                        selected = email == "admin@verve.shop",
                        onClick = {
                            email = "admin@verve.shop"
                            password = "VerveAdmin2026!"
                        },
                        label = { Text("Platform Admin") },
                        modifier = Modifier.testTag("login_demo_admin_button")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(onClick = onNavigateSignUp, modifier = Modifier.testTag("login_to_signup_button")) {
                    Text("New to Verve? Create an account")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SignUpScreen(
    errorMessage: String?,
    externalLegalAccepted: Boolean,
    onBack: () -> Unit,
    onOpenLegal: (tab: String) -> Unit,
    onSignUp: (
        fullName: String,
        email: String,
        password: String,
        registerAsMerchant: Boolean,
        storeName: String,
        acceptedLegal: Boolean,
        marketingOptIn: Boolean
    ) -> Unit,
    onGoogleSignUp: (
        identity: VerifiedGoogleIdentity,
        registerAsMerchant: Boolean,
        storeName: String,
        acceptedLegal: Boolean,
        marketingOptIn: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    onGoogleAuthError: (String) -> Unit = {},
    onNavigateLogin: () -> Unit
) {
    SecureScreenEffect()
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var registerAsMerchant by remember { mutableStateOf(false) }
    var storeName by remember { mutableStateOf("") }
    var acceptedLegal by remember(externalLegalAccepted) { mutableStateOf(externalLegalAccepted) }
    var marketingOptIn by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val strength = remember(password) {
        var score = 0f
        if (password.length >= 6) score += 0.35f
        if (password.any { it.isDigit() }) score += 0.3f
        if (password.any { !it.isLetterOrDigit() || it.isUpperCase() }) score += 0.35f
        score.coerceIn(0f, 1f)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Account") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Join Verve", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Shop luxury drops or launch your own multi-tenant storefront with Starter inventory.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_name_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_password_input")
            )

            LinearProgressIndicator(
                progress = { strength },
                color = if (strength >= 0.7f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_confirm_password_input")
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Open a Merchant Store", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Includes 5 SKUs / 50 Units Starter storage",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = registerAsMerchant,
                            onCheckedChange = { registerAsMerchant = it },
                            modifier = Modifier.testTag("signup_merchant_switch")
                        )
                    }

                    if (registerAsMerchant) {
                        OutlinedTextField(
                            value = storeName,
                            onValueChange = { storeName = it },
                            label = { Text("Storefront Name") },
                            placeholder = { Text("e.g. Atelier Nord") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_store_name_input")
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = acceptedLegal,
                            onCheckedChange = {
                                acceptedLegal = it
                                if (it) localError = null
                            },
                            modifier = Modifier.testTag("signup_legal_checkbox")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "I accept the Verve Privacy Policy and Terms of Service (required)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { onOpenLegal("privacy") },
                                    modifier = Modifier.testTag("signup_read_privacy_button")
                                ) {
                                    Text("Read Privacy Policy")
                                }
                                TextButton(
                                    onClick = { onOpenLegal("terms") },
                                    modifier = Modifier.testTag("signup_read_terms_button")
                                ) {
                                    Text("Read Terms")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Send me exclusive drops & promo codes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 12.dp)
                        )
                        Switch(
                            checked = marketingOptIn,
                            onCheckedChange = { marketingOptIn = it },
                            modifier = Modifier.testTag("signup_marketing_switch")
                        )
                    }
                }
            }

            val shownError = localError ?: errorMessage
            if (shownError != null) {
                ErrorBanner(shownError)
            }

            Button(
                onClick = {
                    if (password != confirmPassword) {
                        localError = "Passwords do not match"
                    } else if (registerAsMerchant && storeName.trim().length < 3) {
                        localError = "Store name must be at least 3 characters"
                    } else if (!acceptedLegal) {
                        localError = "Please read and accept the Privacy Policy and Terms of Service"
                    } else {
                        localError = null
                        onSignUp(fullName, email, password, registerAsMerchant, storeName.trim(), acceptedLegal, marketingOptIn)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("signup_submit_button")
            ) {
                Text(
                    if (registerAsMerchant) "Create Account & Launch Store" else "Create Account",
                    fontWeight = FontWeight.SemiBold
                )
            }

            GoogleAuthActionButton(
                label = "Sign Up with Google",
                testTag = "signup_google_button",
                onValidateBeforeLaunch = {
                    when {
                        !acceptedLegal -> {
                            localError = "Please accept Privacy Policy & Terms before Google Sign-Up"
                            false
                        }
                        registerAsMerchant && storeName.trim().length < 3 -> {
                            localError = "Enter a store name (at least 3 characters)"
                            false
                        }
                        else -> {
                            localError = null
                            true
                        }
                    }
                },
                onAuthSuccess = { identity ->
                    onGoogleSignUp(identity, registerAsMerchant, storeName.trim(), acceptedLegal, marketingOptIn)
                },
                onAuthError = { err ->
                    localError = err
                    onGoogleAuthError(err)
                }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onNavigateLogin) {
                    Text("Already have an account? Sign in")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordScreen(
    errorMessage: String?,
    onBack: () -> Unit,
    onRequestCode: (String) -> Unit
) {
    var email by remember { mutableStateOf("alex.morgan@verve.shop") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Forgot Password") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Recover Access", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Enter your account email and we will send a 6-digit security verification code.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Account Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forgot_email_input")
            )

            if (errorMessage != null) {
                ErrorBanner(errorMessage)
            }

            Button(
                onClick = { onRequestCode(email) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("forgot_send_code_button")
            ) {
                Text("Send Verification Code")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordResetScreen(
    prefilledEmail: String,
    demoOtpHint: String?,
    errorMessage: String?,
    onBack: () -> Unit,
    onResetPassword: (String, String, String) -> Unit
) {
    SecureScreenEffect()
    var email by remember(prefilledEmail) { mutableStateOf(prefilledEmail) }
    var otp by remember { mutableStateOf(demoOtpHint ?: "") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reset Password") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Set New Password", style = MaterialTheme.typography.headlineLarge)
            if (demoOtpHint != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Verification code sent: $demoOtpHint",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = otp,
                onValueChange = { otp = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text("6-Digit Code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_otp_input")
            )
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("New Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_new_password_input")
            )
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm New Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val shownError = localError ?: errorMessage
            if (shownError != null) {
                ErrorBanner(shownError)
            }

            Button(
                onClick = {
                    if (newPassword != confirmPassword) {
                        localError = "Passwords do not match"
                    } else {
                        localError = null
                        onResetPassword(email, otp, newPassword)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("reset_submit_button")
            ) {
                Text("Update Password")
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
fun GoogleAuthActionButton(
    label: String,
    testTag: String,
    onValidateBeforeLaunch: () -> Boolean = { true },
    onAuthSuccess: (VerifiedGoogleIdentity) -> Unit,
    onAuthError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = {
            if (!onValidateBeforeLaunch()) return@OutlinedButton
            isLoading = true
            GoogleAuthManager.onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { identity ->
                    isLoading = false
                    onAuthSuccess(identity)
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                onAuthCancelled = {
                    isLoading = false
                }
            )
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag(testTag)
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.AccountCircle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpVerificationScreen(
    email: String,
    purpose: String,
    reason: String?,
    demoOtpHint: String?,
    errorMessage: String?,
    onBack: () -> Unit,
    onVerifyOtp: (String, String) -> Unit,
    onResendOtp: (String, String) -> Unit
) {
    SecureScreenEffect()
    var otpCode by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verify Ownership") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("otp_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                StatusPill(label = "OWNERSHIP CHALLENGE", color = MaterialTheme.colorScheme.secondary)
            }
            Text("Confirm Account Ownership", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = reason ?: "We sent a custom 6-digit Verve security email to $email. Enter the code below within 5 minutes.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (demoOtpHint != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Email Outbox Preview Code: $demoOtpHint (check Security Inbox for full branded email)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = otpCode,
                onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text("6-Digit Ownership Code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("otp_code_input")
            )

            if (errorMessage != null) {
                ErrorBanner(errorMessage)
            }

            Button(
                onClick = { onVerifyOtp(email, otpCode) },
                enabled = otpCode.length == 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("otp_verify_button")
            ) {
                Text("Verify Account Ownership", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { onResendOtp(email, purpose) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("otp_resend_button")
            ) {
                Text("Resend 6-Digit Code")
            }
        }
    }
}
