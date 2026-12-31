package com.jinatra.cuelist.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Posters, fetched once and then kept.
 *
 * No image library. Coil would do this in a line, but it arrives with its own fetcher, decoder
 * and memory model for an app that shows one picture per row of one list, and the whole project
 * has so far gone without an SDK for anything. This is the same bargain as [Cloud]: a hundred
 * lines against a dependency and its transitive weight.
 *
 * Two caches. Decoded bitmaps live in memory up to an eighth of the heap, which is the figure
 * Android's own guidance uses, and the bytes live in the app's cache directory, which the system
 * is free to delete when storage runs short — exactly the right promise for a picture that can
 * always be fetched again. A title's painted artwork is what shows until a poster arrives and
 * whenever one cannot be, so a failure here is never a broken screen.
 *
 * Nothing but the poster's own address is sent. The services are told which picture is wanted,
 * which is unavoidable in fetching it, and never which list it is for or who is asking. Someone
 * who would rather not say even that can turn posters off in Settings, and then nothing here
 * is ever called.
 */
object Posters {

    /** The decoded bitmaps, newest-used last, trimmed by total byte size. */
    private val memory = LinkedHashMap<String, Bitmap>(0, 0.75f, true)
    private var bytes = 0L
    private val limit = (Runtime.getRuntime().maxMemory() / 8).coerceAtLeast(4L * 1024 * 1024)
    private val lock = Any()

    /**
     * Addresses that have failed, and when, so a dead link is not retried on every scroll.
     *
     * With a time against each rather than a bare set, because the two things that look
     * identical here are not: a poster that no longer exists will fail for ever, and a
     * poster that lost a race against nine others starting at the same moment will succeed
     * on the next ask. Remembering the second one as dead meant a title page could show a
     * painting and a row of initials until the app was killed and reopened -- which is
     * exactly what it did, with everything else about the title already on the screen.
     *
     * So: a short silence, then one more try. Callers try twice at most per composition, so
     * a link that is really dead costs one extra request and then nothing; a link that was
     * merely unlucky fixes itself without anybody noticing it went wrong.
     */
    private val dead = mutableMapOf<String, Long>()

    /** How long a failure is believed before the picture is worth asking for again. */
    internal const val FORGET_FAILURE_MS = 10_000L

    /** The colour worked out for each poster, keyed without its size. */
    private val grounds = mutableMapOf<String, Int>()

    suspend fun load(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        synchronized(lock) {
            memory[url]?.let { return it }
            dead[url]?.let { failedAt ->
                if (System.currentTimeMillis() - failedAt < FORGET_FAILURE_MS) return null
                dead.remove(url)
            }
        }

        val bitmap = withContext(Dispatchers.IO) {
            val file = File(dir(context), key(url))
            val fromDisk = if (file.exists()) decode(file) else null
            fromDisk ?: runCatching { fetch(url, file) }.getOrNull()
        }

        synchronized(lock) {
            if (bitmap == null) {
                dead[url] = System.currentTimeMillis()
                return null
            }
            put(url, bitmap)
        }
        return bitmap
    }

    /**
     * The decoded picture, if it is already in memory. Does not fetch and does not suspend.
     *
     * For a composable that must decide on its first frame whether it has a picture to draw.
     * Going through [load] for a bitmap that is already in hand costs a frame -- enough for a
     * blank card to be seen and then replaced, which is the thing the opening prefetch exists
     * to prevent.
     */
    fun peek(url: String): Bitmap? =
        if (url.isBlank()) null else synchronized(lock) { memory[url] }

    /** How much of the cache directory the posters are using, for Settings to show. */
    suspend fun cacheBytes(context: Context): Long = withContext(Dispatchers.IO) {
        dir(context).listFiles()?.sumOf { it.length() } ?: 0L
    }

    /** Throws the pictures away. They come back by themselves when next wanted. */
    suspend fun clear(context: Context) {
        withContext(Dispatchers.IO) { dir(context).listFiles()?.forEach { it.delete() } }
        synchronized(lock) {
            memory.clear()
            dead.clear()
            bytes = 0
        }
    }

