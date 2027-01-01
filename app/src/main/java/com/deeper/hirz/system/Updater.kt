package com.deeper.hirz.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.VisibleForTesting
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.URL
import java.net.UnknownHostException

enum class UpdateProblem {
    NO_NETWORK, INTERRUPTED, NO_SPACE, NO_CHECKSUM, CHECKSUM_MISMATCH, CERTIFICATE_MISMATCH, WRONG_APK
}

/** Why a verified file has not been installed yet. The file is kept. */
enum class InstallNotice { NOT_ALLOWED, REFUSED }

sealed interface UpdateStage {
    data object Idle : UpdateStage
    data class Downloading(val done: Long, val total: Long) : UpdateStage
    data object Verifying : UpdateStage
    data class Ready(val file: File, val checksum: String, val notice: InstallNotice? = null) : UpdateStage
    data class Failed(val problem: UpdateProblem, val checksum: String? = null) : UpdateStage
}

/**
 * Downloads an update into Hirz's own cache, checks it, and hands it to Android's
 * installer. Kept outside the screen, so turning the phone does not drop a download.
 */
object Updater {

    private const val RELEASES = "https://github.com/Deeper1deep/Hirz-Updates/releases/download/"
    private const val MAX_BYTES = 300L * 1024 * 1024
    private const val SPARE_BYTES = 20L * 1024 * 1024
    private const val APK_TYPE = "application/vnd.android.package-archive"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    /** The release a download was last started for, so the screen can show it again. */
    var release: UpdateStatus? = null
        private set

    val busy: Boolean get() = job?.isActive == true
    private val _stage = MutableStateFlow<UpdateStage>(UpdateStage.Idle)
    val stage: StateFlow<UpdateStage> = _stage.asStateFlow()

    @VisibleForTesting
    internal fun show(stage: UpdateStage) {
        _stage.value = stage
    }

    fun directory(context: Context): File = File(context.cacheDir, "updates")

    private fun target(context: Context, version: String) =
        File(directory(context), "hirz-" + version.filter { it.isLetterOrDigit() || it == '.' } + ".apk")

    fun clear(context: Context) {
        job?.cancel()
        directory(context).deleteRecursively()
        _stage.value = UpdateStage.Idle
    }

