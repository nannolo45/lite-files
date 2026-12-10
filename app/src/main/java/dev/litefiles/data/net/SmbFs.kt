package dev.litefiles.data.net

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2CreateOptions
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.protocol.commons.EnumWithValue
import com.hierynomus.security.bc.BCSecurityProvider
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import dev.litefiles.R
import dev.litefiles.data.OpException
import java.io.InputStream
import java.io.OutputStream
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/** SMB 2/3 (Windows shares, most NAS boxes) through smbj. */
class SmbFs(conn: NetConn, password: String) : RemoteFs {
    private val client = SMBClient(
        SmbConfig.builder()
            .withSecurityProvider(BCSecurityProvider())
            // Fail fast when the server is out of reach (e.g. the VPN is off), instead of hanging.
            .withSocketFactory(com.hierynomus.protocol.commons.socket.ProxySocketFactory(CONNECT_TIMEOUT_MS))
            .withTimeout(20, TimeUnit.SECONDS)
            .withSoTimeout(25, TimeUnit.SECONDS)
            .withDfsEnabled(false)
            // Start with the old-style negotiate so an SMB1-only server is recognised and explained
            // instead of just hanging up; still settles on SMB 2/3.
            .withMultiProtocolNegotiate(true)
            // Use SMB3 encryption where the server offers it (some shares require it).
            .withEncryptData(true)
            .build(),
    )
    private val connection: Connection
    private val session: Session
    private val share: DiskShare
    /** Folder inside the share that acts as the top, e.g. "photos/2024" -> "2024". */
    private val base: String

    init {
        val parts = conn.path.replace('\\', '/').trim('/').split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) throw OpException(R.string.net_err_no_share)
        base = parts.drop(1).joinToString("/")
        // Which step failed goes into the error, so "the server hung up" says when.
        var stage = R.string.net_stage_connect
        try {
            connection = client.connect(conn.host.trim(), conn.portOrDefault)
            stage = R.string.net_stage_login
            val auth = if (conn.user.isBlank()) AuthenticationContext.guest()
            else AuthenticationContext(conn.user.trim(), password.toCharArray(), conn.domain.trim().ifEmpty { null })
            session = connection.authenticate(auth)
            stage = R.string.net_stage_share
            share = session.connectShare(parts[0]) as? DiskShare ?: throw OpException(R.string.net_err_share)
        } catch (e: Exception) {
            runCatching { client.close() }
            if (e is OpException) throw e
            throw StageException(stage, e)
        }
    }

    private fun sp(path: String): String = (base + "/" + path.trim('/')).trim('/').replace('/', '\\')

    override fun space(): Space? = share.shareInformation.let { i ->
        Space(i.totalSpace, i.callerFreeSpace.takeIf { it > 0 } ?: i.freeSpace).takeIf { it.total > 0 }
    }

    override val alive: Boolean get() = runCatching { connection.isConnected && share.isConnected }.getOrDefault(false)

    override fun list(path: String): List<RemoteEntry> =
        share.list(sp(path)).filter { it.fileName != "." && it.fileName != ".." }.map { i ->
            val attrs = i.fileAttributes
            RemoteEntry(
                name = i.fileName,
                path = Remote.join(path, i.fileName),
                isDir = EnumWithValue.EnumUtils.isSet(attrs, FileAttributes.FILE_ATTRIBUTE_DIRECTORY),
                size = i.endOfFile,
                modified = i.lastWriteTime.toEpochMillis(),
                hidden = i.fileName.startsWith(".") || EnumWithValue.EnumUtils.isSet(attrs, FileAttributes.FILE_ATTRIBUTE_HIDDEN),
            )
        }

    override fun stat(path: String): RemoteEntry? {
        val p = sp(path)
        if (p.isEmpty()) return RemoteEntry("", "/", true, 0, 0)
        if (!share.fileExists(p) && !share.folderExists(p)) return null
        val info = share.getFileInformation(p)
        return RemoteEntry(
            Remote.nameOf(path), path, info.standardInformation.isDirectory,
            info.standardInformation.endOfFile, info.basicInformation.lastWriteTime.toEpochMillis(),
        )
    }

    override fun read(path: String, out: OutputStream) {
        share.openFile(sp(path), EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use { f ->
            CountingInput(f.inputStream).use { it.copyTo(out, 256 * 1024) }
        }
    }

    override fun readRange(path: String, offset: Long, len: Int): ByteArray =
        share.openFile(sp(path), EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use { f ->
            val buf = ByteArray(len)
            var got = 0
            while (got < len) {
                val n = f.read(buf, offset + got, got, len - got)
                if (n <= 0) break
                got += n
            }
            if (got == len) buf else buf.copyOf(got)
        }

    override fun write(path: String, input: InputStream, size: Long) {
        share.openFile(sp(path), EnumSet.of(AccessMask.GENERIC_WRITE), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OVERWRITE_IF, null).use { f ->
            f.outputStream.use { out -> CountingInput(input).copyTo(out, 256 * 1024) }
        }
    }

    override fun mkdir(path: String) = share.mkdir(sp(path))

    override fun delete(path: String, isDir: Boolean) = if (isDir) share.rmdir(sp(path), false) else share.rm(sp(path))

    override fun rename(from: String, to: String) {
        val isDir = share.folderExists(sp(from))
        share.open(
            sp(from), EnumSet.of(AccessMask.DELETE, AccessMask.FILE_READ_ATTRIBUTES), null, SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN, if (isDir) EnumSet.of(SMB2CreateOptions.FILE_DIRECTORY_FILE) else EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE),
        ).use { it.rename(sp(to), false) }
    }

    override fun close() {
        runCatching { share.close() }
        runCatching { session.close() }
        runCatching { connection.close() }
        runCatching { client.close() }
    }
}
