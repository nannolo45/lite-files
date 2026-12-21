package dev.litefiles.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Folder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import dev.litefiles.data.FileOps
import dev.litefiles.data.OnClash
import dev.litefiles.data.SortBy
import dev.litefiles.data.SortRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Square, flat dialog shell shared by every dialog. */
@Composable
fun SwissDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: Pair<String, () -> Unit>?,
    dismissLabel: String? = stringResource(R.string.cancel),
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = content,
        confirmButton = {
            if (confirm != null) BlockButton(confirm.first, accent = destructive, enabled = confirmEnabled, onClick = confirm.second)
        },
        dismissButton = { if (dismissLabel != null) TextAction(dismissLabel, color = MaterialTheme.colorScheme.onBackground, onClick = onDismiss) },
    )
}

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirm: String,
    onDismiss: () -> Unit,
    allowUnchanged: Boolean = false,
    onConfirm: (String) -> Unit,
) {
    val dot = initial.lastIndexOf('.')
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, if (dot > 0) dot else initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val valid = value.text.isNotBlank() && !value.text.contains('/') && (allowUnchanged || value.text != initial)
    SwissDialog(title, onDismiss, confirm to { if (valid) onConfirm(value.text) }, confirmEnabled = valid) {
        OutlinedTextField(
            value = value, onValueChange = { value = it }, singleLine = true, shape = RectangleShape,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            isError = value.text.contains('/'),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(value.text) }),
        )
    }
}

/** Password for an encrypted archive; [wrong] when the last try didn't open it. */
@Composable
fun PasswordDialog(name: String, wrong: Boolean, onDismiss: () -> Unit, confirm: String = stringResource(R.string.extract), onConfirm: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    SwissDialog(stringResource(R.string.dlg_password), onDismiss, confirm to { if (value.isNotEmpty()) onConfirm(value) }, confirmEnabled = value.isNotEmpty()) {
        // In here, so the field exists by the time it's focused.
        LaunchedEffect(Unit) { focus.requestFocus() }
        Column {
            Text(stringResource(if (wrong) R.string.password_wrong else R.string.password_body, name),
                color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            Gap(8.dp)
            OutlinedTextField(
                value = value, onValueChange = { value = it }, singleLine = true, shape = RectangleShape,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (value.isNotEmpty()) onConfirm(value) }),
            )
        }
    }
}

@Composable
fun DeleteDialog(files: List<File>, toTrash: Boolean, onDismiss: () -> Unit, title: String? = null, onConfirm: () -> Unit) {
    val what = if (files.size == 1) "“${files[0].name}”" else itemsText(files.size)
    SwissDialog(
        title = title ?: stringResource(if (toTrash) R.string.del_trash_title else R.string.del_forever_title, what),
        onDismiss = onDismiss,
        confirm = stringResource(if (toTrash) R.string.move_to_trash else R.string.delete) to onConfirm,
        destructive = true,
    ) { Text(stringResource(if (toTrash) R.string.del_trash_body else R.string.del_forever_body)) }
}

@Composable
fun PropertiesDialog(files: List<File>, onDismiss: () -> Unit) {
    val summary by produceState<Pair<Long, Int>?>(null, files) {
        value = withContext(Dispatchers.IO) {
            var size = 0L
            var count = 0
            files.forEach { f ->
                if (f.isDirectory) FileOps.folderSize(f).let { size += it.first; count += it.second }
                else { size += f.length(); count++ }
            }
            size to count
        }
    }
    val single = files.singleOrNull()
    val calc = stringResource(R.string.calculating)
    SwissDialog(single?.name ?: itemsText(files.size), onDismiss, null, dismissLabel = stringResource(R.string.close)) {
        Column {
            if (single != null) {
                Prop(stringResource(R.string.prop_location), single.parent ?: "/")
                Prop(stringResource(R.string.prop_type), if (single.isDirectory) stringResource(R.string.folder_label) else FileOps.mimeOf(single))
                Prop(stringResource(R.string.prop_modified), formatDate(single.lastModified(), withTime = true))
            }
            Prop(
                stringResource(R.string.prop_size),
                summary?.let { stringResource(R.string.bytes, formatSize(it.first), "%,d".format(it.first)) } ?: calc,
            )
            if (single == null || single.isDirectory) Prop(stringResource(R.string.prop_contains), summary?.let { filesText(it.second) } ?: calc)
            if (single != null) Prop(stringResource(R.string.prop_permissions), buildString {
                append(if (single.canRead()) "r" else "-")
                append(if (single.canWrite()) "w" else "-")
                append(if (single.canExecute()) "x" else "-")
            })
        }
    }
}

