package dev.litefiles.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import dev.litefiles.data.FileKind
import dev.litefiles.data.IconStyle
import dev.litefiles.data.Settings
import dev.litefiles.data.ThemeMode
import dev.litefiles.ui.theme.AccentChoices
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which pages [OnboardingScreen] shows: the first-run setup, or the tips (replayed from Settings or the guide). */
enum class TourMode { SETUP, TIPS }

/**
 * First-run setup and tips. Setup pages make real choices (language, access, look, layout, default app) and end
 * on a summary that offers the guided look around the real app (see Guide.kt). Tip pages explain one feature
 * each with a small animated "screenshot", drawn with the app's own colours, type and icons, so they follow the
 * theme, accent and icon style picked in setup.
 */
private enum class Page(val setup: Boolean) {
    WELCOME(true), ACCESS(true), LOOK(true), LAYOUT(true), DEFAULT(true), READY(true),
    HOME(false), GESTURES(false), BROWSE(false), SELECT(false), SWIPE(false), TRASH(false), ARCHIVES(false), NETWORK(false), DONE(false),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    settings: Settings,
    update: ((Settings) -> Settings) -> Unit,
    granted: Boolean,
    onLanguage: (String) -> Unit,
    onSetDefault: () -> Unit,
    onAllFilesAccess: () -> Unit,
    onPermissionResult: () -> Unit,
    mode: TourMode = TourMode.SETUP,
    onGuide: () -> Unit = {},
    startPage: Int = 0,
    onDone: () -> Unit,
) {
    val pages = remember(mode) { Page.entries.filter { it.setup == (mode == TourMode.SETUP) } }
    val pager = rememberPagerState(startPage) { pages.size }
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onPermissionResult() }
    fun go(i: Int) {
        scope.launch { if (motion) pager.animateScrollToPage(i) else pager.scrollToPage(i) }
    }
    fun finish() {
        update { it.copy(onboarded = true) }
        onDone()
    }
    fun showAround() {
        update { it.copy(onboarded = true) }
        onGuide()
    }
    fun requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) onAllFilesAccess()
        else legacyLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }
    BackHandler(pager.currentPage > 0) { go(pager.currentPage - 1) }

    val current = pages[pager.currentPage]
    // Access just granted in Android's screen: move on by itself, after a beat to show the tick.
    var wasGranted by remember { mutableStateOf(granted) }
    LaunchedEffect(granted) {
        if (granted && !wasGranted && pages[pager.currentPage] == Page.ACCESS) {
            delay(700)
            if (pages[pager.currentPage] == Page.ACCESS) go(pager.currentPage + 1)
        }
        wasGranted = granted
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Header: where you are, and a way out.
        Row(Modifier.fillMaxWidth().height(48.dp).padding(start = Space.edge, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
            val label = stringResource(if (mode == TourMode.SETUP) R.string.ob_setup else R.string.ob_tips)
            Caption(stringResource(R.string.ob_step, label, pager.currentPage + 1, pages.size), Modifier.weight(1f))
            if (current != Page.DONE && current != Page.READY) TextAction(stringResource(R.string.ob_skip)) { finish() }
        }
        // Progress: one rule that fills with the accent as you go (it follows the finger while swiping).
        Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
            val f = ((pager.currentPage + pager.currentPageOffsetFraction) / (pages.size - 1)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth(f.coerceAtLeast(0.02f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
            val active = pager.settledPage == i
            PageContent(pages[i], active, settings, update, granted, onLanguage, onSetDefault)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            // The last setup page: look around the app (the point of the page), or go straight in.
            if (current == Page.READY) LineButton(stringResource(R.string.ob_ready_skip), Modifier.weight(1f)) { finish() }
            else if (pager.currentPage > 0) LineButton(stringResource(R.string.back), Modifier.weight(1f)) { go(pager.currentPage - 1) }
            val (label, action) = when {
                current == Page.READY -> stringResource(R.string.ob_ready_go) to { showAround() }
                current == Page.WELCOME -> stringResource(R.string.ob_start) to { go(1) }
                current == Page.ACCESS && !granted -> stringResource(R.string.perm_grant) to { requestAccess() }
                current == Page.DONE -> stringResource(R.string.done) to { finish() }
                else -> stringResource(R.string.ob_next) to { go(pager.currentPage + 1) }
            }
            BlockButton(label, Modifier.weight(2f), accent = true, onClick = action)
        }
    }
}

@Composable
private fun PageContent(
    page: Page, active: Boolean, s: Settings, update: ((Settings) -> Settings) -> Unit, granted: Boolean,
    onLanguage: (String) -> Unit, onSetDefault: () -> Unit,
) {
    when (page) {
        Page.WELCOME -> PageBody(R.string.ob_welcome_title, R.string.ob_welcome_body, art = { Logo(active) }) {
            ObChoice(stringResource(R.string.sec_language), listOf("" to stringResource(R.string.lang_system), "en" to "English", "it" to "Italiano"), s.language) { tag ->
                update { it.copy(language = tag) }
                onLanguage(tag)
            }
        }
        Page.ACCESS -> PageBody(R.string.ob_access_title, R.string.ob_access_body, art = { PhoneMock { AccessDemo(active, granted) } }) {
            if (granted) Row(Modifier.padding(horizontal = Space.edge, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                SquareCheck(true)
                HSpace(Space.iconGap)
                Text(stringResource(R.string.ob_access_done), style = MaterialTheme.typography.titleMedium)
            }
        }
        Page.LOOK -> PageBody(R.string.ob_look_title, R.string.ob_look_body, art = { PhoneMock { HomeDemo(false) } }) {
            ObChoice(
                stringResource(R.string.theme),
                listOf(ThemeMode.SYSTEM to stringResource(R.string.theme_system), ThemeMode.LIGHT to stringResource(R.string.theme_light), ThemeMode.DARK to stringResource(R.string.theme_dark)),
                s.themeMode,
            ) { m -> update { it.copy(themeMode = m) } }
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                AccentChoices.forEach { c ->
                    val selected = s.accent == c && !s.dynamicColor
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground) else Modifier)
                            .padding(if (selected) 5.dp else 0.dp)
                            .background(Color(c).let { if (it == Color.Black) MaterialTheme.colorScheme.onBackground else it })
                            .clickable { update { it.copy(accent = c, dynamicColor = false) } },
                    )
                }
            }
        }
        Page.LAYOUT -> PageBody(R.string.ob_layout_title, R.string.ob_layout_body, art = { PhoneMock { LayoutDemo(s.gridView) } }) {
            ObChoice(stringResource(R.string.label_view), listOf(false to stringResource(R.string.view_list), true to stringResource(R.string.view_grid)), s.gridView) { g ->
                update { it.copy(gridView = g) }
            }
            ObChoice(stringResource(R.string.icons), IconStyle.entries.map { it to stringResource(it.label) }, s.iconStyle) { st ->
                update { it.copy(iconStyle = st) }
            }
        }
        Page.DEFAULT -> PageBody(R.string.ob_default_title, R.string.ob_default_body, art = { PhoneMock { DefaultDemo(active) } }) {
            LineButton(stringResource(R.string.make_default), Modifier.fillMaxWidth().padding(horizontal = Space.edge)) { onSetDefault() }
        }
        Page.READY -> PageBody(R.string.ob_ready_title, R.string.ob_ready_body, art = { SetupSummary(s, granted) }) {
            Row(
                Modifier.fillMaxWidth().clickable { update { it.copy(autoUpdateCheck = !it.autoUpdateCheck) } }
                    .padding(horizontal = Space.edge, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.upd_auto), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.upd_auto_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HSpace(Space.l)
                SquareCheck(s.autoUpdateCheck)
            }
        }
        Page.HOME -> PageBody(R.string.ob_home_title, R.string.ob_home_body, art = { PhoneMock { HomeDemo(active) } })
        Page.GESTURES -> PageBody(R.string.ob_gest_title, R.string.ob_gest_body, art = { PhoneMock { GesturesDemo(active) } })
        Page.BROWSE -> PageBody(R.string.ob_browse_title, R.string.ob_browse_body, art = { PhoneMock { BrowseDemo(active) } })
        Page.SELECT -> PageBody(R.string.ob_select_title, R.string.ob_select_body, art = { PhoneMock { SelectDemo(active) } })
        Page.SWIPE -> PageBody(R.string.ob_swipe_title, R.string.ob_swipe_body, art = { PhoneMock { SwipeDemo(active) } })
        Page.TRASH -> PageBody(R.string.ob_trash_title, R.string.ob_trash_body, art = { PhoneMock { TrashDemo(active) } })
        Page.ARCHIVES -> PageBody(R.string.ob_arc_title, R.string.ob_arc_body, art = { PhoneMock { ArchiveDemo(active) } })
        Page.NETWORK -> PageBody(R.string.ob_net_title, R.string.ob_net_body, art = { PhoneMock { NetworkDemo(active) } })
        Page.DONE -> PageBody(R.string.ob_done_title, R.string.ob_done_body, art = { Logo(active) })
    }
}

