package id.byremote.tv.controller.ui

/**
 * Perangkat Bluetooth yang sedang aktif di layar Remote, bila entri aktif adalah entri Bluetooth: namanya dan jenisnya.
 * Jenis bukan TV/kotak TV (ponsel, komputer, lainnya) berarti layar tidak boleh memakai bahasa "TV" dan harus menawarkan mouse, keyboard, dan gamepad.
 */
data class RemotePeer(val name: String, val kind: BtDeviceKind, val connected: Boolean) {
    val isTv: Boolean get() = kind == BtDeviceKind.TV || kind == BtDeviceKind.TV_BOX
}
