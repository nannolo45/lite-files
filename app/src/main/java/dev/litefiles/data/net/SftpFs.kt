package dev.litefiles.data.net

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpException
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import java.io.InputStream
import java.io.OutputStream

/**
 * SFTP (SSH file transfer) through JSch. The server's key is remembered the first time ([onNewKey]); if it ever
 * changes, connecting stops with [HostKeyChanged] instead of sending the password to an unknown machine.
 */
class SftpFs(conn: NetConn, password: String, onNewKey: (String) -> Unit) : RemoteFs {
    private val jsch = JSch()
    private val session: Session
    private val sftp: ChannelSftp
    private val base: String = "/" + conn.path.trim().trim('/')

    init {
        session = jsch.getSession(conn.user.trim(), conn.host.trim(), conn.portOrDefault)
        session.setPassword(password)
        session.userInfo = object : UserInfo, UIKeyboardInteractive {
            override fun getPassphrase(): String? = null
            override fun getPassword(): String = password
            override fun promptPassword(message: String?) = true
            override fun promptPassphrase(message: String?) = false
            override fun promptYesNo(message: String?) = false
            override fun showMessage(message: String?) = Unit
            override fun promptKeyboardInteractive(
                destination: String?, name: String?, instruction: String?, prompt: Array<String>?, echo: BooleanArray?,
            ): Array<String>? = Array(prompt?.size ?: 0) { password }
        }
        // Checked below against the remembered fingerprint, before any file is touched.
        session.setConfig("StrictHostKeyChecking", "no")
        session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        session.setTimeout(25_000)
        session.connect(CONNECT_TIMEOUT_MS)
        val fp = session.hostKey.getFingerPrint(jsch)
        if (conn.hostKey.isNotEmpty() && conn.hostKey != fp) {
            session.disconnect()
            throw HostKeyChanged(fp)
        }
        if (conn.hostKey.isEmpty()) onNewKey(fp)
        sftp = session.openChannel("sftp") as ChannelSftp
        sftp.connect(CONNECT_TIMEOUT_MS)
    }

    /** JSch treats * and ? as wildcards; escape them so odd names still work. */
    private fun q(path: String): String {
        val abs = if (path == "/" || path.isEmpty()) base else (base.trimEnd('/') + "/" + path.trim('/'))
        return abs.ifEmpty { "/" }.replace("\\", "\\\\").replace("*", "\\*").replace("?", "\\?")
    }

    /** Needs the server's statvfs extension (OpenSSH has it); others report nothing. */
    override fun space(): Space? = sftp.statVFS(q("/")).let { v ->
        Space(v.size * 1024, v.availForNonRoot * 1024).takeIf { it.total > 0 }
    }

    override val alive: Boolean get() = session.isConnected && sftp.isConnected && !sftp.isClosed

    override fun list(path: String): List<RemoteEntry> =
        sftp.ls(q(path)).filter { it.filename != "." && it.filename != ".." }.map { e ->
            val p = Remote.join(path, e.filename)
            var a = e.attrs
            if (a.isLink) a = runCatching { sftp.stat(q(p)) }.getOrDefault(a)
            RemoteEntry(e.filename, p, a.isDir, a.size, a.mTime * 1000L)
        }

    override fun stat(path: String): RemoteEntry? = try {
        val a = sftp.stat(q(path))
        RemoteEntry(Remote.nameOf(path), path, a.isDir, a.size, a.mTime * 1000L)
    } catch (e: SftpException) {
        if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) null else throw e
    }

    override fun read(path: String, out: OutputStream) {
        CountingInput(sftp.get(q(path))).use { it.copyTo(out, 128 * 1024) }
    }

    override fun readRange(path: String, offset: Long, len: Int): ByteArray =
        sftp.get(q(path), null, offset).use { it.readUpTo(len) }

    override fun write(path: String, input: InputStream, size: Long) = sftp.put(CountingInput(input), q(path), ChannelSftp.OVERWRITE)

    override fun mkdir(path: String) = sftp.mkdir(q(path))

    override fun delete(path: String, isDir: Boolean) = if (isDir) sftp.rmdir(q(path)) else sftp.rm(q(path))

    override fun rename(from: String, to: String) = sftp.rename(q(from), q(to))

    override fun close() {
        runCatching { sftp.disconnect() }
        runCatching { session.disconnect() }
    }
}
