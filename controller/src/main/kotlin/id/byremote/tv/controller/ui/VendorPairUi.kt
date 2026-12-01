package id.byremote.tv.controller.ui

enum class VendorPairError { BAD_ADDRESS, REJECTED, FAILED }

/** Keadaan layar pemasangan TV Samsung/LG: [busy] selama sambungan dibuka (termasuk menunggu izin di layar TV). */
data class VendorPairUi(val busy: Boolean = false, val error: VendorPairError? = null)
