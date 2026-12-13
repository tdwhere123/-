package com.example.timer

import android.content.Context
import android.provider.Settings
import android.util.AtomicFile
import android.util.Log
import java.io.File
import com.example.data.TimerMode
import org.json.JSONObject

internal data class ClosingCue(
    val elapsedDeadline: Long,
    val targetSeconds: Int,
    val mode: TimerMode,
    val soundPath: String?,
    val volume: Float,
    val ambientTitle: String,
)

/** Just enough to finish an already scheduled sit after the OS reclaims the process. */
internal class ClosingCueStore(context: Context) {
    private val journal = AtomicFile(File(context.noBackupFilesDir, "closing-cue.json"))
    private val bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private fun read(): ClosingCue? = runCatching {
        val json = JSONObject(journal.readFully().toString(Charsets.UTF_8))
        if (bootCount < 0 || json.getInt("boot") != bootCount) return null
        ClosingCue(json.getLong("deadline"), json.getInt("duration"), TimerMode.valueOf(json.getString("mode")),
            if (json.isNull("sound")) null else json.getString("sound"),
            json.getDouble("volume").toFloat(), json.getString("ambientTitle"))
    }.getOrNull()

    fun active(): ClosingCue? = read()

    fun due(now: Long): ClosingCue? = active()?.takeIf { now >= it.elapsedDeadline }

    fun replace(cue: ClosingCue?) {
        if (cue == null) {
            clear()
            return
        }
        if (bootCount < 0 || active() == cue) return
        val bytes = JSONObject()
            .put("boot", bootCount)
            .put("deadline", cue.elapsedDeadline)
            .put("duration", cue.targetSeconds)
            .put("mode", cue.mode.name)
            .put("sound", cue.soundPath ?: JSONObject.NULL)
            .put("volume", cue.volume.toDouble())
            .put("ambientTitle", cue.ambientTitle).toString().toByteArray(Charsets.UTF_8)
        // Finish the atomic write before installing the independent system alarm.
        runCatching {
            val output = journal.startWrite()
            try {
                output.write(bytes)
                journal.finishWrite(output)
            } catch (e: java.io.IOException) {
                journal.failWrite(output)
                throw e
            }
        }.onFailure { Log.w("ClosingCueStore", "Unable to persist closing cue", it) }
    }

    fun clear() { journal.delete() }
}
