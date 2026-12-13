package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.audio.ZenAudioSynthesizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.UUID

class ZenRepository(
    private val context: Context,
    private val dao: ZenDao,
    private val prefsRepo: ZenPreferencesRepository,
    private val synthesizer: ZenAudioSynthesizer
) {

    private val importedDir: File
        get() = File(context.filesDir, "imported_audio").apply { mkdirs() }

    val preferencesFlow: Flow<ZenPreferences> = prefsRepo.preferencesFlow
    val sessionsFlow: Flow<List<MeditationSessionEntity>> = dao.observeAllSessions()
    val importedTracksFlow: Flow<List<AudioTrackEntity>> = dao.observeAllAudioTracks()

    val bellOptionsFlow: Flow<List<SoundOption>> = importedTracksFlow.map { tracks ->
        val builtInBells = listOf(
            SoundOption(
                id = BuiltInSounds.ID_WOODEN_FISH_3,
                title = "木鱼三声",
                subtitle = "传统禅堂止静",
                category = AudioCategory.BELL_CHIME,
                isBuiltIn = true,
                filePath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_WOODEN_FISH_3),
                durationMs = 3450L
            ),
            SoundOption(
                id = BuiltInSounds.ID_YINQING,
                title = "引磬",
                subtitle = "清越下座开静",
                category = AudioCategory.BELL_CHIME,
                isBuiltIn = true,
                filePath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_YINQING),
                durationMs = 3800L
            ),
            SoundOption(
                id = BuiltInSounds.ID_WOODEN_FISH_1,
                title = "木鱼单声",
                subtitle = "温厚木音",
                category = AudioCategory.BELL_CHIME,
                isBuiltIn = true,
                filePath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_WOODEN_FISH_1),
                durationMs = 1050L
            ),
            SoundOption(
                id = BuiltInSounds.ID_SINGING_BOWL,
                title = "颂钵",
                subtitle = "低沉泛音",
                category = AudioCategory.BELL_CHIME,
                isBuiltIn = true,
                filePath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_SINGING_BOWL),
                durationMs = 4400L
            ),
            SoundOption(
                id = BuiltInSounds.ID_TEMPLE_BELL,
                title = "古钟",
                subtitle = "浑厚绵长",
                category = AudioCategory.BELL_CHIME,
                isBuiltIn = true,
                filePath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_TEMPLE_BELL),
                durationMs = 5000L
            ),
            SoundOption(
                id = BuiltInSounds.ID_MUTE,
                title = "无声",
                subtitle = "默照不鸣",
                category = AudioCategory.BELL_CHIME,
                isBuiltIn = true,
                filePath = null,
                durationMs = 0L
            )
        )

        val userBells = tracks
            .filter { it.audioCategory == AudioCategory.BELL_CHIME }
            .map { entity ->
                SoundOption(
                    id = entity.id,
                    title = entity.title,
                    subtitle = formatShortDuration(entity.durationMs),
                    category = AudioCategory.BELL_CHIME,
                    isBuiltIn = false,
                    filePath = entity.localFilePath,
                    durationMs = entity.durationMs
                )
            }

        userBells + builtInBells
    }

    val ambientOptionsFlow: Flow<List<SoundOption>> = importedTracksFlow.map { tracks ->
        val silenceOption = SoundOption(
            id = BuiltInSounds.ID_MUTE,
            title = "无声",
            subtitle = "静默纯修",
            category = AudioCategory.AMBIENT_GUIDED,
            isBuiltIn = true,
            filePath = null,
            durationMs = 0L
        )

        val userAmbients = tracks
            .filter { it.audioCategory == AudioCategory.AMBIENT_GUIDED }
            .map { entity ->
                SoundOption(
                    id = entity.id,
                    title = entity.title,
                    subtitle = formatShortDuration(entity.durationMs),
                    category = AudioCategory.AMBIENT_GUIDED,
                    isBuiltIn = false,
                    filePath = entity.localFilePath,
                    durationMs = entity.durationMs
                )
            }

        listOf(silenceOption) + userAmbients
    }

    val statsFlow: Flow<JournalStats> = sessionsFlow.map { sessions ->
        val sitSessions = sessions.filter { !it.isPureNote }
        val totalSeconds = sitSessions.sumOf { it.durationSeconds }
        val totalMinutes = if (totalSeconds > 0) ((totalSeconds + 30) / 60).coerceAtLeast(1) else 0
        JournalStats(
            totalMinutes = totalMinutes,
            totalSessions = sitSessions.size,
            currentStreakDays = calculateCurrentStreak(sitSessions.map { it.completedAt })
        )
    }

    fun getIntervalChimePath(): String? =
        synthesizer.getBuiltInFilePath(BuiltInSounds.ID_WOODEN_FISH_1)

    suspend fun initializeBuiltInBells() {
        synthesizer.ensureBuiltInSoundsReady()
    }

    suspend fun importAudioFromUri(uri: Uri, category: AudioCategory): Result<AudioTrackEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawDisplayName = queryDisplayName(uri) ?: "自定义音频"
                val baseTitle = rawDisplayName.substringBeforeLast('.').trim().ifEmpty { "自定义音频" }
                val ext = rawDisplayName.substringAfterLast('.', "mp3")
                    .lowercase()
                    .filter { it.isLetterOrDigit() }
                    .take(5)
                    .ifEmpty { "mp3" }

                val id = "user_${UUID.randomUUID()}"
                val destFile = File(importedDir, "$id.$ext")

                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("无法打开所选音频文件")

                inputStream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }

                if (!destFile.exists() || destFile.length() <= 0L) {
                    destFile.delete()
                    throw IllegalArgumentException("所选音频文件为空")
                }

                val durationMs = extractAudioDurationMs(destFile)
                if (durationMs <= 0L) {
                    destFile.delete()
                    throw IllegalArgumentException("不支持的音频格式或文件已损坏")
                }

                val entity = AudioTrackEntity(
                    id = id,
                    title = baseTitle,
                    category = category.name,
                    localFilePath = destFile.absolutePath,
                    durationMs = durationMs
                )
                dao.insertAudioTrack(entity)
                entity
            }
        }

    suspend fun renameAudioTrack(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            dao.updateAudioTrackTitle(id, clean)
        }
    }

    suspend fun deleteAudioTrack(id: String) = withContext(Dispatchers.IO) {
        val existing = dao.getAudioTrackById(id) ?: return@withContext
        runCatching { File(existing.localFilePath).delete() }
        dao.deleteAudioTrackById(id)

        val currentPrefs = prefsRepo.preferencesFlow.first()
        if (currentPrefs.startBellSoundId == id) {
            prefsRepo.updateTimerConfig(startBellSoundId = BuiltInSounds.ID_WOODEN_FISH_3)
        }
        if (currentPrefs.endBellSoundId == id) {
            prefsRepo.updateTimerConfig(endBellSoundId = BuiltInSounds.ID_YINQING)
        }
        if (currentPrefs.ambientSoundId == id) {
            prefsRepo.updateTimerConfig(ambientSoundId = BuiltInSounds.ID_MUTE)
        }
    }

    suspend fun recordSession(
        durationSeconds: Int,
        completedAtMillis: Long,
        timerMode: TimerMode,
        ambientName: String,
        note: String
    ) {
        if (durationSeconds <= 0) return
        dao.insertSession(
            MeditationSessionEntity(
                durationSeconds = durationSeconds,
                completedAt = completedAtMillis,
                timerMode = timerMode.name,
                ambientName = ambientName,
                note = note.trim()
            )
        )
    }

    suspend fun recordCalendarNote(
        completedAtMillis: Long,
        note: String
    ) {
        val trimmed = note.trim()
        if (trimmed.isEmpty()) return
        dao.insertSession(
            MeditationSessionEntity(
                completedAt = completedAtMillis,
                durationSeconds = 0,
                timerMode = "NOTE",
                ambientName = "修习随笔",
                note = trimmed
            )
        )
    }

    suspend fun updateSessionNote(id: Long, note: String) {
        dao.updateSessionNote(id, note.trim())
    }

    suspend fun deleteSession(id: Long) {
        dao.deleteSessionById(id)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun extractAudioDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    companion object {
        fun formatShortDuration(durationMs: Long): String {
            val totalSec = (durationMs / 1000L).coerceAtLeast(1L)
            val min = totalSec / 60L
            val sec = totalSec % 60L
            return if (min > 0) {
                "${min}分${sec.toString().padStart(2, '0')}秒"
            } else {
                "${sec}秒"
            }
        }

        fun calculateCurrentStreak(timestamps: List<Long>, nowMillis: Long = System.currentTimeMillis()): Int {
            if (timestamps.isEmpty()) return 0

            fun toDayEpoch(ms: Long): Int {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = ms
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return (cal.timeInMillis / 86_400_000L).toInt()
            }

            val distinctDays = timestamps.map { toDayEpoch(it) }.distinct().sortedDescending()
            val today = toDayEpoch(nowMillis)

            val firstDay = distinctDays.first()
            if (firstDay < today - 1) return 0

            var streak = 1
            var expectedPrev = firstDay - 1
            for (i in 1 until distinctDays.size) {
                if (distinctDays[i] == expectedPrev) {
                    streak++
                    expectedPrev--
                } else {
                    break
                }
            }
            return streak
        }
    }
}
