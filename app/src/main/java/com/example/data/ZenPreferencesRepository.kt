package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zenDataStore: DataStore<Preferences> by preferencesDataStore(name = "zen_preferences")

class ZenPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOW_BUDDHIST_CALENDAR = booleanPreferencesKey("show_buddhist_calendar")
        val SHOW_BREATH_GUIDE = booleanPreferencesKey("show_breath_guide")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val BELL_VOLUME = floatPreferencesKey("bell_volume")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TARGET_MINUTES = intPreferencesKey("target_minutes")
        val PREP_SECONDS = intPreferencesKey("prep_seconds")
        val INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
        val START_BELL_SOUND_ID = stringPreferencesKey("start_bell_sound_id")
        val END_BELL_SOUND_ID = stringPreferencesKey("end_bell_sound_id")
        val AMBIENT_SOUND_ID = stringPreferencesKey("ambient_sound_id")
        val LOOP_AMBIENT = booleanPreferencesKey("loop_ambient")
    }

    val preferencesFlow: Flow<ZenPreferences> = context.zenDataStore.data.map { prefs ->
        val theme = ThemeMode.fromStored(prefs[Keys.THEME_MODE])

        val mode = prefs[Keys.TIMER_MODE]?.let {
            runCatching { TimerMode.valueOf(it) }.getOrNull()
        } ?: TimerMode.COUNTDOWN

        val rawAmbient = prefs[Keys.AMBIENT_SOUND_ID] ?: BuiltInSounds.ID_MUTE
        val sanitizedAmbient = if (rawAmbient.startsWith("builtin_")) {
            BuiltInSounds.ID_MUTE
        } else {
            rawAmbient
        }

        ZenPreferences(
            themeMode = theme,
            showBuddhistCalendar = prefs[Keys.SHOW_BUDDHIST_CALENDAR] ?: true,
            showBreathingGuide = prefs[Keys.SHOW_BREATH_GUIDE] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            bellVolume = (prefs[Keys.BELL_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            ambientVolume = (prefs[Keys.AMBIENT_VOLUME] ?: 0.70f).coerceIn(0f, 1f),
            timerMode = mode,
            targetMinutes = (prefs[Keys.TARGET_MINUTES] ?: 25).coerceIn(1, 180),
            prepSeconds = prefs[Keys.PREP_SECONDS] ?: 10,
            intervalMinutes = prefs[Keys.INTERVAL_MINUTES] ?: 0,
            startBellSoundId = prefs[Keys.START_BELL_SOUND_ID] ?: BuiltInSounds.ID_WOODEN_FISH_3,
            endBellSoundId = prefs[Keys.END_BELL_SOUND_ID] ?: BuiltInSounds.ID_YINQING,
            ambientSoundId = sanitizedAmbient,
            loopAmbient = prefs[Keys.LOOP_AMBIENT] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.zenDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setShowBuddhistCalendar(enabled: Boolean) {
        context.zenDataStore.edit { it[Keys.SHOW_BUDDHIST_CALENDAR] = enabled }
    }

    suspend fun setShowBreathingGuide(enabled: Boolean) {
        context.zenDataStore.edit { it[Keys.SHOW_BREATH_GUIDE] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.zenDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setBellVolume(volume: Float) {
        context.zenDataStore.edit { it[Keys.BELL_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAmbientVolume(volume: Float) {
        context.zenDataStore.edit { it[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun updateTimerConfig(
        timerMode: TimerMode? = null,
        targetMinutes: Int? = null,
        prepSeconds: Int? = null,
        intervalMinutes: Int? = null,
        startBellSoundId: String? = null,
        endBellSoundId: String? = null,
        ambientSoundId: String? = null,
        loopAmbient: Boolean? = null
    ) {
        context.zenDataStore.edit { prefs ->
            timerMode?.let { prefs[Keys.TIMER_MODE] = it.name }
            targetMinutes?.let { prefs[Keys.TARGET_MINUTES] = it.coerceIn(1, 180) }
            prepSeconds?.let { prefs[Keys.PREP_SECONDS] = it.coerceIn(0, 60) }
            intervalMinutes?.let { prefs[Keys.INTERVAL_MINUTES] = it.coerceIn(0, 120) }
            startBellSoundId?.let { prefs[Keys.START_BELL_SOUND_ID] = it }
            endBellSoundId?.let { prefs[Keys.END_BELL_SOUND_ID] = it }
            ambientSoundId?.let { prefs[Keys.AMBIENT_SOUND_ID] = it }
            loopAmbient?.let { prefs[Keys.LOOP_AMBIENT] = it }
        }
    }
}
