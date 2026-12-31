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

    /**
     * Takes either of the two things Supabase can put in that email.
     *
     * A project whose email template carries `{{ .Token }}` sends a six-digit code, which is
     * the nicer thing to type. The stock template sends a link instead, and a user who only
     * has a link should not be stuck staring at a box that wants six digits. So this accepts
     * the link too: the hash in its `token` parameter verifies by exactly the same endpoint,
     * under a different field name.
     *
     * Doing it this way means sign-in works against an untouched project, and keeps working
     * if the template is changed later.
     */
    suspend fun verifyCode(email: String, entered: String): Result<Session> = call {
        val input = entered.trim()
        val digits = input.filter(Char::isDigit)

        val body = if (input.length <= 8 && digits.length in 6..8 && digits == input) {
            post(
                path = "/auth/v1/verify",
                body = """{"type":"email","email":${quote(email)},"token":${quote(input)}}""",
                token = null,
            )
        } else {
            val hash = tokenHash(input)
                ?: error("That is not a code or a sign-in link")
            // The kind of token is written into the link, and it is not always the same one:
            // a first sign-in on a new address is a sign-up confirmation, a later one is a
            // magic link. Sending the wrong kind is rejected, so the link is asked what it is
            // and, when it will not say, each kind is tried in turn.
            var answer: String? = null
            var refusal: Throwable? = null
            for (kind in linkTypes(input)) {
                try {
                    answer = post(
                        path = "/auth/v1/verify",
                        body = """{"type":${quote(kind)},"token_hash":${quote(hash)}}""",
                        token = null,
                    )
                    break
                } catch (e: Exception) {
                    refusal = e
                }
            }
            answer ?: throw (refusal ?: IllegalStateException("That link was not accepted"))
        }
        session(body, fallbackEmail = email)
    }

    /**
     * The token out of a pasted sign-in link, or the bare token itself.
     *
     * Supabase has used both `token` and `token_hash` as the parameter name over the years,
     * so both are read. Anything else that looks like a bare token (`pkce_…`, or a long hex
     * digest) is taken as one, because people paste the tail of a link as often as the whole.
     */
    /**
     * Which verification types to try for a pasted link, best guess first.
     *
     * Supabase puts `type=` in the confirmation URL and has used several values for it over
     * the years -- `email` and `signup` for a new address, `magiclink` for a return visit. If
     * the link says, that one is used alone; if it does not, all three are tried, because a
     * wrong guess costs one rejected request and a right one is the difference between
     * signing in and staring at an error.
     */
    internal fun linkTypes(input: String): List<String> {
        val stated = Regex("[?&#]type=([A-Za-z_]+)").find(input)?.groupValues?.get(1)
        return if (stated != null) listOf(stated) else listOf("email", "magiclink", "signup")
    }

    internal fun tokenHash(input: String): String? {
        val fromUrl = Regex("[?&#](?:token_hash|token)=([^&\\s#]+)").find(input)?.groupValues?.get(1)
        if (fromUrl != null) return fromUrl
        val bare = input.substringAfterLast('/').trim()
        val plausible = bare.length >= 16 &&
            (bare.startsWith("pkce_") || bare.all { it.isLetterOrDigit() || it == '_' || it == '-' })
        return bare.takeIf { plausible }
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
                error(readable(said) ?: "HTTP $code")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Puts the server's answer into the app's own words.
     *
     * What comes back is written for a developer reading a log: lower case, no punctuation, and
     * silent about what to do next ("email rate limit exceeded"). The few that a person can
     * actually hit are given a sentence that says what happened and what they can do; anything
     * unforeseen is still shown rather than swallowed, just with a capital letter on it.
     */
    internal fun readable(said: String?): String? {
        val raw = said?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Some of these arrive as prose and some as a code word, so underscores are flattened
        // and the narrower matches are asked first: a malformed address also says "invalid".
        val key = raw.lowercase().replace('_', ' ')
        return when {
            "rate limit" in key || "too many request" in key ->
                "Too many sign-in emails just now. Try again in a few minutes."
            "invalid format" in key || "unable to validate email" in key ->
                "That does not look like an email address."
            "not confirmed" in key ->
                "That address has not been confirmed yet. Open the email first."
            "expired" in key || "invalid" in key ->
                "That code or link has expired. Ask for a new one."
            else -> raw.replaceFirstChar(Char::uppercaseChar)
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
