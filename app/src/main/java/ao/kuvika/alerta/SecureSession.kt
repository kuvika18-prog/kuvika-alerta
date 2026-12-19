package ao.kuvika.alerta

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class SessionTokens(val accessToken: String, val refreshToken: String)

class SecureSession(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "kuvika_secure_session",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun save(tokens: SessionTokens) {
        prefs.edit().putString("access_token", tokens.accessToken)
            .putString("refresh_token", tokens.refreshToken).apply()
    }

    fun accessToken(): String? = prefs.getString("access_token", null)
    fun clear() { prefs.edit().clear().apply() }
}