    /** Picks up a file downloaded earlier, for example if Android restarted Hirz meanwhile. */
    fun restore(context: Context, status: UpdateStatus) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        val version = status.latestVersion ?: return
        val file = target(app, version)
        directory(app).listFiles()?.filter { it != file }?.forEach { it.delete() }
        _stage.value = UpdateStage.Idle
        if (!file.isFile) return
        job = scope.launch { check(app, file, status.sha256 ?: published(status)) }
    }

    fun download(context: Context, status: UpdateStatus) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        val url = status.apkUrl ?: return
        val version = status.latestVersion ?: return
        release = status
        _stage.value = UpdateStage.Downloading(0, status.apkSize)
        job = scope.launch {
            val file = target(app, version)
            val partial = File(file.path + "." + System.nanoTime() + ".part")
            try {
                directory(app).deleteRecursively()
                directory(app).mkdirs()
                val checksum = status.sha256 ?: published(status)
                if (checksum == null) {
                    _stage.value = UpdateStage.Failed(UpdateProblem.NO_CHECKSUM)
                    return@launch
                }
                val problem = fetch(url, partial, status.apkSize)
                ensureActive()
                if (problem != null || !partial.renameTo(file)) {
                    _stage.value = UpdateStage.Failed(problem ?: UpdateProblem.INTERRUPTED)
                    return@launch
                }
                check(app, file, checksum)
            } finally {
                partial.delete()
            }
        }
    }

    fun cancel() {
        // The download deletes its own partial file as it stops.
        job?.cancel()
        _stage.value = UpdateStage.Idle
    }

    private suspend fun check(context: Context, file: File, checksum: String?) {
        _stage.value = UpdateStage.Verifying
        val verdict = runCatching { UpdateVerifier.verify(context, file, checksum) }
            .getOrDefault(UpdateVerifier.Verdict.WRONG_APK)
        withContext(Dispatchers.IO) { ensureActive() }
        _stage.value = settle(file, checksum, verdict)
    }

    /** A file that fails any check is deleted here, so there is nothing left to offer. */
    @VisibleForTesting
    internal fun settle(file: File, checksum: String?, verdict: UpdateVerifier.Verdict): UpdateStage {
        val expected = UpdateVerifier.normalise(checksum)
        if (verdict == UpdateVerifier.Verdict.OK && expected != null) return UpdateStage.Ready(file, expected)
        file.delete()
        val problem = when (verdict) {
            UpdateVerifier.Verdict.CERTIFICATE_MISMATCH -> UpdateProblem.CERTIFICATE_MISMATCH
            UpdateVerifier.Verdict.WRONG_APK -> UpdateProblem.WRONG_APK
            else -> if (expected == null) UpdateProblem.NO_CHECKSUM else UpdateProblem.CHECKSUM_MISMATCH
        }
        return UpdateStage.Failed(problem, expected)
    }

    /** The checksum list the release workflow publishes, for a release whose listing has none. */
    private fun published(status: UpdateStatus): String? {
        val url = status.checksumsUrl?.takeIf { it.startsWith(RELEASES) } ?: return null
        val name = status.apkName ?: return null
        return runCatching {
            val connection = open(url)
            try {
                if (connection.responseCode !in 200..299) return null
                val listing = connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var length = 0
                    while (length < buffer.size) {
                        val read = input.read(buffer, length, buffer.size - length)
                        if (read < 0) break
                        length += read
                    }
                    String(buffer, 0, length)
                }
                UpdateVerifier.checksumFor(listing, name)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
    }

    /** Null when the whole file arrived. */
    private suspend fun fetch(url: String, into: File, expected: Long): UpdateProblem? {
        if (!url.startsWith(RELEASES)) return UpdateProblem.INTERRUPTED
        if (expected > 0 && into.parentFile!!.usableSpace < expected + SPARE_BYTES) return UpdateProblem.NO_SPACE
        var connected = false
        var connection: HttpURLConnection? = null
        return try {
            val open = open(url).also { connection = it }
            val code = open.responseCode
            connected = true
            // GitHub redirects to its file host; only an encrypted one is accepted.
            if (code !in 200..299 || open.url.protocol != "https") return UpdateProblem.INTERRUPTED
            val total = if (expected > 0) expected else open.contentLengthLong
            var done = 0L
            var shown = 0L
            open.inputStream.use { input ->
                into.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        // A cancel that arrived during the read must not bring the progress back.
                        kotlin.coroutines.coroutineContext.ensureActive()
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (done > MAX_BYTES) return UpdateProblem.INTERRUPTED
                        if (done - shown >= 128 * 1024 || done == total) {
                            shown = done
                            _stage.value = UpdateStage.Downloading(done, total)
                        }
                    }
                }
            }
            if (total > 0 && done != total) UpdateProblem.INTERRUPTED else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            problemFor(e, connected, into.parentFile!!.usableSpace)
        } finally {
            connection?.disconnect()
        }
    }

    @VisibleForTesting
    internal fun problemFor(error: IOException, connected: Boolean, usableSpace: Long): UpdateProblem = when {
        error.message?.contains("ENOSPC") == true || usableSpace < 1024 * 1024 -> UpdateProblem.NO_SPACE
        !connected && (error is UnknownHostException || error is ConnectException || error is NoRouteToHostException) ->
            UpdateProblem.NO_NETWORK
        else -> UpdateProblem.INTERRUPTED
    }

    fun mayInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesSettings(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))

    fun note(notice: InstallNotice) {
        val ready = _stage.value as? UpdateStage.Ready ?: return
        _stage.value = ready.copy(notice = notice)
    }

    /**
     * The only place an install request is built. The file is checked again here, so
     * what Android is given is what passed, even if the cache changed in between.
     */
    suspend fun prepareInstall(context: Context): Intent? {
        val ready = _stage.value as? UpdateStage.Ready ?: return null
        val app = context.applicationContext
        val verdict = withContext(Dispatchers.IO) {
            runCatching { UpdateVerifier.verify(app, ready.file, ready.checksum) }
                .getOrDefault(UpdateVerifier.Verdict.WRONG_APK)
        }
        if (verdict != UpdateVerifier.Verdict.OK) {
            _stage.value = settle(ready.file, ready.checksum, verdict)
            return null
        }
        _stage.value = ready.copy(notice = null)
        val uri = FileProvider.getUriForFile(app, app.packageName + ".updates", ready.file)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(Intent.EXTRA_RETURN_RESULT, true)
    }
}
