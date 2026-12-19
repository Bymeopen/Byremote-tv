package id.byremote.tv.controller.ui

enum class HealthStatus { OK, WARNING, PROBLEM }

enum class HealthItem {
    WIFI, SAME_SUBNET, DISCOVERY, NOTIFICATIONS, BLUETOOTH_PERMISSION, MICROPHONE, BLUETOOTH_ENABLED, HID_PROFILE,
    HID_CONFLICT, IR_EMITTER, BATTERY_OPTIMIZATION, POWER_SAVE,
}

/** Tombol perbaikan per baris (satu aksi). */
enum class FixAction { NONE, OPEN_WIFI_SETTINGS, REQUEST_PERMISSION, OPEN_BLUETOOTH_SETTINGS, OPEN_BATTERY_SETTINGS, RUN_DISCOVERY, OPEN_APP_SETTINGS, OPEN_POWER_SAVE_SETTINGS }

data class HealthRow(val item: HealthItem, val status: HealthStatus, val fix: FixAction, val detail: String? = null)

/** Masukan yang dikumpulkan lapisan Android; logika penilaiannya murni dan diuji. */
data class HealthInputs(
    val wifiConnected: Boolean,
    val phoneIp: String?,
    val tvIp: String?,
    val tvFoundByDiscovery: Boolean?,
    val notificationsGranted: Boolean,
    val bluetoothPermissionGranted: Boolean,
    val microphoneGranted: Boolean,
    val bluetoothEnabled: Boolean,
    /** null = belum diketahui; false = profil HID Device tidak tersedia (ROM menonaktifkannya). */
    val hidProfileAvailable: Boolean?,
    val hidRegisterConflict: Boolean,
    val irEmitterPresent: Boolean,
    val batteryOptimizationIgnored: Boolean,
    /** Mode hemat daya sistem aktif: bisa menunda lalu lintas Wi-Fi dan Bluetooth latar (dugaan penyebab sambungan tersendat; belum terbukti). */
    val powerSaveActive: Boolean = false,
    /**
     * false = entri aktif tidak punya saluran Wi-Fi (REMOTE_V2), mis. ponsel atau komputer lewat Bluetooth: baris Wi-Fi, jaringan sama dan
     * penemuan tidak dinilai sama sekali (dulu muncul "ditemukan di jaringan: Bermasalah" padahal tidak berlaku).
     */
    val networkChecksApply: Boolean = true,
)

/** Ringkasan layar Kesehatan: jumlah masalah dan peringatan (UXR-125). */
data class HealthSummary(val problems: Int, val warnings: Int) { val allGood: Boolean get() = problems == 0 && warnings == 0 }

object HealthChecks {
    /** Saluran yang diperlukan tiap baris; null = berlaku untuk semua saluran (notifikasi, baterai). */
    fun channelOf(item: HealthItem): id.byremote.tv.controller.ChannelType? = when (item) {
        HealthItem.WIFI, HealthItem.SAME_SUBNET, HealthItem.DISCOVERY, HealthItem.MICROPHONE -> id.byremote.tv.controller.ChannelType.REMOTE_V2
        HealthItem.BLUETOOTH_PERMISSION, HealthItem.BLUETOOTH_ENABLED, HealthItem.HID_PROFILE, HealthItem.HID_CONFLICT -> id.byremote.tv.controller.ChannelType.BT_HID
        HealthItem.IR_EMITTER -> id.byremote.tv.controller.ChannelType.IR
        HealthItem.NOTIFICATIONS, HealthItem.BATTERY_OPTIMIZATION, HealthItem.POWER_SAVE -> null
    }

    /**
     * Baris yang tampil: hanya yang relevan bagi saluran TV aktif ([channels]; null = semua), urut MASALAH → PERINGATAN → OK (urutan asli dipertahankan dalam tiap kelompok).
     * Pengguna hanya-IR tidak lagi melihat baris Bluetooth/mikrofon yang tidak berlaku (UXR-125).
     */
    fun visible(rows: List<HealthRow>, channels: Set<id.byremote.tv.controller.ChannelType>?): List<HealthRow> {
        val relevant = rows.filter { r -> channels == null || channelOf(r.item).let { it == null || it in channels } }
        return relevant.sortedByDescending { it.status.ordinal }
    }

