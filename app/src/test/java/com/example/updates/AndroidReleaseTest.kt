package com.example.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class AndroidReleaseTest {
    private fun release(version: String) = """
        {"tag_name":"android-v$version","draft":false,"prerelease":false,
        "published_at":"2026-12-04T06:33:47Z","assets":[{
        "name":"ZenTimer-Android-v$version.apk","size":14327935,"state":"uploaded",
        "browser_download_url":"https://github.com/tdwhere123/zen-timer/releases/download/android-v$version/ZenTimer-Android-v$version.apk"}]}
    """.trimIndent()

    @Test
    fun onlyExactStableAndroidArtifactsAreOffered() {
        val next = release("4.0")
        val ignored = listOf(
            next.replace("android-v", "ios-v"),
            next.replace("\"draft\":false", "\"draft\":true"),
            next.replace("\"prerelease\":false", "\"prerelease\":true"),
            next.replace("\"2026-12-04T06:33:47Z\"", "null"),
            next.replace("14327935", "0"),
            next.replace("uploaded", "starter"),
            next.replace(".apk", ".aab"),
            next.replace("github.com/", "github.com.invalid/"),
            next.replace("zen-timer/", "other/"),
            next.replace(".apk\"", ".apk?unexpected\""),
            next.replace("/download/android-v4.0/", "/download/android-v4.1/"),
            release("4.0-rc1")
        )
        for (invalid in ignored) {
            assertThrows(IOException::class.java) { AndroidRelease.latestFrom("[$invalid]") }
        }
        val mixed = ignored + release("3.9") + release("3.10") + release("3.9.1") + release("3.0")
        val latest = AndroidRelease.latestFrom(mixed.joinToString(prefix = "[", postfix = "]"))
        assertEquals("3.10", latest.version)
        assertEquals("https://github.com/tdwhere123/zen-timer/releases/tag/android-v3.10", latest.page)
    }

    @Test
    fun numericComparisonAndValidatedCacheValues() {
        val original = AndroidRelease.parse("3.0")!!
        assertEquals(0, original.compareTo(AndroidRelease.parse("3.0.0")!!))
        assertTrue(AndroidRelease.parse("3.0.1")!! > original)
        assertTrue(AndroidRelease.parse("2.99")!! < original)
        for (invalid in listOf(null, "", "03.0", "3.0/", "3.0?next=https://example.com", "3.1.0.1", "2147483648.0")) {
            assertNull(AndroidRelease.parse(invalid))
        }
        assertThrows(IOException::class.java) { AndroidRelease.latestFrom("[]") }
    }
}