/** Title and text at the top, the picture in the middle (it takes whatever room is left), choices at the bottom. */
@Composable
private fun PageBody(title: Int, body: Int, art: @Composable () -> Unit, controls: @Composable ColumnScope.() -> Unit = {}) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = Space.edge, end = Space.edge, top = Space.xl)) {
            Text(stringResource(title), style = MaterialTheme.typography.headlineMedium)
            Gap(Space.m)
            Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.xl), contentAlignment = Alignment.Center) { art() }
        controls()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ObChoice(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.edge)) {
        Caption(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            options.forEach { (v, label) -> TextAction(label, selected = v == selected) { onPick(v) } }
        }
    }
}

// ---------------------------------------------------------------- animation helpers

/** A looping 0..1 clock for a demo; [still] when motion is off or the page isn't showing. */
@Composable
private fun demoClock(active: Boolean, ms: Int, still: Float): Float {
    if (!LocalMotion.current || !active) return still
    val t = rememberInfiniteTransition(label = "demo")
    return t.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "p").value
}

/** How far [p] is through [a]..[b], eased. */
private fun seg(p: Float, a: Float, b: Float): Float = FastOutSlowInEasing.transform(((p - a) / (b - a)).coerceIn(0f, 1f))

/** 1 between [a] and [b], fading in and out over [fade]. */
private fun window(p: Float, a: Float, b: Float, fade: Float = 0.04f): Float = seg(p, a, a + fade) - seg(p, b - fade, b)

private fun lerp(a: Dp, b: Dp, t: Float): Dp = a + (b - a) * t

// ---------------------------------------------------------------- the phone frame and its parts

private val MockW = 360.dp
private val MockH = 720.dp
/** Where the first list row starts under [MockTop]. */
private val ListTop = 114.dp
private val RowH = 68.dp

