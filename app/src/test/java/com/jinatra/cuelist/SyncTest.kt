package com.jinatra.cuelist

import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Cloud
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Sync
import com.jinatra.cuelist.data.Sync.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The sync rules, which are the part that can lose somebody's list.
 *
 * None of this touches the network. That is the point: the decision is a pure function over
 * four strings, so every case a real phone could get into can be written down here.
 */
class SyncTest {

    // A library with something in it, because every case below is about a change to one.
    // Library() is empty now that a fresh install no longer seeds itself.
    private val lib = Library(titles = Catalog.seed)
    private val fp = Sync.fingerprint(lib)

    @Test
    fun `an empty library with nothing on the server does nothing`() {
        assertEquals(Move.Nothing, Sync.decide("", null, null, null))
    }

    @Test
    fun `a list with nothing on the server is pushed`() {
        assertEquals(Move.Push, Sync.decide(fp, null, null, null))
    }

    @Test
    fun `a first sync against a server that already has a list takes the server's`() {
        // This is the case that matters most: a fresh install arrives carrying seed data, and
        // pushing it would wipe a real list that is already up there.
        assertEquals(Move.Pull, Sync.decide(fp, null, "2026-12-30T10:00:00Z", null))
    }

    @Test
    fun `nothing changed on either side`() {
        assertEquals(
            Move.Nothing,
            Sync.decide(fp, fp, "2026-12-30T10:00:00Z", "2026-12-30T10:00:00Z"),
        )
    }

    @Test
    fun `an edit here is pushed`() {
        val edited = Sync.fingerprint(lib.setSeen("severance", 9, LocalDate.of(2026, 12, 30)))
        assertNotEquals(fp, edited)
        assertEquals(
            Move.Push,
            Sync.decide(edited, fp, "2026-12-30T10:00:00Z", "2026-12-30T10:00:00Z"),
        )
    }

    @Test
    fun `an edit on the other phone is pulled`() {
        assertEquals(
            Move.Pull,
            Sync.decide(fp, fp, "2026-12-30T12:00:00Z", "2026-12-30T10:00:00Z"),
        )
    }

    @Test
    fun `both changed is a conflict, not a silent overwrite`() {
        val edited = Sync.fingerprint(lib.setSeen("severance", 9, LocalDate.of(2026, 12, 30)))
        assertEquals(
            Move.Conflict,
            Sync.decide(edited, fp, "2026-12-30T12:00:00Z", "2026-12-30T10:00:00Z"),
        )
    }

    @Test
    fun `opening the app on a second device does not push its older copy`() {
        // The device has synced before and has made no edits since; the server has moved on.
        // Without the lastPushed check this would be a Push and the newer list would be lost.
        assertEquals(
            Move.Pull,
            Sync.decide(fp, fp, "2026-12-31T09:00:00Z", "2026-12-30T10:00:00Z"),
        )
    }

    @Test
    fun `erasing everything is an edit worth pushing`() {
        val erased = Sync.fingerprint(Library(titles = emptyList()))
        assertEquals("", erased)
        assertEquals(
            Move.Push,
            Sync.decide(erased, fp, "2026-12-30T10:00:00Z", "2026-12-30T10:00:00Z"),
        )
    }

    // ------------------------------------------------------------ fingerprint

    @Test
    fun `the fingerprint moves for everything a person would call a change`() {
        val base = Sync.fingerprint(lib)
        assertNotEquals(base, Sync.fingerprint(lib.setSeen("severance", 9, LocalDate.of(2026, 12, 30))))
        assertNotEquals(base, Sync.fingerprint(lib.setRating("severance", 3)))
        assertNotEquals(base, Sync.fingerprint(lib.setWhere("severance", "Netflix")))
        assertNotEquals(base, Sync.fingerprint(lib.setRemind("severance", true)))
        assertNotEquals(base, Sync.fingerprint(lib.setStatus("severance", Status.Dropped)))
        assertNotEquals(base, Sync.fingerprint(lib.remove("severance")))
    }

