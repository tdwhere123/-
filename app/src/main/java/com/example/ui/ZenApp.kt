package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.AudioCategory
import com.example.data.BellRole
import com.example.ui.components.ZenMotion
import com.example.ui.components.ZenSoftIconButton
import com.example.ui.screens.ActiveMeditationScreen
import com.example.ui.screens.JournalSettingsScreen
import com.example.ui.screens.ZenHallScreen
import com.example.ui.theme.ZenMeditationTheme
import com.example.ui.theme.ZenRadius
import com.example.ui.theme.ZenSpacing
import com.example.ui.theme.ZenTheme
import kotlinx.coroutines.delay

enum class ZenDestination(
    val routeId: String,
    val labelRes: Int,
    val navTestTag: String
) {
    HALL(
        routeId = "zen_hall",
        labelRes = R.string.nav_meditate,
        navTestTag = "nav_tab_hall"
    ),
    JOURNAL(
        routeId = "journal_records",
        labelRes = R.string.nav_records,
        navTestTag = "nav_tab_journal"
    )
}

@Composable
fun ZenApp(
    zenViewModel: ZenViewModel = viewModel(
        factory = ZenViewModel.provideFactory(LocalContext.current)
    )
) {
    val uiState by zenViewModel.uiState.collectAsStateWithLifecycle()
    val exactAlarmMissing by zenViewModel.exactAlarmMissing.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { zenViewModel.refreshAlarmPermission() }
    var currentDestination by rememberSaveable { mutableStateOf(ZenDestination.HALL) }
    var showPreferencesSheet by rememberSaveable { mutableStateOf(false) }
    var pendingImportCategory by rememberSaveable { mutableStateOf(AudioCategory.AMBIENT_GUIDED) }
    var activeToast by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional: denial only hides the ongoing notification, not the timer or its bell. */ }
    LaunchedEffect(uiState.isInActiveMeditation) {
        if (uiState.isInActiveMeditation && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            val preferences = context.getSharedPreferences("timer_permissions", Context.MODE_PRIVATE)
            if (!preferences.getBoolean("asked_notifications", false)) {
                preferences.edit().putBoolean("asked_notifications", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val importSuccessMsg = stringResource(R.string.audio_import_success)
    val importErrorMsg = stringResource(R.string.audio_import_error)

    val audioDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            zenViewModel.importUserAudio(
                uri = uri,
                category = pendingImportCategory,
                successMsg = importSuccessMsg,
                errorMsg = importErrorMsg
            )
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            activeToast = msg
            zenViewModel.clearSnackbar()
            delay(2200L)
            if (activeToast == msg) {
                activeToast = null
            }
        }
    }

    ZenMeditationTheme(themeMode = uiState.preferences.themeMode) {
        val palette = ZenTheme.palette

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas)
        ) {
            AnimatedContent(
                targetState = uiState.phase != SessionPhase.Idle,
                transitionSpec = {
                    fadeIn(ZenMotion.ceremonyTween()) togetherWith fadeOut(ZenMotion.continuityTween())
                },
                label = "session_spatial_transition"
            ) { inSessionOverlay ->
                if (inSessionOverlay) {
                    ActiveMeditationScreen(
                        uiState = uiState,
                        onTogglePauseResume = zenViewModel::togglePauseResume,
                        onFinishEarly = zenViewModel::finishEarly,
                        onDiscardSession = zenViewModel::discardActiveSession,
                        onToggleBreathGuide = zenViewModel::setShowBreathingGuide,
                        onBellVolumeChange = zenViewModel::setBellVolume,
                        onAmbientVolumeChange = zenViewModel::setAmbientVolume,
                        onSaveCompletedSession = zenViewModel::saveCompletedSessionAndReset,
                        onDismissCompleted = zenViewModel::dismissCompletedWithoutSaving
                    )
                } else {
                    val launchAudioPicker: (AudioCategory, BellRole?) -> Unit = { category, bellRole ->
                        pendingImportCategory = category
                        if (bellRole != null) {
                            zenViewModel.setPendingBellImportRole(bellRole)
                        }
                        audioDocumentLauncher.launch(arrayOf("audio/*"))
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useWideRail = maxWidth >= 600.dp

                        if (useWideRail) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                            ) {
                                MinimalSideRail(
                                    currentDestination = currentDestination,
                                    onSelect = { dest ->
                                        zenViewModel.stopPreviewSound()
                                        showPreferencesSheet = false
                                        currentDestination = dest
                                    },
                                    onOpenPreferences = {
                                        currentDestination = ZenDestination.JOURNAL
                                        showPreferencesSheet = true
                                    }
                                )

                                Box(modifier = Modifier.weight(1f)) {
                                    DestinationStage(
                                        destination = currentDestination,
                                        uiState = uiState,
                                        viewModel = zenViewModel,
                                        showPreferencesSheet = showPreferencesSheet,
                                        onDismissPreferencesSheet = { showPreferencesSheet = false },
                                        onNavigateToHall = {
                                            showPreferencesSheet = false
                                            currentDestination = ZenDestination.HALL
                                        },
                                        onRequestImportAudio = launchAudioPicker
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                            ) {
                                CenteredTwoPageTopBar(
                                    currentDestination = currentDestination,
                                    onSelectDestination = { dest ->
                                        zenViewModel.stopPreviewSound()
                                        if (dest != ZenDestination.JOURNAL) {
                                            showPreferencesSheet = false
                                        }
                                        currentDestination = dest
                                    },
                                    onOpenPreferences = { showPreferencesSheet = true }
                                )

                                DestinationStage(
                                    destination = currentDestination,
                                    uiState = uiState,
                                    viewModel = zenViewModel,
                                    showPreferencesSheet = showPreferencesSheet,
                                    onDismissPreferencesSheet = { showPreferencesSheet = false },
                                    onNavigateToHall = {
                                        showPreferencesSheet = false
                                        currentDestination = ZenDestination.HALL
                                    },
                                    onRequestImportAudio = launchAudioPicker,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isInActiveMeditation && exactAlarmMissing) {
                androidx.compose.material3.Surface(
                    modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    tonalElevation = 3.dp
                ) {
                    if (Build.VERSION.SDK_INT in 31..32) {
                        androidx.compose.material3.TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")))
                            }
                        }) { Text(stringResource(R.string.timer_exact_alarm_settings)) }
                    } else {
                        Text(stringResource(R.string.timer_exact_alarm_unavailable), Modifier.padding(12.dp))
                    }
                }
            }

            // Quiet floating glass toast
            AnimatedVisibility(
                visible = activeToast != null,
                enter = slideInVertically(tween(220)) { -it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 12.dp)
            ) {
                activeToast?.let { text ->
                    Box(
                        modifier = Modifier
                            .shadow(
                                elevation = if (palette.isDark) 0.dp else 4.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.08f)
                            )
                            .clip(CircleShape)
                            .background(palette.glassSurface)
                            .border(1.dp, palette.glassBorder, CircleShape)
                            .padding(horizontal = 20.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.text
                        )
                    }
                }
            }
        }
    }
}

