package com.jinatra.cuelist.data

import com.jinatra.cuelist.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * The four calls CueList makes to its own Supabase project, and nothing else.
 *
 * No SDK. Supabase's auth and table APIs are plain JSON over HTTPS, this app needs four
 * endpoints, and `HttpURLConnection` has been in Android since the beginning. Pulling in a
 * client library and its transitive Ktor stack to save a hundred lines would be the larger
 * change, not the smaller one.
 *
 * Sign-in is a six-digit code sent to an email address. There is no password, so there is no
 * password field to get wrong, nothing to leak, and adding a second device is just signing in
 * on it with the same address.
 *
 * Nothing in here throws at the caller: every call returns a [Result] so the sync loop can
 * decide what a failure means. A phone on a train is the normal case, not the exception.
 */
object Cloud {

    val configured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    private const val TABLE = "cuelist_library"
    private const val TIMEOUT = 20_000

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    data class Session(
        val accessToken: String,
        val refreshToken: String,
        val userId: String,
        val email: String,
        /** Epoch seconds. Refreshed a minute early, because a token that expires mid-request
         *  fails in a way that looks like a network problem and is not. */
        val expiresAt: Long,
    ) {
        fun stale(nowSeconds: Long): Boolean = nowSeconds >= expiresAt - 60
    }

    /** What the server holds for this user, or null when it holds nothing yet. */
    data class Remote(val payload: String, val updatedAt: String)

    // ---------------------------------------------------------------- auth

    /** Sends a six-digit code. [create] lets a brand-new address become an account. */
    suspend fun requestCode(email: String, create: Boolean = true): Result<Unit> = call {
        post(
            path = "/auth/v1/otp",
            body = buildString {
                append("""{"email":${quote(email)},"create_user":$create}""")
            },
            token = null,
        )
        Unit
    }

    suspend fun verifyCode(email: String, code: String): Result<Session> = call {
        val body = post(
            path = "/auth/v1/verify",
            body = """{"type":"email","email":${quote(email)},"token":${quote(code)}}""",
            token = null,
        )
        session(body, fallbackEmail = email)
    }

    suspend fun refresh(session: Session): Result<Session> = call {
        val body = post(
            path = "/auth/v1/token?grant_type=refresh_token",
            body = """{"refresh_token":${quote(session.refreshToken)}}""",
            token = null,
        )
        session(body, fallbackEmail = session.email)
    }

    private fun session(body: String, fallbackEmail: String): Session {
        val o = json.parseToJsonElement(body).jsonObject
        val user = o["user"]?.jsonObject
        return Session(
            accessToken = o.str("access_token") ?: error("no access token"),
            refreshToken = o.str("refresh_token") ?: error("no refresh token"),
            userId = user?.str("id") ?: error("no user id"),
            email = user?.str("email") ?: fallbackEmail,
            expiresAt = o.str("expires_at")?.toLongOrNull()
                ?: (System.currentTimeMillis() / 1000 + (o.str("expires_in")?.toLongOrNull() ?: 3600)),
        )
    }

    // --------------------------------------------------------------- table

    suspend fun fetch(session: Session): Result<Remote?> = call {
        val body = request(
            method = "GET",
            path = "/rest/v1/$TABLE?select=payload,updated_at&user_id=eq.${session.userId}",
            body = null,
            token = session.accessToken,
        )
        val rows = json.parseToJsonElement(body).jsonArray
        rows.firstOrNull()?.jsonObject?.let {
            Remote(
                // payload is stored as jsonb, so it comes back as an object, not a string.
                payload = it["payload"]?.toString() ?: "null",
                updatedAt = it.str("updated_at").orEmpty(),
            )
        }
    }

    suspend fun push(session: Session, payload: String, device: String): Result<Unit> = call {
        request(
            method = "POST",
            path = "/rest/v1/$TABLE?on_conflict=user_id",
            body = """[{"user_id":${quote(session.userId)},"payload":$payload,""" +
                """"device":${quote(device)}}]""",
            token = session.accessToken,
            extra = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
        Unit
    }

    suspend fun forget(session: Session): Result<Unit> = call {
        request(
            method = "DELETE",
            path = "/rest/v1/$TABLE?user_id=eq.${session.userId}",
            body = null,
            token = session.accessToken,
            extra = mapOf("Prefer" to "return=minimal"),
        )
        Unit
    }

    // ------------------------------------------------------------ plumbing

    private suspend fun <T> call(block: () -> T): Result<T> = withContext(Dispatchers.IO) {
        runCatching(block)
    }

    private fun post(path: String, body: String, token: String?) =
        request("POST", path, body, token)

    private fun request(
        method: String,
        path: String,
        body: String?,
        token: String?,
        extra: Map<String, String> = emptyMap(),
    ): String {
        check(configured) { "No Supabase URL or key in this build" }
        val conn = (URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path).openConnection()
            as HttpURLConnection)
        try {
            conn.requestMethod = method
            conn.connectTimeout = TIMEOUT
            conn.readTimeout = TIMEOUT
            conn.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            conn.setRequestProperty(
                "Authorization",
                "Bearer " + (token ?: BuildConfig.SUPABASE_PUBLISHABLE_KEY),
            )
            conn.setRequestProperty("Content-Type", "application/json")
            extra.forEach { (k, v) -> conn.setRequestProperty(k, v) }

            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }

            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                // Supabase puts something readable in msg/error_description/message; the raw
                // body is the fallback so a surprise is never swallowed.
                val said = runCatching {
                    val o = json.parseToJsonElement(text).jsonObject
                    o.str("msg") ?: o.str("error_description") ?: o.str("message")
                }.getOrNull()
                error(said ?: "HTTP $code")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun JsonObject.str(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.content }.getOrNull()?.takeIf { it != "null" }

    private fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
        append('"')
    }
}
