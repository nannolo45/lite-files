package dev.litefiles.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import dev.litefiles.data.OpProgress

/** "1:05" or "1:02:05". */
fun formatDuration(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/**
 * The running operation: a bar that fills by bytes, what is being copied, how much of how much,
 * the speed and the time left, and Cancel. Without known sizes the bar just runs.
 */
@Composable
fun TransferBar(p: OpProgress, onCancel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ink = LocalContentColor.current
    val fraction = p.fraction
    if (fraction != null) LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(4.dp), color = scheme.primary, trackColor = ink.copy(alpha = 0.15f),
        strokeCap = StrokeCap.Butt, gapSize = 0.dp, drawStopIndicator = {},
    ) else LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp), color = scheme.primary, trackColor = Color.Transparent, strokeCap = StrokeCap.Butt)
    Row(
        Modifier.fillMaxWidth().padding(start = Space.edge, end = Space.m, top = Space.s, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (p.name.isEmpty()) p.label else "${p.label} ${p.name}",
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val parts = buildList {
                if (p.files > 1) add(stringResource(R.string.progress_files, p.file.coerceAtLeast(1), p.files))
                if (p.total > 0) add(stringResource(R.string.progress_of, formatSize(p.done), formatSize(p.total)))
                else if (p.done > 0) add(formatSize(p.done))
                if (p.speed > 0) add(formatSize(p.speed.toLong()) + "/s")
                val left = p.secondsLeft
                if (left != null) add(stringResource(R.string.progress_left, formatDuration(left)))
                else if (p.total > 0) add(stringResource(R.string.progress_estimating))
            }
            if (parts.isNotEmpty()) Text(
                parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.65f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (fraction != null) Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        TextAction(stringResource(R.string.cancel), color = scheme.primary, onClick = onCancel)
    }
}
