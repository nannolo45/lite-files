package dev.litefiles.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.litefiles.R
import dev.litefiles.data.Updater
import dev.litefiles.data.Updater.State

/** The update dialog: offer, download progress, install, and what went wrong. Shows nothing otherwise. */
@Composable
fun UpdateDialog() {
    val ctx = LocalContext.current
    val state by Updater.state.collectAsStateWithLifecycle()
    when (val s = state) {
        is State.Available -> SwissDialog(
            stringResource(R.string.upd_available, s.release.version),
            onDismiss = { Updater.skip(ctx, s.release) },
            confirm = stringResource(R.string.upd_now) to { Updater.update(ctx, s.release) },
            dismissLabel = stringResource(R.string.upd_later),
        ) {
            val news = if (LocalConfiguration.current.locales[0].language == "it") s.release.news.it else s.release.news.en
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (news.isNotEmpty()) {
                    Text(stringResource(R.string.upd_whats_new), style = MaterialTheme.typography.labelLarge)
                    Gap(6.dp)
                    news.forEach { line ->
                        Text("—  $line", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Gap(4.dp)
                    }
                    Gap(8.dp)
                }
                if (s.release.size > 0) Caption(stringResource(R.string.upd_size, formatSize(s.release.size)))
            }
        }
        is State.Downloading -> SwissDialog(
            stringResource(R.string.upd_available, s.release.version),
            onDismiss = { Updater.cancel() }, confirm = null,
        ) {
            Column {
                val frac = if (s.total > 0) (s.done.toFloat() / s.total).coerceIn(0f, 1f) else 0f
                Text(
                    stringResource(R.string.upd_downloading, if (s.total > 0) "${(frac * 100).toInt()}%" else formatSize(s.done)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Gap(12.dp)
                Box(Modifier.fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
                    Box(Modifier.fillMaxWidth(frac).height(4.dp).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        is State.Installing -> SwissDialog(
            stringResource(R.string.upd_available, s.release.version),
            onDismiss = {}, confirm = null, dismissLabel = null,
        ) { Text(stringResource(R.string.upd_installing), style = MaterialTheme.typography.bodyMedium) }
        is State.NeedsPermission -> SwissDialog(
            stringResource(R.string.upd_available, s.release.version),
            onDismiss = { Updater.cancel() },
            confirm = stringResource(R.string.upd_allow) to {
                if (Build.VERSION.SDK_INT >= 26) runCatching {
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
                }
            },
        ) { Text(stringResource(R.string.upd_needs_perm), style = MaterialTheme.typography.bodyMedium) }
        is State.Failed -> if (s.release != null) SwissDialog(
            stringResource(R.string.upd_failed_title, s.release.version),
            onDismiss = { Updater.cancel() },
            confirm = stringResource(R.string.upd_retry) to { Updater.update(ctx, s.release) },
        ) {
            Column {
                Text(failText(s.reason), style = MaterialTheme.typography.bodyMedium)
                s.detail?.takeIf { it.isNotBlank() }?.let { Gap(6.dp); Caption(it) }
            }
        }
        else -> {}
    }
}

@Composable
private fun failText(r: Updater.Reason): String = stringResource(
    when (r) {
        Updater.Reason.OFFLINE -> R.string.upd_err_offline
        Updater.Reason.NO_RELEASE -> R.string.upd_err_none
        Updater.Reason.DOWNLOAD -> R.string.upd_err_download
        Updater.Reason.BAD_APK -> R.string.upd_err_apk
        Updater.Reason.INSTALL -> R.string.upd_err_install
        Updater.Reason.CANCELLED -> R.string.upd_err_cancelled
    }
)

/** Subtitle of the "Check for updates" row in Settings › About. */
@Composable
fun updateRowText(state: State, installed: String): String = when (state) {
    is State.Checking -> stringResource(R.string.upd_checking)
    is State.UpToDate -> stringResource(R.string.upd_latest, installed)
    is State.Available -> stringResource(R.string.upd_available, state.release.version)
    is State.Downloading, is State.Installing, is State.NeedsPermission -> stringResource(R.string.upd_installed, installed)
    is State.Failed -> if (state.release == null) failText(state.reason) else stringResource(R.string.upd_installed, installed)
    State.Idle -> stringResource(R.string.upd_installed, installed)
}