@Composable
private fun Prop(label: String, value: String) {
    Column(Modifier.padding(vertical = Space.xs)) {
        Caption(label)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SortSheet(
    folderName: String,
    initialChain: List<SortRule>,
    initiallyFolderOnly: Boolean,
    foldersFirst: Boolean,
    onFoldersFirst: (Boolean) -> Unit,
    onApply: (List<SortRule>, Boolean) -> Unit,
    onDismiss: () -> Unit,
    /** false hides "Folders first" and "Remember for" (lists that are not folders, like Clean up). */
    scope: Boolean = true,
) {
    var chain by remember { mutableStateOf(initialChain) }
    var folderOnly by remember { mutableStateOf(initiallyFolderOnly) }
    // Every change is saved immediately, so closing the sheet any way keeps it.
    fun commit(c: List<SortRule> = chain, f: Boolean = folderOnly) {
        chain = c; folderOnly = f
        onApply(c, f)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = Space.edge, end = 8.dp, top = Space.xl), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.label_sort), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextAction(stringResource(R.string.reset), color = MaterialTheme.colorScheme.onBackground) {
                    commit(listOf(SortRule(SortBy.NAME, true)))
                }
            }
            Text(
                stringResource(R.string.sort_help), Modifier.padding(horizontal = Space.edge, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Rule()
            chain.forEachIndexed { i, rule ->
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = Space.edge, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(32.dp))
                    var pick by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        Column(Modifier.fillMaxWidth().clickable { pick = true }.padding(vertical = 8.dp)) {
                            Text(stringResource(rule.by.label) + "  ▾", style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(if (rule.asc) rule.by.ascLabel else rule.by.descLabel),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = pick, onDismissRequest = { pick = false }, shape = RectangleShape) {
                            SortBy.entries.filter { it != rule.by }.forEach { b ->
                                DropdownMenuItem(text = { Text(stringResource(b.label)) }, onClick = {
                                    pick = false
                                    val c = chain.toMutableList()
                                    val other = c.indexOfFirst { it.by == b }
                                    if (other >= 0) c[other] = c[other].copy(by = rule.by)
                                    c[i] = SortRule(b, b != SortBy.DATE && b != SortBy.SIZE)
                                    commit(c)
                                })
                            }
                        }
                    }
                    TextAction(if (rule.asc) "↑" else "↓", color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = Space.s)) {
                        commit(chain.toMutableList().also { it[i] = rule.copy(asc = !rule.asc) })
                    }
                    if (i > 0) SquareIcon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.move_up)) {
                        commit(chain.toMutableList().also { val r = it.removeAt(i); it.add(i - 1, r) })
                    } else Box(Modifier.size(48.dp))
                    if (chain.size > 1) SquareIcon(Icons.Filled.Close, stringResource(R.string.remove_rule)) { commit(chain - rule) }
                    else Box(Modifier.size(48.dp))
                }
                Hairline()
            }
            val unused = SortBy.entries.filter { b -> chain.none { it.by == b } }
            if (unused.isNotEmpty()) {
                Caption(stringResource(R.string.sort_then_by), Modifier.padding(start = Space.edge, top = 16.dp))
                FlowRow(Modifier.padding(horizontal = Space.edge), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    unused.forEach { b ->
                        TextAction("+ " + stringResource(b.label), color = MaterialTheme.colorScheme.onBackground) {
                            commit(chain + SortRule(b, b != SortBy.DATE && b != SortBy.SIZE))
                        }
                    }
                }
            }
            Gap(8.dp)
            Rule()
            if (scope) {
                ListRow(stringResource(R.string.folders_first), onClick = { onFoldersFirst(!foldersFirst) }) { SquareCheck(foldersFirst) }
                Hairline()
                Caption(stringResource(R.string.remember_for), Modifier.padding(start = Space.edge, top = 16.dp))
                Row(Modifier.padding(horizontal = Space.edge), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    TextAction(stringResource(R.string.all_folders), selected = !folderOnly) { commit(f = false) }
                    TextAction(stringResource(R.string.only_folder, folderName), selected = folderOnly) { commit(f = true) }
                }
            }
            BlockButton(stringResource(R.string.done), Modifier.fillMaxWidth().padding(Space.edge), onClick = onDismiss)
        }
    }
}

