package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AudioCategory
import com.example.data.BellRole
import com.example.data.BuiltInSounds
import com.example.data.SoundOption
import com.example.data.TimerMode
import com.example.ui.ZenUiState
import com.example.ui.components.ZenEnsoVessel
import com.example.ui.components.ZenMotion
import com.example.ui.components.ZenPrimaryActionButton
import com.example.ui.components.ZenSegmentedControl
import com.example.ui.components.ZenSittingStage
import com.example.ui.components.ZenSoftButton
import com.example.ui.components.ZenSoftIconButton
import com.example.ui.components.ZenSoftTextField
import com.example.ui.components.ZenVernierTimeRuler
import com.example.ui.theme.ZenRadius
import com.example.ui.theme.ZenSerifFamily
import com.example.ui.theme.ZenSpacing
import com.example.ui.theme.ZenTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenHallScreen(
    uiState: ZenUiState,
    onSelectTimerMode: (TimerMode) -> Unit,
    onSelectTargetMinutes: (Int) -> Unit,
    onSelectPrepSeconds: (Int) -> Unit,
    onSelectIntervalMinutes: (Int) -> Unit,
    onSelectBellSoundForRole: (BellRole, String) -> Unit,
    onSelectAmbientSound: (String) -> Unit,
    onToggleLoopAmbient: (Boolean) -> Unit,
    onRequestImportAudio: (AudioCategory, BellRole?) -> Unit,
    onTogglePreviewSound: (SoundOption) -> Unit,
    onStopPreview: () -> Unit,
    onRenameAudio: (String, String) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onStartMeditation: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAudioRuleSheet by rememberSaveable { mutableStateOf(false) }
    var isScrubbingTime by remember { mutableStateOf(false) }

    val prefs = uiState.preferences
    val palette = ZenTheme.palette
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val isCountdown = prefs.timerMode == TimerMode.COUNTDOWN
    val toggleModeDescription = stringResource(R.string.toggle_timer_mode_cd)

    val currentMinutes by rememberUpdatedState(prefs.targetMinutes)
    val currentOnSelectMinutes by rememberUpdatedState(onSelectTargetMinutes)
    var ringDragAccumMinutes by remember { mutableFloatStateOf(prefs.targetMinutes.toFloat()) }

    val ensoSwipeModifier = if (isCountdown) {
        val pxPerMinute = with(density) { 9.5.dp.toPx() }
        Modifier.pointerInput(pxPerMinute) {
            detectHorizontalDragGestures(
                onDragStart = {
                    isScrubbingTime = true
                    ringDragAccumMinutes = currentMinutes.toFloat()
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    ringDragAccumMinutes = (ringDragAccumMinutes - dragAmount / pxPerMinute)
                        .coerceIn(1f, 180f)
                    val target = ringDragAccumMinutes.roundToInt().coerceIn(1, 180)
                    if (target != currentMinutes) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnSelectMinutes(target)
                    }
                },
                onDragEnd = { isScrubbingTime = false },
                onDragCancel = { isScrubbingTime = false }
            )
        }
    } else {
        Modifier
    }

    val numeralScrubScale by animateFloatAsState(
        targetValue = if (isScrubbingTime) 1.04f else 1f,
        animationSpec = ZenMotion.pressScaleSpring,
        label = "numeral_scrub_scale"
    )

    ZenSittingStage(modifier.background(palette.canvas)) { diameter ->
        Spacer(Modifier.weight(0.8f))
        ZenSegmentedControl(
            items = listOf(
                TimerMode.COUNTDOWN to stringResource(R.string.mode_countdown),
                TimerMode.STOPWATCH to stringResource(R.string.mode_stopwatch)
            ),
            selectedItem = prefs.timerMode,
            onSelect = onSelectTimerMode,
            height = 40.dp,
            modifier = Modifier.width(164.dp).padding(top = 12.dp),
            itemTestTag = { if (it == TimerMode.COUNTDOWN) "mode_countdown" else "mode_stopwatch" }
        )
        Spacer(Modifier.height(16.dp))

        // 1. Continuous Calligraphic Zen Ensō + Tappable Sculptural Numeral
        ZenEnsoVessel(
            progress = 1f,
            isFreeMode = !isCountdown,
            diameter = diameter,
            modifier = ensoSwipeModifier
        ) {
            val centerInteraction = remember { MutableInteractionSource() }
            val centerPressed by centerInteraction.collectIsPressedAsState()
            val centerScale by animateFloatAsState(
                targetValue = if (centerPressed) 0.96f else numeralScrubScale,
                animationSpec = ZenMotion.pressScaleSpring,
                label = "center_mode_tap_scale"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(168.dp)
                    .graphicsLayer {
                        scaleX = centerScale
                        scaleY = centerScale
                    }
                    .clip(CircleShape)
                    .semantics { contentDescription = toggleModeDescription }
                    .clickable(
                        interactionSource = centerInteraction,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val nextMode = if (isCountdown) TimerMode.STOPWATCH else TimerMode.COUNTDOWN
                            onSelectTimerMode(nextMode)
                        }
                    )
                    .testTag("center_mode_toggle_target")
            ) {
                AnimatedContent(
                    targetState = isCountdown,
                    transitionSpec = {
                        (fadeIn(ZenMotion.continuityTween()) + scaleIn(
                            initialScale = 0.95f,
                            animationSpec = ZenMotion.continuityTween()
                        )) togetherWith (fadeOut(ZenMotion.microTween()) + scaleOut(
                            targetScale = 0.97f,
                            animationSpec = ZenMotion.microTween()
                        ))
                    },
                    label = "mode_numeral_morph"
                ) { countdownActive ->
                    if (countdownActive) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // Rock-steady sculptural numeral (zero frantic vertical slide jitter during drag)
                            Text(
                                text = prefs.targetMinutes.toString(),
                                style = MaterialTheme.typography.displayLarge,
                                color = palette.text,
                                modifier = Modifier.testTag("target_duration_display")
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Box(
                                modifier = Modifier.height(22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formatDurationSubCaption(
                                        minutes = prefs.targetMinutes,
                                        defaultUnit = stringResource(R.string.unit_minutes_full)
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = ZenSerifFamily,
                                        letterSpacing = 2.0.sp
                                    ),
                                    color = palette.textMuted,
                                    modifier = Modifier.testTag("duration_sub_caption")
                                )
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "∞",
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 60.sp),
                                color = palette.text,
                                modifier = Modifier.testTag("stopwatch_infinity_display")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier.height(22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.stopwatch_caption),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = ZenSerifFamily,
                                        letterSpacing = 2.2.sp
                                    ),
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Silky Horizontal Vernier Ruler (1..180 mins)
        ZenVernierTimeRuler(
            minutes = prefs.targetMinutes,
            visible = isCountdown,
            onMinutesChange = onSelectTargetMinutes,
            onDragStateChange = { dragging -> isScrubbingTime = dragging }
        )

        Spacer(modifier = Modifier.weight(1.06f))

        // Keep the timing cues visible even when a guided track is selected.
        val endBell = uiState.selectedEndBell
        val muted = prefs.bellVolume <= 0f || prefs.endBellSoundId == BuiltInSounds.ID_MUTE
        val hasInterval = !muted && prefs.intervalMinutes > 0 &&
            (!isCountdown || prefs.intervalMinutes < prefs.targetMinutes)
        val summary = listOf(
            if (prefs.prepSeconds == 0) stringResource(R.string.summary_no_prep)
            else stringResource(R.string.summary_prep, prefs.prepSeconds),
            if (hasInterval) stringResource(R.string.summary_interval, prefs.intervalMinutes)
            else stringResource(R.string.summary_no_interval),
            if (muted || endBell == null) stringResource(R.string.summary_muted)
            else stringResource(R.string.summary_closing, endBell.title)
        ).joinToString("  ·  ")

        val audioTriggerInteraction = remember { MutableInteractionSource() }
        val audioTriggerPressed by audioTriggerInteraction.collectIsPressedAsState()
        val audioTriggerAlpha by animateFloatAsState(
            targetValue = if (audioTriggerPressed) 0.65f else 1f,
            animationSpec = ZenMotion.microTween(),
            label = "audio_trigger_alpha"
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .minimumInteractiveComponentSize()
                .graphicsLayer { alpha = audioTriggerAlpha }
                .clip(ZenRadius.pill)
                .clickable(
                    interactionSource = audioTriggerInteraction,
                    indication = null,
                    onClick = { showAudioRuleSheet = true }
                )
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .testTag("open_audio_drawer_button")
        ) {
            Text(
                text = summary,
                modifier = Modifier.weight(1f, fill = false),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.sound_drawer_trigger_cd),
                tint = palette.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 4. Single Poised Ink-Inverted Primary CTA
        ZenPrimaryActionButton(
            text = stringResource(R.string.action_start_sit),
            onClick = onStartMeditation,
            height = 52.dp,
            modifier = Modifier
                .width(192.dp)
                .testTag("start_meditation_button")
        )

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(Modifier.weight(0.3f))
    }

    if (showAudioRuleSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                onStopPreview()
                showAudioRuleSheet = false
            },
            sheetState = sheetState,
            shape = ZenRadius.sheetTop,
            containerColor = palette.surface,
            tonalElevation = 0.dp
        ) {
            AudioAndRuleDrawerContent(
                uiState = uiState,
                onSelectPrepSeconds = onSelectPrepSeconds,
                onSelectIntervalMinutes = onSelectIntervalMinutes,
                onSelectBellSoundForRole = onSelectBellSoundForRole,
                onSelectAmbientSound = onSelectAmbientSound,
                onToggleLoopAmbient = onToggleLoopAmbient,
                onRequestImportAudio = onRequestImportAudio,
                onTogglePreviewSound = onTogglePreviewSound,
                onStopPreview = onStopPreview,
                onRenameAudio = onRenameAudio,
                onDeleteAudio = onDeleteAudio
            )
        }
    }
}

