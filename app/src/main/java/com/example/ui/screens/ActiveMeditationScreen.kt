package com.example.ui.screens

import android.app.Activity
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BuddhistCalendarHelper
import com.example.data.BuiltInSounds
import com.example.ui.SessionPhase
import com.example.ui.ZenUiState
import com.example.ui.components.ZenEnsoVessel
import com.example.ui.components.ZenMotion
import com.example.ui.components.ZenPebbleVolumeSlider
import com.example.ui.components.ZenPrimaryActionButton
import com.example.ui.components.ZenSittingStage
import com.example.ui.components.ZenSoftButton
import com.example.ui.components.ZenSoftIconButton
import com.example.ui.components.ZenSoftTextField
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.theme.ZenRadius
import com.example.ui.theme.ZenSerifFamily
import com.example.ui.theme.ZenSpacing
import com.example.ui.theme.ZenTheme
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos

@Composable
fun ActiveMeditationScreen(
    uiState: ZenUiState,
    onTogglePauseResume: () -> Unit,
    onFinishEarly: () -> Unit,
    onDiscardSession: () -> Unit,
    onToggleBreathGuide: (Boolean) -> Unit,
    onBellVolumeChange: (Float) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onSaveCompletedSession: (String) -> Unit,
    onDismissCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val phase = uiState.phase
    val palette = ZenTheme.palette
    val view = LocalView.current

    DisposableEffect(prefs.keepScreenOn, uiState.isInActiveMeditation) {
        val window = (view.context as? Activity)?.window
        if (prefs.keepScreenOn && uiState.isInActiveMeditation) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler {
        when (phase) {
            is SessionPhase.Preparing -> onDiscardSession()
            is SessionPhase.Running -> {
                if (!phase.isPaused) onTogglePauseResume() else onFinishEarly()
            }
            is SessionPhase.Completed -> onDismissCompleted()
            SessionPhase.Idle -> Unit
        }
    }

    var showVolumeMixer by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = phase::class,
            transitionSpec = {
                (fadeIn(ZenMotion.ceremonyTween()) + scaleIn(
                    initialScale = 0.965f,
                    animationSpec = ZenMotion.ceremonyTween()
                )) togetherWith fadeOut(ZenMotion.continuityTween())
            },
            label = "session_phase_ceremony"
        ) { _ ->
            when (phase) {
                is SessionPhase.Preparing -> {
                    PreparingStage(
                        remainingSeconds = phase.remainingSeconds,
                        totalSeconds = phase.totalSeconds,
                        startRealtimeMs = phase.startRealtimeMs,
                        onCancel = onDiscardSession
                    )
                }

                is SessionPhase.Running -> {
                    val activeAmbientLabel = uiState.selectedAmbient
                        ?.takeIf { it.id != BuiltInSounds.ID_MUTE }
                        ?.title

                    RunningStage(
                        phase = phase,
                        showBreathingGuide = prefs.showBreathingGuide,
                        showVolumeMixer = showVolumeMixer,
                        bellVolume = prefs.bellVolume,
                        ambientVolume = prefs.ambientVolume,
                        ambientTitle = activeAmbientLabel,
                        onToggleBreathGuide = { onToggleBreathGuide(!prefs.showBreathingGuide) },
                        onToggleVolumeMixer = { showVolumeMixer = !showVolumeMixer },
                        onBellVolumeChange = onBellVolumeChange,
                        onAmbientVolumeChange = onAmbientVolumeChange,
                        onTogglePauseResume = onTogglePauseResume,
                        onFinishEarly = onFinishEarly,
                        onDiscard = onDiscardSession
                    )
                }

                is SessionPhase.Completed -> {
                    CompletedReceiptStage(
                        phase = phase,
                        showBuddhistCalendar = prefs.showBuddhistCalendar,
                        onSave = onSaveCompletedSession,
                        onSkip = onDismissCompleted
                    )
                }

                SessionPhase.Idle -> Unit
            }
        }
    }
}

