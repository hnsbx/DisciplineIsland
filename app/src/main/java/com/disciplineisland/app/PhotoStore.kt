package com.disciplineisland.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/** Loads downscaled pictures for the overlay background and copies album picks into app storage. */
object PhotoStore {
    private const val DIR = "overlay_photos"

    /** Photo slots: the overlay picture and the big-clock background each keep their own files. */
    const val PREFIX_OVERLAY = "overlay_photo_"
    const val PREFIX_CLOCK = "clock_photo_"

    fun load(path: String?, maxPx: Int = 720): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Copies the picked image into app files so it never depends on a temporary URI grant.
     * Only older files of the same [prefix] are removed, so the overlay picture and the clock
     * background never delete each other (they used to share one folder and wipe everything).
     */
    fun copyFromUri(context: Context, uri: Uri, prefix: String = PREFIX_OVERLAY): String? {
        return try {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val dest = File(dir, prefix + System.currentTimeMillis() + ".jpg")
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { src -> dest.outputStream().use { out -> src.copyTo(out) } }
            dir.listFiles()?.forEach {
                if (it.name != dest.name && it.name.startsWith(prefix)) it.delete()
            }
            dest.absolutePath
        } catch (e: Exception) {
            null
        }
    }
}