fun formatDurationSubCaption(minutes: Int, defaultUnit: String): String {
    if (minutes < 60) return defaultUnit
    val hours = minutes / 60
    val remMins = minutes % 60
    return if (remMins == 0) {
        "$hours 小时"
    } else {
        "$hours 小时 $remMins 分"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioAndRuleDrawerContent(
    uiState: ZenUiState,
    onSelectPrepSeconds: (Int) -> Unit,
    onSelectIntervalMinutes: (Int) -> Unit,
    onSelectBellSoundForRole: (BellRole, String) -> Unit,
    onSelectAmbientSound: (String) -> Unit,
    onToggleLoopAmbient: (Boolean) -> Unit,
    onRequestImportAudio: (AudioCategory, BellRole?) -> Unit,
    onTogglePreviewSound: (SoundOption) -> Unit,
    onStopPreview: () -> Unit,
    onRenameAudio: (String, String) -> Unit,
    onDeleteAudio: (String) -> Unit
) {
    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    var selectedCategory by rememberSaveable { mutableStateOf(AudioCategory.AMBIENT_GUIDED) }
    var activeBellRole by rememberSaveable { mutableStateOf(BellRole.START_SIT) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var renameDraft by rememberSaveable { mutableStateOf("") }

    val palette = ZenTheme.palette
    val prefs = uiState.preferences

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenSpacing.pageHorizontal)
            .padding(bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(ZenSpacing.groupGap)
    ) {
        ZenSegmentedControl(
            items = listOf(
                AudioCategory.AMBIENT_GUIDED to stringResource(R.string.drawer_tab_ambient),
                AudioCategory.BELL_CHIME to stringResource(R.string.drawer_tab_bell)
            ),
            selectedItem = selectedCategory,
            onSelect = {
                onStopPreview()
                renamingId = null
                selectedCategory = it
            },
            modifier = Modifier.fillMaxWidth(),
            itemTestTag = { cat ->
                if (cat == AudioCategory.AMBIENT_GUIDED) "audio_tab_ambient" else "audio_tab_bell"
            }
        )

        if (selectedCategory == AudioCategory.AMBIENT_GUIDED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenSoftButton(
                    onClick = { onRequestImportAudio(AudioCategory.AMBIENT_GUIDED, null) },
                    selected = true,
                    height = 38.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.testTag("import_audio_primary_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = palette.actionFg,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_import_ambient),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.actionFg
                    )
                }

                if (uiState.ambientOptions.size > 1) {
                    ZenSegmentedControl(
                        items = listOf(
                            false to stringResource(R.string.config_ambient_once),
                            true to stringResource(R.string.config_ambient_loop)
                        ),
                        selectedItem = prefs.loopAmbient,
                        onSelect = onToggleLoopAmbient,
                        height = 34.dp,
                        modifier = Modifier
                            .width(112.dp)
                            .testTag("loop_ambient_switch")
                    )
                }
            }

            if (uiState.ambientOptions.size <= 1) {
                Text(
                    text = stringResource(R.string.audio_empty_ambient_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(ZenSpacing.microGap)
            ) {
                items(uiState.ambientOptions, key = { it.id }) { sound ->
                    DrawerSoundRow(
                        sound = sound,
                        isSelected = sound.id == prefs.ambientSoundId,
                        isPreviewing = uiState.previewingSoundId == sound.id,
                        isRenaming = renamingId == sound.id,
                        renameDraft = renameDraft,
                        onRenameDraftChange = { renameDraft = it },
                        onConfirmRename = {
                            if (renameDraft.isNotBlank()) onRenameAudio(sound.id, renameDraft)
                            renamingId = null
                        },
                        onCancelRename = { renamingId = null },
                        onSelect = { onSelectAmbientSound(sound.id) },
                        onTogglePreview = { onTogglePreviewSound(sound) },
                        onStartRename = if (!sound.isBuiltIn) {
                            {
                                renameDraft = sound.title
                                renamingId = if (renamingId == sound.id) null else sound.id
                            }
                        } else null,
                        onDelete = if (!sound.isBuiltIn) {
                            { onDeleteAudio(sound.id) }
                        } else null
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactChipRow(
                    label = stringResource(R.string.config_prep_title),
                    values = listOf(0, 5, 10, 15, 30),
                    selectedValue = prefs.prepSeconds,
                    formatValue = { sec ->
                        if (sec == 0) stringResource(R.string.config_prep_off)
                        else stringResource(R.string.config_prep_seconds, sec)
                    },
                    onSelect = onSelectPrepSeconds
                )

                CompactChipRow(
                    label = stringResource(R.string.config_interval_title),
                    values = listOf(0, 5, 10, 15, 20, 30),
                    selectedValue = prefs.intervalMinutes,
                    formatValue = { min ->
                        if (min == 0) stringResource(R.string.config_interval_off)
                        else stringResource(R.string.config_interval_minutes, min)
                    },
                    onSelect = onSelectIntervalMinutes
                )
            }

            // Ritual Role Selector: 开座止静 (Default 木鱼三声) vs 下座开静 (Default 引磬)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenSegmentedControl(
                    items = listOf(
                        BellRole.START_SIT to stringResource(R.string.config_bell_role_start),
                        BellRole.END_SIT to stringResource(R.string.config_bell_role_end)
                    ),
                    selectedItem = activeBellRole,
                    onSelect = { activeBellRole = it },
                    height = 34.dp,
                    modifier = Modifier.width(196.dp),
                    itemTestTag = { role ->
                        if (role == BellRole.START_SIT) "bell_role_start" else "bell_role_end"
                    }
                )

                ZenSoftButton(
                    onClick = { onRequestImportAudio(AudioCategory.BELL_CHIME, activeBellRole) },
                    height = 34.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.testTag("import_bell_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_import_bell),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.text
                    )
                }
            }

            val selectedBellIdForRole = if (activeBellRole == BellRole.START_SIT) {
                prefs.startBellSoundId
            } else {
                prefs.endBellSoundId
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 224.dp),
                verticalArrangement = Arrangement.spacedBy(ZenSpacing.microGap)
            ) {
                items(uiState.bellOptions, key = { it.id }) { sound ->
                    DrawerSoundRow(
                        sound = sound,
                        isSelected = sound.id == selectedBellIdForRole,
                        isPreviewing = uiState.previewingSoundId == sound.id,
                        isRenaming = renamingId == sound.id,
                        renameDraft = renameDraft,
                        onRenameDraftChange = { renameDraft = it },
                        onConfirmRename = {
                            if (renameDraft.isNotBlank()) onRenameAudio(sound.id, renameDraft)
                            renamingId = null
                        },
                        onCancelRename = { renamingId = null },
                        onSelect = { onSelectBellSoundForRole(activeBellRole, sound.id) },
                        onTogglePreview = { onTogglePreviewSound(sound) },
                        onStartRename = if (!sound.isBuiltIn) {
                            {
                                renameDraft = sound.title
                                renamingId = if (renamingId == sound.id) null else sound.id
                            }
                        } else null,
                        onDelete = if (!sound.isBuiltIn) {
                            { onDeleteAudio(sound.id) }
                        } else null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactChipRow(
    label: String,
    values: List<Int>,
    selectedValue: Int,
    formatValue: @Composable (Int) -> String,
    onSelect: (Int) -> Unit
) {
    val palette = ZenTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            values.forEach { item ->
                val selected = item == selectedValue
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(if (selected) palette.actionBg else palette.fieldBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(item) }
                        )
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = formatValue(item),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (selected) palette.actionFg else palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSoundRow(
    sound: SoundOption,
    isSelected: Boolean,
    isPreviewing: Boolean,
    isRenaming: Boolean,
    renameDraft: String,
    onRenameDraftChange: (String) -> Unit,
    onConfirmRename: () -> Unit,
    onCancelRename: () -> Unit,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    onStartRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val palette = ZenTheme.palette
    val canPreview = sound.filePath != null && sound.id != BuiltInSounds.ID_MUTE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZenRadius.tray)
            .background(if (isSelected) palette.surfaceSubtle else Color.Transparent)
            .testTag("sound_item_card_${sound.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSelect
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canPreview) {
                ZenSoftIconButton(
                    onClick = onTogglePreview,
                    active = isPreviewing,
                    size = 32.dp,
                    modifier = Modifier.testTag("preview_sound_${sound.id}")
                ) {
                    Icon(
                        imageVector = if (isPreviewing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (isPreviewing) {
                            stringResource(R.string.audio_preview_stop_cd)
                        } else {
                            stringResource(R.string.audio_preview_play_cd)
                        },
                        tint = if (isPreviewing) palette.accent else palette.text,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sound.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sound.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
            }

            if (onStartRename != null) {
                ZenSoftIconButton(
                    onClick = onStartRename,
                    subtle = true,
                    size = 30.dp,
                    modifier = Modifier.testTag("rename_sound_${sound.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.audio_rename_cd),
                        tint = palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (onDelete != null) {
                ZenSoftIconButton(
                    onClick = onDelete,
                    subtle = true,
                    size = 30.dp,
                    modifier = Modifier.testTag("delete_sound_${sound.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.audio_delete_cd),
                        tint = palette.textMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isRenaming,
            enter = ZenMotion.disclosureEnter,
            exit = ZenMotion.disclosureExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZenSoftTextField(
                    value = renameDraft,
                    onValueChange = onRenameDraftChange,
                    placeholder = stringResource(R.string.audio_rename_placeholder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rename_audio_input")
                )
                ZenSoftButton(
                    onClick = onConfirmRename,
                    selected = renameDraft.isNotBlank(),
                    height = 36.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_confirm),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (renameDraft.isNotBlank()) palette.actionFg else palette.textMuted
                    )
                }
                ZenSoftButton(
                    onClick = onCancelRename,
                    height = 36.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}
