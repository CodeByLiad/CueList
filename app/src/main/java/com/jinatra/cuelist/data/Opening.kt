package com.jinatra.cuelist.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The work that runs underneath the opening animation.
 *
 * The first run used to do nothing at all for the two and a half seconds the mark was being
 * drawn, and only then start asking TMDB what to show -- two round trips deep, since the
 * titles have to arrive before anybody knows which pictures to fetch. The result was a welcome
 * screen of flat coloured rectangles that turned into posters a second after you were already
 * looking at it, which reads as a fault rather than as loading.
 *
 * So the asking starts the moment the process does, and the animation covers it. By the time
 * the welcome screen composes, the titles are in hand and their pictures are already decoded
 * in [Posters]' memory cache, so the first frame of that screen is the finished one.
 *
 * The two halves are waited for separately, and that distinction is the whole robustness of
 * this thing. The opening animation waits for [ready], which is titles *and* their first
 * pictures, and gives up after a ceiling it sets itself. The screens wait only for [titles],
 * which lands a second or more earlier. So on a slow connection, where the ceiling is reached,
 * the wall still knows what it is showing and each tile fades in as its own picture arrives --
 * a screen filling in, rather than a screen of blank rectangles waiting on one slow fetch.
 *
 * Process-scoped on purpose. There is exactly one opening per process, the work is wanted
 * before any composition exists to own it, and it must survive the configuration changes that
 * would cancel anything scoped to the activity.
 */
object Opening {

    /**
     * Pictures fetched before the opening animation is willing to end.
     *
     * Six: the two rows of the poster wall that sit above its fade. The third row is already
     * under a scrim by then and the rest is below the words, so holding the screen for any of
     * those would be paying for something nobody can see.
     */
    private const val IMMEDIATE = 6

    /** And these behind them, unwaited: the rest of the wall and the intro panes after it. */
    private const val AHEAD = 12

    /** The longest the titles are waited for before the screens are told there are none. */
    private const val PATIENCE = 12_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Completed as soon as the titles are known, well before any picture is. */
    private val named = CompletableDeferred<List<Lookup.Found>>()

    @Volatile
    private var work: Deferred<Unit>? = null

    /**
     * Starts the fetch, once per process. Safe to call from anywhere, including [android.app
     * .Activity.onCreate] before anything is drawn; it returns immediately.
     */
    fun begin(context: Context, store: CueStore) {
        if (work != null) return
        synchronized(this) {
            if (work != null) return
            val app = context.applicationContext
            work = scope.async { fetch(app, store) }.also { job ->
                // Whatever happens in there, nobody is left waiting on [named] forever.
                job.invokeOnCompletion { named.complete(emptyList()) }
            }
        }
    }

    /**
     * The titles, as soon as they are known. Does not wait for their pictures.
     *
     * Empty if the fetch failed, if this install has been through the first run already, or if
     * [begin] was never called -- all of which are the same thing to a caller: there is nothing
     * to show, paint something instead.
     */
    suspend fun titles(): List<Lookup.Found> = named.await()

    /** Titles and the pictures the first screen shows. What the opening animation waits on. */
    suspend fun ready() {
        work?.await()
    }

    private suspend fun fetch(app: Context, store: CueStore) {
        // A ceiling on the whole thing. Everything inside already falls back on failure, but a
        // socket that neither answers nor refuses does not fail -- it waits -- and the screens
        // below are waiting on this. Better to paint artwork than to sit on a blank wall.
        val found = withTimeoutOrNull(PATIENCE) { gather(store) }.orEmpty()
        named.complete(found)
        if (found.isEmpty()) return

        // Posters off in Settings means nothing here is ever called, exactly as on every other
        // screen. The painted artwork is what those cards show instead, and it needs nothing.
        if (!quietly(true) { store.settings.first().showPosters }) return

        val urls = found.mapNotNull { it.poster?.takeIf(String::isNotBlank) }

        // The ones that will be plainly visible are waited for. The rest are set going and
        // left to arrive on their own, so the screen about to be looked at is never held up by
        // pictures for a row under a scrim or a screen two taps away.
        coroutineScope {
            urls.take(IMMEDIATE).map { async { quietly(null) { Posters.load(app, it) } } }.awaitAll()
        }
        (urls.drop(IMMEDIATE).take(AHEAD) + GenreArt.urls).forEach {
            scope.launch { quietly(null) { Posters.load(app, it) } }
        }
    }

    private suspend fun gather(store: CueStore): List<Lookup.Found> {
        // Somebody who has already been through the first run will never see these screens,
        // so asking costs them a request and a few hundred kilobytes for nothing. Reading one
        // boolean off disk takes a millisecond or two; the network call it saves does not.
        if (quietly(false) { store.onboarded.first() }) return emptyList()
        return quietly(emptyList()) { Lookup.trending() }
    }

    /**
     * Runs [body], answering [fallback] if it fails.
     *
     * Not `runCatching`, which catches [CancellationException] as well and so quietly turns a
     * cancelled coroutine into a successful empty answer -- which is how a timeout somewhere
     * above here ends up looking like "TMDB returned nothing" to everything below.
     */
    private suspend fun <T> quietly(fallback: T, body: suspend () -> T): T =
        try {
            body()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failed: Throwable) {
            fallback
        }
}
