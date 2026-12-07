package dev.litefiles

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.litefiles.data.SettingsStore
import dev.litefiles.ui.theme.AccentChoices

/**
 * The launcher icon follows the accent colour by enabling one of the `.LauncherN` activity aliases
 * (one per entry of [AccentChoices]) and disabling the rest.
 */
object LauncherIcon {
    private fun wanted(ctx: Context): Int {
        val s = SettingsStore.get(ctx).state.value
        if (!s.iconFollowsAccent) return 0
        return AccentChoices.indexOf(s.accent).coerceAtLeast(0)
    }

    /** Applies the wanted icon if it differs from the current one. Call when the app goes to the background. */
    fun sync(ctx: Context) {
        val pm = ctx.packageManager
        val want = wanted(ctx)
        fun name(i: Int) = ComponentName(ctx, "${ctx.packageName}.Launcher$i")
        fun enabled(i: Int): Boolean = when (pm.getComponentEnabledSetting(name(i))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> i == 0 // manifest default
            else -> false
        }
        if (enabled(want) && AccentChoices.indices.none { it != want && enabled(it) }) return
        runCatching {
            // Enable the new one first so the app is never without a launcher entry.
            pm.setComponentEnabledSetting(name(want), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            AccentChoices.indices.filter { it != want }.forEach {
                pm.setComponentEnabledSetting(name(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
