package dev.litefiles.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.res.stringResource
import dev.litefiles.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.litefiles.MainActivity
import dev.litefiles.data.MotionLevel
import dev.litefiles.ui.theme.LiteFilesTheme

@Composable
fun App(vm: BrowserViewModel, activity: MainActivity) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var granted by remember { mutableStateOf(activity.hasStoragePermission()) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = activity.hasStoragePermission()
        if (now && !granted) vm.open(vm.state.value.dir)
        granted = now
        if (now) {
            vm.refreshRoots()
            vm.refresh()
            if (vm.state.value.home) vm.refreshRecents()
        }
    }
    LaunchedEffect(granted) { if (granted) vm.refresh() }

    LiteFilesTheme(settings) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          val motion = if (remember(granted, showSettings) { systemReducedMotion(activity) }) MotionLevel.OFF else settings.motion
          CompositionLocalProvider(
            LocalIconStyle provides settings.iconStyle, LocalFolderColors provides settings.folderColors,
            LocalMotionLevel provides motion, LocalMotion provides (motion != MotionLevel.OFF), LocalButtonStyle provides settings.buttonStyle, LocalIconScale provides settings.iconSize.scale,
          ) {
            when {
                !granted -> PermissionScreen(activity) { granted = activity.hasStoragePermission() }
                showSettings -> {
                    BackHandler { showSettings = false }
                    Box(Modifier.enterOnChange(Unit)) {
                        SettingsScreen(settings, vm::updateSettings, activity::requestDefault, activity::applyLanguage, vm.state.value.dir.absolutePath) { showSettings = false }
                    }
                }
                else -> BrowserScreen(vm, activity, settings, onOpenSettings = { showSettings = true })
            }
          }
        }
    }
}

@Composable
private fun PermissionScreen(activity: MainActivity, onResult: () -> Unit) {
    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onResult() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.Bottom) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.perm_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
        BlockButton(stringResource(R.string.perm_grant), Modifier.fillMaxWidth(), accent = true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.requestAllFilesAccess()
            else legacyLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
        Spacer(Modifier.height(24.dp))
    }
}
