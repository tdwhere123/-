package com.example.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.BuddhistCalendarHelper
import com.example.data.JournalStats
import com.example.data.MeditationSessionEntity
import com.example.data.TimerMode
import com.example.ui.ZenUiState
import com.example.ui.components.ZenMotion
import com.example.ui.components.ZenPebbleSwitch
import com.example.ui.components.ZenSoftButton
import com.example.ui.components.ZenSoftIconButton
import com.example.ui.components.ZenSoftTextField
import com.example.ui.theme.EmberPalette
import com.example.ui.theme.GrovePalette
import com.example.ui.theme.OceanPalette
import com.example.ui.theme.PureDarkPalette
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ZenNumeralFamily
import com.example.ui.theme.ZenRadius
import com.example.ui.theme.ZenSerifFamily
import com.example.ui.theme.ZenSpacing
import com.example.ui.theme.ZenTheme
import kotlinx.coroutines.launch
import com.example.updates.UpdateStatus
import com.example.updates.UpdateViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import java.util.TreeSet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalSettingsScreen(
    uiState: ZenUiState,
    showPreferencesSheet: Boolean,
    onDismissPreferencesSheet: () -> Unit,
    onNavigateBackToHall: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleBuddhistCalendar: (Boolean) -> Unit,
    onToggleBreathGuide: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onBellVolumeChange: (Float) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onAddCalendarReflection: (Int, Int, Int, String) -> Unit,
    onUpdateSessionNote: (Long, String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBackToHall() }

    val updates: UpdateViewModel = viewModel()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updates.onResume() }

    val palette = ZenTheme.palette
    val prefs = uiState.preferences

    var zone by remember { mutableStateOf(TimeZone.getDefault()) }
    var todayKey by remember { mutableStateOf(DayKey.from(GregorianCalendar(zone))) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        zone = TimeZone.getDefault()
        todayKey = DayKey.from(GregorianCalendar(zone))
    }
    var selectedKey by rememberSaveable { mutableStateOf(todayKey) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var isWritingDayNote by rememberSaveable { mutableStateOf(false) }
    var drafts by rememberSaveable { mutableStateOf<Map<DayKey, String>>(emptyMap()) }
    val dayNoteDraft = drafts[selectedKey].orEmpty()
    var editingSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingSessionDraft by rememberSaveable { mutableStateOf("") }

    val sessionsByDay = remember(uiState.sessions, zone) {
        val cal = GregorianCalendar(zone)
        uiState.sessions.groupBy { session ->
            cal.timeInMillis = session.completedAt
            DayKey.from(cal)
        }
    }
    val recordDays = remember(sessionsByDay) { TreeSet(sessionsByDay.keys) }
    val recordCountsByDay = rememberUpdatedState(
        remember(sessionsByDay) { sessionsByDay.mapValues { (_, sessions) -> sessions.size } }
    )
    val previousRecordDay = recordDays.lower(selectedKey)
    val nextRecordDay = recordDays.higher(selectedKey)

    val todayNextObservance = remember(todayKey, zone, prefs.showBuddhistCalendar) {
        if (prefs.showBuddhistCalendar) BuddhistCalendarHelper.getNextObservanceHint(
            todayKey.year, todayKey.monthZero, todayKey.day
        ) else null
    }
    val selectedDaySessions = sessionsByDay[selectedKey].orEmpty()
    val selectedDayPracticeSeconds = selectedDaySessions.sumOf {
        if (it.isPureNote) 0 else it.durationSeconds
    }

    var shareCard by remember { mutableStateOf<PracticeShareCard?>(null) }
    val shareAppName = stringResource(R.string.app_name)
    val selectedShareDate = stringResource(
        R.string.journal_dated_title, selectedKey.year, selectedKey.monthZero + 1, selectedKey.day
    )

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val detailsHeight = with(LocalDensity.current) { 288.dp.roundToPx() }
    fun selectDay(date: DayKey, reveal: Boolean = true) {
        if (date != selectedKey) {
            selectedKey = date
            isWritingDayNote = false
            editingSessionId = null
            editingSessionDraft = ""
        }
        // Leave the month controls in place while paging. For a deliberate selection,
        // reveal the details on short screens without hiding the whole calendar.
        if (reveal) scope.launch {
            withFrameNanos { }
            val layout = listState.layoutInfo
            val top = (layout.viewportEndOffset - detailsHeight).coerceAtLeast(0)
            val header = layout.visibleItemsInfo.firstOrNull { it.key == "day-header" }
            if (header == null || header.offset !in 0..top) {
                listState.animateScrollToItem(index = 1, scrollOffset = -top)
            }
        }
    }

    if (showPicker) {
        val context = LocalContext.current
        DisposableEffect(context) {
            val dialog = DatePickerDialog(
                context,
                { _, year, month, day -> selectDay(DayKey(year, month, day)) },
                selectedKey.year, selectedKey.monthZero, selectedKey.day
            )
            dialog.setOnDismissListener { showPicker = false }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = ZenSpacing.maxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = ZenSpacing.pageHorizontal)
                .padding(top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.journal_selected_practice_label,
                    journalDateTitle(selectedKey, todayKey)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Text(
                text = if (selectedDayPracticeSeconds > 0) {
                    formatHumanReadableDuration(selectedDayPracticeSeconds)
                } else {
                    stringResource(R.string.journal_no_practice_duration)
                },
                style = if (selectedDayPracticeSeconds > 0) {
                    MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
                } else {
                    MaterialTheme.typography.titleMedium
                },
                color = palette.text,
                modifier = Modifier.testTag("selected_day_practice_duration")
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .testTag("journal_history")
                .widthIn(max = ZenSpacing.maxContentWidth)
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                start = ZenSpacing.pageHorizontal,
                end = ZenSpacing.pageHorizontal,
                top = 14.dp,
                bottom = 56.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Keep this item at index 0 even when an update becomes available.
            item(key = "month") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!showPreferencesSheet && updates.automatic) {
                        (updates.status as? UpdateStatus.Available)?.let { UpdateNotice(it.release) }
                    }
                    BorderlessBuddhistCalendar(
                        todayKey = todayKey,
                        selectedKey = selectedKey,
                        showBuddhistCalendar = prefs.showBuddhistCalendar,
                        recordCountsByDay = recordCountsByDay,
                        hasMonthRecords = recordDays.ceiling(selectedKey.copy(day = 1))?.let {
                            it.year == selectedKey.year && it.monthZero == selectedKey.monthZero
                        } == true,
                        onPickDate = { showPicker = true },
                        onPreviousMonth = { selectDay(selectedKey.shiftMonth(-1), reveal = false) },
                        onNextMonth = { selectDay(selectedKey.shiftMonth(1), reveal = false) },
                        onJumpToToday = { selectDay(todayKey) },
                        onSelectDay = { selectDay(it) }
                    )
                }
            }

            // Show the selected day directly after the month, before long-term stats.
            item(key = "day-header") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    AnimatedContent(
                        targetState = selectedKey,
                        transitionSpec = {
                            fadeIn(ZenMotion.continuityTween()) togetherWith fadeOut(ZenMotion.microTween())
                        },
                        label = "selected_day_header_fade"
                    ) { key ->
                        val info = remember(key, prefs.showBuddhistCalendar) {
                            if (prefs.showBuddhistCalendar) BuddhistCalendarHelper.getDayInfo(
                                key.year, key.monthZero, key.day
                            ) else null
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = journalDateTitle(key, todayKey),
                                        modifier = Modifier.testTag("selected_day_title").semantics { heading() },
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                        color = palette.text
                                    )


                                }

                                ZenSoftButton(
                                    onClick = {
                                        editingSessionId = null
                                        isWritingDayNote = !isWritingDayNote
                                    },
                                    selected = isWritingDayNote,
                                    height = 36.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.testTag("add_calendar_note_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = if (isWritingDayNote) palette.actionFg else palette.text,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_write_calendar_note),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = ZenSerifFamily,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = if (isWritingDayNote) palette.actionFg else palette.text
                                    )
                                }
                            }

                            if (info != null) {
                                val nextHint = todayNextObservance.takeIf { key == todayKey }
                                Text(
                                    text = if (nextHint == null) info.fullSummary else
                                        stringResource(R.string.journal_today_observance, info.fullSummary, nextHint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (info.holyDayFull != null) palette.accent else palette.textMuted,
                                    modifier = Modifier.testTag("selected_day_buddhist_info")
                                )
                            }
                        }
                    }

                    if (selectedDayPracticeSeconds > 0) {
                        ZenSoftButton(
                            onClick = {
                                shareCard = PracticeShareCard(
                                    shareAppName,
                                    selectedShareDate,
                                    formatHumanReadableDuration(selectedDayPracticeSeconds)
                                )
                            },
                            height = 48.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.align(Alignment.End).testTag("share_practice_image")
                        ) {
                            Text(
                                text = stringResource(R.string.journal_share_image),
                                color = palette.accent,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    if (previousRecordDay != null || nextRecordDay != null) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (previousRecordDay != null) {
                                RecordDayLink(previous = true) { selectDay(previousRecordDay) }
                            }
                            Spacer(Modifier.weight(1f))
                            if (nextRecordDay != null) {
                                RecordDayLink(previous = false) { selectDay(nextRecordDay) }
                            }
                        }
                    }

                    // Inline Warm-Paper Calendar Note Composer
                    AnimatedVisibility(
                        visible = isWritingDayNote,
                        enter = ZenMotion.disclosureEnter,
                        exit = ZenMotion.disclosureExit
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ZenRadius.tray)
                                .background(palette.surface)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ZenSoftTextField(
                                value = dayNoteDraft,
                                onValueChange = { drafts = drafts + (selectedKey to it) },
                                placeholder = stringResource(R.string.calendar_note_placeholder),
                                singleLine = false,
                                minLines = 3,
                                modifier = Modifier.testTag("calendar_note_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ZenSoftButton(
                                    onClick = {
                                        isWritingDayNote = false
                                        drafts = drafts - selectedKey
                                    },
                                    height = 34.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_cancel),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textMuted
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                ZenSoftButton(
                                    onClick = {
                                        if (isWritingDayNote && dayNoteDraft.isNotBlank()) {
                                            onAddCalendarReflection(
                                                selectedKey.year,
                                                selectedKey.monthZero,
                                                selectedKey.day,
                                                dayNoteDraft
                                            )
                                            drafts = drafts - selectedKey
                                            isWritingDayNote = false
                                        }
                                    },
                                    selected = dayNoteDraft.isNotBlank(),
                                    height = 34.dp,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier.testTag("save_calendar_note_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_confirm),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (dayNoteDraft.isNotBlank()) palette.actionFg else palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Sessions & Written Reflections
            if (selectedDaySessions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.day_no_sessions),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .testTag("selected_day_empty_card")
                    )
                }
            } else {
                items(selectedDaySessions, key = { it.id }) { session ->
                    SessionHistoryRow(
                        session = session,
                        isEditingNote = editingSessionId == session.id,
                        editDraft = editingSessionDraft,
                        onEditDraftChange = { editingSessionDraft = it },
                        onStartEditNote = {
                            isWritingDayNote = false
                            editingSessionDraft = session.note
                            editingSessionId = if (editingSessionId == session.id) null else session.id
                        },
                        onSaveEditedNote = {
                            onUpdateSessionNote(session.id, editingSessionDraft)
                            editingSessionId = null
                        },
                        onCancelEditNote = {
                            editingSessionId = null
                        },
                        onDelete = { onDeleteSession(session.id) }
                    )
                }
            }

            item(key = "practice-totals") {
                JournalPracticeTotals(uiState.stats)
            }
        }
    }

    shareCard?.let { PracticeSharePreview(it) { shareCard = null } }

    if (showPreferencesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissPreferencesSheet,
            sheetState = sheetState,
            shape = ZenRadius.sheetTop,
            containerColor = palette.surface,
            tonalElevation = 0.dp
        ) {
            PreferencesSheetContent(
                updates = updates,
                themeMode = prefs.themeMode,
                showBuddhistCalendar = prefs.showBuddhistCalendar,
                showBreathingGuide = prefs.showBreathingGuide,
                keepScreenOn = prefs.keepScreenOn,
                bellVolume = prefs.bellVolume,
                ambientVolume = prefs.ambientVolume,
                onSelectThemeMode = onSelectThemeMode,
                onToggleBuddhistCalendar = onToggleBuddhistCalendar,
                onToggleBreathGuide = onToggleBreathGuide,
                onToggleKeepScreenOn = onToggleKeepScreenOn,
                onBellVolumeChange = onBellVolumeChange,
                onAmbientVolumeChange = onAmbientVolumeChange
            )
        }
    }
}

