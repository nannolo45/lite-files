package dev.litefiles

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.litefiles.data.OpProgress
import dev.litefiles.data.Progress
import dev.litefiles.ui.formatDuration
import dev.litefiles.ui.formatSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps the app alive while a file operation runs, with its progress and Cancel in a notification. The work itself
 * runs in [scope]; this service only follows [Progress.state] and stops by itself when the operation ends.
 */
class OpService : Service() {
    companion object {
        /** File operations run here, not in a screen's scope, so closing the screen doesn't stop them. */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** Whether PFM is on screen. Set by [MainActivity]. */
        var appVisible = false
            private set

        private const val ACTION_CANCEL = "dev.litefiles.action.CANCEL_OP"
        private const val CHANNEL_PROGRESS = "transfers"
        private const val CHANNEL_DONE = "transfers_done"
        private const val ID_PROGRESS = 1
        private const val ID_DONE = 2
        /** Operations shorter than this get no notification. */
        private const val START_AFTER_MS = 400L

        /** Call right after [Progress.begin]: shows the notification if the operation takes more than a moment. */
        fun follow(ctx: Context) {
            val app = ctx.applicationContext
            scope.launch {
                delay(START_AFTER_MS)
                // A plain start: Android allows it while the app is on screen or has only just left it.
                if (Progress.state.value != null) runCatching { app.startService(Intent(app, OpService::class.java)) }
            }
        }

        fun setAppVisible(ctx: Context, visible: Boolean) {
            appVisible = visible
            // The result is on screen now: its notification has done its job.
            if (visible) NotificationManagerCompat.from(ctx).cancel(ID_DONE)
            if (visible) dev.litefiles.data.Reopen.dismiss(ctx)
        }

        /** Tells how an operation ended, when it ended while PFM was not on screen. */
        fun finished(ctx: Context, title: String, text: String) {
            if (appVisible || !canNotify(ctx)) return
            createChannels(ctx)
            val n = NotificationCompat.Builder(ctx, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openApp(ctx))
                .setAutoCancel(true)
                .build()
            try { NotificationManagerCompat.from(ctx).notify(ID_DONE, n) } catch (_: SecurityException) { }
        }

        fun canNotify(ctx: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        private fun createChannels(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_PROGRESS, ctx.getString(R.string.notif_channel_progress), NotificationManager.IMPORTANCE_LOW)
                    .apply { setShowBadge(false) },
                NotificationChannel(CHANNEL_DONE, ctx.getString(R.string.notif_channel_done), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )

        /** Brings PFM back as it was. (Not through a launcher alias: those change with the accent colour.) */
        fun openIntent(ctx: Context): Intent =
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
            ctx, 0, openIntent(ctx), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private val own = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watch: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) Progress.cancel()
        val p = Progress.state.value
        if (p == null) { finish(startId); return START_NOT_STICKY }
        createChannels(this)
        try {
            ServiceCompat.startForeground(
                this, ID_PROGRESS, build(p),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
        } catch (_: IllegalStateException) {
            // Android refuses from the background: the operation goes on without the notification.
            finish(startId)
            return START_NOT_STICKY
        }
        // Without this the phone may sleep with the screen off, and the copy with it.
        if (wakeLock == null) wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PFM:transfer").apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        watch?.cancel()
        watch = own.launch {
            while (true) {
                // Once a second is enough for a notification (Android drops faster updates), but end at once.
                if (withTimeoutOrNull(1000) { Progress.state.first { it == null } } == null) {
                    val now = Progress.state.value
                    if (now != null) { show(now); continue }
                }
                finish(startId)
                break
            }
        }
        return START_NOT_STICKY
    }

    private fun show(p: OpProgress) {
        if (canNotify(this)) try { NotificationManagerCompat.from(this).notify(ID_PROGRESS, build(p)) } catch (_: SecurityException) { }
    }

    private fun build(p: OpProgress): Notification {
        val fraction = p.fraction
        val parts = buildList {
            if (p.files > 1) add(getString(R.string.progress_files, p.file.coerceAtLeast(1), p.files))
            if (p.total > 0) add(getString(R.string.progress_of, formatSize(p.done), formatSize(p.total)))
            else if (p.done > 0) add(formatSize(p.done))
            p.secondsLeft?.let { add(getString(R.string.progress_left, formatDuration(it))) }
        }
        val cancel = PendingIntent.getService(
            this, 0, Intent(this, OpService::class.java).setAction(ACTION_CANCEL), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(if (p.name.isEmpty()) p.label else "${p.label} ${p.name}")
            .setContentText(parts.joinToString(" · "))
            .apply { if (fraction != null) setSubText("${(fraction * 100).toInt()}%") }
            .setProgress(1000, ((fraction ?: 0f) * 1000).toInt(), fraction == null)
            .setContentIntent(openApp(this))
            .addAction(0, getString(R.string.cancel), cancel)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Android 15+ allows this kind of service 6 hours in the background, and wants it gone within seconds after that. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        watch?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Stops, unless another operation has asked for the service since [startId]. */
    private fun finish(startId: Int) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        own.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }
}
