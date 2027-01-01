package com.deeper.hirz.lock

/**
 * Who a Wi-Fi network is, for trusting it (unified brief §1.1). A name alone never counts:
 * the access point and its security type have to be ones he saved. Anything that cannot be
 * read matches nothing.
 */
data class TrustedWifi(
    val ssid: String,
    val accessPoints: List<TrustedAccessPoint>,
    /** The locked apps this network opens. None until he picks them. */
    val packageNames: Set<String>,
)

data class TrustedAccessPoint(val bssid: String, val securityType: Int)

/** The network the phone is on. Built only when all three parts could be read. */
data class WifiIdentity private constructor(val ssid: String, val accessPoint: TrustedAccessPoint) {

    companion object {
        /** `WifiInfo.SECURITY_TYPE_UNKNOWN`, which the platform names only from Android 12. */
        private const val SECURITY_UNKNOWN = -1

        // What Android hands out in place of an address it will not tell.
        private val HIDDEN_BSSIDS = setOf("02:00:00:00:00:00", "00:00:00:00:00:00")

        fun of(ssid: String?, bssid: String?, securityType: Int?): WifiIdentity? {
            val name = normalSsid(ssid) ?: return null
            val address = normalBssid(bssid) ?: return null
            val security = securityType?.takeIf { it > SECURITY_UNKNOWN } ?: return null
            return WifiIdentity(name, TrustedAccessPoint(address, security))
        }

        fun normalSsid(ssid: String?): String? =
            ssid?.removeSurrounding("\"")?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" }

        fun normalBssid(bssid: String?): String? =
            bssid?.lowercase()?.takeIf { it.isNotEmpty() && it !in HIDDEN_BSSIDS }
    }
}

/** Whether being on [current] opens [packageName] without the code. */
fun List<TrustedWifi>.opens(current: WifiIdentity?, packageName: String): Boolean =
    current != null && any {
        packageName in it.packageNames &&
            WifiIdentity.normalSsid(it.ssid) == current.ssid &&
            it.accessPoints.any { saved ->
                WifiIdentity.normalBssid(saved.bssid) == current.accessPoint.bssid &&
                    saved.securityType == current.accessPoint.securityType
            }
    }
