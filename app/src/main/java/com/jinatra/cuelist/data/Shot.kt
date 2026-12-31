package com.jinatra.cuelist.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Putting a picture on the phone, with no permission asked for.
 *
 * From Android 10 the gallery is written through MediaStore and an app needs nothing granted to
 * add its own picture to it, which is the whole reason this does not ask for storage access.
 * Below that there is no permission-free way into the gallery, so the file goes to the app's own
 * folder instead and the message says where. Asking every owner of a modern phone for storage
 * access to serve a handful of old ones would be the wrong trade.
 */
object Shot {

    private const val FOLDER = "CueList"

    /**
     * Writes [bitmap] as a PNG and returns a line to show the person saying where it went, or
     * what stopped it. The caller is on the main thread, so the encoding and the write are
     * moved off it here rather than at every call site.
     */
    suspend fun save(context: Context, bitmap: Bitmap, name: String): String =
        withContext(Dispatchers.IO) {
            val file = "$name-${System.currentTimeMillis()}.png"
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) toGallery(context, bitmap, file)
                else toAppFolder(context, bitmap, file)
            }.getOrElse { "Could not save it: ${it.message ?: "unknown"}." }
        }

    private fun toGallery(context: Context, bitmap: Bitmap, file: String): String {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER")
            // Hidden from the gallery until the bytes are all there, so no half-written ticket
            // can show up in it.
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return "Could not save it: the gallery turned the file down."
        resolver.openOutputStream(uri).use { out ->
            out ?: return "Could not save it: the gallery turned the file down."
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        resolver.update(uri, ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }, null, null)
        return "Saved to Pictures/$FOLDER."
    }

    private fun toAppFolder(context: Context, bitmap: Bitmap, file: String): String {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: return "Could not save it: no storage available."
        val out = File(dir, file)
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return "Saved to ${out.absolutePath}."
    }
}
