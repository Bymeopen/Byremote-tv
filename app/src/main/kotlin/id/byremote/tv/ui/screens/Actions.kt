package id.byremote.tv.ui.screens

import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.NavMode

/** Seluruh aksi layar Remote. Layar bersifat stateless terhadap ini sehingga dapat diuji dengan implementasi palsu. */
interface RemoteActions {
    fun press(key: RemoteKey)
    /** Kisi angka di TV: kursor TV dibawa ke angka (atau hapus) lewat panah lalu OK. */
    fun pressGrid(key: RemoteKey)
    fun resetGrid()
    fun holdStart(key: RemoteKey)
    fun holdEnd()
    fun powerFire()
    fun powerShortTap()
    fun micDown()
    fun micUp()
    /** Untuk TalkBack/Switch Access yang tidak bisa menahan: ketuk pertama mulai merekam, ketuk berikutnya berhenti. */
    fun micToggle()
    fun reconnect()
    /** TV sedang "Mencari aksesori": daftarkan HP sebagai perangkat HID dan minta mode terlihat supaya muncul di daftar TV. */
    fun makeDiscoverable() {}
    fun useIr()
    fun showReason(reason: DisabledReason)
    /** @return true bila diterima untuk dikirim; false bila ditolak (pesannya sudah tampil) dan draf harus dipertahankan. */
    fun sendText(text: String): Boolean
    /** Cadangan: ketik huruf demi huruf sebagai tombol (IME TV tidak menerima teks). */
    fun typeKeys(text: String)
    fun launchApp(link: String)
    fun openTvPicker()
    fun openHealth()
    fun openSettings()
    fun openTouchpad()
    /** Pusat Input: keyboard penuh, mouse, gamepad, dan tombol media lewat Bluetooth HID. */
    fun openInputCenter() {}
    fun openShortcuts()
    /** Layar kirim berkas ke TV (Wi-Fi: server lokal + tautan; Bluetooth: menu Bagikan sistem). */
    fun openSendFile() {}
    /** Remote AC lewat IR (percobaan). */
    fun openAcRemote() {}
    fun setNavMode(mode: NavMode)
    fun mouseMove(dx: Int, dy: Int)
    fun mouseClick()
    /** Klik kanan (tombol 2). Bawaan tidak melakukan apa-apa supaya implementasi lain tidak wajib menyediakannya. */
    fun mouseRightClick() {}
    /** Pengaturan Bluetooth sistem (mis. untuk menyambungkan penerima LE sebagai perangkat input). */
    fun openBluetoothSettings() {}
}
