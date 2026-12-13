package com.example.timer

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.audio.ZenSoundEngine
import com.example.data.TimerMode
import com.example.ui.SessionPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class SitConfig(
    val prepSeconds: Int,
    val targetSeconds: Int?,
    val intervalSeconds: Int,
    val timerMode: TimerMode,
    val opening: String?,
    val interval: String?,
    val closing: String?,
    val ambient: String?,
    val ambientTitle: String,
    val loop: Boolean,
    val bellVolume: Float,
    val ambientVolume: Float
)

internal data class NextDeadlines(val intermediate: Long?, val end: Long?) {
    fun nearest(): Long? = listOfNotNull(intermediate, end).minOrNull()
}

/** The service, not an Activity or ViewModel, owns the running timer and cue player. */
internal class MeditationTimer private constructor(private val context: Context) {
    private val sound = ZenSoundEngine(context)
    private val mutablePhase = MutableStateFlow<SessionPhase>(SessionPhase.Idle)
    val phase = mutablePhase.asStateFlow()
    private val mutableNotice = MutableStateFlow<String?>(null)
    val notice = mutableNotice.asStateFlow()
    private val mutableExactAlarmMissing = MutableStateFlow(false)
    val exactAlarmMissing = mutableExactAlarmMissing.asStateFlow()
    private var config: SitConfig? = null
    private var clock: SitTimeline? = null
    private var service: MeditationTimerService? = null
    private var hasStartedAmbient = false
    private var bellVolume = 0f
    private var ambientVolume = 0f
    private var stopAfterMs = 0L

    private fun now() = SystemClock.elapsedRealtime()

    fun start(settings: SitConfig) {
        if (config != null || mutablePhase.value is SessionPhase.Completed) return
        config = settings
        val current = now()
        val timeline = SitTimeline(current, settings.prepSeconds * 1000L,
            settings.targetSeconds?.times(1000L), settings.intervalSeconds * 1000L)
        clock = timeline
        setVolumes(settings.bellVolume, settings.ambientVolume)
        publish(timeline, settings, current)
        // Starting is always an explicit tap while the Activity is visible.
        if (service != null) {
            refresh()
            return
        }
        runCatching {
            ContextCompat.startForegroundService(context, Intent(context, MeditationTimerService::class.java))
        }.onFailure { stopUnavailable() }
    }

    fun attach(owner: MeditationTimerService): Boolean {
        if (config == null) return false
        service = owner
        refresh()
        return true
    }

    fun detach(owner: MeditationTimerService) {
        if (service !== owner) return
        service = null
        sound.releaseAll()
        if (config != null) stopUnavailable()
    }

    fun refresh() {
        val owner = service ?: return
        val current = now()
        val settings = config
        val timeline = clock
        if (settings == null || timeline == null) {
            if (current >= stopAfterMs) owner.stopSelf()
            return
        }

        when (timeline.advance(current)) {
            SitTimeline.Cue.END -> {
                complete(requireNotNull(settings.targetSeconds), settings)
                return
            }
            SitTimeline.Cue.OPEN -> sound.playBellStrike(settings.opening, bellVolume, timerCue = true)
            SitTimeline.Cue.INTERVAL -> sound.playBellStrike(settings.interval, bellVolume * .75f, timerCue = true)
            SitTimeline.Cue.NONE -> Unit
        }
        if (!timeline.paused && current >= timeline.sitStartsAt && !hasStartedAmbient) {
            hasStartedAmbient = true
            sound.startAmbient(settings.ambient, loop = settings.loop, volume = ambientVolume)
        }
        publish(timeline, settings, current)
        owner.updateDeadlines(NextDeadlines(timeline.nextMidCue(current), timeline.endAt()), timeline.paused)
    }

    private fun publish(clock: SitTimeline, settings: SitConfig, current: Long) {
        val prep = clock.remainingPrep(current)
        if (prep > 0) {
            mutablePhase.value = SessionPhase.Preparing(((prep + 999) / 1000).toInt(),
                settings.prepSeconds, clock.sitStartsAt - clock.prepMs)
        } else {
            val elapsed = (clock.elapsed(current) / 1000).toInt()
            val (carried, started) = clock.segment()
            mutablePhase.value = SessionPhase.Running(
                elapsed, settings.targetSeconds?.let { (it - elapsed).coerceAtLeast(0) },
                settings.targetSeconds, clock.paused, carried, started
            )
        }
    }

    fun togglePauseResume() {
        if (mutablePhase.value !is SessionPhase.Running) return
        refresh()
        val timeline = clock ?: return
        if (timeline.paused) {
            timeline.resume(now())
            sound.resumeAmbient()
        } else {
            timeline.pause(now())
            sound.pauseAmbient()
        }
        refresh()
    }

    fun finishEarly() {
        refresh()
        val settings = config ?: return
        val timeline = clock ?: return
        val seconds = (timeline.elapsed(now()) / 1000).toInt()
        if (seconds >= 5) complete(seconds, settings) else discard()
    }

    fun discard() {
        config = null
        clock = null
        hasStartedAmbient = false
        sound.releaseAll()
        mutablePhase.value = SessionPhase.Idle
        service?.updateDeadlines(NextDeadlines(null, null), false)
        stopAfterMs = now() + 300L
    }

    private fun complete(seconds: Int, settings: SitConfig) {
        config = null
        clock = null
        hasStartedAmbient = false
        val bellDuration = sound.playBellStrike(settings.closing, bellVolume, timerCue = true)
        sound.fadeOutAndStopAmbient(2400L)
        mutablePhase.value = SessionPhase.Completed(seconds.coerceAtLeast(1), settings.timerMode, settings.ambientTitle)
        stopAfterMs = now() + maxOf(2600L, bellDuration + 300L)
        service?.updateDeadlines(NextDeadlines(null, null), false, completed = true)
    }

    fun resetCompleted() {
        if (mutablePhase.value is SessionPhase.Completed) mutablePhase.value = SessionPhase.Idle
    }

    fun setVolumes(bell: Float, ambient: Float) {
        bellVolume = bell
        ambientVolume = ambient
        sound.setVolumes(bell, ambient)
    }

    fun clearNotice() { mutableNotice.value = null }

    fun reportExactAlarmUnavailable(missing: Boolean) {
        mutableExactAlarmMissing.value = missing
    }

    fun refreshAlarmPermission() {
        service?.refreshAlarmPermission()
    }

    fun stopUnavailable() {
        discard()
        mutableNotice.value = "未能启动锁屏计时，请重新打开应用后再试。"
    }

    companion object {
        // All callers (including the OS alarm receiver) run on the app's main thread.
        private var instance: MeditationTimer? = null
        fun get(context: Context): MeditationTimer = instance
            ?: MeditationTimer(context.applicationContext).also { instance = it }
    }
}
