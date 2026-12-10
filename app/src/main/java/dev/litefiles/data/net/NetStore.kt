package dev.litefiles.data.net

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class NetProto(val label: String, val defaultPort: Int) {
    SMB("SMB", 445), SFTP("SFTP", 22), WEBDAV("WebDAV", 443);
}

/** A saved network location. The password is kept apart, encrypted (see [NetStore.password]). */
data class NetConn(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val proto: NetProto = NetProto.SMB,
    val host: String = "",
    /** 0 = the protocol's default. */
    val port: Int = 0,
    /** SMB: share name, optionally followed by /folder. SFTP and WebDAV: the starting path. */
    val path: String = "",
    val user: String = "",
    /** SMB only; empty for most home NAS boxes. */
    val domain: String = "",
    /** WebDAV: https (true) or plain http. */
    val secure: Boolean = true,
    /** SFTP: the server's host key fingerprint, remembered on first connect. */
    val hostKey: String = "",
) {
    val portOrDefault: Int get() = if (port > 0) port else if (proto == NetProto.WEBDAV && !secure) 80 else proto.defaultPort
    val title: String get() = name.ifBlank { host }

    /** A readable address, e.g. smb://nas/photos. */
    val address: String get() {
        val scheme = when (proto) { NetProto.SMB -> "smb"; NetProto.SFTP -> "sftp"; NetProto.WEBDAV -> if (secure) "https" else "http" }
        val p = if (port > 0) ":$port" else ""
        return "$scheme://$host$p/" + path.trim('/')
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("proto", proto.name).put("host", host).put("port", port)
        .put("path", path).put("user", user).put("domain", domain).put("secure", secure).put("hostKey", hostKey)

    companion object {
        fun fromJson(o: JSONObject) = NetConn(
            id = o.getString("id"), name = o.optString("name"),
            proto = runCatching { NetProto.valueOf(o.optString("proto")) }.getOrDefault(NetProto.SMB),
            host = o.optString("host"), port = o.optInt("port"), path = o.optString("path"),
            user = o.optString("user"), domain = o.optString("domain"), secure = o.optBoolean("secure", true),
            hostKey = o.optString("hostKey"),
        )
    }
}

/**
 * Saved network locations. Connection details live in a private preferences file; passwords are encrypted
 * with an AES key that never leaves the Android keystore.
 */
class NetStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("network", Context.MODE_PRIVATE)
    private val _conns = MutableStateFlow(load())
    val conns: StateFlow<List<NetConn>> = _conns.asStateFlow()

    private fun load(): List<NetConn> = runCatching {
        val a = JSONArray(prefs.getString("conns", "[]"))
        (0 until a.length()).map { NetConn.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun save(list: List<NetConn>) {
        prefs.edit().putString("conns", JSONArray(list.map { it.toJson() }).toString()).apply()
        _conns.value = list
    }

    fun get(id: String): NetConn? = _conns.value.firstOrNull { it.id == id }

    /** Add or replace a connection. A null password keeps the stored one. */
    @Synchronized
    fun put(conn: NetConn, password: String?) {
        val list = _conns.value
        save(if (list.any { it.id == conn.id }) list.map { if (it.id == conn.id) conn else it } else list + conn)
        if (password != null) setPassword(conn.id, password)
    }

    @Synchronized
    fun remove(id: String) {
        save(_conns.value.filter { it.id != id })
        prefs.edit().remove("pw_$id").apply()
    }

    @Synchronized
    fun move(order: List<String>) {
        val byId = _conns.value.associateBy { it.id }
        save(order.mapNotNull { byId[it] } + _conns.value.filter { it.id !in order })
    }

    fun rememberHostKey(id: String, fingerprint: String) {
        val c = get(id) ?: return
        put(c.copy(hostKey = fingerprint), null)
    }

    fun hasPassword(id: String): Boolean = prefs.contains("pw_$id")

    fun password(id: String): String {
        val stored = prefs.getString("pw_$id", null) ?: return ""
        return runCatching {
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
            String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun setPassword(id: String, pw: String) {
        if (pw.isEmpty()) { prefs.edit().remove("pw_$id").apply(); return }
        val c = Cipher.getInstance(TRANSFORM)
        c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.iv + c.doFinal(pw.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("pw_$id", Base64.encodeToString(out, Base64.NO_WRAP)).apply()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    companion object {
        private const val ALIAS = "pfm_network"
        private const val TRANSFORM = "AES/GCM/NoPadding"

        @Volatile private var instance: NetStore? = null
        fun get(context: Context): NetStore = instance ?: synchronized(this) {
            instance ?: NetStore(context.applicationContext).also { instance = it }
        }
    }
}
