package com.museai.container

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.security.SecureRandom
import javax.net.ssl.SSLException

@Immutable
data class SpaceConfig(
    val baseUrl: String = CloudflareSpaceClient.DEFAULT_SPACE_URL,
    val roomName: String = "",
    val token: String = "",
    val displayName: String = "Anda"
) {
    val normalizedBaseUrl: String
        get() = baseUrl.trim().trimEnd('/')

    val normalizedRoom: String
        get() = roomName.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "-")
            .trim('-')
            .ifEmpty { "main" }

    val isConfigured: Boolean
        get() = normalizedBaseUrl.startsWith("https://") && normalizedBaseUrl.length > 10
}

@Immutable
data class SpaceMessage(
    val id: Long,
    val sender: String,
    val role: String,
    val text: String,
    val mentions: List<String> = emptyList(),
    val createdAt: Long = 0L
)

internal class CloudflareSpaceClient(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()
    private val roomDir = java.io.File(context.applicationContext.filesDir, "group_rooms").apply { mkdirs() }
    private val localStores = java.util.concurrent.ConcurrentHashMap<String, LocalSpaceStore>()

    private fun local(config: SpaceConfig): LocalSpaceStore =
        localStores.getOrPut(config.normalizedRoom) {
            LocalSpaceStore(java.io.File(roomDir, "${config.normalizedRoom}.json"))
        }

    fun loadConfig(): SpaceConfig {
        var baseUrl = (prefs.getString(KEY_BASE_URL, "") ?: "").trim()
        var roomName = (prefs.getString(KEY_ROOM_NAME, "") ?: "").trim()
        var token = (prefs.getString(KEY_TOKEN, "") ?: "").trim()
        val displayName = (prefs.getString(KEY_DISPLAY_NAME, "Anda") ?: "Anda").trim().ifEmpty { "Anda" }

        var dirty = false
        if (baseUrl.isEmpty()) {
            baseUrl = DEFAULT_SPACE_URL
            dirty = true
        }
        val usingDefaultServer = baseUrl.equals(DEFAULT_SPACE_URL, ignoreCase = true)
        if (roomName.isEmpty() || (usingDefaultServer && roomName == "main" && token.isEmpty())) {
            roomName = generatePrivateRoomId()
            dirty = true
        }
        if (usingDefaultServer && token.isEmpty()) {
            token = generatePrivateToken()
            dirty = true
        }

        val config = SpaceConfig(
            baseUrl = baseUrl,
            roomName = roomName,
            token = token,
            displayName = displayName
        )
        return if (dirty) saveConfig(config) else config
    }

    fun saveConfig(config: SpaceConfig): SpaceConfig {
        val clean = config.copy(
            baseUrl = config.normalizedBaseUrl.ifEmpty { DEFAULT_SPACE_URL },
            roomName = config.normalizedRoom,
            token = config.token.trim(),
            displayName = config.displayName.trim().ifEmpty { "Anda" }
        )
        prefs.edit()
            .putString(KEY_BASE_URL, clean.baseUrl)
            .putString(KEY_ROOM_NAME, clean.roomName)
            .putString(KEY_TOKEN, clean.token)
            .putString(KEY_DISPLAY_NAME, clean.displayName)
            .apply()
        return clean
    }

    fun createFreshPrivateConfig(currentDisplayName: String): SpaceConfig {
        return saveConfig(
            SpaceConfig(
                baseUrl = DEFAULT_SPACE_URL,
                roomName = generatePrivateRoomId(),
                token = generatePrivateToken(),
                displayName = currentDisplayName.ifBlank { "Anda" }
            )
        )
    }

    private fun generatePrivateRoomId(): String = "ms-${randomAlnum(10)}"

    private fun generatePrivateToken(): String = randomAlnum(20)

    private fun randomAlnum(length: Int): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(alphabet[secureRandom.nextInt(alphabet.length)])
        }
        return sb.toString()
    }

    suspend fun testHealth(config: SpaceConfig): Result<String> = withContext(Dispatchers.IO) {
        runSafeNetwork(tr("Gagal terhubung ke ruang grup", "Could not connect to the group room")) {
            require(config.isConfigured) { tr("Layanan ruang grup belum siap", "The group room service is not ready") }
            val encodedRoom = URLEncoder.encode(config.normalizedRoom, "UTF-8")
            val endpoint = "${config.normalizedBaseUrl}/api/health?room=$encodedRoom"
            val conn = openConnection(endpoint, "GET", config.token)
            try {
                val code = conn.responseCode
                val body = readBody(conn, code)
                if (code !in 200..299) {
                    val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    error(err?.takeIf { it.isNotBlank() } ?: tr("Server merespons HTTP $code", "The server answered HTTP $code"))
                }
                val json = JSONObject(body)
                if (!json.optBoolean("ok", false)) {
                    error(json.optString("error", tr("Health check gagal", "Health check failed")))
                }
                tr("Terhubung ke Space (room #${config.normalizedRoom})", "Connected to Space (room #${config.normalizedRoom})")
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun fetchMessages(config: SpaceConfig, afterId: Long = 0L): Result<List<SpaceMessage>> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext runCatching { local(config).fetch(afterId) }
            runSafeNetwork(tr("Gagal memuat pesan grup", "Could not load group messages"), retryOnce = true) {
                require(config.isConfigured) { tr("Layanan ruang grup belum siap", "The group room service is not ready") }
                val encodedRoom = URLEncoder.encode(config.normalizedRoom, "UTF-8")
                val endpoint = "${config.normalizedBaseUrl}/api/messages?room=$encodedRoom&after=$afterId&limit=100"
                val conn = openConnection(endpoint, "GET", config.token)
                try {
                    val code = conn.responseCode
                    val body = readBody(conn, code)
                    if (code !in 200..299) {
                        val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                        error(err?.takeIf { it.isNotBlank() } ?: tr("Gagal memuat pesan (HTTP $code)", "Could not load messages (HTTP $code)"))
                    }
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("messages") ?: JSONArray()
                    buildList(arr.length()) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            add(parseMessage(item))
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun postMessage(
        config: SpaceConfig,
        sender: String,
        text: String,
        mentions: List<String>,
        role: String = "user"
    ): Result<SpaceMessage> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext runCatching { local(config).post(sender, text, mentions, role) }
        runSafeNetwork(tr("Gagal mengirim pesan ke grup", "Could not send the message to the group"), retryOnce = true) {
            require(config.isConfigured) { tr("Layanan ruang grup belum siap", "The group room service is not ready") }
            val endpoint = "${config.normalizedBaseUrl}/api/messages"
            val conn = openConnection(endpoint, "POST", config.token).apply {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val payload = JSONObject().apply {
                    put("room", config.normalizedRoom)
                    put("sender", sender.ifBlank { "Anda" })
                    put("role", if (role == "agent") "agent" else "user")
                    put("text", text)
                    put("mentions", JSONArray(mentions))
                }
                conn.outputStream.use { out ->
                    out.write(payload.toString().toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                val body = readBody(conn, code)
                if (code !in 200..299) {
                    val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    error(err?.takeIf { it.isNotBlank() } ?: tr("Gagal mengirim pesan (HTTP $code)", "Could not send the message (HTTP $code)"))
                }
                val msgObj = JSONObject(body).getJSONObject("message")
                parseMessage(msgObj)
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun deleteMessage(config: SpaceConfig, messageId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext runCatching { local(config).delete(messageId) }
        runSafeNetwork(tr("Gagal menghapus pesan", "Could not delete the message")) {
            require(config.isConfigured) { tr("Layanan ruang grup belum siap", "The group room service is not ready") }
            val encodedRoom = URLEncoder.encode(config.normalizedRoom, "UTF-8")
            val endpoint = "${config.normalizedBaseUrl}/api/messages?room=$encodedRoom&id=$messageId"
            val conn = openConnection(endpoint, "DELETE", config.token)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val body = readBody(conn, code)
                    val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    error(err?.takeIf { it.isNotBlank() } ?: tr("Gagal menghapus pesan (HTTP $code)", "Could not delete the message (HTTP $code)"))
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun clearRoom(config: SpaceConfig): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext runCatching { local(config).clear() }
        runSafeNetwork(tr("Gagal membersihkan ruang grup", "Could not clear the group room")) {
            require(config.isConfigured) { tr("Layanan ruang grup belum siap", "The group room service is not ready") }
            val encodedRoom = URLEncoder.encode(config.normalizedRoom, "UTF-8")
            val endpoint = "${config.normalizedBaseUrl}/api/messages?room=$encodedRoom"
            val conn = openConnection(endpoint, "DELETE", config.token)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val body = readBody(conn, code)
                    val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    error(err?.takeIf { it.isNotBlank() } ?: tr("Gagal membersihkan room (HTTP $code)", "Could not clear the room (HTTP $code)"))
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun transcribeAudio(
        config: SpaceConfig,
        audioBase64: String,
        language: String = "id"
    ): Result<String> = withContext(Dispatchers.IO) {
        runSafeNetwork(tr("Gagal mengubah suara menjadi teks", "Could not turn the recording into text"), retryOnce = true) {
            require(config.isConfigured) { tr("Layanan ruang grup belum siap", "The group room service is not ready") }
            val endpoint = "${config.normalizedBaseUrl}/api/transcribe"
            val conn = openConnection(endpoint, "POST", config.token).apply {
                connectTimeout = 12_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val payload = JSONObject().apply {
                    put("audio", audioBase64)
                    put("language", language)
                }
                conn.outputStream.use { out ->
                    out.write(payload.toString().toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                val body = readBody(conn, code)
                if (code !in 200..299) {
                    val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    error(err?.takeIf { it.isNotBlank() } ?: tr("Transkrip gagal (HTTP $code)", "Transcription failed (HTTP $code)"))
                }
                val json = JSONObject(body)
                if (!json.optBoolean("ok", false)) {
                    error(json.optString("error", tr("Gagal mengubah suara menjadi teks", "Could not turn the recording into text")))
                }
                json.optString("text", "").trim()
            } finally {
                conn.disconnect()
            }
        }
    }

    private suspend fun <T> runSafeNetwork(
        fallbackMessage: String,
        retryOnce: Boolean = false,
        block: () -> T
    ): Result<T> {
        var lastError: Throwable? = null
        val attempts = if (retryOnce) 2 else 1
        for (attempt in 1..attempts) {
            try {
                return Result.success(block())
            } catch (t: Throwable) {
                lastError = t
                if (attempt < attempts && t is IOException) {
                    delay(850L)
                } else {
                    break
                }
            }
        }
        return Result.failure(IllegalStateException(formatUserFacingError(lastError, fallbackMessage)))
    }

    private fun formatUserFacingError(err: Throwable?, fallback: String): String {
        if (err == null) return fallback
        return when (err) {
            is UnknownHostException ->
                tr("Koneksi ruang grup terputus atau DNS operator sedang gangguan. Coba ganti jaringan atau aktifkan DNS Pribadi (dns.google).", "The group room connection dropped or your carrier's DNS is failing. Switch networks or turn on Private DNS (dns.google).")
            is SocketTimeoutException ->
                tr("Koneksi ke server grup terlalu lama (timeout). Periksa internet lalu coba lagi.", "The group server took too long to answer. Check your internet and try again.")
            is ConnectException, is SSLException ->
                tr("Tidak dapat terhubung ke server grup. Periksa koneksi internet Anda.", "Could not reach the group server. Check your internet connection.")
            is IOException ->
                tr("Gangguan jaringan saat menghubungi server grup. Coba lagi sebentar.", "Network trouble while contacting the group server. Try again shortly.")
            else -> {
                val raw = err.localizedMessage?.trim().orEmpty()
                if (raw.isEmpty()) return fallback
                sanitizeMessage(raw, fallback)
            }
        }
    }

    private fun sanitizeMessage(raw: String, fallback: String): String {
        val lower = raw.lowercase()
        if (lower.contains("unable to resolve host") || lower.contains("no address associated")) {
            return tr("Koneksi ruang grup terputus atau DNS operator sedang gangguan. Coba ganti jaringan atau aktifkan DNS Pribadi (dns.google).", "The group room connection dropped or your carrier's DNS is failing. Switch networks or turn on Private DNS (dns.google).")
        }
        val stripped = raw
            .replace(URL_REDACT_REGEX, "[server]")
            .replace(HOST_REDACT_REGEX, "[server]")
            .trim()
        return stripped.ifBlank { fallback }
    }

    private fun openConnection(endpoint: String, method: String, token: String): HttpURLConnection {
        return (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 9000
            readTimeout = 12000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Sekawan-Android")
            if (DEFAULT_CLIENT_KEY.isNotBlank()) {
                setRequestProperty("X-Muse-Client", DEFAULT_CLIENT_KEY)
            }
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
    }

    private fun readBody(conn: HttpURLConnection, statusCode: Int): String {
        val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader()?.use { it.readText() }.orEmpty()
    }

    private fun parseMessage(obj: JSONObject): SpaceMessage {
        val mentionsArr = obj.optJSONArray("mentions")
        val mentions = buildList {
            if (mentionsArr != null) {
                for (i in 0 until mentionsArr.length()) {
                    val m = mentionsArr.optString(i, "").trim()
                    if (m.isNotEmpty()) add(m)
                }
            }
        }
        return SpaceMessage(
            id = obj.optLong("id", 0L),
            sender = obj.optString("sender", "Muse"),
            role = obj.optString("role", "agent"),
            text = obj.optString("text", ""),
            mentions = mentions,
            createdAt = obj.optLong("createdAt", 0L)
        )
    }

    companion object {
        val DEFAULT_SPACE_URL: String by lazy {
            decodeObfuscated(BuildConfig.SPACE_EP_HEX, BuildConfig.SPACE_MASK_HEX)
        }
        private val DEFAULT_CLIENT_KEY: String by lazy {
            decodeObfuscated(BuildConfig.SPACE_CK_HEX, BuildConfig.SPACE_MASK_HEX)
        }
        private const val PREFS_NAME = "muse_cloudflare_space"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_ROOM_NAME = "room_name"
        private const val KEY_TOKEN = "token"
        private const val KEY_DISPLAY_NAME = "display_name"
        private val URL_REDACT_REGEX = Regex("https?://[^\\s\"']+", RegexOption.IGNORE_CASE)
        private val HOST_REDACT_REGEX = Regex("\\b[a-z0-9-]+(?:\\.[a-z0-9-]+)+\\.(?:dev|com|net|org|io|app|id)\\b", RegexOption.IGNORE_CASE)

        private fun decodeObfuscated(cipherHex: String, maskHex: String): String {
            if (cipherHex.isBlank() || maskHex.isBlank() || cipherHex.length % 2 != 0 || maskHex.length % 2 != 0) {
                return ""
            }
            return runCatching {
                val mask = hexToBytes(maskHex)
                val enc = hexToBytes(cipherHex)
                val out = ByteArray(enc.size)
                for (i in enc.indices) {
                    val salt = (i * 31 + 17) and 0xFF
                    out[i] = ((enc[i].toInt() and 0xFF) xor (mask[i % mask.size].toInt() and 0xFF) xor salt).toByte()
                }
                String(out, Charsets.UTF_8).trim()
            }.getOrDefault("")
        }

        private fun hexToBytes(hex: String): ByteArray {
            val len = hex.length / 2
            val out = ByteArray(len)
            for (i in 0 until len) {
                val hi = Character.digit(hex[i * 2], 16)
                val lo = Character.digit(hex[i * 2 + 1], 16)
                out[i] = ((hi shl 4) or lo).toByte()
            }
            return out
        }
    }
}
