package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ui.theme.ThemeMode

enum class AudioCategory {
    AMBIENT_GUIDED,
    BELL_CHIME
}

enum class BellRole {
    START_SIT,
    END_SIT
}

enum class TimerMode {
    COUNTDOWN,
    STOPWATCH
}

@Entity(tableName = "audio_tracks")
data class AudioTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val localFilePath: String,
    val durationMs: Long,
    val addedAt: Long = System.currentTimeMillis()
) {
    val audioCategory: AudioCategory
        get() = runCatching { AudioCategory.valueOf(category) }.getOrDefault(AudioCategory.AMBIENT_GUIDED)
}

@Entity(tableName = "meditation_presets")
data class MeditationPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val timerMode: String,
    val targetMinutes: Int,
    val prepSeconds: Int,
    val intervalMinutes: Int,
    val bellSoundId: String,
    val ambientSoundId: String,
    val loopAmbient: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "meditation_sessions")
data class MeditationSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val completedAt: Long = System.currentTimeMillis(),
    val durationSeconds: Int,
    val timerMode: String,
    val ambientName: String,
    val note: String = ""
) {
    val isPureNote: Boolean
        get() = durationSeconds <= 0 || timerMode == "NOTE"

    val mode: TimerMode
        get() = runCatching { TimerMode.valueOf(timerMode) }.getOrDefault(TimerMode.COUNTDOWN)
}

data class SoundOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: AudioCategory,
    val isBuiltIn: Boolean,
    val filePath: String?,
    val durationMs: Long = 0L
)

object BuiltInSounds {
    const val ID_MUTE = "sound_mute"
    const val ID_WOODEN_FISH_3 = "builtin_wooden_fish_3"
    const val ID_YINQING = "builtin_yinqing"
    const val ID_WOODEN_FISH_1 = "builtin_wooden_fish_1"
    const val ID_SINGING_BOWL = "builtin_singing_bowl"
    const val ID_TEMPLE_BELL = "builtin_temple_bell"
}

data class ZenPreferences(
    val themeMode: ThemeMode = ThemeMode.EMBER,
    val showBuddhistCalendar: Boolean = true,
    val showBreathingGuide: Boolean = true,
    val keepScreenOn: Boolean = true,
    val bellVolume: Float = 0.85f,
    val ambientVolume: Float = 0.70f,
    val timerMode: TimerMode = TimerMode.COUNTDOWN,
    val targetMinutes: Int = 25,
    val prepSeconds: Int = 10,
    val intervalMinutes: Int = 0,
    val startBellSoundId: String = BuiltInSounds.ID_WOODEN_FISH_3,
    val endBellSoundId: String = BuiltInSounds.ID_YINQING,
    val ambientSoundId: String = BuiltInSounds.ID_MUTE,
    val loopAmbient: Boolean = false
)

data class JournalStats(
    val totalMinutes: Int = 0,
    val totalSessions: Int = 0,
    val currentStreakDays: Int = 0
)
