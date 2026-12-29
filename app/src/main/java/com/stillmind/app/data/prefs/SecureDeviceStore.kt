package com.stillmind.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import java.util.UUID

class SecureDeviceStore(context: Context) {
    private val prefs: SharedPreferences

    init {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        prefs = EncryptedSharedPreferences.create(
            PREFS_NAME,
            masterKeyAlias,
            context.applicationContext,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun installId(): String {
        val existing = prefs.getString(KEY_INSTALL_ID, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_INSTALL_ID, created).apply()
        return created
    }

    fun deviceToken(): String = prefs.getString(KEY_DEVICE_TOKEN, "").orEmpty()

    fun setDeviceToken(value: String) {
        prefs.edit().putString(KEY_DEVICE_TOKEN, value.trim()).apply()
    }

    fun clearDeviceToken() {
        prefs.edit().remove(KEY_DEVICE_TOKEN).apply()
    }

    companion object {
        const val PREFS_NAME = "stillmind_device_prefs"
        private const val KEY_INSTALL_ID = "install_id"
        private const val KEY_DEVICE_TOKEN = "device_token"
    }
}
