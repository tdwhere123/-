package com.example.updates

import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

private const val REPOSITORY = "tdwhere123/zen-timer"
private const val RELEASES = "https://github.com/$REPOSITORY/releases"
private const val MAX_RESPONSE_CHARS = 512 * 1024

// The public Android distribution uses android-v3.0 and ZenTimer-Android-v3.0.apk.
// Never use a URL supplied by the response (or preferences) as a navigation target.
internal class AndroidRelease private constructor(val version: String) : Comparable<AndroidRelease> {
    private val parts = version.split('.').map(String::toInt)
    val page: String get() = "$RELEASES/tag/android-v$version"

    override fun compareTo(other: AndroidRelease): Int {
        for (index in 0..2) {
            val comparison = (parts.getOrNull(index) ?: 0).compareTo(other.parts.getOrNull(index) ?: 0)
            if (comparison != 0) return comparison
        }
        return 0
    }

    companion object {
        private val versionPattern = Regex("""(?:0|[1-9][0-9]{0,8})(?:\.(?:0|[1-9][0-9]{0,8})){1,2}""")

        fun parse(version: String?): AndroidRelease? =
            version?.takeIf(versionPattern::matches)?.let(::AndroidRelease)

        fun latestFrom(json: String): AndroidRelease {
            val releases = JSONArray(json)
            var best: AndroidRelease? = null
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.opt("draft") != false || release.opt("prerelease") != false ||
                    (release.opt("published_at") as? String).isNullOrBlank()
                ) continue
                val tag = release.optString("tag_name")
                if (!tag.startsWith("android-v")) continue
                val candidate = parse(tag.removePrefix("android-v")) ?: continue
                val name = "ZenTimer-Android-v${candidate.version}.apk"
                val assets = release.optJSONArray("assets") ?: continue
                val hasApk = (0 until assets.length()).any { index ->
                    val asset = assets.optJSONObject(index) ?: return@any false
                    asset.optString("state") == "uploaded" &&
                        asset.optLong("size") > 0 &&
                        asset.optString("name") == name &&
                        asset.optString("browser_download_url") == "$RELEASES/download/$tag/$name"
                }
                if (hasApk && (best == null || candidate > best)) best = candidate
            }
            return best ?: throw IOException("No published Android APK in release feed")
        }
    }
}

internal fun fetchAndroidRelease(): AndroidRelease {
    val url = URI.create("https://api.github.com/repos/$REPOSITORY/releases?per_page=30").toURL()
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 5_000
        connection.readTimeout = 8_000
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "ZenTimer-Android")
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Release feed unavailable")
        val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(8192)
            buildString {
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (length + count > MAX_RESPONSE_CHARS) throw IOException("Oversized release feed")
                    append(buffer, 0, count)
                }
            }
        }
        return AndroidRelease.latestFrom(response)
    } finally {
        connection.disconnect()
    }
}
