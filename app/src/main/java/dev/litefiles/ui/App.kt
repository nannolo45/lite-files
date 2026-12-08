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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import dev.litefiles.MainActivity
import dev.litefiles.data.MotionLevel
import dev.litefiles.ui.theme.LiteFilesTheme

@Composable
fun App(vm: BrowserViewModel, activity: MainActivity) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var granted by remember { mutableStateOf(activity.hasStoragePermission()) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // The gesture that opened Settings, if any: doing it again, or its opposite, closes Settings.
    var settingsBy by remember { mutableStateOf<dev.litefiles.data.GestureTrigger?>(null) }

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
                    BackHandler { showSettings = false; settingsBy = null }
                    Box(Modifier.enterOnChange(Unit).then(settingsBy?.let { closeGesture(it, settings.gestureSensitivity) { showSettings = false; settingsBy = null } } ?: Modifier)) {
                        SettingsScreen(settings, vm::updateSettings, activity::requestDefault, activity::applyLanguage, vm.state.value.dir.absolutePath) { showSettings = false; settingsBy = null }
                    }
                }
                else -> BrowserScreen(vm, activity, settings, onOpenSettings = { t -> settingsBy = t; showSettings = true })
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

/**
 * On a screen a gesture opened: the same gesture, or its opposite, closes it. Vertical ones work as a pull
 * past the top or the end of the page; sideways ones as a quick, straight swipe away from the screen edges.
 */
@Composable
private fun closeGesture(t: dev.litefiles.data.GestureTrigger, sens: dev.litefiles.data.GestureSensitivity, onClose: () -> Unit): Modifier {
    val close by androidx.compose.runtime.rememberUpdatedState(onClose)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val wanted = setOf(t, t.opposite())
    val pull = remember(t, sens) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var pulled = 0f
            var fired = false
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y != 0f) {
                    pulled += available.y
                    val limit = with(density) { sens.pullDp.dp.toPx() }
                    val hit = when {
                        pulled > limit -> dev.litefiles.data.GestureTrigger.PULL_DOWN
                        pulled < -limit -> dev.litefiles.data.GestureTrigger.TITLE_SWIPE_UP
                        else -> null
                    }
                    if (!fired && hit != null && hit in wanted) { fired = true; close() }
                } else if (consumed.y != 0f) pulled = 0f
                return androidx.compose.ui.geometry.Offset.Zero
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity { pulled = 0f; fired = false; return androidx.compose.ui.unit.Velocity.Zero }
        }
    }
    return Modifier.nestedScroll(pull).pointerInput(t, sens) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val edge = 32.dp.toPx()
            if (down.position.x < edge || down.position.x > size.width - edge) return@awaitEachGesture
            var last = down.position
            var lastTime = down.uptimeMillis
            while (true) {
                val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                last = c.position; lastTime = c.uptimeMillis
                if (!c.pressed) break
            }
            if (lastTime - down.uptimeMillis > 600) return@awaitEachGesture
            val d = last - down.position
            if (kotlin.math.abs(d.x) > sens.swipeDp.dp.toPx() && kotlin.math.abs(d.x) > kotlin.math.abs(d.y) * sens.straightness) {
                val right = d.x > 0
                val hit = setOf(
                    if (right) dev.litefiles.data.GestureTrigger.TITLE_SWIPE_RIGHT else dev.litefiles.data.GestureTrigger.TITLE_SWIPE_LEFT,
                    if (right) dev.litefiles.data.GestureTrigger.BROWSE_SWIPE_RIGHT else dev.litefiles.data.GestureTrigger.BROWSE_SWIPE_LEFT,
                )
                if (hit.any { it in wanted }) close()
            }
        }
    }
}