@Composable
private fun PreparingStage(
    remainingSeconds: Int,
    totalSeconds: Int,
    startRealtimeMs: Long,
    onCancel: () -> Unit
) {
    val palette = ZenTheme.palette
    val reducedMotion = rememberReducedMotionEnabled()

    val fallbackProgress = if (totalSeconds > 0) {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var liveProgress by remember(startRealtimeMs, totalSeconds) {
        mutableFloatStateOf(fallbackProgress)
    }

    LaunchedEffect(startRealtimeMs, totalSeconds, reducedMotion) {
        if (reducedMotion || totalSeconds <= 0) {
            liveProgress = fallbackProgress
            return@LaunchedEffect
        }
        val totalMs = totalSeconds * 1000f
        while (true) {
            withFrameMillis {
                val elapsed = (SystemClock.elapsedRealtime() - startRealtimeMs).coerceAtLeast(0L)
                liveProgress = (1f - elapsed / totalMs).coerceIn(0f, 1f)
            }
        }
    }

    ZenSittingStage { diameter ->
        Spacer(Modifier.height(16.dp))
        Spacer(modifier = Modifier.weight(0.92f))

        ZenEnsoVessel(
            progress = if (reducedMotion) fallbackProgress else liveProgress,
            isContinuousFrameDriven = !reducedMotion,
            showActiveEmber = true,
            diameter = diameter
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    targetState = remainingSeconds,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    },
                    label = "prep_digit_fade"
                ) { sec ->
                    Text(
                        text = sec.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.text,
                        modifier = Modifier.testTag("prep_countdown_text")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.session_preparing_label),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = ZenSerifFamily,
                        letterSpacing = 2.4.sp
                    ),
                    color = palette.textMuted
                )
            }
        }

        Spacer(modifier = Modifier.weight(1.08f))

        ZenSoftButton(
            onClick = onCancel,
            height = 44.dp,
            modifier = Modifier.testTag("cancel_prep_button")
        ) {
            Text(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun RunningStage(
    phase: SessionPhase.Running,
    showBreathingGuide: Boolean,
    showVolumeMixer: Boolean,
    bellVolume: Float,
    ambientVolume: Float,
    ambientTitle: String?,
    onToggleBreathGuide: () -> Unit,
    onToggleVolumeMixer: () -> Unit,
    onBellVolumeChange: (Float) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onTogglePauseResume: () -> Unit,
    onFinishEarly: () -> Unit,
    onDiscard: () -> Unit
) {
    val palette = ZenTheme.palette
    val reducedMotion = rememberReducedMotionEnabled()

    // Smooth 12s organic cosine respiratory cycle: 4s inhale -> 2s poised hold -> 6s calm exhale
    val infiniteTransition = rememberInfiniteTransition(label = "breath_motion")
    val breathClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath_clock"
    )

    val organicBreathPhase = when {
        reducedMotion || !showBreathingGuide || phase.isPaused -> 0.45f
        breathClock < 4f -> {
            val u = breathClock / 4f
            0.5f - 0.5f * cos(u * PI.toFloat())
        }
        breathClock < 6f -> 1f
        else -> {
            val u = (breathClock - 6f) / 6f
            0.5f + 0.5f * cos(u * PI.toFloat())
        }
    }

    val breathCue = when {
        phase.isPaused -> stringResource(R.string.action_pause)
        breathClock < 4f -> stringResource(R.string.breath_inhale)
        breathClock < 6f -> stringResource(R.string.breath_hold)
        else -> stringResource(R.string.breath_exhale)
    }

    // 60fps millisecond-interpolated Ensō progress so the ring never steps once per second
    val discreteProgress = if (phase.targetSeconds != null && phase.targetSeconds > 0) {
        val ratio = (phase.elapsedSeconds.toFloat() / phase.targetSeconds.toFloat()).coerceIn(0f, 1f)
        1f - ratio
    } else {
        1f
    }

    var liveProgress by remember(phase.targetSeconds) {
        mutableFloatStateOf(discreteProgress)
    }

    LaunchedEffect(
        phase.isPaused,
        phase.targetSeconds,
        phase.accumulatedMsBeforeSegment,
        phase.segmentStartRealtimeMs,
        reducedMotion
    ) {
        val targetSec = phase.targetSeconds
        if (targetSec == null || targetSec <= 0) {
            liveProgress = 1f
            return@LaunchedEffect
        }
        val targetMs = targetSec * 1000f
        if (phase.isPaused || reducedMotion) {
            liveProgress = (1f - phase.accumulatedMsBeforeSegment / targetMs).coerceIn(0f, 1f)
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis {
                val totalMs = phase.accumulatedMsBeforeSegment +
                    (SystemClock.elapsedRealtime() - phase.segmentStartRealtimeMs).coerceAtLeast(0L)
                liveProgress = (1f - totalMs / targetMs).coerceIn(0f, 1f)
            }
        }
    }

    ZenSittingStage { diameter ->
        Spacer(Modifier.height(16.dp))
        // 1. Minimalist Top Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ambientTitle.orEmpty(),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ZenSoftIconButton(
                    onClick = onToggleBreathGuide,
                    active = showBreathingGuide,
                    subtle = !showBreathingGuide,
                    size = 36.dp,
                    modifier = Modifier.testTag("toggle_breath_guide_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Air,
                        contentDescription = stringResource(R.string.breath_toggle_cd),
                        tint = if (showBreathingGuide) palette.text else palette.textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }

                ZenSoftIconButton(
                    onClick = onToggleVolumeMixer,
                    active = showVolumeMixer,
                    subtle = !showVolumeMixer,
                    size = 36.dp,
                    modifier = Modifier.testTag("toggle_volume_mixer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.volume_panel_cd),
                        tint = if (showVolumeMixer) palette.text else palette.textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.90f))

        // 2. Silky 60fps Continuous Ensō Vessel + Incense Ember Tip
        ZenEnsoVessel(
            progress = if (phase.targetSeconds != null) liveProgress else 1f,
            isContinuousFrameDriven = !reducedMotion && !phase.isPaused && phase.targetSeconds != null,
            isFreeMode = phase.targetSeconds == null,
            showBreathHalo = showBreathingGuide,
            showActiveEmber = phase.targetSeconds != null && !phase.isPaused,
            breathPhase = organicBreathPhase,
            diameter = diameter
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val displaySeconds = phase.remainingSeconds ?: phase.elapsedSeconds
                val clockText = formatClockTime(displaySeconds)
                // Fit the full clock inside the ink stroke, including hours and large fonts.
                val clockSize = with(LocalDensity.current) {
                    val maxGlyphWidth = (diameter - 76.dp).coerceAtLeast(1.dp) / (0.56f * clockText.length)
                    minOf(if (clockText.length >= 7) 44.sp.toDp() else 56.sp.toDp(), maxGlyphWidth).toSp()
                }
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = clockSize,
                        lineHeight = clockSize * 1.15f,
                        letterSpacing = 0.sp
                    ),
                    maxLines = 1,
                    color = if (phase.isPaused) palette.textMuted else palette.text,
                    modifier = Modifier.testTag("active_timer_clock")
                )

                if (showBreathingGuide || phase.isPaused) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AnimatedContent(
                        targetState = breathCue,
                        transitionSpec = {
                            fadeIn(tween(380)) togetherWith fadeOut(tween(320))
                        },
                        label = "breath_cue_fade"
                    ) { cue ->
                        Text(
                            text = cue,
                            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 3.sp),
                            color = palette.textMuted,
                            modifier = Modifier.testTag("breath_phase_label")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1.10f))

        // 3. Fold-in-Place Pebble Volume Mixer + Restrained Controls
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AnimatedVisibility(
                visible = showVolumeMixer,
                enter = ZenMotion.disclosureEnter,
                exit = ZenMotion.disclosureExit
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ZenRadius.card)
                        .background(palette.surface)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VolumeSliderRow(
                        label = stringResource(R.string.volume_bell_label),
                        value = bellVolume,
                        onValueChange = onBellVolumeChange,
                        sliderTag = "bell_volume_slider"
                    )
                    VolumeSliderRow(
                        label = stringResource(R.string.volume_ambient_label),
                        value = ambientVolume,
                        onValueChange = onAmbientVolumeChange,
                        sliderTag = "ambient_volume_slider"
                    )
                }
            }

            Row(
                modifier = Modifier.widthIn(max = 272.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenSoftButton(
                    onClick = onTogglePauseResume,
                    selected = phase.isPaused,
                    height = 48.dp,
                    modifier = Modifier.weight(1f).testTag("pause_resume_button")
                ) {
                    Text(
                        text = stringResource(if (phase.isPaused) R.string.action_resume else R.string.action_pause),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (phase.isPaused) palette.actionFg else palette.text
                    )
                }

                ZenSoftButton(
                    onClick = onFinishEarly,
                    height = 48.dp,
                    modifier = Modifier.weight(1f).testTag("finish_session_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_finish_early),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.text
                    )
                }
            }

            AnimatedVisibility(
                visible = phase.isPaused,
                enter = ZenMotion.disclosureEnter,
                exit = ZenMotion.disclosureExit
            ) {
                Text(
                    text = stringResource(R.string.action_discard_session),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    modifier = Modifier
                        .clip(ZenRadius.micro)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDiscard
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("discard_session_button")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
internal fun VolumeSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    sliderTag: String
) {
    val palette = ZenTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text
            )
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        ZenPebbleVolumeSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.testTag(sliderTag)
        )
    }
}

