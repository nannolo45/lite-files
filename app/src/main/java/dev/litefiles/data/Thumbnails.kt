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
        val bmp = make(file, kind, px) ?: return null
        cache.put(k, bmp)
        return bmp
    }

    /** Make a thumbnail without caching it. Blocking. */
    fun make(file: File, kind: FileKind, px: Int): Bitmap? =
        runCatching {
            when (kind) {
                FileKind.IMAGE -> runCatching {
                    if (Build.VERSION.SDK_INT >= 29) ThumbnailUtils.createImageThumbnail(file, Size(px, px), CancellationSignal())
                    else decodeSampled(file, px)
                }.getOrNull() ?: embeddedPreview(file, px)
                FileKind.VIDEO -> if (Build.VERSION.SDK_INT >= 29) {
                    ThumbnailUtils.createVideoThumbnail(file, Size(px, px), CancellationSignal())
                } else null
                else -> null
            }
        }.getOrNull()

    /** A small picture held in memory, decoded at about [px]. */
    fun decodeBytes(bytes: ByteArray, px: Int): Bitmap? = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, sampled(bytes, px)) }.getOrNull()

    /** Raw photos (DNG, CR2, NEF…) carry a JPEG preview inside; use it when the image itself can't be decoded. */
    private fun embeddedPreview(file: File, px: Int): Bitmap? = runCatching {
        val exif = android.media.ExifInterface(file.absolutePath)
        val bmp = exif.thumbnailBitmap ?: exif.previewBytes()?.let { BitmapFactory.decodeByteArray(it, 0, it.size, sampled(it, px)) }
            ?: return null
        val rotation = when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rotation == 0f) bmp
        else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rotation) }, true)
    }.getOrNull()

    private fun android.media.ExifInterface.previewBytes(): ByteArray? = if (hasThumbnail()) thumbnail else null

    private fun sampled(bytes: ByteArray, px: Int): BitmapFactory.Options {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var sample = 1
        while (o.outWidth / (sample * 2) >= px && o.outHeight / (sample * 2) >= px) sample *= 2
        return BitmapFactory.Options().apply { inSampleSize = sample }
    }

    private fun decodeSampled(file: File, px: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / (sample * 2) >= px && opts.outHeight / (sample * 2) >= px) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
