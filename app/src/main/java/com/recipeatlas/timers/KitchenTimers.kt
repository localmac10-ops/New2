package com.recipeatlas.timers

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.recipeatlas.MainActivity
import com.recipeatlas.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class KitchenTimer(
    val id: Int,
    val label: String,
    val totalSec: Int,
    /** Wall-clock end time (ms). */
    val endAt: Long,
    val done: Boolean = false,
) {
    fun remainingSec(now: Long): Int = ((endAt - now + 999) / 1000).toInt().coerceAtLeast(0)
}

/**
 * Cooking timers. Each timer schedules an alarm (exact when allowed) that posts a "done"
 * notification even if the app is closed, plus an ongoing countdown notification while it runs.
 */
class KitchenTimers(private val context: Context, private val scope: CoroutineScope) {
    private val _timers = MutableStateFlow<List<KitchenTimer>>(emptyList())
    val timers: StateFlow<List<KitchenTimer>> = _timers
    private val _now = MutableStateFlow(System.currentTimeMillis())
    val now: StateFlow<Long> = _now
    private var ticker: Job? = null
    private var nextId = 1
    private var ringtone: Ringtone? = null

    init { createChannels(context) }

    fun start(label: String, seconds: Int): KitchenTimer {
        val t = KitchenTimer(nextId++, label, seconds, System.currentTimeMillis() + seconds * 1000L)
        _timers.update { it + t }
        schedule(t)
        ensureTicker()
        return t
    }

    fun addMinute(id: Int) {
        val t = _timers.value.firstOrNull { it.id == id } ?: return
        val base = if (t.done) System.currentTimeMillis() else t.endAt
        val n = t.copy(endAt = base + 60_000, totalSec = t.totalSec + 60, done = false)
        _timers.update { list -> list.map { if (it.id == id) n else it } }
        stopRinging()
        schedule(n)
        ensureTicker()
    }

    fun cancel(id: Int) {
        _timers.update { list -> list.filterNot { it.id == id } }
        alarmManager().cancel(pending(id))
        NotificationManagerCompat.from(context).cancel(NOTIF_BASE + id)
        if (_timers.value.none { it.done }) stopRinging()
    }

    fun dismissDone() {
        _timers.value.filter { it.done }.forEach { cancel(it.id) }
        stopRinging()
    }

    private fun ensureTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive && _timers.value.any { !it.done }) {
                val now = System.currentTimeMillis()
                _now.value = now
                val finished = _timers.value.filter { !it.done && it.endAt <= now }
                if (finished.isNotEmpty()) {
                    _timers.update { list -> list.map { t -> if (finished.any { it.id == t.id }) t.copy(done = true) else t } }
                    // Notification channel plays the alarm sound when allowed; otherwise ring in-app.
                    if (!notificationsAllowed(context)) ringInApp()
                }
                delay(250)
            }
            _now.value = System.currentTimeMillis()
        }
    }

    private fun ringInApp() {
        if (ringtone?.isPlaying == true) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
            audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            play()
        }
    }

    fun stopRinging() {
        ringtone?.stop()
        ringtone = null
    }

    private fun alarmManager() = context.getSystemService(AlarmManager::class.java)

    private fun pending(id: Int): PendingIntent = PendingIntent.getBroadcast(
        context, id,
        Intent(context, TimerReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(t: KitchenTimer) {
        val am = alarmManager()
        val pi = Intent(context, TimerReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_ID, t.id).putExtra(EXTRA_LABEL, t.label)
            .let { PendingIntent.getBroadcast(context, t.id, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val trigger = SystemClock.elapsedRealtime() + (t.endAt - System.currentTimeMillis()).coerceAtLeast(0)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
        else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
        postRunning(t)
    }

    @SuppressLint("MissingPermission") // guarded by notificationsAllowed() on the next line
    private fun postRunning(t: KitchenTimer) {
        if (!notificationsAllowed(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(t.label)
            .setWhen(t.endAt)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp(context))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_BASE + t.id, n) }
    }

    companion object {
        const val CHANNEL_DONE = "timer_done"
        const val CHANNEL_RUNNING = "timer_running"
        const val ACTION_DONE = "com.recipeatlas.TIMER_DONE"
        const val EXTRA_ID = "id"
        const val EXTRA_LABEL = "label"
        const val NOTIF_BASE = 1000

        fun notificationsAllowed(ctx: Context): Boolean =
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
                NotificationManagerCompat.from(ctx).areNotificationsEnabled()

        fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun createChannels(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            val done = NotificationChannel(CHANNEL_DONE, ctx.getString(R.string.notif_channel_timers), NotificationManager.IMPORTANCE_HIGH).apply {
                description = ctx.getString(R.string.notif_channel_timers_desc)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
                enableVibration(true)
            }
            val running = NotificationChannel(CHANNEL_RUNNING, ctx.getString(R.string.timers), NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null) }
            nm.createNotificationChannel(done)
            nm.createNotificationChannel(running)
        }
    }
}

/** Fires when a timer ends, even if the app process was killed. */
class TimerReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission") // guarded by KitchenTimers.notificationsAllowed() below
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != KitchenTimers.ACTION_DONE) return
        val id = intent.getIntExtra(KitchenTimers.EXTRA_ID, -1)
        if (id < 0 || !KitchenTimers.notificationsAllowed(context)) return
        val label = intent.getStringExtra(KitchenTimers.EXTRA_LABEL).orEmpty()
        KitchenTimers.createChannels(context)
        val n = NotificationCompat.Builder(context, KitchenTimers.CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(context.getString(R.string.timer_done, label))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(KitchenTimers.openApp(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(KitchenTimers.NOTIF_BASE + id, n) }
    }
}