/**
 * Post-Meditation Diary Leaf (`止静圆满 · 修习手札`).
 * Displays an immediately open, warm Xuan-paper note input box so practitioners can write
 * reflections and save them directly into today's calendar cell in one tap.
 */
@Composable
private fun CompletedReceiptStage(
    phase: SessionPhase.Completed,
    showBuddhistCalendar: Boolean,
    onSave: (String) -> Unit,
    onSkip: () -> Unit
) {
    val palette = ZenTheme.palette
    var noteText by rememberSaveable { mutableStateOf("") }

    val todayHeader = remember(showBuddhistCalendar) {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH)
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val solar = "${m + 1} 月 $d 日"
        if (showBuddhistCalendar) {
            val info = BuddhistCalendarHelper.getDayInfo(y, m, d)
            "$solar  ·  ${info.lunarMonthLabel}${info.lunarDayShortLabel}"
        } else {
            solar
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(ZenSpacing.pageHorizontal)
            .clip(ZenRadius.card)
            .background(palette.surface)
            .padding(horizontal = 26.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
            Text(
                text = stringResource(R.string.complete_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    letterSpacing = 3.0.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = palette.text
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }

        Text(
            text = todayHeader,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Text(
            text = formatHumanReadableDuration(phase.actualDurationSeconds),
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = 36.sp,
                lineHeight = 42.sp
            ),
            color = palette.text,
            modifier = Modifier.testTag("completed_duration_text")
        )

        // Open, inviting journal sheet writing directly into the calendar
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.complete_note_label),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = ZenSerifFamily,
                    letterSpacing = 1.2.sp
                ),
                color = palette.textMuted
            )

            ZenSoftTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = stringResource(R.string.complete_note_placeholder),
                singleLine = false,
                minLines = 3,
                modifier = Modifier.testTag("session_note_input")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        ZenPrimaryActionButton(
            text = stringResource(R.string.action_save_record),
            onClick = { onSave(noteText) },
            height = 48.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_session_button")
        )

        Text(
            text = stringResource(R.string.action_skip_record),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier
                .clip(ZenRadius.micro)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSkip
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("skip_save_session_button")
        )
    }
}

fun formatClockTime(totalSeconds: Int): String {
    val sec = totalSeconds.coerceAtLeast(0)
    val hours = sec / 3600
    val minutes = (sec % 3600) / 60
    val seconds = sec % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun formatHumanReadableDuration(totalSeconds: Int): String {
    val sec = totalSeconds.coerceAtLeast(1)
    val hours = sec / 3600
    val mins = (sec % 3600) / 60
    val remSec = sec % 60
    return when {
        hours > 0 && mins == 0 && remSec == 0 -> "${hours} 小时"
        hours > 0 && remSec == 0 -> "${hours} 小时 ${mins} 分"
        hours > 0 -> "${hours} 小时 ${mins} 分 ${remSec} 秒"
        mins == 0 -> "${remSec} 秒"
        remSec == 0 -> "${mins} 分钟"
        else -> "${mins} 分 ${remSec} 秒"
    }
}
