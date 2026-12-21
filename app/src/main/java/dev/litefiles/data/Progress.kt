package dev.litefiles.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** What the running copy, move, upload or download has done so far. Sizes in bytes; [total] 0 means not known. */
data class OpProgress(
    val label: String,
    val name: String,
    val done: Long,
    val total: Long,
    val file: Int,
    val files: Int,
    /** Smoothed speed in bytes per second, 0 until it's known. */
    val speed: Double,
    val startedAt: Long,
) {
    val fraction: Float? get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null

    /** Seconds left, once there has been time enough to measure the speed. */
    val secondsLeft: Long?
        get() = if (total > 0 && speed > 0 && System.currentTimeMillis() - startedAt > 1500) ((total - done).coerceAtLeast(0) / speed).toLong() else null
}

/** The user pressed Cancel on the progress bar. */
class CancelledException : IOException("cancelled")

/**
 * Progress of the running file operation. Transfers report files and bytes here as they go,
 * the screen draws the bar from [state], and Cancel makes the next report throw [CancelledException].
 */
object Progress {
    private val _state = MutableStateFlow<OpProgress?>(null)
    val state: StateFlow<OpProgress?> = _state

    @Volatile var cancelled = false
        private set

    private val lock = Any()
    /** Reports outside begin()..end() (e.g. a stray background read) are ignored. */
    @Volatile private var active = false
    /** Operations between begin() and end(). Usually one; a second one started meanwhile shares the bar. */
    private var running = 0
    private var label = ""
    private var name = ""
    private var done = 0L
    private var total = 0L
    private var file = 0
    private var files = 0
    private var startedAt = 0L
    private var speed = 0.0
    private var sampleAt = 0L
    private var sampleDone = 0L
    private var shownAt = 0L

    fun begin(label: String) = synchronized(lock) {
        if (running++ > 0) return@synchronized
        this.label = label; name = ""; done = 0; total = 0; file = 0; files = 0; speed = 0.0
        startedAt = System.currentTimeMillis(); sampleAt = startedAt; sampleDone = 0
        cancelled = false
        active = true
        show(force = true)
    }

    fun end() = synchronized(lock) {
        if (--running > 0) return@synchronized
        running = 0
        active = false
        _state.value = null
        cancelled = false
    }

    fun cancel() { cancelled = true }

    /** Throws if the user cancelled. Safe to call often. */
    fun check() { if (cancelled) throw CancelledException() }

    /** Work that is about to be done: adds to the totals the bar measures against. */
    fun plan(bytes: Long, count: Int) = synchronized(lock) {
        total += bytes.coerceAtLeast(0); files += count
        show(force = true)
    }

    /** Planned work that turned out to need no copying (a move that was only a rename). */
    fun skip(bytes: Long, count: Int) = synchronized(lock) {
        total = (total - bytes).coerceAtLeast(done); files = (files - count).coerceAtLeast(file)
        show(force = true)
    }

    /** A new file starts. */
    fun file(name: String) {
        check()
        synchronized(lock) {
            this.name = name
            file++
            show(force = true)
        }
    }

    /** [n] more bytes went through. */
    fun bytes(n: Long) {
        check()
        synchronized(lock) {
            done += n
            val now = System.currentTimeMillis()
            if (now - sampleAt >= 500) {
                val inst = (done - sampleDone) * 1000.0 / (now - sampleAt)
                speed = if (speed == 0.0) inst else speed * 0.75 + inst * 0.25
                sampleAt = now; sampleDone = done
            }
            show(force = false)
        }
    }

    private fun show(force: Boolean) {
        if (!active) return
        val now = System.currentTimeMillis()
        if (!force && now - shownAt < 100) return
        shownAt = now
        _state.value = OpProgress(label, name, done, total, file.coerceAtMost(maxOf(files, file)), files, speed, startedAt)
    }

    /** Copies [input] to [out], reporting bytes as they go. */
    fun pump(input: InputStream, out: OutputStream) {
        val buf = ByteArray(256 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            bytes(n.toLong())
        }
    }
}

/** Reports bytes read to [Progress]. */
class ProgressInput(input: InputStream) : FilterInputStream(input) {
    override fun read(): Int = super.read().also { if (it >= 0) Progress.bytes(1) }
    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) Progress.bytes(it.toLong()) }
}

/** Reports bytes written to [Progress]. */
class ProgressOutput(out: OutputStream) : FilterOutputStream(out) {
    override fun write(b: Int) { out.write(b); Progress.bytes(1) }
    override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); Progress.bytes(len.toLong()) }
}
