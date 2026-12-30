package com.deeper.hirz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.system.IntruderCamera
import com.deeper.hirz.system.LockTrace
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class LockTraceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun writesToTheSameFileTheCameraUses() {
        LockTrace.log(context, "front", "com.example.chat from=launcher cover=up in 7ms")
        val text = IntruderCamera.logFile(context).readText()
        assertTrue(text.contains("front: com.example.chat"))
        assertTrue(text.contains("cover=up"))
        assertTrue("the device line comes first", text.contains("Android"))
    }

    @Test
    fun keepsTheFileShortAndTheNewestLine() {
        repeat(400) { LockTrace.log(context, "front", "com.example.chat cover=up in " + it + "ms") }
        val text = IntruderCamera.logFile(context).readText()
        assertTrue(text.length <= 16_000)
        assertTrue("the newest line survives", text.contains("cover=up in 399ms"))
    }
}
