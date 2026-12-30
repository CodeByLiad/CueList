package com.jinatra.cuelist.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
 * Process-scoped on purpose. There is exactly one opening per process, the work is wanted
 * before any composition exists to own it, and it must survive the configuration changes that
 * would cancel anything scoped to the activity.
 */
object Opening {

    /** Pictures fetched before the welcome screen is considered ready. It shows three. */
    private const val IMMEDIATE = 3

    /** And these behind them, unwaited: the intro panes that follow use them. */
    private const val AHEAD = 8

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var work: Deferred<List<Lookup.Found>>? = null

    /**
     * Starts the fetch, once per process. Safe to call from anywhere, including [android.app
     * .Activity.onCreate] before anything is drawn; it returns immediately.
     */
    fun begin(context: Context, store: CueStore) {
        if (work != null) return
        synchronized(this) {
            if (work != null) return
            val app = context.applicationContext
            work = scope.async { fetch(app, store) }
        }
    }

    /** The titles, waiting for them if they are still coming. Empty if they never arrive. */
    suspend fun await(): List<Lookup.Found> =
        runCatching { work?.await() }.getOrNull().orEmpty()

    private suspend fun CoroutineScope.fetch(
        app: Context,
        store: CueStore,
    ): List<Lookup.Found> {
        // Somebody who has already been through the first run will never see these screens,
        // so asking costs them a request and a few hundred kilobytes for nothing. Reading one
        // boolean off disk takes a millisecond or two; the network call it saves does not.
        if (runCatching { store.onboarded.first() }.getOrDefault(false)) return emptyList()

        val found = runCatching { Lookup.trending() }.getOrDefault(emptyList())
        if (found.isEmpty()) return found

        // Posters off in Settings means nothing here is ever called, exactly as on every other
        // screen. The painted artwork is what those cards show instead, and it needs nothing.
        val wanted = runCatching { store.settings.first().showPosters }.getOrDefault(true)
        if (!wanted) return found

        val urls = found.mapNotNull { it.poster?.takeIf(String::isNotBlank) }

        // The three the welcome screen itself shows are waited for. The rest are set going and
        // left to arrive on their own, so the screen that is about to be looked at is never
        // held up by pictures for screens that are two taps away.
        urls.take(IMMEDIATE).map { async { runCatching { Posters.load(app, it) } } }.awaitAll()
        urls.drop(IMMEDIATE).take(AHEAD).forEach {
            scope.launch { runCatching { Posters.load(app, it) } }
        }
        return found
    }
}
