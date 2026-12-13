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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
    val previousRecordDay = recordDays.lower(selectedKey)
    val nextRecordDay = recordDays.higher(selectedKey)

    val dailyMinutesByDay = remember(sessionsByDay) {
        sessionsByDay.mapValues { (_, list) ->
            val totalSecs = list.filter { !it.isPureNote }.sumOf { it.durationSeconds }
            if (totalSecs > 0) (totalSecs / 60).coerceAtLeast(1) else 0
        }
    }

    val daysWithWrittenNote = remember(sessionsByDay) {
        sessionsByDay.filterValues { list -> list.any { it.note.isNotBlank() } }.keys
    }

    val todayBannerText = remember(todayKey, zone) {
        BuddhistCalendarHelper.getTodayObservanceBanner(todayKey.year, todayKey.monthZero, todayKey.day)
    }
    val selectedDaySessions = sessionsByDay[selectedKey].orEmpty()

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
                listState.animateScrollToItem(index = 2, scrollOffset = -top)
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .testTag("journal_history")
                .widthIn(max = ZenSpacing.maxContentWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = ZenSpacing.pageHorizontal,
                end = ZenSpacing.pageHorizontal,
                top = 14.dp,
                bottom = 56.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Editorial Metrics Strip + Buddhist Observance Ribbon
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    EditorialMetricsStrip(stats = uiState.stats)
                    if (!showPreferencesSheet && updates.automatic) {
                        (updates.status as? UpdateStatus.Available)?.let { UpdateNotice(it.release) }
                    }

                    if (prefs.showBuddhistCalendar) {
                        Text(
                            text = if (selectedKey == todayKey) todayBannerText else
                                stringResource(R.string.journal_today_banner, todayBannerText),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ZenSerifFamily),
                            color = palette.textMuted,
                            modifier = Modifier.testTag("today_observance_banner")
                        )
                    }
                }
            }

            // 2. Monthly Calendar with a Single Selection Wash and Record Marks
            item {
                BorderlessBuddhistCalendar(
                    todayKey = todayKey,
                    selectedKey = selectedKey,
                    showBuddhistCalendar = prefs.showBuddhistCalendar,
                    dailyMinutesByDay = dailyMinutesByDay,
                    daysWithWrittenNote = daysWithWrittenNote,
                    recordCount = { sessionsByDay[it].orEmpty().size },
                    onPickDate = { showPicker = true },
                    onPreviousMonth = { selectDay(selectedKey.shiftMonth(-1), reveal = false) },
                    onNextMonth = { selectDay(selectedKey.shiftMonth(1), reveal = false) },
                    onJumpToToday = { selectDay(todayKey) },
                    onSelectDay = { selectDay(it) }
                )
            }

            // 3. Selected Date Header + Direct "+ 写随笔" Action into Calendar
            item(key = "day-header") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    AnimatedContent(
                        targetState = selectedKey,
                        transitionSpec = {
                            fadeIn(ZenMotion.continuityTween()) togetherWith fadeOut(ZenMotion.microTween())
                        },
                        label = "selected_day_header_fade"
                    ) { key ->
                        val info = BuddhistCalendarHelper.getDayInfo(key.year, key.monthZero, key.day)
                        val daySecs = sessionsByDay[key].orEmpty()
                            .filter { !it.isPureNote }
                            .sumOf { it.durationSeconds }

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
                                    val dateTitle = if (key.year == todayKey.year) {
                                        "${key.monthZero + 1} 月 ${key.day} 日"
                                    } else {
                                        "${key.year} 年 ${key.monthZero + 1} 月 ${key.day} 日"
                                    }
                                    Text(
                                        text = dateTitle,
                                        modifier = Modifier.testTag("selected_day_title"),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.text
                                    )

                                    if (daySecs > 0) {
                                        Text(
                                            text = formatHumanReadableDuration(daySecs),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = palette.accent,
                                            modifier = Modifier.padding(bottom = 1.dp)
                                        )
                                    }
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

                            if (prefs.showBuddhistCalendar) {
                                Text(
                                    text = info.fullSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (info.holyDayFull != null) palette.accent else palette.textMuted,
                                    modifier = Modifier.testTag("selected_day_buddhist_info")
                                )
                            }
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

            // 4. Selected Day Sessions & Written Reflections List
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
        }
    }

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
private fun EditorialMetricsStrip(stats: JournalStats) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetricItem(
            label = stringResource(R.string.stat_total_minutes),
            value = stats.totalMinutes.toString(),
            unit = stringResource(R.string.unit_minutes),
            modifier = Modifier
                .weight(1f)
                .testTag("stat_total_minutes_card")
        )

        MetricItem(
            label = stringResource(R.string.stat_total_sessions),
            value = stats.totalSessions.toString(),
            unit = stringResource(R.string.unit_sessions),
            alignCenter = true,
            modifier = Modifier
                .weight(1f)
                .testTag("stat_total_sessions_card")
        )

        MetricItem(
            label = stringResource(R.string.stat_current_streak),
            value = stats.currentStreakDays.toString(),
            unit = stringResource(R.string.unit_days),
            accent = stats.currentStreakDays > 0,
            alignEnd = true,
            modifier = Modifier
                .weight(1f)
                .testTag("stat_streak_card")
        )
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    unit: String,
    accent: Boolean = false,
    alignCenter: Boolean = false,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = ZenTheme.palette
    val horizontalAlign = when {
        alignCenter -> Alignment.CenterHorizontally
        alignEnd -> Alignment.End
        else -> Alignment.Start
    }
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlign,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = ZenSerifFamily,
                letterSpacing = 1.sp
            ),
            color = palette.textMuted
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Light,
                    fontSize = 26.sp
                ),
                color = if (accent) palette.accent else palette.text
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun RecordDayLink(previous: Boolean, onClick: () -> Unit) {
    val tint = ZenTheme.palette.accent
    Row(
        modifier = Modifier
            .testTag(if (previous) "previous_record_day" else "next_record_day")
            .clip(ZenRadius.field)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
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
    dailyMinutesByDay: Map<DayKey, Int>,
    daysWithWrittenNote: Set<DayKey>,
    recordCount: (DayKey) -> Int,
    onPickDate: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDay: (DayKey) -> Unit
) {
    val palette = ZenTheme.palette
    val displayedYear = selectedKey.year
    val displayedMonthZero = selectedKey.monthZero
    val weekHeaders = listOf("日", "一", "二", "三", "四", "五", "六")
    val monthSerial = displayedYear * 12 + displayedMonthZero

    val midMonthBuddhistInfo = remember(displayedYear, displayedMonthZero) {
        BuddhistCalendarHelper.getDayInfo(displayedYear, displayedMonthZero, 15)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_calendar_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Month Header + Subtle Directional Arrows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ZenRadius.field)
                    .clickable(onClick = onPickDate)
                    .testTag("calendar_choose_date")
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = "${displayedYear} 年 ${displayedMonthZero + 1} 月",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text,
                    modifier = Modifier.testTag("calendar_month_title")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.journal_choose_date),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp), palette.accent)
                    if (showBuddhistCalendar) {
                        Text(
                            text = "${midMonthBuddhistInfo.ganZhiYear} · ${midMonthBuddhistInfo.lunarMonthLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.padding(start = 8.dp).testTag("calendar_buddhist_header")
                        )
                    }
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

        // Weekday Header Row
        Row(modifier = Modifier.fillMaxWidth()) {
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

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (rowIdx in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (colIdx in 0 until 7) {
                            val slot = rowIdx * 7 + colIdx
                            val dayNumber = slot - firstDayOffset + 1
                            if (dayNumber in 1..daysInMonth) {
                                val cellKey = DayKey(yr, moZero, dayNumber)
                                val minutes = dailyMinutesByDay[cellKey] ?: 0
                                val hasNote = cellKey in daysWithWrittenNote
                                val isSelected = cellKey == selectedKey
                                val isToday = cellKey == todayKey
                                val info = if (showBuddhistCalendar) dayInfos.getOrNull(dayNumber - 1) else null
                                val selectiveLabel = info?.selectiveCellLabel

                                // Leave the wash exclusively to the selection. A note has a dot;
                                // a longer sit broadens that mark instead of painting a second halo.
                                val markWidth = when {
                                    minutes >= 60 -> 13.dp
                                    minutes >= 30 -> 9.dp
                                    minutes > 0 -> 6.dp
                                    else -> 4.dp
                                }
                                val dateDescription = stringResource(
                                    R.string.journal_date_records, yr, moZero + 1, dayNumber, recordCount(cellKey)
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(ZenRadius.field)
                                        .semantics {
                                            selected = isSelected
                                            contentDescription = dateDescription
                                        }
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onSelectDay(cellKey) }
                                        )
                                        .heightIn(min = 48.dp)
                                        .testTag("calendar_day_$dayNumber")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(36.dp)
                                            .heightIn(min = 36.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) palette.softFillPressed else Color.Transparent)
                                    ) {
                                        Text(
                                            text = dayNumber.toString(),
                                            modifier = Modifier.padding(vertical = 7.dp),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = ZenNumeralFamily,
                                                fontWeight = if (isSelected || isToday || minutes > 0) {
                                                    FontWeight.Medium
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            ),
                                            color = if (isToday) palette.accent else palette.text
                                        )

                                        if (hasNote || minutes > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(bottom = 3.dp)
                                                    .width(markWidth)
                                                    .height(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (hasNote) palette.accent else palette.textMuted)
                                            )
                                        }
                                    }

                                    if (showBuddhistCalendar) {
                                        Box(
                                            modifier = Modifier.heightIn(min = 15.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selectiveLabel != null) {
                                                val isHoly = info.holyDayTwoChar != null
                                                Text(
                                                    text = selectiveLabel,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = ZenSerifFamily,
                                                        fontSize = 10.sp,
                                                        lineHeight = 13.sp,
                                                        fontWeight = if (isHoly) FontWeight.Medium else FontWeight.Normal
                                                    ),
                                                    color = if (isHoly) palette.accent else palette.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Clip
                                                )
                                            }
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
    }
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
