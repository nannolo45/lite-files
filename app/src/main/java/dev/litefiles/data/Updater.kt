package dev.litefiles.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Updates straight from the GitHub releases that CI publishes (tag v0.<minor>.<run>, asset PFM-*.apk,
 * versionCode = run number). Checks the latest release, downloads its APK into the cache and hands it to
 * Android's PackageInstaller as an update of this app, so no browser or file juggling is needed.
 *
 * From Android 12 an update can install without a confirmation once PFM is the app that installed itself
 * (so from the second in-app update on); before that, or if the phone insists, Android asks once with its
 * own "Update" dialog.
 */
object Updater {
    private const val REPO = "nannolo45/lite-files"
    private const val API = "https://api.github.com/repos/$REPO"
    private const val PREFS = "updates"
    /** At most one automatic check in this long. */
    private const val AUTO_EVERY_MS = 60 * 60 * 1000L
    /** Keeps "What's new" brief after many missed versions. */
    private const val MAX_NEWS = 12
    const val ACTION_STATUS = "dev.litefiles.UPDATE_STATUS"

    data class Release(val version: String, val code: Int, val apkUrl: String, val size: Long, val news: News)

    /** What's new since the installed version, in the languages PFM speaks. */
    data class News(val en: List<String> = emptyList(), val it: List<String> = emptyList())

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val release: Release) : State
        /** [done] of [total] bytes (total 0 when unknown). */
        data class Downloading(val release: Release, val done: Long, val total: Long) : State
        data class Installing(val release: Release) : State
        /** Android needs "Install unknown apps" allowed for PFM first. */
        data class NeedsPermission(val release: Release) : State
        data class Failed(val reason: Reason, val release: Release?, val detail: String? = null) : State
    }

    enum class Reason { OFFLINE, NO_RELEASE, DOWNLOAD, BAD_APK, INSTALL, CANCELLED }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    }

    fun installedCode(ctx: Context): Int = runCatching {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else @Suppress("DEPRECATION") info.versionCode
    }.getOrDefault(0)

    private fun installedName(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()

    /** The version the user waved away with "Later"; the banner stays quiet until a newer one. */
    fun skip(ctx: Context, release: Release) {
        prefs(ctx).edit().putInt("skipped", release.code).apply()
        _state.value = State.Idle
    }

    fun isSkipped(ctx: Context, release: Release) = prefs(ctx).getInt("skipped", 0) >= release.code

    /** Called when the app comes to the front: checks at most once an hour, quietly. */
    fun autoCheck(ctx: Context) {
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        if (now - p.getLong("lastCheck", 0) < AUTO_EVERY_MS) return
        if (_state.value !is State.Idle && _state.value !is State.UpToDate && _state.value !is State.Failed) return
        check(ctx, manual = false)
    }

    /** Look for a newer release. A failed automatic check stays silent. */
    fun check(ctx: Context, manual: Boolean) {
        if (job?.isActive == true) return
        val app = ctx.applicationContext
        job = scope.launch {
            if (manual) _state.value = State.Checking
            val result = runCatching { latest(app) }
            prefs(app).edit().putLong("lastCheck", System.currentTimeMillis()).apply()
            val rel = result.getOrNull()
            _state.value = when {
                result.isFailure -> if (manual) State.Failed(Reason.OFFLINE, null) else State.Idle
                rel == null -> if (manual) State.Failed(Reason.NO_RELEASE, null) else State.Idle
                rel.code <= installedCode(app) -> if (manual) State.UpToDate else State.Idle
                !manual && isSkipped(app, rel) -> State.Idle
                else -> State.Available(rel)
            }
        }
    }

    private fun latest(ctx: Context): Release? {
        val json = JSONObject(get("$API/releases/latest") ?: return null)
        val tag = json.optString("tag_name")
        val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
        val assets = json.optJSONArray("assets") ?: JSONArray()
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) } ?: return null
        val version = tag.removePrefix("v")
        val installed = installedCode(ctx)
        val news = if (code > installed) news(installed, code) ?: changes(installedName(ctx), tag).let { News(it, it) } else News()
        return Release(version, code, apk.getString("browser_download_url"), apk.optLong("size"), news)
    }

    /**
     * What's new in every release after [installed] up to [latest], newest first, from the lists that
     * scripts/release_notes.py writes into the release text. Null when none has a list (best effort).
     */
    private fun news(installed: Int, latest: Int): News? = runCatching {
        val releases = JSONArray(get("$API/releases?per_page=50") ?: return null)
        val texts = (0 until releases.length()).map { releases.getJSONObject(it) }
            .map { (it.optString("tag_name").substringAfterLast('.').toIntOrNull() ?: 0) to it.optString("body") }
            .filter { (code, _) -> code in installed + 1..latest }
            .sortedByDescending { it.first }.map { it.second }
        News(bullets(texts, "## English"), bullets(texts, "## Italiano")).takeIf { it.en.isNotEmpty() }
    }.getOrNull()

    /** The "- " lines under [heading] in each of [texts]. */
    internal fun bullets(texts: List<String>, heading: String): List<String> = texts.flatMap { text ->
        text.lines().map { it.trim() }.dropWhile { it != heading }.drop(1).takeWhile { !it.startsWith("## ") }
            .filter { it.startsWith("- ") }.map { it.removePrefix("- ") }
    }.distinct().take(MAX_NEWS)

    /** Fallback for releases without notes: the subjects of the commits between the installed release and [tag] (best effort). */
    private fun changes(installed: String, tag: String): List<String> = runCatching {
        if (installed.isEmpty()) return emptyList()
        val body = get("$API/compare/v$installed...$tag") ?: return emptyList()
        val commits = JSONObject(body).optJSONArray("commits") ?: return emptyList()
        (0 until commits.length()).map { commits.getJSONObject(it).getJSONObject("commit").optString("message") }
            .map { m ->
                // A merged pull request: its title is the line after the "Merge pull request" line.
                if (m.startsWith("Merge pull request")) m.lines().drop(1).firstOrNull { it.isNotBlank() }.orEmpty().trim()
                else m.lineSequence().first().trim()
            }
            .filter { it.isNotEmpty() && !it.startsWith("Merge ") }
            .distinct().reversed().take(MAX_NEWS)
    }.getOrDefault(emptyList())

    private fun get(url: String): String? {
        val req = Request.Builder().url(url).header("Accept", "application/vnd.github+json").build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            return r.body?.string()
        }
    }

    /** Download [release] and install it. Asks for "Install unknown apps" first when Android needs it. */
    fun update(ctx: Context, release: Release) {
        if (job?.isActive == true && _state.value !is State.Available) return
        val app = ctx.applicationContext
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            _state.value = State.NeedsPermission(release)
            return
        }
        job?.cancel()
        job = scope.launch {
            val file = runCatching { download(app, release) }.getOrElse { e ->
                _state.value = State.Failed(if (e is kotlinx.coroutines.CancellationException) Reason.CANCELLED else Reason.DOWNLOAD, release, e.message)
                return@launch
            } ?: return@launch
            // Same app, newer version: anything else would only fail inside the installer with a vaguer message.
            val info = app.packageManager.getPackageArchiveInfo(file.path, 0)
            val code = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else @Suppress("DEPRECATION") it.versionCode }
            if (info?.packageName != app.packageName || code == null || code <= installedCode(app)) {
                file.delete()
                _state.value = State.Failed(Reason.BAD_APK, release)
                return@launch
            }
            _state.value = State.Installing(release)
            runCatching { install(app, file) }.onFailure { e ->
                Reopen.forget(app)
                _state.value = State.Failed(Reason.INSTALL, release, e.message)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _state.value = State.Idle
    }

    private suspend fun download(ctx: Context, release: Release): File? {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "PFM-${release.version}.apk")
        val req = Request.Builder().url(release.apkUrl).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            val body = r.body ?: throw java.io.IOException("empty")
            val total = body.contentLength().takeIf { it > 0 } ?: release.size
            _state.value = State.Downloading(release, 0, total)
            body.byteStream().use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = 0L
                    while (true) {
                        if (!kotlinx.coroutines.currentCoroutineContext().isActive) { out.delete(); return null }
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        if (done - shown > 128 * 1024) { shown = done; _state.value = State.Downloading(release, done, total) }
                    }
                }
            }
        }
        return out
    }

    private fun install(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            if (Build.VERSION.SDK_INT >= 26) setInstallReason(PackageManager.INSTALL_REASON_USER)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out, 64 * 1024) }
                session.fsync(out)
            }
            val intent = Intent(ctx, UpdateReceiver::class.java).setAction(ACTION_STATUS)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(ctx, id, intent, flags)
            // When this succeeds Android stops PFM; the new version's UpdatedReceiver brings it back.
            Reopen.prepare(ctx)
            session.commit(pending.intentSender)
        }
    }

    internal fun onStatus(ctx: Context, intent: Intent) {
        val release = (_state.value as? State.Installing)?.release
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION && status != PackageInstaller.STATUS_SUCCESS) Reopen.forget(ctx)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android wants a tap on its own "Update" dialog.
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm != null) runCatching { ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { _state.value = State.Failed(Reason.INSTALL, release, it.message) }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                File(ctx.cacheDir, "updates").listFiles()?.forEach { it.delete() }
                _state.value = State.Idle
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> _state.value = State.Failed(Reason.CANCELLED, release)
            else -> _state.value = State.Failed(Reason.INSTALL, release, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        }
    }

    internal fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Receives PackageInstaller's answer for an update session. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Updater.ACTION_STATUS) Updater.onStatus(context, intent)
    }
}
