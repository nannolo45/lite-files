package dev.litefiles.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.first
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
    var showCleanup by rememberSaveable { mutableStateOf(false) }
    // The setup or the tips, replayed from Settings (setup also shows by itself until finished once).
    var tour by rememberSaveable { mutableStateOf<TourMode?>(null) }
    // The guided look around the real main screen, offered at the end of setup.
    var guide by rememberSaveable { mutableStateOf(false) }
    val guideState = remember { GuideState() }
    // The network location being edited ("" = a new one). Network folders open in the normal browser.
    var netEdit by rememberSaveable { mutableStateOf<String?>(null) }
    val netActions = remember {
        NetActions(open = { id -> showSettings = false; showCleanup = false; vm.openNetwork(id) }, add = { netEdit = "" }, edit = { netEdit = it })
    }
    // The gesture that opened Settings, if any: doing it again, or its opposite, closes Settings.
    var settingsBy by remember { mutableStateOf<Set<dev.litefiles.data.GestureTrigger>>(emptySet()) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = activity.hasStoragePermission()
        if (now && !granted) vm.open(vm.state.value.dir)
        granted = now
        // Look for a newer PFM on GitHub (at most hourly), and pick an update back up after "Install unknown apps".
        val upd = dev.litefiles.data.Updater.state.value
        if (upd is dev.litefiles.data.Updater.State.NeedsPermission &&
            (Build.VERSION.SDK_INT < 26 || activity.packageManager.canRequestPackageInstalls())
        ) dev.litefiles.data.Updater.update(activity, upd.release)
        else if (settings.autoUpdateCheck && !vm.pickMode) dev.litefiles.data.Updater.autoCheck(activity)
        if (now) {
            vm.refreshRoots()
            vm.refresh()
            if (vm.state.value.home) vm.refreshRecents()
        }
    }
    LaunchedEffect(granted) { if (granted) vm.refresh() }

    LiteFilesTheme(settings) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          val phone24h = android.text.format.DateFormat.is24HourFormat(activity)
          val dateFormats = remember(settings.dateStyle, settings.timeFormat, settings.language, phone24h) {
              DateFormats.build(settings.dateStyle, settings.timeFormat, phone24h).also { DateFormats.current = it }
          }
          val motion = if (remember(granted, showSettings) { systemReducedMotion(activity) }) MotionLevel.OFF else settings.motion
          CompositionLocalProvider(
            LocalIconStyle provides settings.iconStyle, LocalFolderColors provides settings.folderColors,
            LocalMotionLevel provides motion, LocalMotion provides (motion != MotionLevel.OFF), LocalButtonStyle provides settings.buttonStyle, LocalIconScale provides settings.iconSize.scale,
            LocalShowTime provides settings.showTime, LocalDateFormats provides dateFormats,
            LocalTypeLabel provides settings.typeLabel, LocalFolderInfo provides settings.folderInfo,
            LocalRowDetails provides settings.rowDetails.filter { settings.detailPlaces[it] == dev.litefiles.data.DetailPlace.LINE },
            LocalEndDetails provides settings.rowDetails.filter { settings.detailPlaces[it] == dev.litefiles.data.DetailPlace.END },
            LocalNetActions provides netActions, LocalGuide provides guideState,
          ) {
            fun startGuide() {
                tour = null; showSettings = false; showCleanup = false; settingsBy = emptySet()
                vm.clearSelection()
                if (vm.state.value.searchActive) vm.setSearchActive(false)
                vm.goHome()
                guide = true
            }
            Box(Modifier.fillMaxSize()) {
            when {
                tour != null || (!settings.onboarded && !vm.pickMode) -> OnboardingScreen(
                    settings, vm::updateSettings, granted,
                    onLanguage = activity::applyLanguage, onSetDefault = activity::requestDefault,
                    onAllFilesAccess = activity::requestAllFilesAccess,
                    onPermissionResult = { granted = activity.hasStoragePermission() },
                    mode = tour ?: TourMode.SETUP,
                    onGuide = ::startGuide,
                ) { tour = null }
                !granted -> PermissionScreen(activity) { granted = activity.hasStoragePermission() }
                showSettings -> {
                    BackHandler { showSettings = false; settingsBy = emptySet() }
                    val scroll = androidx.compose.foundation.rememberScrollState()
                    val back = settingsBy
                    val closeOnSwipe = Modifier.quickSwipes(
                        settings.gestureSensitivity, enabled = back.isNotEmpty(),
                        // Up only from the end of the page, down only from the top, so normal scrolling never closes it.
                        startOk = { d -> when (d) { SwipeDir.UP -> scroll.value >= scroll.maxValue; SwipeDir.DOWN -> scroll.value == 0; else -> true } },
                    ) { d -> if (d.triggers().any { it in back }) { showSettings = false; settingsBy = emptySet() } }
                    Box(Modifier.enterOnChange(Unit).then(closeOnSwipe).then(if (back.isNotEmpty()) closeGesture(back, settings.gestureSensitivity) { showSettings = false; settingsBy = emptySet() } else Modifier)) {
                        SettingsScreen(settings, vm::updateSettings, activity::requestDefault, activity::applyLanguage, dev.litefiles.data.ArchiveFolders.outside(vm.state.value.dir).absolutePath, scroll, onTour = { m -> if (m == null) startGuide() else tour = m }) { showSettings = false; settingsBy = emptySet() }
                    }
                }
                showCleanup -> Box(Modifier.enterOnChange(Unit)) {
                    CleanupScreen(vm, activity, settings) { showCleanup = false }
                }
                else -> BrowserScreen(vm, activity, settings, onOpenSettings = { back -> settingsBy = back; showSettings = true }, onOpenCleanup = { showCleanup = true })
            }
            }
            // Only over the main screen, once there is something to show (after access is granted).
            val guiding = guide && tour == null && settings.onboarded && granted && !showSettings && !showCleanup && !vm.pickMode
            if (guiding) GuideOverlay(onMoreTips = { guide = false; tour = TourMode.TIPS }, onDone = { guide = false })
            if (!vm.pickMode && settings.onboarded && tour == null && !guiding) UpdateDialog()
            AskNotifications(activity)
            netEdit?.let { id ->
                NetConnDialog(
                    id.ifEmpty { null },
                    onDismiss = { netEdit = null },
                    onSaved = { saved ->
                        netEdit = null
                        if (id.isEmpty()) netActions.open(saved)
                        else if (dev.litefiles.data.net.NetPath.connId(vm.state.value.dir) == saved) vm.refresh()
                    },
                    onDeleted = {
                        if (dev.litefiles.data.net.NetPath.connId(vm.state.value.dir) == id) vm.goHome()
                        vm.forgetNetwork(id)
                        netEdit = null
                    },
                )
            }
          }
        }
    }
}

/** The first time an operation takes a while, asks (once) to show its progress in a notification. Android 13+ only. */
@Composable
private fun AskNotifications(activity: MainActivity) {
    if (Build.VERSION.SDK_INT < 33) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = activity.getSharedPreferences("background", android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean("askedNotifications", false) || dev.litefiles.OpService.canNotify(activity)) return@LaunchedEffect
        dev.litefiles.data.Progress.state.first { it != null && dev.litefiles.OpService.appVisible && System.currentTimeMillis() - it.startedAt > 1500 }
        prefs.edit().putBoolean("askedNotifications", true).apply()
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
private fun closeGesture(wanted: Set<dev.litefiles.data.GestureTrigger>, sens: dev.litefiles.data.GestureSensitivity, onClose: () -> Unit): Modifier {
    val close by androidx.compose.runtime.rememberUpdatedState(onClose)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pull = remember(wanted, sens) {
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
    return Modifier.nestedScroll(pull)
}
