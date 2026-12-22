package com.example.aiquotawidget

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

data class AgentQuotaUpdate(
    val id: String,
    val usagePercent: Int,
    val resetOverride: String? = null
)

/**
 * Fetches a continuously updated quota JSON file from a NAS over HTTP/HTTPS or FTP.
 *
 * Supported URL examples:
 * - http://100.x.x.x:8080/quota.json
 * - https://nas.example.ts.net/quota.json
 * - ftp://100.x.x.x:21/quota.json  (put read-only ID & password in the auth fields)
 *
 * Supported JSON formats:
 *
 * 1) Object keyed by agent id:
 * {
 *   "muse": { "percent": 42, "resetText": "월 09:00 · D-4" },
 *   "gemini": { "used": 68, "limit": 100 },
 *   "antigravity": 88,
 *   "gpt": { "percent": 54 }
 * }
 *
 * 2) Array under "agents":
 * {
 *   "agents": [
 *     { "id": "muse", "percent": 42, "resetText": "월 09:00 · D-4" }
 *   ]
 * }
 */
object QuotaCollector {
    private const val PREFS_NAME = "ai_quota_prefs"
    private const val KEY_ENDPOINT_URL = "quota_endpoint_url"
    private const val KEY_AUTH_USER = "quota_auth_user"
    private const val KEY_AUTH_SECRET = "quota_auth_secret"
    private const val KEY_LAST_SYNC = "quota_last_sync"
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val executor = Executors.newSingleThreadExecutor()

    fun getEndpointUrl(context: Context): String =
        prefs(context).getString(KEY_ENDPOINT_URL, "").orEmpty().trim()

    fun getAuthUser(context: Context): String =
        prefs(context).getString(KEY_AUTH_USER, "").orEmpty().trim()

    fun getAuthSecret(context: Context): String =
        prefs(context).getString(KEY_AUTH_SECRET, "").orEmpty()

    fun getLastSync(context: Context): String =
        prefs(context).getString(KEY_LAST_SYNC, "").orEmpty()

    fun saveConfig(context: Context, url: String, authUser: String, authSecret: String) {
        prefs(context).edit()
            .putString(KEY_ENDPOINT_URL, url.trim())
            .putString(KEY_AUTH_USER, authUser.trim())
            .putString(KEY_AUTH_SECRET, authSecret)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun fetchAsync(
        context: Context,
        onResult: (Result<List<AgentQuotaUpdate>>) -> Unit
    ) {
        val urlString = getEndpointUrl(context)
        if (urlString.isBlank()) {
            onResult(Result.failure(IllegalStateException("NAS JSON URL이 설정되지 않았습니다.")))
            return
        }

        val authUser = getAuthUser(context)
        val authSecret = getAuthSecret(context)
        val appContext = context.applicationContext

        executor.execute {
            val result = runCatching {
                val body = if (urlString.startsWith("ftp://", ignoreCase = true)) {
                    fetchOverFtp(urlString, authUser, authSecret)
                } else {
                    fetchOverHttp(urlString, authUser, authSecret)
                }

                val updates = parseJson(body)
                if (updates.isEmpty()) {
                    error("JSON에서 인식할 수 있는 쿼터 항목(muse/gemini/antigravity/gpt)이 없습니다.")
                }
                updates.forEach { update ->
                    QuotaRepository.saveUsage(
                        appContext,
                        update.id,
                        update.usagePercent,
                        update.resetOverride
                    )
                }
                val syncStamp = LocalTime.now().format(TIME_FMT)
                prefs(appContext).edit().putString(KEY_LAST_SYNC, syncStamp).apply()
                AiQuotaWidgetProvider.updateAll(appContext)
                updates
            }
            onResult(result)
        }
    }

    private fun fetchOverHttp(urlString: String, authUser: String, authSecret: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            applyAuthHeader(this, authUser, authSecret)
        }

        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code 응답 (주소 또는 인증 정보를 확인하세요)")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchOverFtp(urlString: String, authUser: String, authSecret: String): String {
        val finalUrl = buildFtpUrlWithAuth(urlString, authUser, authSecret)
        val connection = URL(finalUrl).openConnection().apply {
            connectTimeout = 7000
            readTimeout = 7000
            useCaches = false
        }
        return connection.getInputStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun buildFtpUrlWithAuth(rawUrl: String, authUser: String, authSecret: String): String {
        if (authUser.isBlank() || authSecret.isBlank()) return rawUrl
        val schemePrefix = "ftp://"
        val withoutScheme = rawUrl.substring(schemePrefix.length)
        val authorityEnd = withoutScheme.indexOf('/').let { if (it == -1) withoutScheme.length else it }
        val authority = withoutScheme.substring(0, authorityEnd)
        if (authority.contains('@')) return rawUrl

        val encodedUser = URLEncoder.encode(authUser, "UTF-8").replace("+", "%20")
        val encodedPass = URLEncoder.encode(authSecret, "UTF-8").replace("+", "%20")
        return "$schemePrefix$encodedUser:$encodedPass@$withoutScheme"
    }

    private fun applyAuthHeader(connection: HttpURLConnection, user: String, secret: String) {
        if (secret.isBlank()) return
        if (user.isNotBlank()) {
            val raw = "$user:$secret".toByteArray(Charsets.UTF_8)
            val encoded = Base64.encodeToString(raw, Base64.NO_WRAP)
            connection.setRequestProperty("Authorization", "Basic $encoded")
        } else {
            connection.setRequestProperty("Authorization", "Bearer $secret")
        }
    }

    internal fun parseJson(raw: String): List<AgentQuotaUpdate> {
        val root = JSONObject(raw)
        val results = mutableListOf<AgentQuotaUpdate>()

        val agentsArray = root.optJSONArray("agents")
        if (agentsArray != null) {
            for (i in 0 until agentsArray.length()) {
                val item = agentsArray.optJSONObject(i) ?: continue
                val id = item.optString("id").trim().lowercase()
                if (id.isEmpty()) continue
                parseEntry(id, item)?.let(results::add)
            }
            return results
        }

        val knownIds = listOf("muse", "gemini", "antigravity", "gpt")
        knownIds.forEach { id ->
            if (!root.has(id)) return@forEach
            val value = root.opt(id)
            when (value) {
                is Number -> results.add(
                    AgentQuotaUpdate(id, value.toInt().coerceIn(0, 100))
                )
                is JSONObject -> parseEntry(id, value)?.let(results::add)
            }
        }
        return results
    }

    private fun parseEntry(id: String, obj: JSONObject): AgentQuotaUpdate? {
        val percent = when {
            obj.has("percent") -> obj.optDouble("percent", Double.NaN)
            obj.has("used") && obj.has("limit") -> {
                val used = obj.optDouble("used", Double.NaN)
                val limit = obj.optDouble("limit", Double.NaN)
                if (used.isFinite() && limit.isFinite() && limit > 0) (used / limit) * 100.0 else Double.NaN
            }
            else -> Double.NaN
        }
        if (!percent.isFinite()) return null

        val resetText = obj.optString("resetText").takeIf { it.isNotBlank() }
            ?: obj.optString("reset_text").takeIf { it.isNotBlank() }

        return AgentQuotaUpdate(
            id = id,
            usagePercent = percent.toInt().coerceIn(0, 100),
            resetOverride = resetText
        )
    }
}