    /**
     * The same picture at the size the slot actually needs.
     *
     * A row's artwork is 48dp across; filling it from TMDB's w500 pulls about a hundred
     * kilobytes to draw something that needs five, and eighteen search results came to
     * nearly two megabytes of pictures for eighteen thumbnails. Both services publish
     * smaller copies of every cover at their own addresses, so this rewrites the address
     * rather than fetching a picture that then has to be thrown away.
     *
     * [widthPx] is the slot in real pixels, not in dp. An address whose shape is not
     * recognised comes back exactly as it went in: a size that cannot be read is never a
     * reason to show nothing.
     */
    fun sized(url: String, widthPx: Int): String {
        if (url.isBlank() || widthPx <= 0) return url
        TMDB_SIZE.find(url)?.let { found ->
            val want = TMDB_WIDTHS.firstOrNull { it >= widthPx } ?: return url
            return url.replaceRange(found.range, "/t/p/w$want/")
        }
        // AniList keeps a medium and a large of each cover at the same path.
        if (widthPx <= ANILIST_MEDIUM && ANILIST_LARGE in url) {
            return url.replace(ANILIST_LARGE, "/cover/medium/")
        }
        return url
    }

    /**
     * The colour a screen should take behind this poster, as an opaque ARGB int, or null
     * while there is no picture to look at.
     *
     * Not the average colour, which on any poster with a face in it comes out mud. The hue
     * the picture is actually about: every pixel weighted by how saturated and how bright
     * it is, so letterbox bars and grey sky get no vote, then the winning hue taken down
     * until white on it clears 7:1. That floor is what makes the answer safe to use --
     * whatever the picture turns out to be, every word the road draws keeps its contrast.
     *
     * Answered from the size-independent key, so the small copy a row fetched and the large
     * one the road fetched agree on the colour instead of disagreeing by a shade.
     */
    /**
     * The colour already worked out for this poster, without fetching or suspending.
     *
     * For a composable that must decide on its first frame. Scrolling the road past a stop
     * whose colour is known and letting it animate from the painted tint anyway is a lurch
     * you can see; this is how the second look at a poster costs nothing.
     */
    fun groundNow(url: String): Int? =
        if (url.isBlank()) null else synchronized(lock) { grounds[groundKey(url)] }

    suspend fun ground(context: Context, url: String): Int? {
        if (url.isBlank()) return null
        val key = groundKey(url)
        synchronized(lock) { grounds[key]?.let { return it } }
        val bitmap = load(context, url) ?: return null
        val colour = withContext(Dispatchers.Default) { groundOf(bitmap) }
        synchronized(lock) { grounds[key] = colour }
        return colour
    }

    // ------------------------------------------------------------ internals

    private fun put(url: String, bitmap: Bitmap) {
        memory[url] = bitmap
        bytes += bitmap.allocationByteCount.toLong()
        val it = memory.entries.iterator()
        // LinkedHashMap in access order hands back the least recently used first, which is
        // precisely the one to drop.
        while (bytes > limit && it.hasNext() && memory.size > 1) {
            val e = it.next()
            bytes -= e.value.allocationByteCount.toLong()
            it.remove()
        }
    }

