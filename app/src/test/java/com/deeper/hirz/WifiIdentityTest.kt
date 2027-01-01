package com.deeper.hirz

import com.deeper.hirz.lock.TrustedAccessPoint
import com.deeper.hirz.lock.TrustedWifi
import com.deeper.hirz.lock.WifiIdentity
import com.deeper.hirz.lock.opens
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiIdentityTest {

    private val bank = "com.example.bank"
    private val saved = listOf(
        TrustedWifi(
            "Home",
            listOf(TrustedAccessPoint("aa:bb:cc:00:00:01", 2), TrustedAccessPoint("aa:bb:cc:00:00:02", 4)),
            setOf(bank),
        ),
    )

    private fun on(ssid: String? = "\"Home\"", bssid: String? = "AA:BB:CC:00:00:01", security: Int? = 2) =
        WifiIdentity.of(ssid, bssid, security)

    @Test
    fun aSavedAccessPointOpensItsOwnAppsOnly() {
        assertTrue(saved.opens(on(), bank))
        assertTrue(saved.opens(on(bssid = "aa:bb:cc:00:00:02", security = 4), bank))
        assertFalse(saved.opens(on(), "com.example.chat"))
    }

    @Test
    fun theNameAloneNeverOpensAnything() {
        assertFalse(saved.opens(on(bssid = "aa:bb:cc:00:00:99"), bank))
        assertFalse(saved.opens(on(security = 0), bank))
        // Each access point keeps its own security type.
        assertFalse(saved.opens(on(security = 4), bank))
        assertFalse(saved.opens(on(ssid = "Cafe"), bank))
    }

    @Test
    fun whatCannotBeReadMatchesNothing() {
        assertNull(on(ssid = "<unknown ssid>"))
        assertNull(on(ssid = null))
        assertNull(on(bssid = null))
        assertNull(on(bssid = "02:00:00:00:00:00"))
        assertNull(on(security = null))
        assertNull(on(security = -1))
        assertFalse(saved.opens(null, bank))
    }

    @Test
    fun aNetworkWithoutAccessPointsOrAppsOpensNothing() {
        assertFalse(listOf(TrustedWifi("Home", emptyList(), setOf(bank))).opens(on(), bank))
        assertFalse(saved.map { it.copy(packageNames = emptySet()) }.opens(on(), bank))
    }
}
