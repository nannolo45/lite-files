package dev.litefiles

import android.Manifest
import android.content.ActivityNotFoundException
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
import dev.litefiles.data.FileOps
import dev.litefiles.ui.App
import dev.litefiles.ui.BrowserViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent { App(vm, this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        vm.pickMode = intent?.action == Intent.ACTION_GET_CONTENT || intent?.action == Intent.ACTION_PICK
        if (intent?.action == Intent.ACTION_VIEW) {
            dirFromUri(intent.data)?.let { if (it.isDirectory) vm.open(it) }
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
            startActivity(if (chooser || mime == "*/*") Intent.createChooser(intent, "Open with") else intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "Can't open file", Toast.LENGTH_SHORT).show()
        }
    }

    fun share(files: List<File>) {
        val only = files.filter { it.isFile }
        if (only.isEmpty()) {
            Toast.makeText(this, "Folders can't be shared", Toast.LENGTH_SHORT).show(); return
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
        startActivity(Intent.createChooser(intent, "Share"))
    }

    /** Return a picked file to the app that asked for one. */
    fun deliverPick(file: File) {
        val uri = uriFor(file)
        val data = Intent().setDataAndType(uri, FileOps.mimeOf(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        setResult(RESULT_OK, data)
        finish()
    }
}
