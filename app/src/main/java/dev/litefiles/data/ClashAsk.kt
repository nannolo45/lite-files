package dev.litefiles.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * The question a copy, move or extraction asks when names are taken. It lives outside any screen, like the operation
 * itself: if PFM is closed while it waits, the question is there again when PFM is opened.
 */
object ClashAsk {
    /** [names] are taken in [dest]. Answer null to cancel the operation. */
    class Question(val names: List<String>, val dest: File, val answer: CompletableDeferred<OnClash?>)

    private val _state = MutableStateFlow<Question?>(null)
    val state: StateFlow<Question?> = _state
    private val one = Mutex()

    /**
     * Ask once for the whole operation. Closing the question, or Cancel on the progress bar or notification, cancels
     * the operation. [onAsk] runs when the question goes up, with the number of names.
     */
    suspend fun ask(taken: List<File>, dest: File, onAsk: (Int) -> Unit = {}): OnClash {
        if (taken.isEmpty()) return OnClash.KEEP_BOTH
        return one.withLock {
            val q = Question(taken.map { it.name }, dest, CompletableDeferred())
            _state.value = q
            try {
                onAsk(taken.size)
                while (withTimeoutOrNull(250) { q.answer.join() } == null) Progress.check()
                q.answer.await() ?: throw CancelledException()
            } finally {
                _state.value = null
            }
        }
    }
}