    @Test
    fun `the fingerprint ignores the order titles happen to be stored in`() {
        val shuffled = lib.copy(titles = lib.titles.reversed())
        assertEquals(Sync.fingerprint(lib), Sync.fingerprint(shuffled))
    }

    @Test
    fun `the fingerprint ignores a note, which syncs but is not worth a round trip`() {
        // A note is carried in the payload like everything else; it just does not by itself
        // decide that a push is due. If this ever becomes surprising, add it to the digest.
        val noted = lib.copy(
            titles = lib.titles.map { if (it.id == "severance") it.copy(note = "rewatch") else it }
        )
        assertEquals(Sync.fingerprint(lib), Sync.fingerprint(noted))
    }

    @Test
    fun `an empty library has an empty fingerprint`() {
        assertEquals("", Sync.fingerprint(Library(titles = emptyList())))
        assertTrue(Sync.fingerprint(Library(titles = Catalog.seed)).isNotEmpty())
    }
}

/**
 * Reading the sign-in token out of whatever the user pasted.
 *
 * Worth testing without a network because the shapes are the fiddly part: the stock Supabase
 * email sends a link, a template with {{ .Token }} sends six digits, and people paste both the
 * whole link and just its tail.
 */
class TokenPasteTest {

    @Test
    fun `the token comes out of a whole sign-in link`() {
        val link = "https://abc.supabase.co/auth/v1/verify?token=pkce_8f3a21bc9d04&" +
            "type=magiclink&redirect_to=https://example.com"
        assertEquals("pkce_8f3a21bc9d04", Cloud.tokenHash(link))
    }

    @Test
    fun `the older parameter name is read too`() {
        val link = "https://abc.supabase.co/auth/v1/verify?token_hash=abc123def456abc123&type=email"
        assertEquals("abc123def456abc123", Cloud.tokenHash(link))
    }

    @Test
    fun `a token in the fragment is found`() {
        assertEquals("deadbeefdeadbeef00", Cloud.tokenHash("https://x.test/#token=deadbeefdeadbeef00"))
    }

    @Test
    fun `a bare token pasted on its own is taken as one`() {
        assertEquals("pkce_8f3a21bc9d04", Cloud.tokenHash("pkce_8f3a21bc9d04"))
    }

    @Test
    fun `something that is plainly not a token is refused`() {
        assertNull(Cloud.tokenHash("hello"))
        assertNull(Cloud.tokenHash(""))
        assertNull(Cloud.tokenHash("not a token at all"))
    }
}

/**
 * What the server says, in the app's words.
 *
 * Supabase answers in log language: lower case, no punctuation, no hint at what to do next. The
 * ones a person can really hit were reaching the screen verbatim, so these pin the translation and
 * pin that an unforeseen message still gets through rather than being swallowed.
 */
class ServerWordingTest {

    @Test
    fun `a rate limit says how to get past it`() {
        assertEquals(
            "Too many sign-in emails just now. Try again in a few minutes.",
            Cloud.readable("email rate limit exceeded"),
        )
    }

    @Test
    fun `the same holds however the server spells it`() {
        assertEquals(
            "Too many sign-in emails just now. Try again in a few minutes.",
            Cloud.readable("over_email_send_rate_limit"),
        )
    }

    @Test
    fun `a spent code says to ask for another`() {
        assertEquals(
            "That code or link has expired. Ask for a new one.",
            Cloud.readable("Email link is invalid or has expired"),
        )
        assertEquals(
            "That code or link has expired. Ask for a new one.",
            Cloud.readable("Token has expired or is invalid"),
        )
    }

    @Test
    fun `a bad address is named as one`() {
        assertEquals(
            "That does not look like an email address.",
            Cloud.readable("Unable to validate email address: invalid format"),
        )
    }

    @Test
    fun `anything unforeseen is still shown, just capitalised`() {
        assertEquals("Database is down", Cloud.readable("database is down"))
    }

    @Test
    fun `nothing said stays nothing, so the caller can fall back to the status code`() {
        assertEquals(null, Cloud.readable(null))
        assertEquals(null, Cloud.readable("   "))
    }
}