/**
 * A miniature screen: drawn at phone size (360 × 720 dp) and scaled down to fit, so it looks like a
 * screenshot. Decorative only: no touch, no accessibility nodes.
 */
@Composable
private fun PhoneMock(content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / MockW, maxHeight / MockH, 1f)
        Box(Modifier.size(MockW * scale, MockH * scale).clipToBounds().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            Box(
                Modifier.requiredSize(MockW, MockH).graphicsLayer { scaleX = scale; scaleY = scale }
                    .background(MaterialTheme.colorScheme.background),
                content = content,
            )
            Box(Modifier.matchParentSize().border(2.dp, MaterialTheme.colorScheme.onBackground))
        }
    }
}

/** Top bar and big title, like every PFM screen. Exactly [ListTop] tall. */
@Composable
private fun MockTop(title: String, titleShift: Dp = 0.dp, titleAlpha: Float = 1f) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Menu, null, Modifier.size(24.dp)) }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Settings, null, Modifier.size(24.dp)) }
        }
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.edge), contentAlignment = Alignment.BottomStart) {
            Text(
                title, Modifier.offset(x = titleShift).graphicsLayer { alpha = titleAlpha }.padding(bottom = Space.xs),
                style = MaterialTheme.typography.displaySmall, maxLines = 1,
            )
        }
        Rule()
    }
}

private data class MockFile(val name: String, val meta: String, val kind: FileKind, val color: Long? = null)

private val CameraFiles = listOf(
    MockFile("IMG_2041.jpg", "Today · 3.1 MB", FileKind.IMAGE),
    MockFile("IMG_2040.jpg", "Today · 2.8 MB", FileKind.IMAGE),
    MockFile("VID_2039.mp4", "Yesterday · 84 MB", FileKind.VIDEO),
    MockFile("IMG_2038.jpg", "Yesterday · 3.4 MB", FileKind.IMAGE),
    MockFile("IMG_2037.jpg", "Mon · 2.9 MB", FileKind.IMAGE),
    MockFile("IMG_2036.jpg", "Mon · 3.0 MB", FileKind.IMAGE),
    MockFile("IMG_2035.jpg", "Sun · 2.7 MB", FileKind.IMAGE),
)

private val DcimFolders = listOf(
    MockFile("Camera", "Today · 214 items", FileKind.FOLDER),
    MockFile("Screenshots", "Today · 58 items", FileKind.FOLDER, 0xFF1046D8),
    MockFile("Edited", "Last week · 12 items", FileKind.FOLDER),
    MockFile(".thumbnails", "Hidden · 640 items", FileKind.FOLDER, 0xFF8A8A8A),
)

private val DocFiles = listOf(
    MockFile("Invoices", "Today · 31 items", FileKind.FOLDER, 0xFFE6A100),
    MockFile("Report 2026.pdf", "Today · 1.2 MB", FileKind.PDF),
    MockFile("Holiday.jpg", "Yesterday · 2.4 MB", FileKind.IMAGE),
    MockFile("Notes.txt", "Mon · 4 KB", FileKind.TEXT),
    MockFile("Song.mp3", "Mon · 7.8 MB", FileKind.AUDIO),
    MockFile("Backup.zip", "Sun · 310 MB", FileKind.ARCHIVE),
    MockFile("Letter.docx", "Sat · 44 KB", FileKind.DOC),
    MockFile("PFM-0.17.apk", "Fri · 4.1 MB", FileKind.APK),
)

@Composable
private fun MockRow(f: MockFile, modifier: Modifier = Modifier, selected: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(RowH - 1.dp).background(if (selected) scheme.primary.copy(alpha = 0.14f) else scheme.background)
                .padding(horizontal = Space.edge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindIcon(f.kind, f.color?.let(::Color) ?: kindColor(f.kind), 40.dp)
            HSpace(Space.iconGap)
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(f.meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
            }
            if (selected) SquareCheck(true)
        }
        Hairline()
    }
}

@Composable
private fun MockList(files: List<MockFile>, modifier: Modifier = Modifier, selected: Set<Int> = emptySet()) {
    Column(modifier.fillMaxWidth()) { files.forEachIndexed { i, f -> MockRow(f, selected = i in selected) } }
}

/** The always-black bottom bar. */
@Composable
private fun BoxScope.MockBar(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).background(Color.Black), content = content)
}

@Composable
private fun RowScope.MockCell(icon: ImageVector, label: String, selected: Boolean = false, accent: Boolean = false) {
    val tint = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        accent -> MaterialTheme.colorScheme.primary
        else -> Color(0xFFBDBDBD)
    }
    Box(Modifier.weight(1f).fillMaxHeight().background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(20.dp), tint = tint)
            Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp))
        }
    }
}

@Composable
private fun BoxScope.NavBar(browse: String = stringResource(R.string.nav_browse), home: Boolean = false, browseShift: Dp = 0.dp, canUp: Boolean = false, canDown: Boolean = false) {
    MockBar {
        MockCell(Icons.Outlined.Home, stringResource(R.string.nav_home), selected = home)
        val sel = !home
        val tint = if (sel) MaterialTheme.colorScheme.onPrimary else Color(0xFFBDBDBD)
        Box(Modifier.weight(1f).fillMaxHeight().background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent), contentAlignment = Alignment.Center) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = tint.copy(alpha = if (canUp) 0.45f else 0f), style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f).offset(x = browseShift), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Folder, null, Modifier.size(20.dp), tint = tint)
                    Text(browse, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                }
                Text("›", color = tint.copy(alpha = if (canDown) 0.45f else 0f), style = MaterialTheme.typography.titleLarge)
            }
        }
        MockCell(Icons.Outlined.Search, stringResource(R.string.search))
    }
}

