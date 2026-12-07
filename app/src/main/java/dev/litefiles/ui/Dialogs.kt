package dev.litefiles.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.litefiles.data.FileOps
import dev.litefiles.data.SortBy
import dev.litefiles.data.SortRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirm: String,
    onDismiss: () -> Unit,
    allowUnchanged: Boolean = false,
    onConfirm: (String) -> Unit,
) {
    // Pre-select the name without its extension, like most file managers.
    val dot = initial.lastIndexOf('.')
    var value by remember {
        mutableStateOf(TextFieldValue(initial, TextRange(0, if (dot > 0) dot else initial.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val valid = value.text.isNotBlank() && !value.text.contains('/') && (allowUnchanged || value.text != initial)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value, onValueChange = { value = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                isError = value.text.contains('/'),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(value.text) }),
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConfirm(value.text) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DeleteDialog(files: List<File>, toTrash: Boolean, onDismiss: () -> Unit, title: String? = null, onConfirm: () -> Unit) {
    val what = if (files.size == 1) "\"${files[0].name}\"" else plural(files.size, "item")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title ?: if (toTrash) "Move $what to trash?" else "Delete $what for good?") },
        text = { Text(if (toTrash) "You can restore it from Trash." else "This can't be undone.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(if (toTrash) "Move to trash" else "Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(single?.name ?: plural(files.size, "item")) },
        text = {
            Column {
                if (single != null) {
                    Prop("Location", single.parent ?: "/")
                    Prop("Type", if (single.isDirectory) "Folder" else FileOps.mimeOf(single))
                    Prop("Modified", formatDate(single.lastModified(), withTime = true))
                }
                Prop("Size", summary?.let { "${formatSize(it.first)} (${"%,d".format(it.first)} bytes)" } ?: "Calculating…")
                if (single == null || single.isDirectory) Prop("Contains", summary?.let { plural(it.second, "file") } ?: "…")
                if (single != null) Prop("Permissions", buildString {
                    append(if (single.canRead()) "r" else "-")
                    append(if (single.canWrite()) "w" else "-")
                    append(if (single.canExecute()) "x" else "-")
                })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun Prop(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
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
) {
    var chain by remember { mutableStateOf(initialChain) }
    var folderOnly by remember { mutableStateOf(initiallyFolderOnly) }
    // Every change is saved immediately, so closing the sheet any way keeps it.
    fun commit(c: List<SortRule> = chain, f: Boolean = folderOnly) {
        chain = c; folderOnly = f
        onApply(c, f)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sort", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { commit(listOf(SortRule(SortBy.NAME, true))) }) { Text("Reset") }
            }
            Text(
                "Sorted by rule 1, ties broken by rule 2, and so on.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            chain.forEachIndexed { i, rule ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Row(Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium) }
                        Spacer(Modifier.width(12.dp))
                        var pick by remember { mutableStateOf(false) }
                        Box(Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth().clickable { pick = true }.padding(vertical = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(rule.by.label, style = MaterialTheme.typography.bodyLarge)
                                    Icon(Icons.Filled.ArrowDropDown, "Change")
                                }
                                Text(
                                    if (rule.asc) rule.by.ascLabel else rule.by.descLabel,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(expanded = pick, onDismissRequest = { pick = false }) {
                                SortBy.entries.filter { it != rule.by }.forEach { b ->
                                    DropdownMenuItem(text = { Text(b.label) }, onClick = {
                                        pick = false
                                        // Swap if that field is already used further down the chain.
                                        val c = chain.toMutableList()
                                        val other = c.indexOfFirst { it.by == b }
                                        if (other >= 0) c[other] = c[other].copy(by = rule.by)
                                        c[i] = SortRule(b, b != SortBy.DATE && b != SortBy.SIZE)
                                        commit(c)
                                    })
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { commit(chain.toMutableList().also { it[i] = rule.copy(asc = !rule.asc) }) },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) { Text(if (rule.asc) "↑ Asc" else "↓ Desc") }
                        IconButton(enabled = i > 0, onClick = {
                            commit(chain.toMutableList().also { val r = it.removeAt(i); it.add(i - 1, r) })
                        }) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                        IconButton(enabled = chain.size > 1, onClick = { commit(chain - rule) }) {
                            Icon(Icons.Filled.Close, "Remove rule")
                        }
                    }
                }
            }
            val unused = SortBy.entries.filter { b -> chain.none { it.by == b } }
            if (unused.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(if (chain.isEmpty()) "Sort by" else "Then by", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    unused.forEach { b ->
                        AssistChip(
                            onClick = { commit(chain + SortRule(b, b != SortBy.DATE && b != SortBy.SIZE)) },
                            label = { Text("+ ${b.label}") },
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Row(
                Modifier.fillMaxWidth().clickable { onFoldersFirst(!foldersFirst) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Folders first", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = foldersFirst, onCheckedChange = onFoldersFirst)
            }
            Spacer(Modifier.height(12.dp))
            Text("Remember this for", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !folderOnly, onClick = { commit(f = false) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("All folders") }
                SegmentedButton(
                    selected = folderOnly, onClick = { commit(f = true) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Only \"$folderName\"", maxLines = 1) }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Done") }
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
    var reload by remember { mutableStateOf(0) }
    val subdirs by produceState(emptyList<File>(), dir, reload) {
        value = withContext(Dispatchers.IO) {
            dir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }
                ?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }) ?: emptyList()
        }
    }
    val atRoot = roots.any { it.absolutePath == dir.absolutePath }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = !atRoot && dir.parentFile != null, onClick = { dir.parentFile?.let { dir = it } }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Up")
                    }
                    Text(dir.name.ifEmpty { "/" }, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                    IconButton(onClick = { creating = true }) { Icon(Icons.Outlined.CreateNewFolder, "New folder") }
                }
                HorizontalDivider()
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    if (atRoot && roots.size > 1) items(roots.filter { it != dir }) { r ->
                        PickerRow(r.absolutePath) { dir = r }
                    }
                    items(subdirs) { d -> PickerRow(d.name) { dir = d } }
                    if (subdirs.isEmpty()) item {
                        Text("No folders here", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(dir) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (creating) NameDialog("New folder", "", "Create", { creating = false }) { name ->
        runCatching { FileOps.mkdir(dir, name.trim()) }.onSuccess { dir = it }
        creating = false
        reload++
    }
}

@Composable
private fun PickerRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(label, maxLines = 1)
    }
}

@Composable
fun ArchiveDialog(file: File, onDismiss: () -> Unit, onExtract: (Boolean) -> Unit, onOpenWith: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(file.name) },
        text = {
            Column {
                Text("${formatSize(file.length())} archive", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                ArchiveOption("Extract to \"${file.nameWithoutExtension}/\"") { onExtract(true) }
                ArchiveOption("Extract here") { onExtract(false) }
                ArchiveOption("Open with another app") { onOpenWith() }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ArchiveOption(label: String, onClick: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
