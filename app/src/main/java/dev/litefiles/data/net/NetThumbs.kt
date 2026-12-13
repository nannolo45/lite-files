package dev.litefiles.data.net

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import dev.litefiles.data.FileKind
import dev.litefiles.data.Thumbnails
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

/**
 * Thumbnails for network pictures and videos. Made only for items on screen, one at a time per server,
 * over a connection of their own (browsing never waits behind them), and kept on disk so each is fetched once.
 * Pictures use the small preview inside the file when it is big enough, else the file is fetched (up to [MAX_FETCH]);
 * videos read only the parts of the file the frame needs.
 */
object NetThumbs {
    private const val SLOT = "thumbs"
    private const val HEAD = 256 * 1024
    private const val MAX_FETCH = 30L * 1024 * 1024
    private const val BLOCK = 256 * 1024

    private val memory = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 32).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val gates = HashMap<String, Mutex>()
    /** Files that gave no thumbnail, so they aren't fetched again while the app runs. */
    private val failed = HashSet<String>()

    private fun key(connId: String, e: RemoteEntry, px: Int) = "$connId:${e.path}:${e.modified}:${e.size}:$px"

    fun cached(connId: String, e: RemoteEntry, px: Int): Bitmap? = memory.get(key(connId, e, px))

    private fun diskFile(ctx: Context, k: String): File {
        val h = MessageDigest.getInstance("SHA-1").digest(k.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(File(Remote.cacheRoot(ctx), ".thumbs"), "$h.jpg")
    }

    suspend fun load(ctx: Context, conn: NetConn, e: RemoteEntry, kind: FileKind, px: Int): Bitmap? {
        val k = key(conn.id, e, px)
        memory.get(k)?.let { return it }
        if (synchronized(failed) { k in failed }) return null
        val disk = diskFile(ctx, k)
        if (disk.isFile) {
            runInterruptible { BitmapFactory.decodeFile(disk.path) }?.let { memory.put(k, it); return it }
        }
        // One at a time per server; leaving the screen (cancelling) drops items still waiting their turn.
        val gate = synchronized(gates) { gates.getOrPut(conn.id) { Mutex() } }
        return gate.withLock {
            currentCoroutineContext().ensureActive()
            memory.get(k)?.let { return@withLock it }
            val bmp = runInterruptible {
                runCatching {
                    when (kind) {
                        FileKind.IMAGE -> image(ctx, conn, e, px)
                        FileKind.VIDEO -> video(ctx, conn, e, px)
                        else -> null
                    }
                }.getOrNull()
            }
            if (bmp == null) synchronized(failed) { failed += k }
            else {
                memory.put(k, bmp)
                runCatching {
                    disk.parentFile?.mkdirs()
                    disk.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                }
            }
            bmp
        }
    }

    private fun image(ctx: Context, conn: NetConn, e: RemoteEntry, px: Int): Bitmap? {
        // The preview most cameras and phones store near the start of the file.
        val head = Remote.use(ctx, conn, SLOT) { it.readRange(e.path, 0, HEAD) }
        val preview = runCatching {
            val exif = android.media.ExifInterface(ByteArrayInputStream(head))
            exif.thumbnailBitmap?.let { rotate(it, exif) }
        }.getOrNull()
        if (preview != null && maxOf(preview.width, preview.height) >= px * 0.6) return preview
        if (e.size in 1..HEAD.toLong() && head.size.toLong() == e.size) {
            Thumbnails.decodeBytes(head, px)?.let { return it }
        }
        if (e.size > MAX_FETCH) return preview
        val tmp = File(ctx.cacheDir, "net-thumb-${Thread.currentThread().id}.${e.name.substringAfterLast('.', "bin")}")
        try {
            tmp.outputStream().use { out -> Remote.use(ctx, conn, SLOT) { it.read(e.path, out) } }
            return Thumbnails.make(tmp, FileKind.IMAGE, px) ?: preview
        } finally {
            tmp.delete()
        }
    }

    private fun rotate(bmp: Bitmap, exif: android.media.ExifInterface): Bitmap {
        val r = when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bmp
        }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(r) }, true)
    }

    private fun video(ctx: Context, conn: NetConn, e: RemoteEntry, px: Int): Bitmap? {
        if (e.size <= 0) return null
        val source = RangeSource(ctx, conn, e)
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(source)
            val frame = if (Build.VERSION.SDK_INT >= 27) mmr.getScaledFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, px, px)
            else mmr.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            return frame ?: mmr.frameAtTime
        } finally {
            runCatching { mmr.release() }
        }
    }

    /** Lets the system video reader pull just the bytes it needs, in blocks, from the server. */
    private class RangeSource(val ctx: Context, val conn: NetConn, val e: RemoteEntry) : MediaDataSource() {
        private val blocks = object : LinkedHashMap<Long, ByteArray>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?) = size > 24
        }
        private var fetched = 0L

        override fun getSize(): Long = e.size

        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position >= e.size) return -1
            var done = 0
            while (done < size && position + done < e.size) {
                val pos = position + done
                val index = pos / BLOCK
                val block = blocks[index] ?: run {
                    // Give up on videos that need far too much of the file (e.g. no index at the start or end).
                    if (fetched > 24L * BLOCK) throw java.io.IOException("too much data")
                    Remote.use(ctx, conn, SLOT) { it.readRange(e.path, index * BLOCK, BLOCK) }.also { blocks[index] = it; fetched += it.size }
                }
                val inBlock = (pos - index * BLOCK).toInt()
                if (inBlock >= block.size) break
                val n = minOf(size - done, block.size - inBlock)
                System.arraycopy(block, inBlock, buffer, offset + done, n)
                done += n
            }
            return if (done == 0) -1 else done
        }

        override fun close() = Unit
    }
}
