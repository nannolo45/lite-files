package dev.litefiles.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import java.io.File

/** Minimal thumbnail loader: no image library, just a memory cache. */
object Thumbnails {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 16).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cached(file: File): Bitmap? = cache.get(key(file))

    private fun key(f: File) = "${f.absolutePath}:${f.lastModified()}"

    /** Blocking; call from a background dispatcher. */
    fun load(file: File, kind: FileKind, px: Int): Bitmap? {
        val k = key(file)
        cache.get(k)?.let { return it }
        val bmp = runCatching {
            when (kind) {
                FileKind.IMAGE -> if (Build.VERSION.SDK_INT >= 29) {
                    ThumbnailUtils.createImageThumbnail(file, Size(px, px), CancellationSignal())
                } else decodeSampled(file, px)
                FileKind.VIDEO -> if (Build.VERSION.SDK_INT >= 29) {
                    ThumbnailUtils.createVideoThumbnail(file, Size(px, px), CancellationSignal())
                } else null
                else -> null
            }
        }.getOrNull() ?: return null
        cache.put(k, bmp)
        return bmp
    }

    private fun decodeSampled(file: File, px: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / (sample * 2) >= px && opts.outHeight / (sample * 2) >= px) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