/**
 * Coming back from the email, which is the other half of signing in.
 *
 * Supabase does the verifying on its own server and then redirects to cuelist://auth with the
 * whole session hung off the fragment, so what reaches the app is an address to be read apart
 * rather than a token to be checked. Every shape it can arrive in is here, refusals included,
 * because none of them can be tried without a real mailbox.
 */
class SignInLinkTest {

    /** A token the app would really be handed: three dots, claims in the middle, unpadded. */
    private fun jwt(sub: String, email: String?): String {
        val claims = if (email == null) """{"sub":"$sub"}""" else """{"sub":"$sub","email":"$email"}"""
        val body = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(claims.toByteArray(Charsets.UTF_8))
        return "header.$body.signature"
    }

    @Test
    fun `a session is read out of the fragment`() {
        val token = jwt("8f3a-21bc", "someone@example.com")
        val link = "cuelist://auth#access_token=$token&expires_at=1800000000" +
            "&refresh_token=r3fr3sh&token_type=bearer&type=magiclink"

        val session = Cloud.sessionFromLink(link).getOrThrow()
        assertEquals(token, session.accessToken)
        assertEquals("r3fr3sh", session.refreshToken)
        assertEquals("8f3a-21bc", session.userId)
        assertEquals("someone@example.com", session.email)
        assertEquals(1800000000L, session.expiresAt)
    }

    @Test
    fun `expires_in is turned into a moment when there is no expires_at`() {
        val link = "cuelist://auth#access_token=${jwt("u1", "a@b.test")}" +
            "&refresh_token=r&expires_in=3600"
        val session = Cloud.sessionFromLink(link).getOrThrow()
        val expected = System.currentTimeMillis() / 1000 + 3600
        assertTrue(kotlin.math.abs(session.expiresAt - expected) < 10)
    }

    @Test
    fun `a link that was already used says so in the server's words`() {
        val link = "cuelist://auth#error=access_denied&error_code=otp_expired" +
            "&error_description=Email+link+is+invalid+or+has+expired"
        val failed = Cloud.sessionFromLink(link).exceptionOrNull()
        assertEquals("Email link is invalid or has expired", failed?.message)
    }

    @Test
    fun `a refusal on the query is caught as well as one on the fragment`() {
        val link = "cuelist://auth?error=server_error&error_description=something+broke"
        assertEquals("something broke", Cloud.sessionFromLink(link).exceptionOrNull()?.message)
    }

    @Test
    fun `an address with no session in it is refused and does not throw`() {
        assertTrue(Cloud.sessionFromLink("cuelist://auth").isFailure)
        assertTrue(Cloud.sessionFromLink("cuelist://auth#refresh_token=r").isFailure)
        assertTrue(Cloud.sessionFromLink("nonsense").isFailure)
    }

    @Test
    fun `a token with no address in it still signs in`() {
        val link = "cuelist://auth#access_token=${jwt("u2", null)}&refresh_token=r"
        assertEquals("Signed in", Cloud.sessionFromLink(link).getOrThrow().email)
    }

    @Test
    fun `both halves of the address are read, and the fragment wins`() {
        val p = Cloud.linkParams("cuelist://auth?type=signup&a=1#type=magiclink&b=2")
        assertEquals("magiclink", p["type"])
        assertEquals("1", p["a"])
        assertEquals("2", p["b"])
    }
}

/**
 * The address the Google button opens.
 *
 * Nothing here can be tried without a browser and a Google account, so what is pinned is the
 * shape: the right provider, and a redirect that is encoded rather than hanging off the query
 * as a second set of parameters, which is how it would quietly stop coming back to the app.
 */
class GoogleUrlTest {

    @Test
    fun `the authorize address names google and brings the app back`() {
        val url = Cloud.googleUrl()
        assertTrue(url, url.contains("/auth/v1/authorize?provider=google&redirect_to="))
        assertTrue(url, url.endsWith("cuelist%3A%2F%2Fauth"))
        // The scheme's own slashes must not survive as slashes, or everything after them
        // reads as more of the authorize path instead of as the address to return to.
        assertTrue(url, !url.substringAfter("redirect_to=").contains("/"))
    }
}
