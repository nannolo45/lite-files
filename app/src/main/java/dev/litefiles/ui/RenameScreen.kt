package dev.litefiles.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import dev.litefiles.data.BulkRename
import dev.litefiles.data.NameCase
import dev.litefiles.data.RenameLine
import dev.litefiles.data.RenameRule
import dev.litefiles.data.RenameSource
import dev.litefiles.data.RenameStatus
import dev.litefiles.data.UndoEntry
import dev.litefiles.data.UndoKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Rename all of [files], in this order, with one pattern. Every new name shows as you type. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenameScreen(files: List<File>, onDismiss: () -> Unit, onRename: (List<RenameLine>) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var pattern by remember { mutableStateOf(TextFieldValue(RenameRule.NAME, TextRange(RenameRule.NAME.length))) }
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var case by remember { mutableStateOf(NameCase.KEEP) }
    var start by remember { mutableStateOf("1") }
    // Enough digits for the last number, so the files sort in the same order everywhere.
    var digits by remember { mutableStateOf(files.size.toString().length) }
    val rule = RenameRule(pattern.text, find, replace, case, start.toIntOrNull() ?: 1, digits)

    val disk by produceState<Pair<List<RenameSource>, Map<String, Set<String>>>?>(null, files) {
        value = withContext(Dispatchers.IO) { files.map { RenameSource(it, it.isDirectory, it.lastModified()) } to BulkRename.existing(files) }
    }
    val preview by produceState<Pair<RenameRule, List<RenameLine>>?>(null, disk, rule) {
        val d = disk ?: return@produceState
        value = withContext(Dispatchers.Default) { rule to BulkRename.preview(d.first, rule, d.second) }
    }
    val lines = preview?.second.orEmpty()
    val changed = lines.count { it.status == RenameStatus.OK }
    val problems = lines.count { it.status != RenameStatus.OK && it.status != RenameStatus.SAME }
    // The names on screen must belong to what is typed now.
    val ready = preview?.first == rule && changed > 0 && problems == 0

    fun insert(token: String) {
        val a = pattern.selection.min
        val b = pattern.selection.max
        pattern = TextFieldValue(pattern.text.replaceRange(a, b, token), TextRange(a + token.length))
    }

    BackHandler(onBack = onDismiss)
    Column(
        Modifier.fillMaxSize().background(scheme.background)
            // Covers the file list: taps on empty space must not reach it.
            .pointerInput(Unit) { detectTapGestures {} }
            .statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = Space.edge, end = Space.xs, top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.bulk_title, itemsText(files.size)), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SquareIcon(Icons.Filled.Close, stringResource(R.string.close), onClick = onDismiss)
        }
        // One example that stays in view while the keyboard covers the list.
        lines.firstOrNull()?.let { l ->
            Text(
                "${l.file.name} → ${l.newName}", Modifier.padding(start = Space.edge, end = Space.edge, bottom = Space.m),
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Rule()
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = Space.l)) {
            item {
                Column(Modifier.padding(horizontal = Space.edge)) {
                    Gap(Space.m)
                    Field(pattern, stringResource(R.string.bulk_pattern), Modifier.fillMaxWidth()) { pattern = it }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                        TextAction("+ " + stringResource(R.string.bulk_old_name), color = scheme.onBackground) { insert(RenameRule.NAME) }
                        TextAction("+ " + stringResource(R.string.bulk_number), color = scheme.onBackground) { insert(RenameRule.NUMBER) }
                        TextAction("+ " + stringResource(R.string.bulk_date), color = scheme.onBackground) { insert(RenameRule.DATE) }
                    }
                    if (RenameRule.NUMBER in pattern.text) Row(
                        Modifier.fillMaxWidth().padding(bottom = Space.s), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.l),
                    ) {
                        OutlinedTextField(
                            start, { v -> start = v.filter { it in '0'..'9' }.take(8) }, Modifier.weight(1f), singleLine = true, shape = RectangleShape,
                            label = { Text(stringResource(R.string.bulk_start)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        )
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                            (1..4).forEach { d -> TextAction("1".padStart(d, '0'), selected = digits == d) { digits = d } }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                        Field(find, stringResource(R.string.bulk_find), Modifier.weight(1f)) { find = it }
                        Field(replace, stringResource(R.string.bulk_replace), Modifier.weight(1f)) { replace = it }
                    }
                    Gap(Space.section)
                    Caption(stringResource(R.string.bulk_case))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                        TextAction(stringResource(R.string.bulk_case_keep), selected = case == NameCase.KEEP) { case = NameCase.KEEP }
                        TextAction(stringResource(R.string.bulk_case_lower), selected = case == NameCase.LOWER) { case = NameCase.LOWER }
                        TextAction(stringResource(R.string.bulk_case_upper), selected = case == NameCase.UPPER) { case = NameCase.UPPER }
                        TextAction(stringResource(R.string.bulk_case_title), selected = case == NameCase.TITLE) { case = NameCase.TITLE }
                    }
                }
                Gap(Space.s)
                Rule()
                Caption(stringResource(R.string.bulk_preview), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
            }
            items(lines, key = { it.file.path }) { PreviewRow(it) }
        }
        Rule()
        if (problems > 0) Text(
            stringResource(R.string.bulk_problems, itemsText(problems)), Modifier.padding(start = Space.edge, end = Space.edge, top = Space.m),
            style = MaterialTheme.typography.bodySmall, color = scheme.error,
        )
        BlockButton(
            if (changed > 0) stringResource(R.string.bulk_title, itemsText(changed)) else stringResource(R.string.rename), Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.m),
            accent = true, enabled = ready,
        ) { onRename(lines) }
    }
}

