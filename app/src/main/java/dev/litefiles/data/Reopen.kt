package dev.litefiles.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.litefiles.OpService
import dev.litefiles.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Brings PFM back after it updated itself: Android closes an app to replace it. Android 10+ only lets an app open
 * itself from the background when the user allowed "Display over other apps"; otherwise a notification does it with a tap.
 */
object Reopen {
    private const val CHANNEL = "updates"
    private const val ID = 3
    private const val KEY_AT = "reopenAt"
    private const val KEY_LAUNCH = "reopenLaunch"
    /** An update the user confirms later than this no longer brings PFM back. */
    private const val VALID_MS = 15 * 60 * 1000L
    /** How long PFM gets to appear before the notification takes over. */
    private const val APPEAR_MS = 2500L

    /** Whether Android lets PFM open by itself. */
    fun allowed(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    /** Android's page for "Display over other apps". */
    fun openPermission(ctx: Context) {
        val page = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
        runCatching { ctx.startActivity(page) }
    }

    /** Call just before installing. Written at once: the process may be gone a moment later. */
    fun prepare(ctx: Context) {
        // Someone who left PFM while it downloaded shouldn't have it pop up over what they do now.
        Updater.prefs(ctx).edit().putLong(KEY_AT, System.currentTimeMillis()).putBoolean(KEY_LAUNCH, OpService.appVisible).commit()
    }

    /** The install didn't happen. */
    fun forget(ctx: Context) = Updater.prefs(ctx).edit().remove(KEY_AT).remove(KEY_LAUNCH).apply()

    internal suspend fun afterUpdate(ctx: Context) {
        val prefs = Updater.prefs(ctx)
        val age = System.currentTimeMillis() - prefs.getLong(KEY_AT, 0)
        val launch = prefs.getBoolean(KEY_LAUNCH, false)
        forget(ctx)
        // Not our own update (a file opened by hand, a computer): leave the user alone.
        if (age !in 0..VALID_MS) return
        if (launch) {
            // Android blocks this without an error, so look whether PFM really came up.
            runCatching { ctx.startActivity(OpService.openIntent(ctx)) }
            delay(APPEAR_MS)
        }
        if (!OpService.appVisible) notify(ctx)
    }

    private fun notify(ctx: Context) {
        if (!OpService.canNotify(ctx)) return
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel_updates), NotificationManager.IMPORTANCE_HIGH),
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(ctx.getString(R.string.upd_done))
            .setContentText(ctx.getString(R.string.upd_done_open))
            .setContentIntent(OpService.openApp(ctx))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(ID, n) } catch (_: SecurityException) { }
    }

    /** PFM is on screen: the notification has done its job. */
    fun dismiss(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID)
}

/** Android calls this in the new version, right after it replaced the old one. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        val pending = goAsync()
        OpService.scope.launch { try { Reopen.afterUpdate(app) } finally { pending?.finish() } }
    }
}