/** A touch point: a soft accent dot in a white ring that shrinks a little while pressed. */
@Composable
private fun Finger(x: Dp, y: Dp, alpha: Float, pressed: Float = 0f) {
    if (alpha <= 0.01f) return
    val c = MaterialTheme.colorScheme.primary
    Box(
        Modifier.offset(x - 28.dp, y - 28.dp).size(56.dp)
            .graphicsLayer { this.alpha = alpha; scaleX = 1f - 0.18f * pressed; scaleY = 1f - 0.18f * pressed }
            // White ring inside a thin black one: visible on light rows, dark rows and the accent bar alike.
            .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape).padding(1.dp)
            .border(3.dp, Color.White, CircleShape)
            .background(c.copy(alpha = 0.35f + 0.25f * pressed), CircleShape),
    )
}

private fun rowY(i: Int): Dp = ListTop + RowH * i + RowH / 2

// ---------------------------------------------------------------- welcome

/** PFM's icon (accent folder over a black rule on a white tile), drawn piece by piece. */
@Composable
private fun Logo(active: Boolean) {
    val motion = LocalMotion.current
    val a = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(active, motion) {
        if (!motion) { a.snapTo(1f); return@LaunchedEffect }
        if (active) { a.snapTo(0f); a.animateTo(1f, tween(1500, easing = LinearEasing)) }
    }
    val accent = MaterialTheme.colorScheme.primary
    val ink = Color.Black
    val p = a.value
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(148.dp).graphicsLayer { val s = 0.85f + 0.15f * seg(p, 0f, 0.3f); scaleX = s; scaleY = s; alpha = seg(p, 0f, 0.2f) }) {
            val u = size.width / 108f
            drawRect(Color.White)
            drawRect(ink, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            val tab = seg(p, 0.2f, 0.4f)
            drawRect(accent, Offset(30 * u, (33 + 8 * (1 - tab)) * u), Size(20 * u, 8 * tab * u))
            val body = seg(p, 0.3f, 0.6f)
            drawRect(accent, Offset(30 * u, (43 + 28 * (1 - body)) * u), Size(48 * u, 28 * body * u))
            val rule = seg(p, 0.55f, 0.85f)
            drawRect(ink, Offset(30 * u, 75 * u), Size(48 * u * rule, 5 * u))
        }
        Gap(Space.l)
        Text("PFM", style = MaterialTheme.typography.displaySmall, modifier = Modifier.graphicsLayer { alpha = seg(p, 0.6f, 0.9f) })
        Caption("Plain Files Manager", Modifier.graphicsLayer { alpha = seg(p, 0.7f, 1f) })
    }
}

// ---------------------------------------------------------------- setup screenshots

/** Android's "All files access" page, with PFM's switch being turned on. */
@Composable
private fun BoxScope.AccessDemo(active: Boolean, granted: Boolean) {
    val p = demoClock(active && !granted, 4200, 0.6f)
    val on = if (granted) 1f else seg(p, 0.38f, 0.46f) - seg(p, 0.9f, 0.97f)
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(24.dp)) }
        }
        Text(stringResource(R.string.ob_mock_allfiles), Modifier.padding(horizontal = Space.edge), style = MaterialTheme.typography.headlineSmall)
        Gap(Space.xl)
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge), verticalAlignment = Alignment.CenterVertically) {
            MiniLogo(40.dp)
            HSpace(Space.iconGap)
            Text("PFM", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        Gap(Space.xl)
        Hairline()
        Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = Space.edge), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ob_mock_allow), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            HSpace(Space.l)
            // The system's own switch (rounded: it is Android's screen, not PFM's).
            Box(
                Modifier.size(52.dp, 32.dp)
                    .background(androidx.compose.ui.graphics.lerp(scheme.outlineVariant, scheme.primary, on), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(Modifier.offset(x = lerp(4.dp, 24.dp, on)).size(24.dp).background(Color.White, CircleShape))
            }
        }
        Hairline()
    }
    if (!granted) Finger(MockW - Space.edge - 26.dp, 56.dp + 40.dp + 24.dp + 40.dp + 24.dp + 1.dp + 36.dp, window(p, 0.18f, 0.6f, 0.06f), seg(p, 0.3f, 0.38f) - seg(p, 0.46f, 0.52f))
}

@Composable
private fun MiniLogo(box: Dp) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(box)) {
        val u = size.width / 108f
        drawRect(Color.White)
        drawRect(Color.Black, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        drawRect(accent, Offset(30 * u, 33 * u), Size(20 * u, 8 * u))
        drawRect(accent, Offset(30 * u, 43 * u), Size(48 * u, 28 * u))
        drawRect(Color.Black, Offset(30 * u, 75 * u), Size(48 * u, 5 * u))
    }
}

