package com.example.audio

import android.content.Context
import android.util.AtomicFile
import com.example.R
import com.example.data.BuiltInSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Installs recorded wooden-fish cues and generates the remaining instrument WAV files.
 */
class ZenAudioSynthesizer(private val context: Context) {

    private val sampleRate = 22050
    private val outputDir: File
        get() = File(context.filesDir, "builtin_audio").apply { mkdirs() }

    fun getBuiltInFilePath(soundId: String): String? {
        return when (soundId) {
            BuiltInSounds.ID_WOODEN_FISH_3 -> File(outputDir, "wooden_fish_three_recorded_v1.ogg").absolutePath
            BuiltInSounds.ID_WOODEN_FISH_1 -> File(outputDir, "wooden_fish_single_recorded_v1.ogg").absolutePath
            BuiltInSounds.ID_YINQING -> File(outputDir, "yinqing_chime_v2.wav").absolutePath
            BuiltInSounds.ID_SINGING_BOWL -> File(outputDir, "singing_bowl.wav").absolutePath
            BuiltInSounds.ID_TEMPLE_BELL -> File(outputDir, "temple_bell.wav").absolutePath
            else -> null
        }
    }

    suspend fun ensureBuiltInSoundsReady() = withContext(Dispatchers.IO) {
        installRecording(BuiltInSounds.ID_WOODEN_FISH_3, R.raw.wooden_fish_three)
        installRecording(BuiltInSounds.ID_WOODEN_FISH_1, R.raw.wooden_fish_single)

        val yinqingFile = File(outputDir, "yinqing_chime_v2.wav")
        if (!yinqingFile.exists() || yinqingFile.length() < 1024L) {
            writeWav(yinqingFile, generateYinqingSamples())
        }

        val bowlFile = File(outputDir, "singing_bowl.wav")
        if (!bowlFile.exists() || bowlFile.length() < 1024L) {
            writeWav(bowlFile, generateSingingBowlSamples())
        }

        val bellFile = File(outputDir, "temple_bell.wav")
        if (!bellFile.exists() || bellFile.length() < 1024L) {
            writeWav(bellFile, generateTempleBellSamples())
        }
    }

    private fun installRecording(id: String, resource: Int) {
        val file = File(requireNotNull(getBuiltInFilePath(id)))
        if (file.length() >= 1024L) return
        val atomicFile = AtomicFile(file)
        val stream = atomicFile.startWrite()
        try {
            context.resources.openRawResource(resource).use { it.copyTo(stream) }
            atomicFile.finishWrite(stream)
        } catch (failure: Exception) {
            atomicFile.failWrite(stream)
            throw failure
        }
    }

    /**
     * Clear, luminous hand chime (`引磬 · 开静`):
     * Bright silver-bronze cup chime (`D6 ~1174.7 Hz`) with delicate natural shimmer and pure long decay.
     */
    private fun generateYinqingSamples(): ShortArray {
        val durationSec = 3.8
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val attack = if (t < 0.0045) (t / 0.0045) else 1.0

            val d6 = sin(2.0 * PI * 1174.66 * t) * exp(-t * 0.86) * 0.48
            val d6Shimmer = sin(2.0 * PI * 1177.15 * t) * exp(-t * 0.94) * 0.22
            val bellMode2 = sin(2.0 * PI * 3135.96 * t) * exp(-t * 1.85) * 0.15
            val bellSparkle = sin(2.0 * PI * 4698.63 * t) * exp(-t * 3.20) * 0.08
            val strikerPing = sin(2.0 * PI * 5873.0 * t) * exp(-t * 28.0) * 0.05
            val tailFade = if (t > durationSec - 0.30) ((durationSec - t) / 0.30).coerceIn(0.0, 1.0) else 1.0

            val value = (d6 + d6Shimmer + bellMode2 + bellSparkle + strikerPing) * attack * tailFade
            samples[i] = (value.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun generateSingingBowlSamples(): ShortArray {
        val durationSec = 4.4
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val attack = if (t < 0.025) (t / 0.025) else 1.0
            val shimmer = 0.88 + 0.12 * sin(2.0 * PI * 1.8 * t)

            val f1 = sin(2.0 * PI * 256.0 * t) * exp(-t * 0.65) * 0.52
            val f2 = sin(2.0 * PI * 257.6 * t) * exp(-t * 0.68) * 0.22
            val f3 = sin(2.0 * PI * 712.0 * t) * exp(-t * 1.15) * 0.16
            val f4 = sin(2.0 * PI * 1318.0 * t) * exp(-t * 1.95) * 0.08
            val tailFade = if (t > durationSec - 0.3) ((durationSec - t) / 0.3).coerceIn(0.0, 1.0) else 1.0

            val value = (f1 + f2 + f3 + f4) * attack * shimmer * tailFade
            samples[i] = (value.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun generateTempleBellSamples(): ShortArray {
        val durationSec = 5.0
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val attack = if (t < 0.018) (t / 0.018) else 1.0
            val undulation = 0.90 + 0.10 * sin(2.0 * PI * 0.95 * t)

            val lowHum = sin(2.0 * PI * 146.8 * t) * exp(-t * 0.52) * 0.48
            val octave = sin(2.0 * PI * 293.6 * t) * exp(-t * 0.78) * 0.26
            val fifth = sin(2.0 * PI * 441.2 * t) * exp(-t * 1.10) * 0.14
            val bronzeStrike = sin(2.0 * PI * 740.0 * t) * exp(-t * 2.60) * 0.10
            val tailFade = if (t > durationSec - 0.35) ((durationSec - t) / 0.35).coerceIn(0.0, 1.0) else 1.0

            val value = (lowHum + octave + fifth + bronzeStrike) * attack * undulation * tailFade
            samples[i] = (value.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun writeWav(targetFile: File, pcmData: ShortArray) {
        val byteRate = sampleRate * 2
        val dataSize = pcmData.size * 2
        val totalDataLen = 36 + dataSize

        BufferedOutputStream(FileOutputStream(targetFile)).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1)
                putShort(1)
                putInt(sampleRate)
                putInt(byteRate)
                putShort(2)
                putShort(16)
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            out.write(header.array())

            val buffer = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
            for (sample in pcmData) {
                if (buffer.remaining() < 2) {
                    out.write(buffer.array(), 0, buffer.position())
                    buffer.clear()
                }
                buffer.putShort(sample)
            }
            if (buffer.position() > 0) {
                out.write(buffer.array(), 0, buffer.position())
            }
            out.flush()
        }
    }
}
