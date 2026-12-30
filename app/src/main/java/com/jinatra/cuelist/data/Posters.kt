package com.jinatra.cuelist.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

    /** Addresses that have already failed, so a dead link is not retried on every scroll. */
    private val dead = mutableSetOf<String>()

    suspend fun load(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        synchronized(lock) {
            memory[url]?.let { return it }
            if (url in dead) return null
        }

        val bitmap = withContext(Dispatchers.IO) {
            val file = File(dir(context), key(url))
            val fromDisk = if (file.exists()) decode(file) else null
            fromDisk ?: runCatching { fetch(url, file) }.getOrNull()
        }

        synchronized(lock) {
            if (bitmap == null) {
                dead += url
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

    /** A file name that is safe, fixed-length, and the same for the same address. */
    private fun key(url: String): String =
        MessageDigest.getInstance("SHA-1").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