/** A folder as a list or a grid, in the icon style just picked. */
@Composable
private fun BoxScope.LayoutDemo(grid: Boolean) {
    Column(Modifier.fillMaxSize()) {
        MockTop("Documents")
        if (!grid) MockList(DocFiles)
        else Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            DocFiles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    row.forEach { f ->
                        Column(Modifier.weight(1f)) {
                            val color = f.color?.let(::Color) ?: kindColor(f.kind)
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(color.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                                if (LocalIconStyle.current == IconStyle.MINIMAL) Text(
                                    if (f.kind == FileKind.FOLDER) "DIR" else f.name.substringAfterLast('.').uppercase(),
                                    color = color, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                                ) else Icon(kindIcon(f.kind, f.kind == FileKind.FOLDER || LocalIconStyle.current == IconStyle.SOLID), null, Modifier.size(44.dp), tint = color)
                            }
                            Text(f.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.xs))
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    NavBar("Documents", canUp = true)
}

/** The "Open with" sheet: PFM is picked, then "Always". */
@Composable
private fun BoxScope.DefaultDemo(active: Boolean) {
    val p = demoClock(active, 5200, 0.7f)
    val scheme = MaterialTheme.colorScheme
    val pick = seg(p, 0.24f, 0.3f) - seg(p, 0.92f, 0.98f)
    val always = window(p, 0.62f, 0.8f, 0.03f)
    Column(Modifier.fillMaxSize()) {
        MockTop(stringResource(R.string.home_title))
        MockList(DcimFolders)
    }
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.45f)))
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(scheme.surface).padding(vertical = Space.l)) {
        Caption(stringResource(R.string.ob_mock_openwith), Modifier.padding(horizontal = Space.edge))
        Gap(Space.m)
        @Composable
        fun Option(name: String, on: Float, icon: @Composable () -> Unit) {
            Row(
                Modifier.fillMaxWidth().height(64.dp).background(scheme.primary.copy(alpha = 0.14f * on)).padding(horizontal = Space.edge),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon()
                HSpace(Space.iconGap)
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (on > 0.5f) Icon(Icons.Filled.Check, null, tint = scheme.primary)
            }
        }
        Option("PFM", pick) { MiniLogo(40.dp) }
        Option(stringResource(R.string.ob_mock_other), 1f - pick) { KindIcon(FileKind.FOLDER, Color(0xFF8A8A8A), 40.dp) }
        Gap(Space.l)
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Box(Modifier.weight(1f).height(48.dp).border(2.dp, scheme.onBackground), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.ob_mock_once), style = MaterialTheme.typography.labelLarge)
            }
            Box(
                Modifier.weight(1f).height(48.dp).background(androidx.compose.ui.graphics.lerp(scheme.onBackground, scheme.primary, always)),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.ob_mock_always), style = MaterialTheme.typography.labelLarge, color = scheme.background) }
        }
    }
    // Sheet: 16 + caption 14 + 12 + 2×64 + 16 + 48 + 16 = ~250 tall; PFM row centre ≈ 720 - 250 + 16 + 14 + 12 + 32.
    val pfmY = MockH - 250.dp + 74.dp
    val btnY = MockH - 16.dp - 24.dp
    val toAlways = seg(p, 0.4f, 0.56f)
    Finger(
        lerp(MockW / 2, MockW * 0.75f, toAlways), lerp(pfmY, btnY, toAlways),
        window(p, 0.1f, 0.86f, 0.06f), (seg(p, 0.18f, 0.24f) - seg(p, 0.3f, 0.36f)) + (seg(p, 0.58f, 0.63f) - seg(p, 0.72f, 0.78f)),
    )
}

// ---------------------------------------------------------------- tour screenshots