/** Pick a destination folder for Move/Copy. */
@Composable
fun FolderPickerDialog(
    title: String,
    start: File,
    roots: List<File>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onPick: (File) -> Unit,
) {
    var dir by remember { mutableStateOf(start) }
    var creating by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val subdirs by produceState(emptyList<File>(), dir, reload) {
        value = withContext(Dispatchers.IO) {
            dir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }
                ?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }) ?: emptyList()
        }
    }
    val atRoot = roots.any { it.absolutePath == dir.absolutePath }
    SwissDialog(title, onDismiss, confirmLabel to { onPick(dir) }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!atRoot && dir.parentFile != null) SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up)) {
                    dir.parentFile?.let { dir = it }
                }
                Text(dir.name.ifEmpty { "/" }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SquareIcon(Icons.Outlined.CreateNewFolder, stringResource(R.string.menu_new_folder)) { creating = true }
            }
            Rule()
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                if (atRoot && roots.size > 1) items(roots.filter { it != dir }) { r -> PickerRow(r.absolutePath) { dir = r } }
                items(subdirs) { d -> PickerRow(d.name) { dir = d } }
                if (subdirs.isEmpty()) item {
                    Text(stringResource(R.string.no_folders), Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (creating) NameDialog(stringResource(R.string.menu_new_folder), "", stringResource(R.string.create), { creating = false }) { name ->
        runCatching { FileOps.mkdir(dir, name.trim()) }.onSuccess { dir = it }
        creating = false
        reload++
    }
}

@Composable
private fun PickerRow(label: String, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.onBackground))
            HSpace(Space.iconGap)
            Text(label, maxLines = 1, fontWeight = FontWeight.Bold, overflow = TextOverflow.Ellipsis)
        }
        Hairline()
    }
}

