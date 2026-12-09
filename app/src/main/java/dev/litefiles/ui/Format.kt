package dev.litefiles.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.litefiles.R
import dev.litefiles.data.DateStyle
import dev.litefiles.data.TimeFormat
import java.text.DateFormat
import java.text.SimpleDateFormat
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

/** The user's date and time formats (Settings > Appearance), shared by lists, dialogs and messages. */
class DateFormats(private val date: DateFormat, private val time: DateFormat) {
    @Synchronized
    fun format(ms: Long, withTime: Boolean): String =
        if (withTime) date.format(Date(ms)) + " " + time.format(Date(ms)) else date.format(Date(ms))

    companion object {
        @Volatile var current = build(DateStyle.SYSTEM, TimeFormat.SYSTEM, true)

        fun build(style: DateStyle, clock: TimeFormat, phone24h: Boolean): DateFormats {
            val loc = Locale.getDefault()
            val date = when (style) {
                DateStyle.SYSTEM -> DateFormat.getDateInstance(DateFormat.MEDIUM, loc)
                DateStyle.NUMERIC -> DateFormat.getDateInstance(DateFormat.SHORT, loc)
                DateStyle.DAY_MONTH -> SimpleDateFormat("d MMM yyyy", loc)
                DateStyle.ISO -> SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            }
            val h24 = when (clock) { TimeFormat.SYSTEM -> phone24h; TimeFormat.H24 -> true; TimeFormat.H12 -> false }
            val time = SimpleDateFormat(if (h24) "HH:mm" else "h:mm a", loc)
            return DateFormats(date, time)
        }
    }
}

fun formatDate(ms: Long, withTime: Boolean = false): String = DateFormats.current.format(ms, withTime)

/** Provided by the app so lists redraw when the format changes. */
val LocalDateFormats = androidx.compose.runtime.staticCompositionLocalOf { DateFormats.current }

@Composable
fun itemsText(n: Int): String = LocalContext.current.resources.getQuantityString(R.plurals.items, n, n)

@Composable
fun filesText(n: Int): String = LocalContext.current.resources.getQuantityString(R.plurals.files, n, n)

/** Whether lists show the time of the last change next to the date (Settings > Appearance). */
val LocalShowTime = androidx.compose.runtime.staticCompositionLocalOf { false }

/** The date for a list row, with the time too when that setting is on. */
@Composable
fun listDate(ms: Long): String = LocalDateFormats.current.format(ms, LocalShowTime.current)
