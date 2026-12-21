package ao.kuvika.alerta

import ao.kuvika.alerta.BuildConfig

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class SupabaseAuth {
    private val http = OkHttpClient()
    private val jsonType = "application/json".toMediaType()

    suspend fun signIn(email: String, password: String): SessionTokens = withContext(Dispatchers.IO) {
        require(BuildConfig.SUPABASE_URL.startsWith("https://")) { "SUPABASE_URL não configurado." }
        require(BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) { "SUPABASE_ANON_KEY não configurada." }
        val body = JSONObject().put("email", email).put("password", password).toString().toRequestBody(jsonType)
        val request = Request.Builder()
            .url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/token?grant_type=password")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Content-Type", "application/json")
            .post(body).build()
        http.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            check(response.isSuccessful) { "Não foi possível iniciar sessão. Verifique as credenciais." }
            val obj = JSONObject(payload)
            SessionTokens(obj.getString("access_token"), obj.getString("refresh_token"))
        }
    }
}
