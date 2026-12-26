package com.cherryblossomdev.greywire.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

// Stores the login JWT in encrypted prefs, as the Prosaurus app does.
// The prefs file name is excluded from backups (res/xml/backup_rules.xml).
class TokenManager(private val context: Context) {

    private val sharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        const val PREFS_NAME = "greywire_secure_prefs"
        private const val KEY_JWT_TOKEN = "jwt_token"
        private const val KEY_USERNAME = "username"
        private const val KEY_VISITOR_ID = "visitor_id"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
    }

    // A random id for analytics (AnalyticsRepository), as the Prosaurus app and
    // the website keep one. Not a hardware id, and kept through sign out.
    fun getOrCreateVisitorId(): String {
        sharedPreferences.getString(KEY_VISITOR_ID, null)?.let { return it }
        val id = java.util.UUID.randomUUID().toString()
        sharedPreferences.edit().putString(KEY_VISITOR_ID, id).apply()
        return id
    }

    /** Whether the app has asked to send notifications (once per install, kept through sign out). */
    var askedForNotifications: Boolean
        get() = sharedPreferences.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) = sharedPreferences.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, value).apply()

    fun saveToken(token: String) {
        sharedPreferences.edit().putString(KEY_JWT_TOKEN, token).apply()
    }

    /**
     * Saves a refreshed token, but only over the one it was issued for: an answer
     * that arrives after sign out must not sign the user back in.
     */
    @Synchronized
    fun replaceToken(sent: String, refreshed: String) {
        if (getToken() == sent) saveToken(refreshed)
    }

    fun getToken(): String? = sharedPreferences.getString(KEY_JWT_TOKEN, null)

    fun getBearerToken(): String? = getToken()?.let { "Bearer $it" }

    fun saveUsername(username: String) {
        sharedPreferences.edit().putString(KEY_USERNAME, username).apply()
    }

    fun getUsername(): String? = sharedPreferences.getString(KEY_USERNAME, null)

    @Synchronized
    fun clearAll() {
        sharedPreferences.edit()
            .remove(KEY_JWT_TOKEN)
            .remove(KEY_USERNAME)
            .apply()
    }

    fun isLoggedIn(): Boolean = getToken() != null
}
