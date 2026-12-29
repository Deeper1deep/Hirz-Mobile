package com.deeper.hirz.system

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.security.MessageDigest

/** The checks a downloaded APK must pass before Android is asked to install it. */
object UpdateVerifier {

    enum class Verdict { OK, CHECKSUM_MISMATCH, CERTIFICATE_MISMATCH, WRONG_APK }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return hex(digest.digest())
    }

    /** A published checksum in one form, or null if it is not a SHA-256 at all. */
    fun normalise(checksum: String?): String? =
        checksum?.trim()?.removePrefix("sha256:")?.lowercase()
            ?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }

    fun checksumMatches(published: String?, actual: String): Boolean {
        val expected = normalise(published) ?: return false
        return expected == actual.lowercase()
    }

    /** The line for [fileName] in a `sha256sum` listing, whatever folder it was run from. */
    fun checksumFor(listing: String, fileName: String): String? =
        listing.lineSequence()
            .map { it.trim().split(Regex("\\s+"), limit = 2) }
            .firstOrNull { it.size == 2 && it[1].removePrefix("*").substringAfterLast('/') == fileName }
            ?.let { normalise(it[0]) }

    fun fingerprint(certificate: ByteArray): String =
        hex(MessageDigest.getInstance("SHA-256").digest(certificate))

    /** Exactly the same signers. Nothing readable on either side is a mismatch, not a pass. */
    fun certificatesMatch(installed: Set<String>, downloaded: Set<String>): Boolean =
        installed.isNotEmpty() && installed == downloaded

    /**
     * Everything about the APK except its checksum: that it is Hirz, that it is not older
     * than what is installed, and that the same key signed it.
     */
    fun judge(
        ownPackage: String,
        ownVersion: Long,
        ownSigners: Set<String>,
        apkPackage: String?,
        apkVersion: Long,
        apkSigners: Set<String>,
    ): Verdict = when {
        apkPackage != ownPackage -> Verdict.WRONG_APK
        !certificatesMatch(ownSigners, apkSigners) -> Verdict.CERTIFICATE_MISMATCH
        apkVersion < ownVersion -> Verdict.WRONG_APK
        else -> Verdict.OK
    }

    fun verify(context: Context, file: File, publishedChecksum: String?): Verdict {
        if (!file.isFile || !checksumMatches(publishedChecksum, sha256(file))) return Verdict.CHECKSUM_MISMATCH
        val manager = context.packageManager
        val installed = manager.getPackageInfo(context.packageName, SIGNER_FLAGS)
        val archive = manager.getPackageArchiveInfo(file.path, SIGNER_FLAGS) ?: return Verdict.WRONG_APK
        return judge(
            context.packageName, versionOf(installed), signersOf(installed),
            archive.packageName, versionOf(archive), signersOf(archive),
        )
    }

    // Both flags: some Android versions fill only the old field when reading a file.
    @Suppress("DEPRECATION")
    private val SIGNER_FLAGS: Int
        get() = PackageManager.GET_SIGNATURES or
            (if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0)

    @Suppress("DEPRECATION")
    private fun signersOf(info: PackageInfo): Set<String> {
        val current: Array<Signature>? =
            (if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else null) ?: info.signatures
        return current?.map { fingerprint(it.toByteArray()) }?.toSet().orEmpty()
    }

    @Suppress("DEPRECATION")
    private fun versionOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