/** Home in edit mode: the first favorite is held, carried two places to the right, and back again. */
@Composable
private fun BoxScope.HomeDemo(active: Boolean) {
    val p = demoClock(active, 7000, 0f)
    val scheme = MaterialTheme.colorScheme
    // Forward in the first half, back in the second, so the loop never jumps.
    val half = if (p < 0.5f) p * 2 else (p - 0.5f) * 2
    val d = if (p < 0.5f) seg(half, 0.36f, 0.76f) else 1f - seg(half, 0.36f, 0.76f)
    val lift = seg(half, 0.2f, 0.34f) - seg(half, 0.78f, 0.9f)
    val slot = { i: Float -> Space.edge + 84.dp * i }
    val favs = listOf(
        "Download" to scheme.primary, "Camera" to Color(0xFF3C8A3C), "Documents" to Color(0xFF1046D8), "Music" to Color(0xFF7A3DD8),
    )
    val x = listOf(
        slot(2f * d),
        slot(1f - seg(d, 0.15f, 0.55f)),
        slot(2f - seg(d, 0.5f, 0.9f)),
        slot(3f),
    )
    val tileTop = ListTop + 40.dp
    Column(Modifier.fillMaxSize()) {
        MockTop(stringResource(R.string.home_title))
        Caption(stringResource(R.string.section_bookmarks), Modifier.padding(start = Space.edge, top = Space.section))
    }
    // Tiles, the held one drawn last so it sits on top.
    listOf(1, 2, 3, 0).forEach { i ->
        val l = if (i == 0) lift else 0f
        Column(
            Modifier.offset(x[i], tileTop).width(64.dp).graphicsLayer {
                scaleX = 1f + 0.12f * l; scaleY = 1f + 0.12f * l; translationY = -10f * l * density
                shadowElevation = 12f * l * density
            }.background(scheme.background),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(56.dp).then(if (l > 0.05f) Modifier.border(2.dp, scheme.primary) else Modifier)) { KindIcon(FileKind.FOLDER, favs[i].second, 56.dp) }
            Text(favs[i].first, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.xs))
        }
    }
    Column(Modifier.fillMaxWidth().offset(y = tileTop + 96.dp)) {
        Hairline()
        Caption(stringResource(R.string.section_storage), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Icons.Outlined.PhoneAndroid, Icons.Filled.PhoneAndroid, scheme.onBackground, 40.dp)
            HSpace(Space.iconGap)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.storage_internal), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Gap(Space.xs)
                Box(Modifier.fillMaxWidth().height(4.dp).background(scheme.outlineVariant)) { Box(Modifier.fillMaxWidth(0.62f).fillMaxHeight().background(scheme.primary)) }
                Gap(Space.xs)
                Caption(stringResource(R.string.storage_free, "97 GB"))
            }
        }
        Hairline(Modifier.padding(top = Space.s))
        Caption(stringResource(R.string.section_recent), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
        Row(Modifier.padding(horizontal = Space.edge), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            listOf(Color(0xFF3C8A3C), Color(0xFFE6A100), Color(0xFF0E8C8C)).forEachIndexed { i, c ->
                Box(Modifier.size(96.dp).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c, c.copy(alpha = 0.35f)))), contentAlignment = Alignment.BottomStart) {
                    Text("IMG_204$i", Modifier.padding(Space.xs), color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    NavBar(home = true)
    val fy = tileTop + 28.dp - 10.dp * lift
    Finger(x[0] + 32.dp, fy, window(half, 0.08f, 0.94f, 0.06f), lift)
}

/** Pull down on a list: the search field drops in and a name is typed. */
@Composable
private fun BoxScope.GesturesDemo(active: Boolean) {
    val p = demoClock(active, 6000, 0.66f)
    val pull = seg(p, 0.1f, 0.36f) - seg(p, 0.38f, 0.48f)
    val field = seg(p, 0.38f, 0.48f) - seg(p, 0.88f, 0.96f)
    val typed = "IMG_204".take(((p - 0.5f) / 0.25f * 7).toInt().coerceIn(0, 7))
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        MockTop("Camera", titleAlpha = 1f - field)
        MockList(CameraFiles, Modifier.offset(y = 72.dp * pull))
    }
    // Pull indicator: a rule that grows from the top of the list.
    Box(Modifier.offset(y = ListTop).fillMaxWidth(pull).height(3.dp).background(scheme.primary))
    if (field > 0.01f) Row(
        Modifier.offset(y = 56.dp + (-12).dp * (1 - field)).graphicsLayer { alpha = field }.fillMaxWidth().height(56.dp)
            .background(scheme.background).padding(horizontal = Space.edge).border(2.dp, scheme.onBackground).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, Modifier.size(22.dp))
        HSpace(Space.m)
        Text(typed.ifEmpty { stringResource(R.string.search) }, style = MaterialTheme.typography.bodyLarge, color = if (typed.isEmpty()) scheme.onSurfaceVariant else scheme.onBackground)
        Box(Modifier.padding(start = 1.dp).width(2.dp).height(22.dp).background(scheme.primary))
    }
    NavBar("Camera", canUp = true)
    Finger(MockW / 2, ListTop + 70.dp + 140.dp * seg(p, 0.1f, 0.36f), window(p, 0.04f, 0.4f, 0.05f), seg(p, 0.08f, 0.12f))
}

/** Swipe the Browse tab right: up to DCIM; swipe it left: back down into Camera. */
@Composable
private fun BoxScope.BrowseDemo(active: Boolean) {
    val p = demoClock(active, 6400, 0.45f)
    val s = seg(p, 0.3f, 0.42f) - seg(p, 0.8f, 0.92f)
    val swipeR = seg(p, 0.12f, 0.32f)
    val swipeL = seg(p, 0.62f, 0.82f)
    val fingerX = 140.dp + 90.dp * swipeR - 90.dp * swipeL
    Column(Modifier.fillMaxSize()) {
        Box {
            MockTop("Camera", titleShift = 60.dp * s, titleAlpha = 1f - s)
            Box(Modifier.matchParentSize()) { MockTopTitleOnly("DCIM", titleShift = (-60).dp * (1 - s), titleAlpha = s) }
        }
        Box {
            MockList(CameraFiles, Modifier.offset(x = 60.dp * s).graphicsLayer { alpha = 1f - s })
            MockList(DcimFolders, Modifier.offset(x = (-60).dp * (1 - s)).graphicsLayer { alpha = s })
        }
    }
    val dragging = window(p, 0.12f, 0.34f, 0.02f) + window(p, 0.62f, 0.84f, 0.02f)
    NavBar(if (s < 0.5f) "Camera" else "DCIM", browseShift = (fingerX - 180.dp) * 0.3f * dragging, canUp = true, canDown = s > 0.5f)
    Finger(fingerX, MockH - 32.dp, window(p, 0.08f, 0.38f, 0.04f) + window(p, 0.58f, 0.88f, 0.04f), dragging)
}

/** Only the title part of [MockTop], for cross-fading two titles. */
@Composable
private fun MockTopTitleOnly(title: String, titleShift: Dp, titleAlpha: Float) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(56.dp))
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.edge), contentAlignment = Alignment.BottomStart) {
            Text(
                title, Modifier.offset(x = titleShift).graphicsLayer { alpha = titleAlpha }.padding(bottom = Space.xs),
                style = MaterialTheme.typography.displaySmall, maxLines = 1,
            )
        }
    }
}