@Composable
fun ArchiveDialog(
    file: File, onDismiss: () -> Unit, onExtract: (Boolean) -> Unit, onOpenWith: () -> Unit, size: Long = file.length(),
    split: FileOps.Split? = null, onJoin: () -> Unit = {}, onBrowse: () -> Unit = {},
) {
    val name = split?.name ?: file.name
    val zip = dev.litefiles.data.Archives.canOpen(name)
    SwissDialog(name, onDismiss, null) {
        Column {
            Caption(
                if (split != null) stringResource(R.string.archive_size_parts, formatSize(size), split.parts.size + if (split.missing != null) 1 else 0)
                else stringResource(R.string.archive_size, formatSize(size))
            )
            split?.missing?.let {
                Gap(4.dp)
                Text(stringResource(R.string.err_part_missing, it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Gap(8.dp)
            Rule()
            val browse = split?.missing == null && dev.litefiles.data.Archives.canBrowse(name)
            if (browse) ArchiveOption(
                androidx.compose.material.icons.Icons.Outlined.FolderOpen,
                stringResource(R.string.arc_browse), stringResource(R.string.arc_browse_sub), style = 0,
            ) { onBrowse() }
            if (zip) {
                ArchiveOption(
                    androidx.compose.material.icons.Icons.Outlined.CreateNewFolder,
                    stringResource(R.string.extract_to, dev.litefiles.data.Archives.baseName(name)), stringResource(R.string.extract_to_sub), style = if (browse) 1 else 0,
                ) { onExtract(true) }
                ArchiveOption(
                    androidx.compose.material.icons.Icons.Outlined.Unarchive,
                    stringResource(R.string.extract_here), stringResource(R.string.extract_here_sub), style = 1,
                ) { onExtract(false) }
            }
            when {
                // Pieces of a file (.001, .aa, .part1) can be joined back; a spanned zip (.z01) can't, it is only extracted.
                split != null && !split.spanned -> ArchiveOption(
                    androidx.compose.material.icons.Icons.Outlined.Link,
                    stringResource(R.string.join_into, split.name), stringResource(R.string.join_sub), style = if (zip) 2 else 0,
                ) { onJoin() }
                split == null -> ArchiveOption(
                    androidx.compose.material.icons.Icons.Outlined.OpenInNew,
                    stringResource(R.string.open_other_app), stringResource(R.string.open_other_sub), style = 2,
                ) { onOpenWith() }
            }
        }
    }
}

/** Names in the destination are taken: replace, skip or keep both, for the whole operation. Answers null when closed. */
@Composable
fun ClashDialog(names: List<String>, place: String, onAnswer: (OnClash?) -> Unit) {
    SwissDialog(androidx.compose.ui.res.pluralStringResource(R.plurals.clash_title, names.size, names.size), { onAnswer(null) }, null) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Caption(stringResource(R.string.clash_in, place))
            Gap(4.dp)
            names.take(3).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (names.size > 3) Caption(stringResource(R.string.clash_more, names.size - 3))
            Gap(8.dp)
            Rule()
            ArchiveOption(Icons.Outlined.LibraryAdd, stringResource(R.string.clash_keep), stringResource(R.string.clash_keep_sub), style = 0) { onAnswer(OnClash.KEEP_BOTH) }
            ArchiveOption(Icons.Outlined.SwapHoriz, stringResource(R.string.clash_replace), stringResource(R.string.clash_replace_sub), style = 1) { onAnswer(OnClash.REPLACE) }
            ArchiveOption(Icons.Outlined.SkipNext, stringResource(R.string.clash_skip), stringResource(R.string.clash_skip_sub), style = 1) { onAnswer(OnClash.SKIP) }
        }
    }
}

/** One choice: icon tile, title and a short explanation. Only the usual choice (style 0) gets an accent tile. */
@Composable
private fun ArchiveOption(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, sub: String, style: Int, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).background(if (style == 0) scheme.primary else scheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(icon, null, Modifier.size(22.dp), tint = if (style == 0) scheme.onPrimary else scheme.onBackground) }
            HSpace(Space.iconGap)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Hairline()
    }
}

@Suppress("unused")
private val unusedShape = RoundedCornerShape(0)

/** Pick a colour tag for a folder, or none. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FolderColorDialog(name: String, current: Long?, onDismiss: () -> Unit, onPick: (Long?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SwissDialog(stringResource(R.string.color_title, name), onDismiss, confirm = null) {
        Column {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.m),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.m),
            ) {
                dev.litefiles.data.FolderColorChoices.forEach { c ->
                    val selected = current == c
                    Box(
                        Modifier.size(48.dp)
                            .border(if (selected) 3.dp else 0.dp, scheme.onBackground)
                            .padding(if (selected) 6.dp else 0.dp)
                            .background(Color(c))
                            .clickable { onPick(c) },
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            androidx.compose.material.icons.Icons.Filled.Folder, null,
                            Modifier.size(22.dp), tint = Color.White,
                        )
                    }
                }
            }
            Box(Modifier.padding(top = 16.dp)) {
                TextAction(stringResource(R.string.color_none), selected = current == null) { onPick(null) }
            }
        }
    }
}