@Composable
private fun JournalPracticeTotals(stats: JournalStats) {
    Text(
        text = stringResource(
            R.string.journal_practice_totals, stats.totalMinutes, stats.totalSessions, stats.currentStreakDays
        ),
        style = MaterialTheme.typography.bodySmall,
        color = ZenTheme.palette.textMuted,
        modifier = Modifier.testTag("journal_stats_summary")
    )
}

@Composable
private fun RecordDayLink(previous: Boolean, onClick: () -> Unit) {
    val tint = ZenTheme.palette.accent
    Row(
        modifier = Modifier
            .testTag(if (previous) "previous_record_day" else "next_record_day")
            .clip(ZenRadius.field)
            .clickable(onClick = onClick, role = Role.Button)
            .heightIn(min = 44.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (previous) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, Modifier.size(16.dp), tint)
        }
        Text(
            text = stringResource(if (previous) R.string.journal_previous_record else R.string.journal_next_record),
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
        if (!previous) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp), tint)
        }
    }
}

@Composable
private fun BorderlessBuddhistCalendar(
    todayKey: DayKey,
    selectedKey: DayKey,
    showBuddhistCalendar: Boolean,
    recordCountsByDay: State<Map<DayKey, Int>>,
    hasMonthRecords: Boolean,
    onPickDate: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDay: (DayKey) -> Unit
) {
    val palette = ZenTheme.palette
    val displayedYear = selectedKey.year
    val displayedMonthZero = selectedKey.monthZero
    val weekHeaders = remember { listOf("日", "一", "二", "三", "四", "五", "六") }
    val monthSerial = displayedYear * 12 + displayedMonthZero

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_calendar_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // The large heading is also the jump-to-date target.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ZenRadius.field)
                    .clickable(onClick = onPickDate, role = Role.Button)
                    .heightIn(min = 48.dp)
                    .testTag("calendar_choose_date")
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.journal_month_title, displayedYear, displayedMonthZero + 1),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, letterSpacing = 0.7.sp),
                    color = palette.text,
                    modifier = Modifier.testTag("calendar_month_title").semantics { heading() }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.journal_choose_date),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp), palette.accent)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedKey != todayKey) {
                    ZenSoftButton(
                        onClick = onJumpToToday,
                        height = 32.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.testTag("calendar_today_button")
                    ) {
                        Text(
                            text = stringResource(R.string.journal_back_to_today),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.text
                        )
                    }
                }

                ZenSoftIconButton(
                    onClick = onPreviousMonth,
                    subtle = true,
                    size = 32.dp,
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.calendar_prev_month_cd),
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                ZenSoftIconButton(
                    onClick = onNextMonth,
                    subtle = true,
                    size = 32.dp,
                    modifier = Modifier.testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.calendar_next_month_cd),
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            weekHeaders.forEach { label ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ZenSerifFamily
                        ),
                        color = palette.textMuted
                    )
                }
            }
        }

        // Animated Month Grid
        AnimatedContent(
            targetState = monthSerial,
            transitionSpec = {
                val next = targetState > initialState
                (slideInHorizontally(ZenMotion.continuityTween()) { if (next) it / 16 else -it / 16 } +
                    fadeIn(ZenMotion.continuityTween())) togetherWith
                    (slideOutHorizontally(ZenMotion.microTween()) { if (next) -it / 18 else it / 18 } +
                        fadeOut(ZenMotion.microTween()))
            },
            label = "calendar_month_slide"
        ) { serial ->
            // The displayed month can stay the same while a record is saved or deleted.
            // Read the current counts inside the animated grid rather than capturing a snapshot.
            val recordCounts = recordCountsByDay.value
            val yr = serial / 12
            val moZero = serial % 12

            val (firstDayOffset, daysInMonth) = remember(yr, moZero) {
                val cal = GregorianCalendar().apply {
                    clear()
                    set(yr, moZero, 1, 12, 0, 0)
                }
                val offset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                offset to maxDay
            }

            val dayInfos = remember(yr, moZero, daysInMonth, showBuddhistCalendar) {
                if (!showBuddhistCalendar) {
                    emptyList()
                } else {
                    (1..daysInMonth).map { d ->
                        BuddhistCalendarHelper.getDayInfo(yr, moZero, d)
                    }
                }
            }

            val totalSlots = firstDayOffset + daysInMonth
            val rowCount = (totalSlots + 6) / 7

            Column(modifier = Modifier.selectableGroup()) {
                for (rowIdx in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (colIdx in 0 until 7) {
                            val slot = rowIdx * 7 + colIdx
                            val dayNumber = slot - firstDayOffset + 1
                            if (dayNumber in 1..daysInMonth) {
                                val cellKey = DayKey(yr, moZero, dayNumber)
                                val isSelected = cellKey == selectedKey
                                val isToday = cellKey == todayKey
                                val info = if (showBuddhistCalendar) dayInfos.getOrNull(dayNumber - 1) else null
                                val selectiveLabel = info?.selectiveCellLabel

                                val count = recordCounts[cellKey] ?: 0
                                val dateLabel = stringResource(
                                    R.string.journal_date_records, yr, moZero + 1, dayNumber, count
                                )
                                val dateDescription = if (isToday) stringResource(
                                    R.string.journal_date_is_today, dateLabel
                                ) else dateLabel
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(ZenRadius.field)
                                        .selectable(
                                            selected = isSelected,
                                            role = Role.RadioButton,
                                            onClick = { onSelectDay(cellKey) }
                                        )
                                        .semantics { contentDescription = dateDescription }
                                        .testTag("calendar_day_$dayNumber")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(34.dp)
                                            .heightIn(min = 33.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) palette.accentSoft else Color.Transparent)
                                    ) {
                                        Text(
                                            text = dayNumber.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = ZenNumeralFamily,
                                                fontWeight = if (isSelected || isToday) FontWeight.Medium
                                                    else FontWeight.Normal
                                            ),
                                            color = if (isToday || isSelected) palette.accent else palette.text
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.heightIn(min = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (count > 0) {
                                            CalendarRecordMark(Modifier.testTag("calendar_record_mark"))
                                        }
                                        if (selectiveLabel != null) {
                                            val isHoly = info.holyDayTwoChar != null
                                            Text(
                                                text = selectiveLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = ZenSerifFamily,
                                                    fontSize = 10.sp,
                                                    lineHeight = 13.sp,
                                                    letterSpacing = 0.sp
                                                ),
                                                color = if (isHoly) palette.accent else palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        if (hasMonthRecords) {
            Row(
                modifier = Modifier.align(Alignment.End),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarRecordMark()
                Text(
                    text = stringResource(R.string.journal_record_mark_legend),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun journalDateTitle(day: DayKey, today: DayKey): String = when {
    day == today -> stringResource(R.string.journal_today_title, day.monthZero + 1, day.day)
    day.year == today.year -> stringResource(R.string.journal_day_title, day.monthZero + 1, day.day)
    else -> stringResource(R.string.journal_dated_title, day.year, day.monthZero + 1, day.day)
}

@Composable
private fun CalendarRecordMark(modifier: Modifier = Modifier) {
    Box(modifier.size(4.dp).clip(CircleShape).background(ZenTheme.palette.accent))
}

@Composable
private fun SessionHistoryRow(
    session: MeditationSessionEntity,
    isEditingNote: Boolean,
    editDraft: String,
    onEditDraftChange: (String) -> Unit,
    onStartEditNote: () -> Unit,
    onSaveEditedNote: () -> Unit,
    onCancelEditNote: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = ZenTheme.palette
    val timeFormatter = remember {
        SimpleDateFormat("HH:mm", Locale.CHINA)
    }
    val formattedTime = remember(session.completedAt) {
        timeFormatter.format(Date(session.completedAt))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZenRadius.tray)
            .background(palette.surface)
            .padding(horizontal = 18.dp, vertical = 15.dp)
            .testTag("session_history_card_${session.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (session.isPureNote) {
                    Text(
                        text = "$formattedTime  ·  ${stringResource(R.string.calendar_note_only_tag)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ZenSerifFamily,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.accent
                    )
                } else {
                    Text(
                        text = formatHumanReadableDuration(session.durationSeconds),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val modeText = if (session.mode == TimerMode.COUNTDOWN) {
                        stringResource(R.string.mode_countdown)
                    } else {
                        stringResource(R.string.mode_stopwatch)
                    }
                    Text(
                        text = "$formattedTime  ·  $modeText  ·  ${session.ambientName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ZenSoftIconButton(
                    onClick = onStartEditNote,
                    subtle = true,
                    size = 32.dp,
                    modifier = Modifier.testTag("edit_session_note_${session.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_edit_note),
                        tint = palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }

                ZenSoftIconButton(
                    onClick = onDelete,
                    subtle = true,
                    size = 32.dp,
                    modifier = Modifier.testTag("delete_session_${session.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.session_delete_cd),
                        tint = palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (isEditingNote) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZenSoftTextField(
                    value = editDraft,
                    onValueChange = onEditDraftChange,
                    placeholder = stringResource(R.string.calendar_note_placeholder),
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.testTag("edit_session_note_input_${session.id}")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenSoftButton(
                        onClick = onCancelEditNote,
                        height = 32.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ZenSoftButton(
                        onClick = onSaveEditedNote,
                        selected = true,
                        height = 32.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.testTag("save_edited_note_${session.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.action_confirm),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.actionFg
                        )
                    }
                }
            }
        } else if (session.note.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ZenRadius.field)
                    .background(palette.canvas)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onStartEditNote
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = session.note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.text
                )
            }
        }
    }
}

@Composable
private fun TimerNotificationPreference() {
    val context = LocalContext.current
    val palette = ZenTheme.palette
    val manager = remember(context) { context.getSystemService(NotificationManager::class.java) }
    val choices = remember(context) { context.getSharedPreferences("timer_permissions", Context.MODE_PRIVATE) }
    var enabled by remember(manager) { mutableStateOf(manager.areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled = manager.areNotificationsEnabled() }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = manager.areNotificationsEnabled()
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(R.string.setting_timer_notification),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text
            )
            Text(
                stringResource(R.string.setting_timer_notification_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        ZenSoftButton(
            onClick = {
                if (Build.VERSION.SDK_INT >= 33 && !enabled &&
                    !choices.getBoolean("asked_notifications", false)
                ) {
                    choices.edit().putBoolean("asked_notifications", true).apply()
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (Build.VERSION.SDK_INT >= 26) {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                } else {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(android.net.Uri.fromParts("package", context.packageName, null)))
                }
            },
            modifier = Modifier.testTag("setting_timer_notification_button")
        ) {
            Text(
                stringResource(if (enabled) R.string.setting_timer_notification_manage
                    else R.string.setting_timer_notification_enable),
                style = MaterialTheme.typography.labelMedium,
                color = palette.text
            )
        }
    }
}

@Composable
private fun PreferencesSheetContent(
    updates: UpdateViewModel,
    themeMode: ThemeMode,
    showBuddhistCalendar: Boolean,
    showBreathingGuide: Boolean,
    keepScreenOn: Boolean,
    bellVolume: Float,
    ambientVolume: Float,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleBuddhistCalendar: (Boolean) -> Unit,
    onToggleBreathGuide: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onBellVolumeChange: (Float) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit
) {
    val palette = ZenTheme.palette

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ZenSpacing.pageHorizontal)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = palette.text
        )

        PreferenceSection(stringResource(R.string.settings_timing)) {
            PreferenceSwitchItem(
                label = stringResource(R.string.setting_breath_guide),
                checked = showBreathingGuide,
                onCheckedChange = onToggleBreathGuide,
                switchTag = "setting_breath_switch"
            )
            PreferenceSwitchItem(
                label = stringResource(R.string.setting_keep_screen_on),
                checked = keepScreenOn,
                onCheckedChange = onToggleKeepScreenOn,
                switchTag = "setting_screen_on_switch"
            )
            TimerNotificationPreference()
            Spacer(Modifier.height(8.dp))
            VolumeSliderRow(
                label = stringResource(R.string.volume_bell_label),
                value = bellVolume,
                onValueChange = onBellVolumeChange,
                sliderTag = "settings_bell_volume_slider"
            )
            VolumeSliderRow(
                label = stringResource(R.string.volume_ambient_label),
                value = ambientVolume,
                onValueChange = onAmbientVolumeChange,
                sliderTag = "settings_ambient_volume_slider"
            )
        }

        PreferenceSection(stringResource(R.string.settings_appearance)) {
            ThemeSwatchRow(currentMode = themeMode, onSelectMode = onSelectThemeMode)
            PreferenceSwitchItem(
                label = stringResource(R.string.setting_buddhist_calendar),
                checked = showBuddhistCalendar,
                onCheckedChange = onToggleBuddhistCalendar,
                switchTag = "setting_buddhist_calendar_switch"
            )
        }

        PreferenceSection(stringResource(R.string.settings_about)) {
            UpdatePreferences(updates)
        }
    }
}

@Composable
private fun PreferenceSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.2.sp),
            color = ZenTheme.palette.accent,
            modifier = Modifier.padding(bottom = 6.dp).semantics { heading() }
        )
        content()
    }
}

private data class SwatchSpec(
    val mode: ThemeMode,
    val labelRes: Int,
    val dotBg: Color,
    val dotAccent: Color,
    val tag: String
)

@Composable
private fun ThemeSwatchRow(
    currentMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    val palette = ZenTheme.palette
    val swatches = listOf(
        SwatchSpec(ThemeMode.EMBER, R.string.theme_ember, EmberPalette.canvas, EmberPalette.accent, "theme_option_ember"),
        SwatchSpec(ThemeMode.GROVE, R.string.theme_grove, GrovePalette.canvas, GrovePalette.accent, "theme_option_grove"),
        SwatchSpec(ThemeMode.OCEAN, R.string.theme_ocean, OceanPalette.canvas, OceanPalette.accent, "theme_option_ocean"),
        SwatchSpec(ThemeMode.DARK, R.string.theme_dark, PureDarkPalette.canvas, PureDarkPalette.accent, "theme_option_dark"),
        SwatchSpec(ThemeMode.SYSTEM, R.string.theme_system, EmberPalette.surfaceSubtle, PureDarkPalette.surface, "theme_option_system")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        swatches.forEach { spec ->
            val isSelected = currentMode == spec.mode
            val bg by animateColorAsState(
                targetValue = if (isSelected) palette.surfaceSubtle else Color.Transparent,
                animationSpec = ZenMotion.microTween(),
                label = "swatch_bg"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(ZenRadius.field)
                    .background(bg)
                    .semantics { selected = isSelected }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelectMode(spec.mode) }
                    )
                    .padding(vertical = 10.dp)
                    .testTag(spec.tag)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(spec.dotBg)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(spec.dotAccent)
                    )
                }

                Text(
                    text = stringResource(spec.labelRes),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = if (isSelected) palette.text else palette.textMuted
                )
            }
        }
    }
}

@Composable
internal fun PreferenceSwitchItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String
) {
    val palette = ZenTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            modifier = Modifier.weight(1f)
        )
        ZenPebbleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag)
        )
    }
}
