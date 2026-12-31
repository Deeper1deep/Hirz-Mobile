package com.deeper.hirz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.lock.Trust
import com.deeper.hirz.lock.TrustedAccessPoint
import com.deeper.hirz.lock.TrustedWifi
import com.deeper.hirz.lock.WifiIdentity
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrustPerAppTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val bank = "com.example.bank"
    private val chat = "com.example.chat"
    private val home = TrustedWifi("Home", listOf(TrustedAccessPoint("aa:bb:cc:00:00:01", 2)), setOf(bank))
    private val realReader = Trust.readWifi

    @After
    fun restore() {
        Trust.readWifi = realReader
    }

    private fun onHome() {
        Trust.readWifi = { WifiIdentity.of("Home", "aa:bb:cc:00:00:01", 2) }
    }

    @Test
    fun aTrustedNetworkOpensOnlyItsOwnLockedApps() {
        onHome()
        val state = HirzState(lockedApps = setOf(bank, chat), trustedWifi = listOf(home))
        assertTrue(Trust.shouldBypass(context, state, bank))
        assertFalse(Trust.shouldBypass(context, state, chat))
        // Unprotecting an app takes it out at once, whatever was chosen before.
        assertFalse(Trust.shouldBypass(context, state.copy(lockedApps = setOf(chat)), bank))
    }

    @Test
    fun aScheduleForOneAppStillOpensOnlyThatApp() {
        val state = HirzState(lockedApps = setOf(bank, chat), windows = listOf(TimeWindow(chat, 0, 24 * 60 - 1)))
        assertTrue(Trust.shouldBypass(context, state, chat))
        assertFalse(Trust.shouldBypass(context, state, bank))
    }

    private fun stored(json: String): HirzStore {
        context.getSharedPreferences("hirz.state", Context.MODE_PRIVATE).edit().putString("state", json).commit()
        return HirzStore.newInstance(context)
    }

    @Test
    fun namesAndPlacesSavedByTheOldVersionOpenNothingUntilReChosen() {
        onHome()
        val old = """{"locked":["$bank"],"trustedWifi":["Home"],
            "places":[{"label":"Office","lat":30.0,"lng":31.0,"radius":200}],
            "windows":[{"pkg":"$bank","start":60,"end":120,"days":3}]}"""
        val state = stored(old).current
        assertEquals(listOf(TrustedWifi("Home", emptyList(), emptySet())), state.trustedWifi)
        assertEquals("Office", state.places.single().label)
        assertEquals(200f, state.places.single().radiusMeters)
        assertTrue(state.places.single().packageNames.isEmpty())
        assertEquals(listOf(TimeWindow(bank, 60, 120, 3)), state.windows)
        assertFalse(Trust.onTrustedWifi(context, state, bank))
        assertFalse(Trust.atTrustedPlace(context, state, bank))
    }

    @Test
    fun savingAndReadingAgainChangesNothing() {
        val store = stored("""{"trustedWifi":["Home"]}""")
        store.verifyAccessPoint(WifiIdentity.of("Home", "aa:bb:cc:00:00:01", 2)!!)
        store.verifyAccessPoint(WifiIdentity.of("Home", "aa:bb:cc:00:00:02", 4)!!)
        store.setWifiApps("Home", setOf(bank))
        val first = store.current.trustedWifi
        assertEquals(2, first.single().accessPoints.size)
        store.setWifiApps("Home", setOf(bank))
        val again = HirzStore.newInstance(context).current
        assertEquals(first, again.trustedWifi)
        val raw = context.getSharedPreferences("hirz.state", Context.MODE_PRIVATE).getString("state", null)!!
        assertEquals(2, JSONObject(raw).getInt("schema"))
    }

    @Test
    fun scanResultsNameTheSecurityType() {
        assertEquals(2, Trust.securityFromCapabilities("[WPA2-PSK-CCMP][ESS]"))
        assertEquals(4, Trust.securityFromCapabilities("[RSN-SAE-CCMP][ESS]"))
        assertEquals(3, Trust.securityFromCapabilities("[WPA2-EAP-CCMP][ESS]"))
        assertEquals(0, Trust.securityFromCapabilities("[ESS]"))
        assertNull(Trust.securityFromCapabilities("[RSN-SOMETHING][ESS]"))
        assertNull(Trust.securityFromCapabilities(null))
    }
}