/** Long-press a file, sweep down over two more: three selected, actions in the bar. */
@Composable
private fun BoxScope.SelectDemo(active: Boolean) {
    val p = demoClock(active, 6500, 0.62f)
    val held = p in 0.18f..0.86f
    val drag = seg(p, 0.26f, 0.5f)
    val count = if (!held) 0 else 1 + (drag * 2.2f).toInt().coerceAtMost(2)
    val selected = (1 until 1 + count).toSet()
    Column(Modifier.fillMaxSize()) {
        MockTop(if (count > 0) stringResource(R.string.selected_count, count) else "Camera")
        MockList(CameraFiles, selected = selected)
    }
    if (count > 0) MockBar {
        MockCell(Icons.Outlined.ContentCopy, stringResource(R.string.act_copy_to))
        MockCell(Icons.Outlined.DriveFileMove, stringResource(R.string.act_move_to))
        MockCell(Icons.Outlined.StarOutline, stringResource(R.string.act_favorite))
        MockCell(Icons.Outlined.Share, stringResource(R.string.act_share))
        MockCell(Icons.Outlined.Delete, stringResource(R.string.delete), accent = true)
    } else NavBar("Camera", canUp = true)
    Finger(MockW * 0.6f, rowY(1) + RowH * 2 * drag, window(p, 0.06f, 0.58f, 0.05f), seg(p, 0.1f, 0.18f))
}

/** Swipe a file left: the Share block opens behind it. */
@Composable
private fun BoxScope.SwipeDemo(active: Boolean) {
    val p = demoClock(active, 5000, 0.42f)
    val out = seg(p, 0.15f, 0.42f) - seg(p, 0.5f, 0.64f)
    val reveal = 140.dp * out
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        MockTop("Camera")
        CameraFiles.forEachIndexed { i, f ->
            if (i == 2) Box(Modifier.fillMaxWidth().height(RowH)) {
                Row(
                    Modifier.align(Alignment.CenterEnd).width(reveal).height(RowH - 1.dp).background(scheme.primary),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (out > 0.3f) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(22.dp), tint = scheme.onPrimary)
                        HSpace(Space.s)
                        Text(stringResource(R.string.act_share), color = scheme.onPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
                MockRow(f, Modifier.offset(x = -reveal))
            } else MockRow(f)
        }
    }
    NavBar("Camera", canUp = true)
    Finger(MockW * 0.7f - reveal, rowY(2), window(p, 0.08f, 0.48f, 0.05f), seg(p, 0.1f, 0.15f))
}

/** Delete a file: it folds away, the note says it went to Trash, then the Trash tile counts it. */
@Composable
private fun BoxScope.TrashDemo(active: Boolean) {
    val p = demoClock(active, 6500, 0.6f)
    val scheme = MaterialTheme.colorScheme
    val held = p in 0.14f..0.42f
    val gone = seg(p, 0.42f, 0.54f) - seg(p, 0.9f, 0.98f)
    val note = window(p, 0.5f, 0.86f, 0.05f)
    Column(Modifier.fillMaxSize()) {
        MockTop("Camera")
        CameraFiles.forEachIndexed { i, f ->
            if (i == 1) MockRow(f, Modifier.height(RowH * (1 - gone)).graphicsLayer { alpha = 1f - gone }.clipToBounds(), selected = held)
            else MockRow(f)
        }
    }
    if (held) MockBar {
        MockCell(Icons.Outlined.ContentCopy, stringResource(R.string.act_copy_to))
        MockCell(Icons.Outlined.DriveFileMove, stringResource(R.string.act_move_to))
        MockCell(Icons.Outlined.Share, stringResource(R.string.act_share))
        MockCell(Icons.Outlined.Delete, stringResource(R.string.delete), accent = true, selected = p > 0.34f)
    } else NavBar("Camera", canUp = true)
    if (note > 0.01f) Row(
        Modifier.align(Alignment.BottomCenter).offset(y = (-80).dp + 16.dp * (1 - note)).graphicsLayer { alpha = note }
            .padding(horizontal = Space.l).fillMaxWidth().background(scheme.onBackground).padding(Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Delete, null, Modifier.size(20.dp), tint = scheme.background)
        HSpace(Space.m)
        Text(stringResource(R.string.msg_trashed, "IMG_2040.jpg"), color = scheme.background, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val toDelete = seg(p, 0.22f, 0.32f)
    Finger(
        lerp(MockW * 0.6f, MockW * 7 / 8, toDelete), lerp(rowY(1), MockH - 32.dp, toDelete),
        window(p, 0.04f, 0.42f, 0.04f), (seg(p, 0.06f, 0.12f) - seg(p, 0.18f, 0.22f)) + (seg(p, 0.32f, 0.36f) - seg(p, 0.38f, 0.42f)),
    )
}

/** Tap the NAS on Home and its share opens like any folder. */
@Composable
private fun BoxScope.NetworkDemo(active: Boolean) {
    val p = demoClock(active, 6500, 0.6f)
    val scheme = MaterialTheme.colorScheme
    val open = seg(p, 0.3f, 0.42f) - seg(p, 0.86f, 0.96f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - open }) {
        Column(Modifier.fillMaxSize()) {
            MockTop(stringResource(R.string.home_title))
            Caption(stringResource(R.string.section_storage), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
            @Composable
            fun Volume(icon: ImageVector, filled: ImageVector, name: String, used: Float, free: String, hit: Float) {
                Row(
                    Modifier.fillMaxWidth().height(76.dp).background(scheme.primary.copy(alpha = 0.14f * hit)).padding(horizontal = Space.edge),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphIcon(icon, filled, scheme.onBackground, 40.dp)
                    HSpace(Space.iconGap)
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Gap(Space.xs)
                        Box(Modifier.fillMaxWidth().height(4.dp).background(scheme.outlineVariant)) { Box(Modifier.fillMaxWidth(used).fillMaxHeight().background(scheme.primary)) }
                        Gap(Space.xs)
                        Caption(stringResource(R.string.storage_free, free))
                    }
                }
                Hairline()
            }
            Volume(Icons.Outlined.PhoneAndroid, Icons.Filled.PhoneAndroid, stringResource(R.string.storage_internal), 0.62f, "97 GB", 0f)
            Volume(Icons.Outlined.Dns, Icons.Filled.Dns, stringResource(R.string.ob_mock_nas), 0.41f, "3.2 TB", window(p, 0.16f, 0.3f, 0.03f))
        }
        NavBar(home = true)
    }
    if (open > 0.01f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = open; translationY = (1 - open) * 40f * density }.background(scheme.background)) {
        Column(Modifier.fillMaxSize()) {
            MockTop("Volume_1")
            MockList(
                listOf(
                    MockFile("Photos", "Today · 12 408 items", FileKind.FOLDER, 0xFF3C8A3C),
                    MockFile("Backups", "Yesterday · 96 items", FileKind.FOLDER),
                    MockFile("Movies", "Last week · 211 items", FileKind.FOLDER, 0xFFD7191C),
                    MockFile("Music", "Last month · 3 870 items", FileKind.FOLDER, 0xFF7A3DD8),
                    MockFile("Scan 0412.pdf", "Mar 4 · 880 KB", FileKind.PDF),
                    MockFile("Notes.txt", "Feb 2 · 3 KB", FileKind.TEXT),
                ),
            )
        }
        NavBar("Volume_1", canUp = true)
    }
    // The NAS row sits under the storage caption: 114 + 16 + 14 + 8 + 76 + 1 + 38.
    Finger(MockW * 0.55f, ListTop + 38.dp + 77.dp + 38.dp, window(p, 0.08f, 0.34f, 0.05f), seg(p, 0.16f, 0.22f) - seg(p, 0.26f, 0.3f))
}

