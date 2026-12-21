package ao.kuvika.alerta

import ao.kuvika.alerta.BuildConfig

import android.content.Context
import android.os.Build
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object FcmDeviceCoordinator {
    fun registerAfterLogin(context: Context) {
        if (!FirebaseBootstrap.initialize(context)) return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { FirebaseMessaging.getInstance().token.await() }
                .onSuccess { registerToken(context.applicationContext, it) }
        }
    }

    fun registerToken(context: Context, token: String) {
        if (token.isBlank()) return
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val accessToken = SecureSession(appContext).accessToken() ?: return@launch
            runCatching { DeviceRegistrationRepository(appContext).register(accessToken, token) }
        }
    }
}

private class DeviceRegistrationRepository(private val context: Context) {
    private val http = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()

    fun register(accessToken: String, fcmToken: String) {
        val userId = JwtClaims.subject(accessToken) ?: return
        val companyId = profileCompanyId(accessToken, userId) ?: return
        val session = SecureSession(context)
        val deviceIdHash = sha256(session.deviceId())
        val payload = JSONObject().apply {
            put("company_id", companyId)
            put("user_id", userId)
            put("device_key_hash", deviceIdHash)
            put("device_label", "Android ${Build.MODEL.take(80)}")
            put("app_version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            put("notification_permission", Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED)
            put("last_seen_at", java.time.Instant.now().toString())
            put("last_fcm_token_at", java.time.Instant.now().toString())
            put("is_active", true)
            put("fcm_token", fcmToken)
            put("platform", "android")
        }
        val request = Request.Builder()
            .url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/kuvika_devices?on_conflict=company_id,device_key_hash")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $accessToken")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(payload.toString().toRequestBody(json))
            .build()
        http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Falha ao registrar dispositivo FCM: HTTP ${response.code}" }
        }
    }

    private fun profileCompanyId(accessToken: String, userId: String): String? {
        val request = Request.Builder()
            .url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/profiles?select=company_id&id=eq.$userId")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $accessToken")
            .get().build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val array = JSONArray(response.body?.string().orEmpty())
            array.optJSONObject(0)?.optString("company_id")?.takeIf { it.isNotBlank() }
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

private object JwtClaims {
    fun subject(jwt: String): String? = runCatching {
        val payload = jwt.split('.')[1]
        val decoded = Base64.getUrlDecoder().decode(payload)
        JSONObject(String(decoded, Charsets.UTF_8)).optString("sub").takeIf { it.isNotBlank() }
    }.getOrNull()
}
