package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The renderer only accepts text meant for the exported image, never a session or journal entry. */
internal data class PracticeShareCard(val appName: String, val date: String, val duration: String)

internal fun renderPracticeShareCard(card: PracticeShareCard): Bitmap =
    Bitmap.createBitmap(960, 1200, Bitmap.Config.ARGB_8888).apply {
        val canvas = Canvas(this)
        canvas.drawColor(0xFFF5F0E6.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

        fun text(value: String, baseline: Float, size: Float, color: Int, face: Typeface) {
            paint.style = Paint.Style.FILL
            paint.color = color
            paint.typeface = face
            paint.textSize = size
            val longest = paint.measureText(value)
            if (longest > 698f) paint.textSize = size * 698f / longest
            canvas.drawText(value, 480f, baseline, paint)
        }

        val ink = 0xFF29392F.toInt()
        val muted = 0xFF59625A.toInt()
        val serif = Typeface.create("serif", Typeface.NORMAL)
        // A faint wash lets the paper read as a landscape without competing with the timer.
        val hills = Path().apply {
            moveTo(0f, 880f)
            cubicTo(126f, 851f, 222f, 846f, 347f, 898f)
            cubicTo(463f, 946f, 575f, 925f, 680f, 864f)
            cubicTo(785f, 803f, 863f, 804f, 960f, 841f)
            lineTo(960f, 1120f)
            lineTo(0f, 1120f)
            close()
        }
        paint.shader = LinearGradient(
            0f, 830f, 0f, 1060f, 0x17859482, 0x00859482, Shader.TileMode.CLAMP
        )
        canvas.drawPath(hills, paint)
        paint.shader = null
        paint.color = 0xFFCCD0C1.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawCircle(480f, 570f, 256f, paint)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF859482.toInt()
        canvas.drawCircle(480f, 314f, 5f, paint)
        text(card.appName, 222f, 34f, ink, serif)
        text(card.duration, 609f, 92f, ink, serif)
        text(card.date, 938f, 32f, muted, serif)
    }

internal fun createPracticeShareIntent(context: Context, bitmap: Bitmap): Intent {
    val folder = File(context.cacheDir, "practice-share")
    if (!folder.isDirectory && !folder.mkdirs() && !folder.isDirectory) {
        throw IOException("Share directory could not be created")
    }
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    folder.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }

    val file = File.createTempFile("practice-", ".png", folder)
    var completed = false
    try {
        file.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                throw IOException("Share image could not be written")
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.practice-share", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, "禅修时长", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(share, null).also { completed = true }
    } finally {
        if (!completed) file.delete()
    }
}

@Composable
internal fun PracticeSharePreview(card: PracticeShareCard, onDismiss: () -> Unit) {
    val bitmap = remember(card) { renderPracticeShareCard(card) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val accessiblePreview = stringResource(R.string.journal_share_description, card.date, card.duration)
    AlertDialog(
        modifier = Modifier.testTag("practice_share_preview"),
        onDismissRequest = { if (!preparing) onDismiss() },
        title = { Text(stringResource(R.string.journal_share_preview)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = accessiblePreview,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f)
                )
                if (failed) Text(stringResource(R.string.journal_share_error))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !preparing,
                modifier = Modifier.testTag("practice_share_cancel")
            ) { Text(stringResource(R.string.action_cancel)) }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!preparing) {
                        preparing = true
                        failed = false
                        scope.launch {
                            try {
                                val chooser = withContext(Dispatchers.IO) {
                                    createPracticeShareIntent(context.applicationContext, bitmap)
                                }
                                context.startActivity(chooser)
                                onDismiss()
                            } catch (_: IOException) {
                                failed = true
                            } catch (_: ActivityNotFoundException) {
                                failed = true
                            } catch (_: IllegalArgumentException) {
                                failed = true
                            } catch (_: SecurityException) {
                                failed = true
                            } finally {
                                preparing = false
                            }
                        }
                    }
                },
                enabled = !preparing,
                modifier = Modifier.testTag("practice_share_confirm")
            ) { Text(stringResource(R.string.journal_share_image)) }
        }
    )
}
