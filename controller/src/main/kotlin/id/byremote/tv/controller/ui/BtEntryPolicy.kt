package id.byremote.tv.controller.ui

import id.byremote.tv.controller.ChannelType

/** Aturan murni (tanpa Android) untuk entri perangkat Bluetooth: kapan sambungan dianggap stabil, bentuk kandidat entri, dan [RemotePeer] layar Remote. */
object BtEntryPolicy {
    /**
     * Klasik: TV bisa menerima lalu langsung memutus, jadi sambungan harus bertahan dulu. BLE: HID host Android memang memutus lalu menyambung ulang
     * beberapa detik setelah berlangganan (log 19 Des: lived_ms=1564), jadi pemutusan awal bukan tanda gagal.
     */
    fun requiresStableLink(transport: String?): Boolean = !transport.equals("BLE", ignoreCase = true)

    /** Alamat dari konfigurasi saluran "mac=XX", atau null bila bentuknya lain/kosong. */
    fun macOf(config: String?): String? = config?.takeIf { it.startsWith("mac=") }?.removePrefix("mac=")?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * [RemotePeer] untuk entri aktif: hanya entri yang punya saluran BT_HID dan tidak punya REMOTE_V2 (Wi-Fi). Selain itu null.
     * [connectedAddress] = alamat HID yang sedang tersambung (null bila tidak ada); connected benar hanya bila sama dengan alamat entri.
     */
    fun peerFor(entryName: String, peerName: String?, kind: BtDeviceKind, channelTypes: Collection<String>, mac: String?, connectedAddress: String?): RemotePeer? {
        if (ChannelType.BT_HID.name !in channelTypes || ChannelType.REMOTE_V2.name in channelTypes) return null
        val name = peerName?.trim()?.takeIf { it.isNotEmpty() } ?: entryName
        val connected = mac != null && connectedAddress != null && mac.equals(connectedAddress, ignoreCase = true)
        return RemotePeer(name, kind, connected)
    }

    /** Rencana `ensureBtEntry`: pakai ulang entri yang cocok ([BtPeerIdentity.find]) atau buat entri baru (bernama perangkat bila namanya diketahui). */
    sealed interface EntryPlan {
        data class Reuse(val tvId: Long) : EntryPlan
        data class Create(val namedAfterPeer: Boolean) : EntryPlan
    }

    fun planEntry(foundTvId: Long?, peerName: String?): EntryPlan =
        if (foundTvId != null) EntryPlan.Reuse(foundTvId) else EntryPlan.Create(namedAfterPeer = !peerName.isNullOrBlank())

    /**
     * `startBtAutoEntry`: apakah sambungan HID yang baru layak memicu entri otomatis. Hanya bila tersambung, transport BLE, dan tidak ada alur pairing
     * yang sedang berjalan (alur itu yang membuat entri sendiri).
     */
    fun shouldAutoEntry(hidConnected: Boolean, btTransport: String?, pairingActive: Boolean): Boolean =
        hidConnected && btTransport.equals("BLE", ignoreCase = true) && !pairingActive

    /** Entri baru langsung diaktifkan hanya dari layar Remote/panduan Bluetooth; entri lama tidak pernah memindahkan layar. */
    fun shouldActivateEntry(created: Boolean, onRemoteOrBluetoothGuide: Boolean): Boolean = created && onRemoteOrBluetoothGuide
}
