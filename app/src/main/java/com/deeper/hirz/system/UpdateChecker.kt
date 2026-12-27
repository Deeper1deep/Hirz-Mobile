package com.deeper.hirz.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateStatus(
    val checked: Boolean = false,
    val latestVersion: String? = null,
    val downloadUrl: String? = null,
    val failed: Boolean = false,
    val notes: String? = null,
    val sha256: String? = null,
)

/**
 * The only network call in Hirz: ask the release repository what the newest
 * version is. Nothing about the user is sent, and a failed check changes nothing.
 */
object UpdateChecker {

    private const val API =
        "https://api.github.com/repos/Deeper1deep/Hirz-Updates/releases/latest"

    suspend fun check(currentVersion: String): UpdateStatus = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching UpdateStatus(failed = true)
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name").trimStart('v', 'V')
                val page = json.optString("html_url")
                val asset = json.optJSONArray("assets")?.let { assets ->
                    (0 until assets.length())
                        .map { assets.getJSONObject(it) }
                        .firstOrNull { it.optString("name").endsWith(".apk") }
                }
                val assetUrl = asset?.optString("browser_download_url")
                // The checksum GitHub lists for the file, shown for the person to compare.
                val digest = asset?.optString("digest")
                    ?.takeIf { it.startsWith("sha256:") }
                    ?.removePrefix("sha256:")
                UpdateStatus(
                    checked = true,
                    latestVersion = tag.ifEmpty { null },
                    downloadUrl = assetUrl?.ifEmpty { null } ?: page.ifEmpty { null },
                    failed = false,
                    notes = json.optString("body").takeIf { it.isNotBlank() && it != "null" },
                    sha256 = digest,
                )
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(UpdateStatus(failed = true))
    }

    /** True when [latest] is a higher dotted version than [current]. */
    fun isNewer(latest: String?, current: String): Boolean {
        if (latest.isNullOrBlank()) return false
        val a = latest.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val b = current.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    fun openDownload(context: Context, url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
