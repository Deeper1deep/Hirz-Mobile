package com.deeper.hirz.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException

data class UpdateStatus(
    val checked: Boolean = false,
    val latestVersion: String? = null,
    val downloadUrl: String? = null,
    val failed: Boolean = false,
    val notes: String? = null,
    val sha256: String? = null,
    val apkUrl: String? = null,
    val apkName: String? = null,
    val apkSize: Long = 0,
    val checksumsUrl: String? = null,
    val offline: Boolean = false,
)

/**
 * Asks the release repository what the newest version is. With [Updater], which
 * downloads it, this is Hirz's only network use. Nothing about the user is sent,
 * and a failed check changes nothing.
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
                val assets = json.optJSONArray("assets")?.let { array ->
                    (0 until array.length()).map { array.getJSONObject(it) }
                }.orEmpty()
                val asset = assets.firstOrNull { it.optString("name").endsWith(".apk") }
                val sums = assets.firstOrNull { it.optString("name") == "SHA256SUMS.txt" }
                val assetUrl = asset?.optString("browser_download_url")
                // The checksum GitHub lists for the file; the download must match it.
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
                    apkUrl = assetUrl?.ifEmpty { null },
                    apkName = asset?.optString("name"),
                    apkSize = asset?.optLong("size") ?: 0,
                    checksumsUrl = sums?.optString("browser_download_url")?.ifEmpty { null },
                )
            } finally {
                connection.disconnect()
            }
        }.getOrElse {
            UpdateStatus(failed = true, offline = it is UnknownHostException || it is ConnectException)
        }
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
}
