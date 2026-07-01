package com.doodle.core.datastore

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores the AI provider API key in Android Keystore-backed encrypted
 * preferences. The key never appears in DataStore, logs, or backups.
 *
 * Note: uses `androidx.security:security-crypto`. If you migrate off this
 * (Google has signalled deprecation), swap the [prefs] implementation while
 * keeping this class's API stable — nothing else references the storage details.
 */
class SecureKeyStore(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun getApiKey(): String? = prefs.getString(KEY_API, null)?.takeIf { it.isNotBlank() }

    fun hasApiKey(): Boolean = !getApiKey().isNullOrBlank()

    fun setApiKey(key: String) {
        prefs.edit().putString(KEY_API, key.trim()).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API).apply()
    }

    private companion object {
        const val FILE_NAME = "doodle_secure_prefs"
        const val KEY_API = "anthropic_api_key"
    }
}
