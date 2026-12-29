package com.deeper.hirz

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.system.UpdateProblem
import com.deeper.hirz.system.UpdateStage
import com.deeper.hirz.system.UpdateVerifier
import com.deeper.hirz.system.UpdateVerifier.Verdict
import com.deeper.hirz.system.Updater
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.net.UnknownHostException

/** The checks before an update is installed, on fixture data. Nothing here touches the network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class UpdateVerifierTest {

    private val context: Application = ApplicationProvider.getApplicationContext()

    // SHA-256 of the three bytes "abc".
    private val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val ours = setOf(UpdateVerifier.fingerprint("our certificate".toByteArray()))
    private val theirs = setOf(UpdateVerifier.fingerprint("another certificate".toByteArray()))

    private fun fixture(text: String = "abc"): File =
        File(context.cacheDir, "fixture.apk").apply { writeText(text) }

    @Test
    fun theChecksumMustMatchExactly() {
        assertEquals(abc, UpdateVerifier.sha256(fixture()))
        assertTrue(UpdateVerifier.checksumMatches(abc, abc))
        assertTrue(UpdateVerifier.checksumMatches("sha256:" + abc.uppercase(), abc))
        assertFalse(UpdateVerifier.checksumMatches(abc, UpdateVerifier.sha256(fixture("abd"))))
        assertFalse(UpdateVerifier.checksumMatches(abc.dropLast(1), abc))
        assertFalse(UpdateVerifier.checksumMatches("", abc))
        assertFalse(UpdateVerifier.checksumMatches(null, abc))
    }

    @Test
    fun theChecksumListIsReadByFileName() {
        val listing = "0".repeat(64) + "  dist/other.apk\n" + abc + "  dist/hirz-9.0.0.apk\n"
        assertEquals(abc, UpdateVerifier.checksumFor(listing, "hirz-9.0.0.apk"))
        assertNull(UpdateVerifier.checksumFor(listing, "hirz-9.0.1.apk"))
        assertNull(UpdateVerifier.checksumFor("not-a-hash  hirz-9.0.0.apk", "hirz-9.0.0.apk"))
    }

    @Test
    fun onlyTheSameCertificatesPass() {
        assertTrue(UpdateVerifier.certificatesMatch(ours, ours.toSet()))
        assertFalse(UpdateVerifier.certificatesMatch(ours, theirs))
        assertFalse(UpdateVerifier.certificatesMatch(ours, ours + theirs))
        assertFalse(UpdateVerifier.certificatesMatch(ours, emptySet()))
        assertFalse(UpdateVerifier.certificatesMatch(emptySet(), emptySet()))
    }

    @Test
    fun anotherKeyPackageOrAnOlderVersionIsRefused() {
        fun judge(name: String? = "com.deeper.hirz", version: Long = 2, signers: Set<String> = ours) =
            UpdateVerifier.judge("com.deeper.hirz", 2, ours, name, version, signers)
        assertEquals(Verdict.OK, judge(version = 3))
        assertEquals(Verdict.CERTIFICATE_MISMATCH, judge(version = 3, signers = theirs))
        assertEquals(Verdict.WRONG_APK, judge(name = "com.example.other"))
        assertEquals(Verdict.WRONG_APK, judge(version = 1))
    }

    @Test
    fun aFileThatFailsACheckIsDeletedAndNeverOffered() {
        val verdicts = listOf(Verdict.CHECKSUM_MISMATCH, Verdict.CERTIFICATE_MISMATCH, Verdict.WRONG_APK)
        verdicts.forEach { verdict ->
            val file = fixture()
            assertTrue(Updater.settle(file, abc, verdict) is UpdateStage.Failed)
            assertFalse(file.exists())
        }
        assertEquals(
            UpdateStage.Failed(UpdateProblem.NO_CHECKSUM),
            Updater.settle(fixture(), null, Verdict.CHECKSUM_MISMATCH),
        )
    }

    @Test
    fun aFileChangedAfterItPassedIsNotHandedToTheInstaller() = runBlocking {
        val file = fixture("changed since")
        Updater.show(UpdateStage.Ready(file, abc))
        assertNull(Updater.prepareInstall(context))
        assertFalse(file.exists())
        assertEquals(UpdateStage.Failed(UpdateProblem.CHECKSUM_MISMATCH, abc), Updater.stage.value)
        Updater.show(UpdateStage.Idle)
        assertNotNull(Updater.directory(context))
    }

    @Test
    fun failuresAreToldApart() {
        assertEquals(UpdateProblem.NO_NETWORK, Updater.problemFor(UnknownHostException(), false, 1L shl 30))
        assertEquals(UpdateProblem.INTERRUPTED, Updater.problemFor(IOException("reset"), true, 1L shl 30))
        assertEquals(UpdateProblem.NO_SPACE, Updater.problemFor(IOException("write failed: ENOSPC"), true, 1L shl 30))
    }
}