// ---------------------------------------------------------------- the last setup page

/** What setup chose, one line each, so the user sees it took. */
@Composable
private fun SetupSummary(s: Settings, granted: Boolean) {
    val scheme = MaterialTheme.colorScheme
    @Composable
    fun Line(label: String, value: String, ok: Boolean, extra: @Composable () -> Unit = {}) {
        Row(Modifier.fillMaxWidth().padding(vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
            if (ok) SquareCheck(true) else Box(Modifier.size(22.dp).border(2.dp, scheme.primary), contentAlignment = Alignment.Center) {
                Text("!", color = scheme.primary, style = MaterialTheme.typography.labelLarge)
            }
            HSpace(Space.iconGap)
            Column(Modifier.weight(1f)) {
                Caption(label)
                Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            extra()
        }
        Hairline()
    }
    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Line(stringResource(R.string.ob_sum_access), stringResource(if (granted) R.string.ob_access_done else R.string.ob_sum_access_no), granted)
        val theme = stringResource(when (s.themeMode) { ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark; else -> R.string.theme_system })
        Line(stringResource(R.string.ob_sum_look), theme, true) {
            Box(Modifier.size(28.dp).background(scheme.primary))
        }
        Line(
            stringResource(R.string.ob_sum_layout),
            stringResource(if (s.gridView) R.string.view_grid else R.string.view_list) + " · " + stringResource(s.iconStyle.label),
            true,
        )
    }
}

// ---------------------------------------------------------------- archives

/** Tap a zip: it opens like a folder, with Extract in the bar. */
@Composable
private fun BoxScope.ArchiveDemo(active: Boolean) {
    val p = demoClock(active, 6500, 0.6f)
    val scheme = MaterialTheme.colorScheme
    val zipRow = 5
    val hit = window(p, 0.16f, 0.3f, 0.03f)
    val open = seg(p, 0.3f, 0.42f) - seg(p, 0.86f, 0.96f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - open }) {
        Column(Modifier.fillMaxSize()) {
            MockTop("Documents")
            DocFiles.forEachIndexed { i, f ->
                if (i == zipRow) Box(Modifier.background(scheme.primary.copy(alpha = 0.14f * hit))) { MockRow(f) } else MockRow(f)
            }
        }
        NavBar("Documents", canUp = true)
    }
    if (open > 0.01f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = open; translationY = (1 - open) * 40f * density }.background(scheme.background)) {
        Column(Modifier.fillMaxSize()) {
            MockTop("Backup.zip")
            MockList(
                listOf(
                    MockFile("Photos 2025", "48 items", FileKind.FOLDER, 0xFF3C8A3C),
                    MockFile("Contacts.vcf", "212 KB", FileKind.TEXT),
                    MockFile("Passport.pdf", "1.9 MB", FileKind.PDF),
                    MockFile("Old phone.7z", "140 MB", FileKind.ARCHIVE),
                    MockFile("Ringtone.mp3", "2.2 MB", FileKind.AUDIO),
                ),
            )
        }
        MockBar {
            MockCell(Icons.Outlined.Unarchive, stringResource(R.string.extract_here), accent = true)
            MockCell(Icons.Outlined.FolderZip, stringResource(R.string.extract))
        }
    }
    Finger(MockW * 0.55f, rowY(zipRow), window(p, 0.08f, 0.34f, 0.05f), seg(p, 0.16f, 0.22f) - seg(p, 0.26f, 0.3f))
}
