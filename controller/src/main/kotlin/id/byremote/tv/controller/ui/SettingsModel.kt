package id.byremote.tv.controller.ui

/** Tema warna. SYSTEM mengikuti mode gelap sistem (Terang/Graphite). Urutan = urutan tampil di pemilih tema. */
enum class ThemeMode { SYSTEM, LIGHT, DARK, BLUE_LIGHT, BLUE_DARK, CREAM, EMERALD, DUSK }
enum class ButtonSize { STANDARD, LARGE }
enum class NavMode { DPAD, TOUCHPAD }

/** Pengaturan pengguna (FR-SET-001). Default mengikuti keputusan pemilik (ADR 0006). */
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val buttonSize: ButtonSize = ButtonSize.STANDARD,
    val defaultNav: NavMode = NavMode.DPAD,
    val haptics: Boolean = true,
    val holdToRepeat: Boolean = true,
    val enterAsOk: Boolean = false,
    /** Volume fisik ponsel → TV hanya saat layar Remote terlihat; MATI default. */
    val physicalVolumeKeys: Boolean = false,
    /** Vol±/Play di notifikasi; MATI default ("Putuskan" selalu ada). */
    val notificationActions: Boolean = false,
    val touchpadSensitivity: Int = 2,
    val swipeThresholdDp: Float = TouchpadGestureModel.DEFAULT_THRESHOLD_DP,
    val highContrast: Boolean = false,
    /** Merekam peristiwa tingkat DEBUG (tiap tombol, tiap perintah) di log lokal; MATI default. */
    val verboseLog: Boolean = false,
    /** Bluetooth: true = QoS best-effort, deskripsi SDP umum, dan tidak membalas GET/SET report (seperti aplikasi remote Bluetooth pembanding); false = lengkap dengan balasan. Subclass HID diatur terpisah oleh [btSubclass]. */
    val btCompat: Boolean = true,
    /** Suara: true = ucapan diubah jadi teks di HP lalu dikirim sebagai ketikan; false = audio dialirkan ke asisten TV (di TV uji, asisten terbuka tetapi tidak menghasilkan teks). */
    val voicePhone: Boolean = false,
    /** Subclass HID di catatan SDP: REMOTE, COMBO, KEYBOARD, UNCATEGORIZED. Tidak mengubah kelas perangkat (CoD) HP, yang tidak bisa diubah tanpa akses sistem. */
    val btSubclass: String = "REMOTE",
    /** true = setelah memasangkan, HP menunggu TV yang menyambung (dari daftar perangkat terpasang di TV) alih-alih HP yang memulai; uji nyata: sambungan yang dimulai HP diputus TV dalam 28-311 ms. */
    val btHostConnect: Boolean = false,
    /** CLASSIC = BluetoothHidDevice (bawaan); BLE = percobaan HID over GATT (butuh izin BLUETOOTH_ADVERTISE, belum terbukti diterima TV). */
    val btTransport: String = "CLASSIC",
    /** HID Bluetooth yang sudah dinyalakan tetap hidup (layanan latar tidak berhenti karena idle, pendaftaran tidak dilepas saat aplikasi ke latar) sampai dimatikan eksplisit; juga dipulihkan otomatis saat aplikasi dibuka kembali. */
    val hidAlwaysOn: Boolean = true,
) {
    init { require(touchpadSensitivity in 1..3) { "sensitivitas 1..3" } }

    /** Pengali ukuran tombol; tidak pernah di bawah target sentuh minimum. */
    fun keyHeightDp(): Int = if (buttonSize == ButtonSize.LARGE) Sizes.KEY_HEIGHT + Spacing.L else Sizes.KEY_HEIGHT

    /** Nama pengaturan yang nilainya berbeda dari [old]; hanya nama yang masuk log, tidak pernah nilainya. */
    fun changedFrom(old: Settings): List<String> = buildList {
        if (theme != old.theme) add("theme"); if (buttonSize != old.buttonSize) add("buttonSize"); if (defaultNav != old.defaultNav) add("defaultNav")
        if (haptics != old.haptics) add("haptics"); if (holdToRepeat != old.holdToRepeat) add("holdToRepeat"); if (enterAsOk != old.enterAsOk) add("enterAsOk")
        if (physicalVolumeKeys != old.physicalVolumeKeys) add("physicalVolumeKeys"); if (notificationActions != old.notificationActions) add("notificationActions")
        if (touchpadSensitivity != old.touchpadSensitivity) add("touchpadSensitivity"); if (swipeThresholdDp != old.swipeThresholdDp) add("swipeThresholdDp")
        if (highContrast != old.highContrast) add("highContrast"); if (verboseLog != old.verboseLog) add("verboseLog"); if (btCompat != old.btCompat) add("btCompat"); if (voicePhone != old.voicePhone) add("voicePhone"); if (btSubclass != old.btSubclass) add("btSubclass"); if (btHostConnect != old.btHostConnect) add("btHostConnect"); if (btTransport != old.btTransport) add("btTransport"); if (hidAlwaysOn != old.hidAlwaysOn) add("hidAlwaysOn")
    }
}
