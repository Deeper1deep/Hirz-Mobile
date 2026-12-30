package com.deeper.hirz

import android.Manifest
import android.app.Application
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Size
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.system.IntruderCamera
import com.deeper.hirz.system.LockTrace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowCameraCharacteristics
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.StreamConfigurationMapBuilder
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class CameraSessionTest {

    /** JPEG as the stream map stores it, which is what its builder wants. */
    private val BLOB = 0x21

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun aCameraThatGivesNoPictureIsAskedBothWaysAndTheTraceSurvives() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.CAMERA)
        val info = ShadowCameraCharacteristics.newCameraCharacteristics()
        shadowOf(info).set(CameraCharacteristics.LENS_FACING, CameraCharacteristics.LENS_FACING_FRONT)
        shadowOf(info).set(
            CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP,
            StreamConfigurationMapBuilder.newBuilder().addOutputSize(BLOB, Size(640, 480)).build(),
        )
        shadowOf(context.getSystemService(CameraManager::class.java)).addCamera("1", info)
        IntruderCamera.logFile(context).delete()
        LockTrace.log(context, "front", "com.example.chat cover=up")
        IntruderCamera.shoot = IntruderCamera::open

        var saved: Boolean? = null
        IntruderCamera.capture(context) { saved = it }
        var rounds = 0
        while (saved == null && rounds++ < 200) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            Thread.sleep(20)
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }

        val log = IntruderCamera.logFile(context).readText()
        assertEquals(log, false, saved)
        assertTrue(log, log.contains("list form"))
        assertTrue(log, log.contains("session-configuration form"))
        assertTrue(log, log.contains("id=1 facing=front"))
        assertTrue(log, log.contains("front: com.example.chat"))
    }
}
