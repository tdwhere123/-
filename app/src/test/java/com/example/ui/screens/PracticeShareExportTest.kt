package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PracticeShareExportTest {
    @Test
    fun `chooser carries exactly the rendered PNG with read-only access`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bitmap = renderPracticeShareCard(PracticeShareCard("禅修计时", "2024 年 2 月 29 日", "47 分钟"))

        val chooser = createPracticeShareIntent(context, bitmap)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val share = requireNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        val uri = requireNotNull(share.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))

        try {
            assertEquals(Intent.ACTION_SEND, share.action)
            assertEquals("image/png", share.type)
            assertEquals("image/png", context.contentResolver.getType(uri))
            assertEquals("content", uri.scheme)
            assertEquals("${context.packageName}.practice-share", uri.authority)
            assertEquals("practice_share", uri.pathSegments.first())
            assertEquals(uri, share.clipData?.getItemAt(0)?.uri)
            assertTrue(share.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertFalse(share.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)

            val exported = requireNotNull(context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            })
            assertEquals(960, exported.width)
            assertEquals(1200, exported.height)
            assertTrue(exported.sameAs(bitmap))
            assertTrue((315..825 step 5).any { y -> exported.getPixel(480, y) != exported.getPixel(0, 0) })
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }
}