/**
 * Centrally-aligned Two-Page Top Navigation (`中轴对称顶部导航：静坐 · 记录`).
 * `静坐` and `记录` sit dead-center on the vertical optical axis above the Zen Ensō,
 * while the subtle `偏好` trigger floats independently on the right edge without shifting center alignment.
 */
@Composable
private fun CenteredTwoPageTopBar(
    currentDestination: ZenDestination,
    onSelectDestination: (ZenDestination) -> Unit,
    onOpenPreferences: () -> Unit
) {
    val palette = ZenTheme.palette
    val tabSlotWidth = 68.dp
    val tabGap = 24.dp
    val indicatorWidth = 14.dp
    val selectedIndex = ZenDestination.entries.indexOf(currentDestination).coerceAtLeast(0)
    val indicatorOffset by animateDpAsState(
        targetValue = (tabSlotWidth + tabGap) * selectedIndex + (tabSlotWidth - indicatorWidth) / 2f,
        animationSpec = ZenMotion.pillSlideSpring,
        label = "centered_top_tab_indicator"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ZenSpacing.topBarHeight)
            .padding(horizontal = ZenSpacing.pageHorizontal)
    ) {
        // Dead-center axial tab group
        Box(modifier = Modifier.align(Alignment.Center)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(tabGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenDestination.entries.forEach { dest ->
                    val selected = dest == currentDestination
                    val textColor by animateColorAsState(
                        targetValue = if (selected) palette.text else palette.textMuted.copy(alpha = 0.58f),
                        animationSpec = ZenMotion.microTween(),
                        label = "top_tab_text_color"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(tabSlotWidth)
                            .minimumInteractiveComponentSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectDestination(dest) }
                            )
                            .testTag(dest.navTestTag)
                    ) {
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = textColor
                        )
                    }
                }
            }

            // Delicate warm cinnabar/pine ink mark sliding smoothly under the active tab
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = indicatorOffset, y = (-3).dp)
                    .width(indicatorWidth)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }

        // Far-right subtle preferences icon on Records tab without nudging center tabs
        AnimatedVisibility(
            visible = currentDestination == ZenDestination.JOURNAL,
            enter = fadeIn(ZenMotion.microTween()),
            exit = fadeOut(ZenMotion.microTween()),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            ZenSoftIconButton(
                onClick = onOpenPreferences,
                subtle = true,
                size = 36.dp,
                modifier = Modifier.testTag("open_preferences_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.preferences_button_cd),
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MinimalSideRail(
    currentDestination: ZenDestination,
    onSelect: (ZenDestination) -> Unit,
    onOpenPreferences: () -> Unit
) {
    val palette = ZenTheme.palette
    Column(
        modifier = Modifier
            .width(120.dp)
            .fillMaxHeight()
            .background(palette.rail)
            .padding(horizontal = 12.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenDestination.entries.forEach { dest ->
                val selected = dest == currentDestination
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(ZenRadius.field)
                        .background(if (selected) palette.surfaceSubtle else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(dest) }
                        )
                        .padding(horizontal = 12.dp)
                        .testTag(dest.navTestTag)
                ) {
                    Text(
                        text = stringResource(dest.labelRes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (selected) palette.text else palette.textMuted
                    )
                }
            }
        }

        ZenSoftIconButton(
            onClick = onOpenPreferences,
            subtle = true,
            size = 38.dp,
            modifier = Modifier.testTag("open_preferences_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = stringResource(R.string.preferences_button_cd),
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DestinationStage(
    destination: ZenDestination,
    uiState: ZenUiState,
    viewModel: ZenViewModel,
    showPreferencesSheet: Boolean,
    onDismissPreferencesSheet: () -> Unit,
    onNavigateToHall: () -> Unit,
    onRequestImportAudio: (AudioCategory, BellRole?) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            (slideInHorizontally(ZenMotion.continuityTween()) { if (forward) it / 18 else -it / 18 } +
                fadeIn(ZenMotion.continuityTween())) togetherWith
                (slideOutHorizontally(ZenMotion.microTween()) { if (forward) -it / 20 else it / 20 } +
                    fadeOut(ZenMotion.microTween()))
        },
        label = "tab_directional_stage",
        modifier = modifier
    ) { dest ->
        when (dest) {
            ZenDestination.HALL -> {
                ZenHallScreen(
                    uiState = uiState,
                    onSelectTimerMode = viewModel::setTimerMode,
                    onSelectTargetMinutes = viewModel::setTargetMinutes,
                    onSelectPrepSeconds = viewModel::setPrepSeconds,
                    onSelectIntervalMinutes = viewModel::setIntervalMinutes,
                    onSelectBellSoundForRole = viewModel::selectBellSoundForRole,
                    onSelectAmbientSound = viewModel::selectAmbientSound,
                    onToggleLoopAmbient = viewModel::setLoopAmbient,
                    onRequestImportAudio = onRequestImportAudio,
                    onTogglePreviewSound = viewModel::togglePreviewSound,
                    onStopPreview = viewModel::stopPreviewSound,
                    onRenameAudio = viewModel::renameImportedAudio,
                    onDeleteAudio = viewModel::deleteImportedAudio,
                    onStartMeditation = viewModel::startMeditation
                )
            }

            ZenDestination.JOURNAL -> {
                JournalSettingsScreen(
                    uiState = uiState,
                    showPreferencesSheet = showPreferencesSheet,
                    onDismissPreferencesSheet = onDismissPreferencesSheet,
                    onNavigateBackToHall = onNavigateToHall,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onToggleBuddhistCalendar = viewModel::setShowBuddhistCalendar,
                    onToggleBreathGuide = viewModel::setShowBreathingGuide,
                    onToggleKeepScreenOn = viewModel::setKeepScreenOn,
                    onBellVolumeChange = viewModel::setBellVolume,
                    onAmbientVolumeChange = viewModel::setAmbientVolume,
                    onAddCalendarReflection = viewModel::addCalendarReflection,
                    onUpdateSessionNote = viewModel::updateSessionNote,
                    onDeleteSession = viewModel::deleteHistorySession
                )
            }
        }
    }
}
