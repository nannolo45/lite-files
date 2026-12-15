package dev.litefiles.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import dev.litefiles.R
import dev.litefiles.data.SelAction

@Suppress("DEPRECATION")
fun SelAction.icon(on: Boolean = false): ImageVector = when (this) {
    SelAction.COPY_TO -> Icons.Outlined.ContentCopy
    SelAction.MOVE_TO -> Icons.Outlined.DriveFileMove
    SelAction.FAVORITE -> if (on) Icons.Filled.Star else Icons.Outlined.StarOutline
    SelAction.SHARE -> Icons.Outlined.Share
    SelAction.DELETE -> Icons.Outlined.Delete
    SelAction.ZIP -> Icons.Outlined.FolderZip
    SelAction.CUT -> Icons.Outlined.ContentCut
    SelAction.COPY -> Icons.Outlined.CopyAll
    SelAction.RENAME -> Icons.Outlined.DriveFileRenameOutline
    SelAction.OPEN_WITH -> Icons.Outlined.OpenInNew
    SelAction.COLOR -> Icons.Outlined.Palette
    SelAction.PROPERTIES -> Icons.Outlined.Info
    SelAction.LOCATE -> Icons.Outlined.FolderOpen
    SelAction.SAVE_LOCAL -> Icons.Outlined.Download
    SelAction.DIVIDER -> Icons.Outlined.Info
}

/** Short label, for the bottom bar and the settings list. */
@Composable
fun SelAction.label(): String = stringResource(
    when (this) {
        SelAction.COPY_TO -> R.string.act_copy_to
        SelAction.MOVE_TO -> R.string.act_move_to
        SelAction.FAVORITE -> R.string.act_favorite
        SelAction.SHARE -> R.string.act_share
        SelAction.DELETE -> R.string.delete
        SelAction.ZIP -> R.string.act_zip
        SelAction.CUT -> R.string.act_cut
        SelAction.COPY -> R.string.act_copy
        SelAction.RENAME -> R.string.rename
        SelAction.OPEN_WITH -> R.string.act_open_with
        SelAction.COLOR -> R.string.act_color
        SelAction.PROPERTIES -> R.string.act_info
        SelAction.LOCATE -> R.string.act_locate
        SelAction.SAVE_LOCAL -> R.string.act_save_local
        SelAction.DIVIDER -> R.string.sel_menu
    },
)

/** Longer label for the ⋮ menu. */
@Composable
fun SelAction.menuLabel(favorited: Boolean): String = when (this) {
    SelAction.FAVORITE -> stringResource(if (favorited) R.string.menu_unbookmark else R.string.menu_bookmark)
    SelAction.CUT -> stringResource(R.string.menu_cut)
    SelAction.COPY -> stringResource(R.string.menu_copy)
    SelAction.OPEN_WITH -> stringResource(R.string.menu_open_with)
    SelAction.COLOR -> stringResource(R.string.menu_color)
    SelAction.PROPERTIES -> stringResource(R.string.menu_properties)
    else -> label()
}

/** Splits the user's order into the bar (at most 5) and the ⋮ menu. */
fun List<SelAction>.barAndMenu(): Pair<List<SelAction>, List<SelAction>> {
    val cut = indexOf(SelAction.DIVIDER).let { if (it < 0) size else it }
    val before = take(cut)
    return before.take(5) to (before.drop(5) + drop(cut + 1)).filter { it != SelAction.DIVIDER }
}
