package com.example.timer

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.content.pm.PackageManager
import android.Manifest
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class MeditationTimerService : Service() {
    private val timer by lazy { MeditationTimer.get(this) }
    private val closingCues by lazy { ClosingCueStore(this) }
    private val alarms by lazy { getSystemService(AlarmManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var scheduled: NextDeadlines? = null
    private var scheduledClosing: ClosingCue? = null
    private var previousTitle: Int? = null
    private var receiverRegistered = false
    private val tick = object : Runnable {
        override fun run() {
            timer.refresh()
            handler.postDelayed(this, 200L)
        }
    }

    private val alarmPermissionChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshAlarmPermission()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (previousTitle == null) {
            if (Build.VERSION.SDK_INT >= 26) {
                notifications.createNotificationChannel(NotificationChannel(CHANNEL,
                    getString(R.string.timer_service_channel), NotificationManager.IMPORTANCE_LOW))
            }
            val success = runCatching {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(R.string.timer_service_running),
                    if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
            }.isSuccess
            if (!success) {
                timer.stopUnavailable()
                stopSelf()
                return START_NOT_STICKY
            }
            previousTitle = R.string.timer_service_running
            if (Build.VERSION.SDK_INT >= 31) {
                val filter = IntentFilter(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)
                ContextCompat.registerReceiver(this, alarmPermissionChanged, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                receiverRegistered = true
            }
        }
        if (!timer.attach(this) && (intent?.action != RECOVER_END || !timer.recoverClosingCue(this))) {
            stopSelf()
        } else {
            handler.removeCallbacks(tick)
            handler.post(tick)
        }
        // A force-stop or reboot cancels the sit rather than resurrecting an outdated bell.
        return START_NOT_STICKY
    }

    internal fun updateDeadlines(
        next: NextDeadlines, paused: Boolean, completed: Boolean = false, closing: ClosingCue? = null
    ) {
        val title = when {
            paused -> R.string.timer_service_paused
            completed -> R.string.timer_service_completed
            else -> R.string.timer_service_running
        }
        if (title != previousTitle) {
            previousTitle = title
            if (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                notifications.notify(NOTIFICATION_ID, notification(title))
            }
        }
        if (scheduled == next && scheduledClosing == closing) return
        if (scheduledClosing != closing) {
            closingCues.replace(closing)
            scheduledClosing = closing
        }
        if (scheduled == next) return
        val exact = canScheduleExact()
        var alarmMissing = next.nearest() != null && !exact
        // Shorten or release the held lock immediately on pause or cancellation. With no
        // timed cue, a silent stopwatch just uses elapsedRealtime and needs no CPU wake lock.
        holdUntil(next.nearest()?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0L) + 5000L })
        if (scheduled?.intermediate != next.intermediate || scheduled == null) {
            val wake = cueIntent(INTERMEDIATE)
            alarms.cancel(wake)
            next.intermediate?.let { elapsed ->
                if (exact) {
                    try {
                        alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, elapsed, wake)
                    } catch (_: SecurityException) {
                        alarmMissing = true
                    }
                }
            }
        }
        if (scheduled?.end != next.end || scheduled == null) {
            pendingCue(this, END, existingOnly = true)?.let(alarms::cancel)
            next.end?.let { elapsed ->
                if (exact) {
                    // Keep the final bell independent of the exact-while-idle quota for interval
                    // cues. This is the user's explicit timer alarm and is visible in system UI.
                    if (!scheduleClosingAlarm(this, elapsed)) alarmMissing = true
                }
            }
        }
        scheduled = next
        timer.reportExactAlarmUnavailable(alarmMissing)
    }

    internal fun holdForClosingAudio(playbackMs: Long) {
        if (playbackMs > 0L) holdUntil(playbackMs + 1000L)
    }

    internal fun refreshAlarmPermission() {
        scheduled = null
        timer.refresh()
    }

    private fun canScheduleExact() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    @SuppressLint("WakelockTimeout") // bounded by the next deadline plus a short delivery margin
    private fun holdUntil(timeout: Long?) {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        if (timeout == null) return
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "${packageName}:MeditationTimer").apply {
            setReferenceCounted(false)
            acquire(timeout)
        }
    }

    private fun cueIntent(request: Int) = checkNotNull(pendingCue(this, request))

    private fun appIntent() = openAppIntent(this)

    private fun notification(title: Int): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(getString(title))
            .setContentText(getString(R.string.timer_service_open))
            .setContentIntent(appIntent())
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSilent(true)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        if (receiverRegistered) unregisterReceiver(alarmPermissionChanged)
        alarms.cancel(cueIntent(INTERMEDIATE))
        // Closing is independent of service/process lifetime. An explicit pause,
        // discard or completion has already canceled it and cleared its record.
        if (closingCues.active() == null) pendingCue(this, END, existingOnly = true)?.let(alarms::cancel)
        holdUntil(null)
        timer.detach(this)
        super.onDestroy()
    }

    internal companion object {
        const val END_ALARM = "com.tdwhere.zentimer.END_ALARM"
        const val INTERMEDIATE_ALARM = "com.tdwhere.zentimer.INTERMEDIATE_ALARM"
        const val RECOVER_END = "com.tdwhere.zentimer.RECOVER_END"
        const val CHANNEL = "meditation_timer"
        const val NOTIFICATION_ID = 17
        const val INTERMEDIATE = 101
        const val END = 102

        private fun openAppIntent(context: Context) = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE)

        private fun pendingCue(context: Context, request: Int, existingOnly: Boolean = false): PendingIntent? =
            PendingIntent.getBroadcast(context, request,
                Intent(context, TimerCueReceiver::class.java).setAction(if (request == END) END_ALARM else INTERMEDIATE_ALARM),
                PendingIntent.FLAG_IMMUTABLE or if (existingOnly) PendingIntent.FLAG_NO_CREATE else 0)

        @SuppressLint("ScheduleExactAlarm") // Permission checked before each installation, including on a cold process.
        fun scheduleClosingAlarm(context: Context, elapsed: Long, existingOnly: Boolean = false): Boolean {
            val alarms = context.getSystemService(AlarmManager::class.java)
            if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) return false
            val alarm = pendingCue(context, END, existingOnly) ?: return false
            val wallTime = System.currentTimeMillis() +
                (elapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            return try {
                alarms.setAlarmClock(AlarmManager.AlarmClockInfo(wallTime, openAppIntent(context)), alarm)
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }
}

/** An OS delivery and a scheduler tick race on the same main-thread timeline. */
class TimerCueReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIME_CHANGED) {
            // Rebase even when the timer service or process is gone, but do not
            // resurrect an alarm whose PendingIntent was removed by the OS.
            ClosingCueStore(context).active()?.let {
                MeditationTimerService.scheduleClosingAlarm(context, it.elapsedDeadline, existingOnly = true)
            }
            return
        }
        val timer = MeditationTimer.get(context)
        timer.refresh()
        if (intent.action != MeditationTimerService.END_ALARM) return
        ClosingCueStore(context).active()?.let {
            // A forward wall-clock jump may deliver the RTC alarm before the
            // monotonic deadline, even before TIME_SET is dispatched.
            if (SystemClock.elapsedRealtime() < it.elapsedDeadline) {
                MeditationTimerService.scheduleClosingAlarm(context, it.elapsedDeadline)
                return
            }
        }
        if (timer.hasRecoverableClosingCue()) {
            // Exact alarms set for a user action may start a foreground service.
            // The usual in-process path has already consumed and cleared this cue.
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, MeditationTimerService::class.java)
                    .setAction(MeditationTimerService.RECOVER_END))
            }
        }
    }
}
