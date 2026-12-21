package dev.litefiles.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/**
 * Minimal thumbnail loader: no image library, just a memory cache and a disk cache, so a folder of photos or
 * videos opens at once the next time, even after the app was closed.
 */
object Thumbnails {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 16).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private const val MAX_DISK = 96L * 1024 * 1024
    private const val MAX_IDLE = 30L * 24 * 60 * 60 * 1000
    /** Pictures this small are as quick to decode as their thumbnail. */
    private const val SMALL = 64L * 1024
    private const val TRIM_EVERY = 200

    /** Where thumbnails are kept between runs (inside the app's cache, which Android may empty). */
    @Volatile var diskDir: File? = null
    private val writes = AtomicInteger()

    fun cached(file: File, px: Int): Bitmap? = cache.get(key(file, px))

    private fun key(f: File, px: Int) = "${f.absolutePath}:${f.lastModified()}:${f.length()}:$px"

    /** Blocking; call from a background dispatcher. */
    fun load(file: File, kind: FileKind, px: Int): Bitmap? {
        val k = key(file, px)
        cache.get(k)?.let { return it }
        val disk = if (kind == FileKind.IMAGE && file.length() < SMALL) null else diskFile(k)
        disk?.let(::readDisk)?.let { cache.put(k, it); return it }
        val bmp = make(file, kind, px) ?: return null
        cache.put(k, bmp)
        disk?.let { writeDisk(it, bmp) }
        return bmp
    }

    private fun diskFile(k: String): File? = diskDir?.let { dir ->
        File(dir, MessageDigest.getInstance("SHA-1").digest(k.toByteArray()).joinToString("") { "%02x".format(it) })
    }

    private fun readDisk(f: File): Bitmap? {
        if (!f.isFile) return null
        val bmp = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull()
        // The date marks the last use, for trimming. An unreadable one is made again.
        if (bmp != null) f.setLastModified(System.currentTimeMillis()) else f.delete()
        return bmp
    }

    /** Written aside and renamed, so a half-written thumbnail is never read. */
    private fun writeDisk(f: File, bmp: Bitmap) {
        val dir = f.parentFile ?: return
        runCatching {
            dir.mkdirs()
            val tmp = File.createTempFile("new", ".tmp", dir)
            try {
                @Suppress("DEPRECATION") // WEBP keeps transparency; its replacement needs Android 11.
                val format = if (bmp.hasAlpha()) Bitmap.CompressFormat.WEBP else Bitmap.CompressFormat.JPEG
                if (tmp.outputStream().use { bmp.compress(format, 85, it) }) tmp.renameTo(f)
            } finally {
                tmp.delete()
            }
        }
        // On the first write of a run, then now and then.
        if (writes.getAndIncrement() % TRIM_EVERY == 0) trim(dir)
    }

    /** Drops thumbnails not used for a month, then the least recently used ones until the rest fits. */
    @Synchronized
    private fun trim(dir: File) {
        val now = System.currentTimeMillis()
        // Dates are read once: they change while sorting when thumbnails are in use.
        val files = dir.listFiles()?.map { Triple(it, it.lastModified(), it.length()) }?.sortedByDescending { it.second } ?: return
        var total = 0L
        for ((f, used, size) in files) {
            total += size
            if (total > MAX_DISK || now - used > MAX_IDLE) f.delete()
        }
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