    fun summarize(rows: List<HealthRow>) = HealthSummary(rows.count { it.status == HealthStatus.PROBLEM }, rows.count { it.status == HealthStatus.WARNING })

    /** Heuristik /24 untuk IPv4; null bila salah satu bukan IPv4 valid. */
    fun sameSubnet24(a: String?, b: String?): Boolean? {
        fun prefix(ip: String?): String? = ip?.split('.')?.takeIf { p -> p.size == 4 && p.all { it.toIntOrNull() in 0..255 } }?.take(3)?.joinToString(".")
        val pa = prefix(a) ?: return null
        val pb = prefix(b) ?: return null
        return pa == pb
    }

    fun evaluate(i: HealthInputs): List<HealthRow> = buildList {
        if (i.networkChecksApply) {
            add(HealthRow(HealthItem.WIFI, if (i.wifiConnected) HealthStatus.OK else HealthStatus.PROBLEM, if (i.wifiConnected) FixAction.NONE else FixAction.OPEN_WIFI_SETTINGS))
            when (sameSubnet24(i.phoneIp, i.tvIp)) {
                true -> add(HealthRow(HealthItem.SAME_SUBNET, HealthStatus.OK, FixAction.NONE))
                false -> add(HealthRow(HealthItem.SAME_SUBNET, HealthStatus.PROBLEM, FixAction.OPEN_WIFI_SETTINGS, "${mask(i.phoneIp)} / ${mask(i.tvIp)}"))
                null -> add(HealthRow(HealthItem.SAME_SUBNET, HealthStatus.WARNING, FixAction.NONE))
            }
            add(HealthRow(HealthItem.DISCOVERY, when (i.tvFoundByDiscovery) { true -> HealthStatus.OK; false -> HealthStatus.PROBLEM; null -> HealthStatus.WARNING }, if (i.tvFoundByDiscovery == true) FixAction.NONE else FixAction.RUN_DISCOVERY))
        }
        add(permission(HealthItem.NOTIFICATIONS, i.notificationsGranted))
        add(permission(HealthItem.BLUETOOTH_PERMISSION, i.bluetoothPermissionGranted))
        add(permission(HealthItem.MICROPHONE, i.microphoneGranted))
        add(HealthRow(HealthItem.BLUETOOTH_ENABLED, if (i.bluetoothEnabled) HealthStatus.OK else HealthStatus.WARNING, if (i.bluetoothEnabled) FixAction.NONE else FixAction.OPEN_BLUETOOTH_SETTINGS))
        add(HealthRow(HealthItem.HID_PROFILE, when (i.hidProfileAvailable) { true -> HealthStatus.OK; false -> HealthStatus.PROBLEM; null -> HealthStatus.WARNING }, FixAction.NONE))
        add(HealthRow(HealthItem.HID_CONFLICT, if (i.hidRegisterConflict) HealthStatus.PROBLEM else HealthStatus.OK, FixAction.NONE))
        add(HealthRow(HealthItem.IR_EMITTER, if (i.irEmitterPresent) HealthStatus.OK else HealthStatus.WARNING, FixAction.NONE))
        add(HealthRow(HealthItem.BATTERY_OPTIMIZATION, if (i.batteryOptimizationIgnored) HealthStatus.OK else HealthStatus.WARNING, if (i.batteryOptimizationIgnored) FixAction.NONE else FixAction.OPEN_BATTERY_SETTINGS))
        add(HealthRow(HealthItem.POWER_SAVE, if (i.powerSaveActive) HealthStatus.WARNING else HealthStatus.OK, if (i.powerSaveActive) FixAction.OPEN_POWER_SAVE_SETTINGS else FixAction.NONE))
    }

    private fun permission(item: HealthItem, granted: Boolean) =
        HealthRow(item, if (granted) HealthStatus.OK else HealthStatus.WARNING, if (granted) FixAction.NONE else FixAction.REQUEST_PERMISSION)

    private fun mask(ip: String?) = ip?.substringBeforeLast('.', "")?.let { "$it.x" } ?: "?"

    /** Ringkasan untuk chip/ikon: status terburuk. */
    fun overall(rows: List<HealthRow>): HealthStatus = rows.maxOfOrNull { it.status } ?: HealthStatus.OK
}
