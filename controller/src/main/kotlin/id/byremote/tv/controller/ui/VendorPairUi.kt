package id.byremote.tv.controller.ui

enum class VendorPairError { BAD_ADDRESS, REJECTED, FAILED }

/** Keadaan layar pemasangan TV Samsung/LG: [busy] selama sambungan dibuka (termasuk menunggu izin di layar TV). */
data class VendorPairUi(val busy: Boolean = false, val error: VendorPairError? = null)

/** Satu TV hasil pindai jaringan. [platform]: nama TvPlatform (ANDROID_TV, SAMSUNG_TIZEN, LG_WEBOS, ROKU, VIZIO, PHILIPS). */
data class ScanResult(val host: String, val platform: String, val certain: Boolean, val supported: Boolean)

/** Keadaan pindai jaringan: [running] dengan [progress]/[total]; selesai bila [done]; [noNetwork] bila HP tidak punya Wi-Fi IPv4. */
data class ScanUi(val running: Boolean = false, val progress: Int = 0, val total: Int = 0, val done: Boolean = false, val noNetwork: Boolean = false, val results: List<ScanResult> = emptyList())
