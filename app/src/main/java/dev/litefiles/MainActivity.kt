package dev.litefiles

import android.Manifest
import android.app.LocaleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import dev.litefiles.data.SettingsStore
import java.util.Locale
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import dev.litefiles.data.FileOps
import dev.litefiles.ui.App
import dev.litefiles.ui.BrowserViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    companion object {
        /** Other apps (darktable for Android) ask for a folder with this action; see [deliverFolder]. */
        const val ACTION_PICK_FOLDER = "dev.litefiles.action.PICK_FOLDER"
        /** In the request: the folder to start in (optional). In the answer: the picked folder's path. */
        const val EXTRA_PATH = "dev.litefiles.extra.PATH"
    }

    private val vm: BrowserViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        // Below Android 13 there is no per-app language setting, so apply ours by hand.
        val lang = SettingsStore.get(newBase).state.value.language
        if (Build.VERSION.SDK_INT < 33 && lang.isNotEmpty()) {
            val config = Configuration(newBase.resources.configuration)
            config.setLocale(Locale.forLanguageTag(lang))
            super.attachBaseContext(newBase.createConfigurationContext(config))
        } else super.attachBaseContext(newBase)
    }

    /** Switch the app language ("" follows the phone). */
    fun applyLanguage(tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        dev.litefiles.data.Thumbnails.diskDir = java.io.File(cacheDir, "thumbs")
        if (savedInstanceState == null) handleIntent(intent)
        setContent { App(vm, this) }
    }

    override fun onStart() {
        super.onStart()
        OpService.setAppVisible(this, true)
    }

    override fun onResume() {
        super.onResume()
        shareLater?.let { shareLater = null; share(it) }
    }

    override fun onStop() {
        super.onStop()
        OpService.setAppVisible(this, false)
        // Swap the launcher icon only while the app is in the background, so nothing jumps mid-use.
        if (!isChangingConfigurations) LauncherIcon.sync(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        vm.pickFolderMode = intent?.action == ACTION_PICK_FOLDER
        vm.pickMode = intent?.action == Intent.ACTION_GET_CONTENT || intent?.action == Intent.ACTION_PICK || vm.pickFolderMode
        if (vm.pickFolderMode) {
            // Start where the asking app suggests (a path), else in the last folder or at home.
            intent?.getStringExtra(EXTRA_PATH)?.let(::File)?.takeIf { it.isDirectory }?.let { vm.open(it) }
        }
        when (intent?.action) {
            "android.intent.action.VIEW_DOWNLOADS" ->
                vm.open(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val type = intent.type ?: contentResolver.getType(uri)
                if (type == "application/zip" || type == "application/x-zip-compressed") {
                    val local = if (uri.scheme == "file") uri.path?.let(::File) else null
                    if (local != null && local.isFile) {
                        local.parentFile?.let { vm.open(it) }
                        vm.extract(local, intoOwnFolder = true)
                    } else {
                        vm.extractUri(uri, displayName(uri) ?: "archive.zip")
                    }
                } else {
                    dirFromUri(uri)?.let { if (it.isDirectory) vm.open(it) }
                }
            }
        }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()

    /** Ask Android to open a folder so the "Always" choice makes Lite Files the default. */
    fun requestDefault() {
        val probe = Intent(Intent.ACTION_VIEW).setDataAndType(
            Uri.parse("content://com.android.externalstorage.documents/root/primary"),
            "vnd.android.document/root",
        )
        val current = packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
        if (current?.activityInfo?.packageName == packageName) {
            Toast.makeText(this, R.string.already_default, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(probe.setPackage(null).addCategory(Intent.CATEGORY_DEFAULT))
            Toast.makeText(this, R.string.pick_always, Toast.LENGTH_LONG).show()
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }

    /** Turn file:// and external-storage document URIs into a real folder. */
    private fun dirFromUri(uri: Uri?): File? {
        uri ?: return null
        if (uri.scheme == "file") return uri.path?.let(::File)
        if (uri.authority == "com.android.externalstorage.documents") {
            val id = runCatching {
                if (DocumentsContract.isTreeUri(uri) && !DocumentsContract.isDocumentUri(this, uri))
                    DocumentsContract.getTreeDocumentId(uri)
                else DocumentsContract.getDocumentId(uri)
            }.getOrNull() ?: return null
            val volume = id.substringBefore(':')
            val rel = id.substringAfter(':', "")
            val base = if (volume.equals("primary", true)) Environment.getExternalStorageDirectory()
            else File("/storage/$volume")
            return if (rel.isEmpty()) base else File(base, rel)
        }
        return null
    }

    fun hasStoragePermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    private fun uriFor(file: File): Uri = FileProvider.getUriForFile(this, "$packageName.provider", file)

    fun openFile(file: File, chooser: Boolean = false) {
        val mime = FileOps.mimeOf(file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(file), mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try {
            startActivity(if (chooser || mime == "*/*") Intent.createChooser(intent, getString(R.string.open_with)) else intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app_open, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.cant_open_file), Toast.LENGTH_SHORT).show()
        }
    }

    /** Files that got ready to share while PFM was not on screen. */
    private var shareLater: List<File>? = null

    fun share(files: List<File>) {
        // Zipping a big folder takes a while, and Android opens nothing for an app that isn't on screen: wait for it.
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            shareLater = files
            OpService.finished(this, getString(R.string.share_ready), getString(R.string.share_ready_sub))
            return
        }
        val only = files.filter { it.isFile }
        if (only.isEmpty()) {
            Toast.makeText(this, R.string.target_missing, Toast.LENGTH_SHORT).show(); return
        }
        val uris = ArrayList(only.map(::uriFor))
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).setType(FileOps.mimeOf(only[0])).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            val types = only.map { FileOps.mimeOf(it) }.distinct()
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType(if (types.size == 1) types[0] else "*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, getString(R.string.share)))
    }

    /** Return a picked file to the app that asked for one. */
    fun deliverPick(file: File) {
        val uri = uriFor(file)
        val data = Intent().setDataAndType(uri, FileOps.mimeOf(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        setResult(RESULT_OK, data)
        finish()
    }

    /**
     * Return a picked folder to the app that asked for one: a tree address of our own folder provider (like the one
     * Android's picker gives), with lasting read and write rights, plus the plain path for apps that read files directly.
     */
    fun deliverFolder(dir: File) {
        // A network folder has no path on the phone: only its tree address, read through our provider.
        val netConn = dev.litefiles.data.net.NetPath.connId(dir)
        val id = if (netConn != null) dev.litefiles.data.PlacesProvider.netIdOf(netConn, dev.litefiles.data.net.NetPath.path(dir))
        else dev.litefiles.data.PlacesProvider.idOf(dir)
        val uri = DocumentsContract.buildTreeDocumentUri(dev.litefiles.data.PlacesProvider.AUTHORITY, id)
        val data = Intent().setData(uri).apply { if (netConn == null) putExtra(EXTRA_PATH, dir.absolutePath) }
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
            )
        setResult(RESULT_OK, data)
        finish()
    }
}
