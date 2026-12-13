package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ZenDao {
    @Query("SELECT * FROM audio_tracks ORDER BY addedAt DESC")
    fun observeAllAudioTracks(): Flow<List<AudioTrackEntity>>

    @Query("SELECT * FROM audio_tracks WHERE id = :id LIMIT 1")
    suspend fun getAudioTrackById(id: String): AudioTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioTrack(track: AudioTrackEntity)

    @Query("UPDATE audio_tracks SET title = :newTitle WHERE id = :id")
    suspend fun updateAudioTrackTitle(id: String, newTitle: String)

    @Query("DELETE FROM audio_tracks WHERE id = :id")
    suspend fun deleteAudioTrackById(id: String)

    @Query("SELECT * FROM meditation_presets ORDER BY createdAt ASC")
    fun observeAllPresets(): Flow<List<MeditationPresetEntity>>

    @Query("SELECT COUNT(*) FROM meditation_presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: MeditationPresetEntity): Long

    @Query("DELETE FROM meditation_presets WHERE id = :id")
    suspend fun deletePresetById(id: Long)

    @Query(
        "UPDATE meditation_presets SET bellSoundId = :fallbackBellId WHERE bellSoundId = :deletedSoundId"
    )
    suspend fun resetPresetsUsingBell(deletedSoundId: String, fallbackBellId: String)

    @Query(
        "UPDATE meditation_presets SET ambientSoundId = :fallbackAmbientId WHERE ambientSoundId = :deletedSoundId"
    )
    suspend fun resetPresetsUsingAmbient(deletedSoundId: String, fallbackAmbientId: String)

    @Query("SELECT * FROM meditation_sessions ORDER BY completedAt DESC")
    fun observeAllSessions(): Flow<List<MeditationSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: MeditationSessionEntity): Long

    @Query("UPDATE meditation_sessions SET note = :note WHERE id = :id")
    suspend fun updateSessionNote(id: Long, note: String)

    @Query("DELETE FROM meditation_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)
}

@Database(
    entities = [
        AudioTrackEntity::class,
        MeditationPresetEntity::class,
        MeditationSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZenDatabase : RoomDatabase() {
    abstract fun zenDao(): ZenDao

    companion object {
        @Volatile
        private var INSTANCE: ZenDatabase? = null

        fun getInstance(context: Context): ZenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZenDatabase::class.java,
                    "zen_meditation_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
