package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "verve_prefs")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val pushShipmentsEnabled: Boolean = true,
    val priceDropAlertsEnabled: Boolean = true,
    val biometricCheckoutEnabled: Boolean = false,
    val personalizedRecommendationsEnabled: Boolean = true,
    val currencyCode: String = "USD",
    val backendBaseUrl: String = "https://api.verve-commerce.internal",
    val loggedInUserId: String? = "user_demo_01"
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PUSH_SHIPMENTS = booleanPreferencesKey("push_shipments")
        val PRICE_DROP_ALERTS = booleanPreferencesKey("price_drop_alerts")
        val BIOMETRIC_CHECKOUT = booleanPreferencesKey("biometric_checkout")
        val PERSONALIZED_RECS = booleanPreferencesKey("personalized_recommendations")
        val CURRENCY = stringPreferencesKey("currency_code")
        val BACKEND_URL = stringPreferencesKey("backend_base_url")
        val LOGGED_IN_USER_ID = stringPreferencesKey("logged_in_user_id")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.DARK)
        val storedUser = prefs[Keys.LOGGED_IN_USER_ID]
        val userId = when {
            storedUser == null -> "user_demo_01" // First launch defaults to demo user
            storedUser.isEmpty() -> null // Explicitly signed out
            else -> storedUser
        }
        UserSettings(
            themeMode = mode,
            pushShipmentsEnabled = prefs[Keys.PUSH_SHIPMENTS] ?: true,
            priceDropAlertsEnabled = prefs[Keys.PRICE_DROP_ALERTS] ?: true,
            biometricCheckoutEnabled = prefs[Keys.BIOMETRIC_CHECKOUT] ?: false,
            personalizedRecommendationsEnabled = prefs[Keys.PERSONALIZED_RECS] ?: true,
            currencyCode = prefs[Keys.CURRENCY] ?: "USD",
            backendBaseUrl = prefs[Keys.BACKEND_URL] ?: "https://api.verve-commerce.internal",
            loggedInUserId = userId
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPushShipmentsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PUSH_SHIPMENTS] = enabled }
    }

    suspend fun setPriceDropAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRICE_DROP_ALERTS] = enabled }
    }

    suspend fun setBiometricCheckoutEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_CHECKOUT] = enabled }
    }

    suspend fun setPersonalizedRecommendationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PERSONALIZED_RECS] = enabled }
    }

    suspend fun setCurrencyCode(code: String) {
        context.dataStore.edit { it[Keys.CURRENCY] = code }
    }

    suspend fun setBackendBaseUrl(url: String) {
        context.dataStore.edit { it[Keys.BACKEND_URL] = url.trim() }
    }

    suspend fun setLoggedInUserId(userId: String?) {
        context.dataStore.edit { it[Keys.LOGGED_IN_USER_ID] = userId ?: "" }
    }
}
