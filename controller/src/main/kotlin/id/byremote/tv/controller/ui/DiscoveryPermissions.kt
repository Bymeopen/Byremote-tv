package id.byremote.tv.controller.ui

/**
 * Izin runtime yang dibutuhkan pencarian TV di jaringan lokal (UXR-120, FR-SET-003).
 * `ACCESS_LOCAL_NETWORK` hanya berlaku bagi aplikasi yang menargetkan Android 17 (SDK 37) ke atas; pada target ≤36 akses jaringan lokal
 * didapat lewat INTERNET dan tidak ada izin untuk diminta (sumber: developer.android.com/privacy-and-security/local-network-permission, diperiksa 2026-11-19).
 * Selama `targetSdk` proyek tetap 36 daftar ini kosong; jalur UI dan ViewModel sudah tersambung dan aktif sendiri bila target dinaikkan.
 */
object DiscoveryPermissions {
    const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val SDK_37 = 37

    fun required(deviceSdk: Int, targetSdk: Int): List<String> =
        if (deviceSdk >= SDK_37 && targetSdk >= SDK_37) listOf(ACCESS_LOCAL_NETWORK) else emptyList()
}