    private fun fetch(url: String, into: File): Bitmap? {
        val conn = (URL(url).openConnection() as HttpURLConnection)
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "image/*")
            if (conn.responseCode !in 200..299) return null
            // Written to a neighbouring file and moved into place, so a download cut off
            // halfway never leaves a half-picture behind to be read as a whole one.
            val part = File(into.parentFile, into.name + ".part")
            conn.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
            if (!part.renameTo(into)) {
                part.delete()
                return null
            }
            return decode(into)
        } finally {
            conn.disconnect()
        }
    }

    private fun decode(file: File): Bitmap? =
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()

    private fun dir(context: Context): File =
        File(context.cacheDir, "posters").apply { mkdirs() }

    /** The same key for every size of one picture, so they share a colour. */
    private fun groundKey(url: String): String =
        TMDB_SIZE.replace(url, "/t/p/-/")
            .replace(ANILIST_LARGE, "/cover/-/")
            .replace("/cover/medium/", "/cover/-/")

    /**
     * The dominant hue of a picture, taken down to a ground white can be read on.
     *
     * Hues are counted in eighteen buckets rather than averaged, because averaging a poster
     * that is half fire and half night sky returns the brown halfway between them, which is
     * in neither picture. The heaviest bucket wins and only its own pixels are averaged.
     */
    private fun groundOf(source: Bitmap): Int {
        val small = runCatching {
            Bitmap.createScaledBitmap(source, GROUND_W, GROUND_H, true)
        }.getOrNull() ?: return DEFAULT_GROUND
        val pixels = IntArray(GROUND_W * GROUND_H)
        small.getPixels(pixels, 0, GROUND_W, 0, 0, GROUND_W, GROUND_H)
        if (small !== source) small.recycle()

        val weight = DoubleArray(HUES)
        val reds = DoubleArray(HUES)
        val greens = DoubleArray(HUES)
        val blues = DoubleArray(HUES)
        val hsv = FloatArray(3)
        for (pixel in pixels) {
            AndroidColor.colorToHSV(pixel, hsv)
            // Near-black and near-grey carry no hue worth taking a whole screen from.
            if (hsv[2] < 0.14f || hsv[1] < 0.22f) continue
            val bucket = ((hsv[0] / 360f) * HUES).toInt().coerceIn(0, HUES - 1)
            val w = Math.pow(hsv[1].toDouble(), 1.3) * hsv[2]
            weight[bucket] += w
            reds[bucket] += ((pixel shr 16) and 0xFF) * w
            greens[bucket] += ((pixel shr 8) and 0xFF) * w
            blues[bucket] += (pixel and 0xFF) * w
        }
        var best = 0
        for (i in 1 until HUES) if (weight[i] > weight[best]) best = i
        if (weight[best] <= 0.0) return DEFAULT_GROUND

        val w = weight[best]
        AndroidColor.colorToHSV(
            AndroidColor.rgb(
                (reds[best] / w).toInt().coerceIn(0, 255),
                (greens[best] / w).toInt().coerceIn(0, 255),
                (blues[best] / w).toInt().coerceIn(0, 255),
            ),
            hsv,
        )
        hsv[1] = minOf(hsv[1], GROUND_SATURATION)
        var value = GROUND_TOP
        while (value > 0.05f) {
            hsv[2] = value
            val colour = AndroidColor.HSVToColor(hsv)
            if (whiteOn(colour) >= GROUND_CONTRAST) return colour
            value -= 0.01f
        }
        return DEFAULT_GROUND
    }

    /**
     * How well white reads on this colour, as a WCAG contrast ratio.
     *
     * Internal so a test can hold the ground rule to the figure it claims, rather than the
     * figure being a comment over a loop nobody checks.
     */
    internal fun whiteOn(colour: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val l = 0.2126 * channel((colour shr 16) and 0xFF) +
            0.7152 * channel((colour shr 8) and 0xFF) +
            0.0722 * channel(colour and 0xFF)
        return 1.05 / (l + 0.05)
    }

    private val TMDB_SIZE = Regex("/t/p/(w\\d+|original)/")

    /** The widths TMDB actually serves a poster at; anything else 404s. */
    private val TMDB_WIDTHS = listOf(92, 154, 185, 342, 500, 780)
    private const val ANILIST_LARGE = "/cover/large/"
    private const val ANILIST_MEDIUM = 230

    private const val GROUND_W = 48
    private const val GROUND_H = 72
    private const val HUES = 18
    private const val GROUND_SATURATION = 0.70f
    private const val GROUND_TOP = 0.70f

    /** Well past the 4.5:1 body floor, so the dimmed text on the road clears it too. */
    internal const val GROUND_CONTRAST = 7.0
    private const val DEFAULT_GROUND = 0xFF101014.toInt()

    /** A file name that is safe, fixed-length, and the same for the same address. */
    private fun key(url: String): String =
        MessageDigest.getInstance("SHA-1").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
