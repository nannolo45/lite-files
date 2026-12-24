package dev.litefiles.data.net

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Used and free space of saved network locations, for Home. Asked in the background over a connection of its
 * own (so an unreachable server never holds up browsing), at most once a minute per location, and after files on it
 * changed. The last answer
 * is remembered, so Home shows it straight away; a server that can't tell simply shows nothing.
 */
object NetSpace {
    private const val SLOT = "info"
    private const val EVERY_MS = 60_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _space = MutableStateFlow<Map<String, Space>>(emptyMap())
    val space: StateFlow<Map<String, Space>> = _space
    private val asked = HashMap<String, Long>()
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("network_space", Context.MODE_PRIVATE)

    /** [now]: ask even if it was asked less than a minute ago, because files there changed. */
    fun refresh(ctx: Context, conns: List<NetConn>, now: Boolean = false) {
        val app = ctx.applicationContext
        if (!loaded) {
            loaded = true
            _space.value = prefs(app).all.mapNotNull { (id, v) ->
                (v as? String)?.split(' ')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 2 }?.let { id to Space(it[0], it[1]) }
            }.toMap()
        }
        val time = System.currentTimeMillis()
        conns.forEach { c ->
            synchronized(asked) {
                if (!now && time - (asked[c.id] ?: 0L) < EVERY_MS) return@forEach
                asked[c.id] = time
            }
            scope.launch {
                val s = runCatching { Remote.use(app, c, SLOT) { it.space() } }
                s.onSuccess { sp ->
                    if (sp == null) {
                        _space.update { it - c.id }
                        prefs(app).edit().remove(c.id).apply()
                    } else {
                        _space.update { it + (c.id to sp) }
                        prefs(app).edit().putString(c.id, "${sp.total} ${sp.free}").apply()
                    }
                }
                // Unreachable: the last known numbers stay; asked again a minute later at the earliest.
            }
        }
    }

    /** After a connection is edited or deleted. */
    fun forget(ctx: Context, id: String) {
        synchronized(asked) { asked.remove(id) }
        _space.update { it - id }
        prefs(ctx.applicationContext).edit().remove(id).apply()
    }
}
