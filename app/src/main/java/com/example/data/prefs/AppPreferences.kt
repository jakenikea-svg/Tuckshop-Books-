package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tuckshop_prefs")

data class AppPrefsSnapshot(
    val activeShopId: String? = null,
    val pinEnabled: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val ACTIVE_SHOP_ID = stringPreferencesKey("active_shop_id")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
    }

    val prefs: Flow<AppPrefsSnapshot> = context.dataStore.data.map { p ->
        AppPrefsSnapshot(
            activeShopId = p[Keys.ACTIVE_SHOP_ID],
            pinEnabled = p[Keys.PIN_ENABLED] ?: false,
            pinHash = p[Keys.PIN_HASH],
            pinSalt = p[Keys.PIN_SALT]
        )
    }

    suspend fun setActiveShopId(shopId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_SHOP_ID] = shopId }
    }

    suspend fun setPin(pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashPin(pin, saltB64)
        context.dataStore.edit {
            it[Keys.PIN_ENABLED] = true
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = saltB64
        }
    }

    suspend fun disablePin() {
        context.dataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }

    fun verifyPin(pin: String, snapshot: AppPrefsSnapshot): Boolean {
        val salt = snapshot.pinSalt ?: return false
        val expected = snapshot.pinHash ?: return false
        val computed = hashPin(pin, salt)
        return MessageDigest.isEqual(
            computed.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
