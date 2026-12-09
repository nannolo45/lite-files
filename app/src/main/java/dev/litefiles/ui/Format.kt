package dev.litefiles.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.litefiles.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val units = arrayOf("B", "KB", "MB", "GB", "TB")

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.size - 1) { v /= 1024; i++ }
    return if (v >= 100) String.format(Locale.getDefault(), "%.0f %s", v, units[i])
    else String.format(Locale.getDefault(), "%.1f %s", v, units[i])
}

private val dateFmt: DateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
private val shortFmt: DateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)

fun formatDate(ms: Long, withTime: Boolean = false): String =
    (if (withTime) dateFmt else shortFmt).format(Date(ms))

@Composable
fun itemsText(n: Int): String = LocalContext.current.resources.getQuantityString(R.plurals.items, n, n)

@Composable
fun filesText(n: Int): String = LocalContext.current.resources.getQuantityString(R.plurals.files, n, n)

/** Whether lists show the time of the last change next to the date (Settings > Appearance). */
val LocalShowTime = androidx.compose.runtime.staticCompositionLocalOf { false }

/** The date for a list row, with the time too when that setting is on. */
@Composable
fun listDate(ms: Long): String = formatDate(ms, withTime = LocalShowTime.current)
