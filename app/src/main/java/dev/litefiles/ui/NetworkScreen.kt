package dev.litefiles.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import dev.litefiles.data.RowDetail
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.litefiles.MainActivity
import dev.litefiles.R
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileOps
import dev.litefiles.data.OpException
import dev.litefiles.data.Settings
import dev.litefiles.data.net.NetConn
import dev.litefiles.data.net.NetProto
import dev.litefiles.data.net.NetStore
import dev.litefiles.data.net.NetPath
import dev.litefiles.data.net.NetSpace
import dev.litefiles.data.net.Remote
import dev.litefiles.data.net.RemoteEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import java.io.File

/** Ways into network storage from anywhere in the app (Home, side menu, Settings). */
class NetActions(val open: (String) -> Unit, val add: () -> Unit, val edit: (String) -> Unit)

val LocalNetActions = staticCompositionLocalOf { NetActions({}, {}, {}) }

// ---------------------------------------------------------------------------------------------------------------
// Saved connections: rows for Home / side menu / Settings, and the editor.

/** Network locations listed under the phone's own storage on Home. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NetStorageRows(editing: Boolean, onEnterEdit: () -> Boolean) {
    val ctx = LocalContext.current
    val store = remember { NetStore.get(ctx) }
    val conns by store.conns.collectAsStateWithLifecycle()
    val actions = LocalNetActions.current
    val space by NetSpace.space.collectAsStateWithLifecycle()
    LaunchedEffect(conns) { NetSpace.refresh(ctx, conns) }
    if (conns.isNotEmpty()) {
        Hairline()
        // In Home's edit mode, hold and drag a volume to change the order (also used by the side menu and Settings).
        ReorderGrid(
            conns, key = { it.id }, editing = editing, onEnterEdit = onEnterEdit,
            onMove = { order -> store.move(order.map { it.id }) },
            onClick = { c -> if (!editing) actions.open(c.id) },
            columns = 1, rowHeight = if (space.isEmpty()) homeRowHeight() else homeRowHeight() + Space.l + Space.xs,
        ) { c ->
            val sp = space[c.id]
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Icons.Outlined.Dns, Icons.Filled.Dns, MaterialTheme.colorScheme.onBackground, homeIconSize())
                HSpace(Space.iconGap)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (sp != null) Caption(stringResource(R.string.storage_free, formatSize(sp.free)))
                    }
                    Caption(
                        c.proto.label + " · " + c.host + if (sp != null) " · " + stringResource(R.string.storage_used, formatSize(sp.total - sp.free), formatSize(sp.total)) else "",
                    )
                    if (sp != null) {
                        Gap(Space.s)
                        val used = (1f - sp.free.toFloat() / sp.total).coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
                            Box(Modifier.fillMaxWidth(used).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                        }
                    }
                }
                if (!editing && sp == null) Text("→", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
    Hairline()
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = { if (!editing) actions.add() }, onLongClick = { onEnterEdit() })
            .heightIn(min = 48.dp).padding(horizontal = Space.edge, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(homeIconSize()), contentAlignment = Alignment.Center) {
            Text("+", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
        HSpace(Space.iconGap)
        Caption(stringResource(R.string.net_add), color = MaterialTheme.colorScheme.primary)
    }
}

/** Add ([id] null) or edit a network location. */
@Composable
fun NetConnDialog(id: String?, onDismiss: () -> Unit, onSaved: (String) -> Unit, onDeleted: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { NetStore.get(ctx) }
    val old = remember(id) { id?.let { store.get(it) } }
    val start = old ?: NetConn()
    var proto by rememberSaveable { mutableStateOf(start.proto) }
    var name by rememberSaveable { mutableStateOf(start.name) }
    var host by rememberSaveable { mutableStateOf(start.host) }
    var port by rememberSaveable { mutableStateOf(if (start.port > 0) start.port.toString() else "") }
    var path by rememberSaveable { mutableStateOf(start.path) }
    var user by rememberSaveable { mutableStateOf(start.user) }
    var password by rememberSaveable { mutableStateOf("") }
    var domain by rememberSaveable { mutableStateOf(start.domain) }
    var secure by rememberSaveable { mutableStateOf(start.secure) }
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(confirmRemove) { if (confirmRemove) { delay(3000); confirmRemove = false } }

    // People paste whole addresses: \\nas\share, smb://nas/share, nas/share. Split off the host; the rest is the share/path.
    val hostClean = host.trim().replace('\\', '/').replace(Regex("^[a-zA-Z]+://"), "").trimStart('/')
    val hostOnly = hostClean.substringBefore('/').trimEnd(':')
    val pathFromHost = hostClean.substringAfter('/', "").trim('/')
    val hostOk = hostOnly.isNotBlank() && !hostOnly.contains(' ')
    val portOk = port.isEmpty() || port.toIntOrNull()?.let { it in 1..65535 } == true
    val pathOk = proto != NetProto.SMB || path.trim('/', ' ').isNotEmpty() || pathFromHost.isNotEmpty()
    val valid = hostOk && portOk && pathOk

    fun save() {
        if (!valid) return
        var c = start.copy(
            name = name.trim(), proto = proto, host = hostOnly, port = port.toIntOrNull() ?: 0,
            path = path.trim().ifEmpty { pathFromHost }, user = user.trim(), domain = domain.trim(), secure = secure,
        )
        // A different server must prove itself again.
        if (old != null && (old.host != c.host || old.portOrDefault != c.portOrDefault || old.proto != c.proto)) c = c.copy(hostKey = "")
        store.put(c, if (old != null && password.isEmpty()) null else password)
        Remote.disconnect(c.id)
        NetSpace.forget(ctx, c.id)
        onSaved(c.id)
    }

    SwissDialog(
        stringResource(if (old == null) R.string.net_new else R.string.net_edit), onDismiss,
        stringResource(R.string.net_save) to ::save, confirmEnabled = valid,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Caption(stringResource(R.string.net_protocol))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NetProto.entries.forEach { p -> TextAction(p.label, selected = proto == p) { proto = p } }
            }
            Gap(4.dp)
            NetField(name, { name = it }, stringResource(R.string.net_name), stringResource(R.string.net_name_hint))
            NetField(host, { host = it }, stringResource(R.string.net_host), stringResource(R.string.net_host_hint), KeyboardType.Uri, isError = host.isNotEmpty() && !hostOk)
            NetField(
                path, { path = it },
                stringResource(if (proto == NetProto.SMB) R.string.net_share else R.string.net_folder),
                stringResource(when (proto) { NetProto.SMB -> R.string.net_share_hint; NetProto.SFTP -> R.string.net_folder_hint; NetProto.WEBDAV -> R.string.net_dav_hint }),
                KeyboardType.Uri,
            )
            NetField(user, { user = it }, stringResource(R.string.net_user), stringResource(if (proto == NetProto.SFTP) R.string.net_user_needed else R.string.net_user_guest))
            NetField(
                password, { password = it }, stringResource(R.string.net_password),
                if (old != null && store.hasPassword(old.id)) stringResource(R.string.net_password_keep) else null,
                KeyboardType.Password, password = true,
            )
            if (proto == NetProto.SMB) NetField(domain, { domain = it }, stringResource(R.string.net_domain), null)
            if (proto == NetProto.WEBDAV) Row(
                Modifier.fillMaxWidth().clickable { secure = !secure }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.net_https), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                SquareCheck(secure)
            }
            val defPort = if (proto == NetProto.WEBDAV && !secure) 80 else proto.defaultPort
            NetField(port, { port = it.filter(Char::isDigit).take(5) }, stringResource(R.string.net_port, defPort), null, KeyboardType.Number, isError = !portOk)
            if (old != null) {
                Gap(12.dp)
                TextAction(
                    stringResource(if (confirmRemove) R.string.net_remove_confirm else R.string.net_remove),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    if (!confirmRemove) confirmRemove = true
                    else { Remote.disconnect(old.id); NetSpace.forget(ctx, old.id); store.remove(old.id); onDeleted() }
                }
            }
        }
    }
}

@Composable
private fun NetField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    hint: String?,
    keyboard: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    password: Boolean = false,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, shape = RectangleShape,
        label = { Text(label) },
        supportingText = if (hint != null) ({ Text(hint) }) else null,
        isError = isError,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}

/** The name shown for a favorite folder: a network location's top folder is called by its connection's name. */
@Composable
fun placeName(p: String): String {
    val f = java.io.File(p)
    if (NetPath.isNet(f) && NetPath.path(f) == "/") {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val conns by remember { NetStore.get(ctx) }.conns.collectAsStateWithLifecycle()
        return conns.firstOrNull { it.id == NetPath.connId(f) }?.title ?: f.name
    }
    return f.name.ifEmpty { "/" }
}