@Composable
private fun Field(value: TextFieldValue, label: String, modifier: Modifier, onChange: (TextFieldValue) -> Unit) = OutlinedTextField(
    value, onChange, modifier, singleLine = true, shape = RectangleShape, label = { Text(label, maxLines = 1) },
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
)

@Composable
private fun Field(value: String, label: String, modifier: Modifier, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, modifier, singleLine = true, shape = RectangleShape, label = { Text(label, maxLines = 1) },
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
)

@Composable
private fun PreviewRow(l: RenameLine) {
    val scheme = MaterialTheme.colorScheme
    val problem = when (l.status) {
        RenameStatus.OK, RenameStatus.SAME -> null
        RenameStatus.INVALID -> stringResource(R.string.err_invalid_name)
        RenameStatus.DUPLICATE -> stringResource(R.string.bulk_duplicate)
        RenameStatus.TAKEN -> stringResource(R.string.bulk_taken)
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Space.edge, vertical = Space.s)) {
        Text(
            l.newName, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = when { problem != null -> scheme.error; l.status == RenameStatus.SAME -> scheme.onSurfaceVariant; else -> scheme.onBackground },
        )
        Text(
            problem ?: if (l.status == RenameStatus.SAME) stringResource(R.string.bulk_same) else l.file.name,
            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (problem != null) scheme.error else scheme.onSurfaceVariant,
        )
    }
    Hairline()
}

/** The last changes, newest first, each with its own Undo. */
@Composable
fun UndoDialog(entries: List<UndoEntry>, onDismiss: () -> Unit, onClear: () -> Unit, onUndo: (UndoEntry) -> Unit) {
    SwissDialog(stringResource(R.string.undo_history), onDismiss, confirm = null, dismissLabel = stringResource(R.string.close)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                stringResource(if (entries.isEmpty()) R.string.undo_empty else R.string.undo_help),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Gap(Space.s)
            entries.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                    val (old, now) = e.moves.first()
                    val one = e.moves.size == 1
                    val what = if (one) "“${old.name}”" else itemsText(e.moves.size)
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (e.kind) {
                                UndoKind.TRASH -> stringResource(R.string.undo_trash, what)
                                UndoKind.MOVE -> stringResource(R.string.undo_move, what, now.parentFile?.name ?: "/")
                                UndoKind.RENAME -> stringResource(R.string.undo_rename, if (one) "“${old.name}” → “${now.name}”" else what)
                            },
                            style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        )
                        Text(formatDate(e.at, withTime = true), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HSpace(Space.m)
                    TextAction(stringResource(R.string.undo), selected = true) { onUndo(e) }
                }
                Hairline()
            }
            if (entries.isNotEmpty()) TextAction(stringResource(R.string.undo_clear), color = MaterialTheme.colorScheme.onBackground, onClick = onClear)
        }
    }
}
