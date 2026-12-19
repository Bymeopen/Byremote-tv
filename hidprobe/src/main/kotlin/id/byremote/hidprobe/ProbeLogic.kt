package id.byremote.hidprobe

import java.util.Locale

/** Asal sebuah perangkat input: dipakai supaya perangkat bawaan HP tidak dikira perangkat Bluetooth. */
enum class Origin(val label: String) {
    /** Cocok dengan perangkat terpasang/ACL tersambung, atau Android menandainya eksternal. */
    BLUETOOTH("kemungkinan Bluetooth"),
    /** Perangkat bawaan HP (tombol fisik, PMIC, layar sentuh) atau perangkat virtual. */
    BUILTIN("bawaan HP"),
    /** Tidak cocok dengan keduanya: tidak bisa dipastikan. Tetap dihitung agar uji tidak melewatkan perangkat, tetapi diberi tanda. */
    UNKNOWN("asal tidak pasti");

    /** Event dari asal ini ikut daftar uji. */
    val counts: Boolean get() = this != BUILTIN
}

/** Penentu [Origin] yang murni (tanpa Android): semua masukan diberikan pemanggil. */
object InputOrigin {
    /** Potongan nama (huruf kecil) perangkat input bawaan yang lazim: tombol fisik, PMIC, layar sentuh, sidik jari, bukan perangkat Bluetooth. */
    private val BUILTIN_HINTS = listOf(
        "gpio-keys", "gpio_keys", "pmic", "qpnp", "xiaomi_touch", "touchscreen", "touch_input", "fingerprint", "goodix", "uinput", "power button", "sensor", "vts", "headset-keys",
    )

    fun norm(s: String?): String = s.orEmpty().trim().lowercase(Locale.ROOT)

    /**
     * @param btNames nama perangkat yang terpasang atau ACL tersambung (dibandingkan tanpa beda huruf besar).
     * @param external hasil InputDevice.isExternal bila bisa dibaca (null = API tidak tersedia).
     */
    fun classify(name: String?, virtual: Boolean, external: Boolean?, btNames: Set<String>): Origin {
        val n = norm(name)
        if (virtual) return Origin.BUILTIN
        if (n.isNotEmpty() && btNames.any { norm(it) == n }) return Origin.BLUETOOTH
        if (external == true) return Origin.BLUETOOTH
        if (BUILTIN_HINTS.any { it in n }) return Origin.BUILTIN
        if (external == false) return Origin.BUILTIN
        return Origin.UNKNOWN
    }

    /** Sumber sentuh murni (layar HP sendiri), bukan mouse/stylus/gamepad yang kebetulan lewat jalur sentuh. */
    fun isPureTouchscreen(source: Int): Boolean {
        val touch = android.view.InputDevice.SOURCE_TOUCHSCREEN
        // Setiap sumber berbagi bit kelas POINTER (0x2): harus dicocokkan penuh, bukan irisan bit.
        val others = listOf(
            android.view.InputDevice.SOURCE_MOUSE, android.view.InputDevice.SOURCE_STYLUS, android.view.InputDevice.SOURCE_GAMEPAD, android.view.InputDevice.SOURCE_JOYSTICK,
            android.view.InputDevice.SOURCE_TOUCHPAD, android.view.InputDevice.SOURCE_MOUSE_RELATIVE,
        )
        return (source and touch) == touch && others.none { (source and it) == it }
    }
}

/** Teks "event terakhir N dtk lalu / belum ada" untuk pita status. */
fun eventAgeText(lastEventMs: Long, nowMs: Long): String =
    if (lastEventMs <= 0L) "belum ada event" else "event terakhir ${"%.1f".format(Locale.US, (nowMs - lastEventMs).coerceAtLeast(0) / 1000.0)} dtk lalu"

/** Baris tanda sinkron untuk dicocokkan dengan log Byremote lewat epoch ms. */
fun markLine(n: Int, clock: String, epochMs: Long): String = "=== TANDA $n $clock epoch_ms=$epochMs ==="

/** Peringatan Inspeksi bila perangkat itu sudah terpasang dan sedang tersambung di sistem; null = aman. */
fun inspectWarning(address: String, bondedAddresses: Set<String>, connectedAddresses: Set<String>): String? {
    val a = address.uppercase(Locale.ROOT)
    val bonded = bondedAddresses.any { it.uppercase(Locale.ROOT) == a }
    val connected = connectedAddresses.any { it.uppercase(Locale.ROOT) == a }
    return if (bonded && connected) "Perangkat ini sudah terpasang dan tersambung di sistem. Inspeksi membuka koneksi GATT klien kedua; ini bisa mengganggu atau memutus koneksi input yang sedang berjalan. Lanjutkan?" else null
}

/** Ringkasan sesi untuk header laporan: jumlah event per jenis per perangkat sumber, perangkat input yang muncul, ACL per alamat. */
class SessionStats {
    private val events = java.util.TreeMap<String, Int>()
    private val appeared = LinkedHashSet<String>()
    private val acl = java.util.TreeMap<String, IntArray>() // [tersambung, terputus]

    @Synchronized fun onEvent(device: String, kind: String) { val k = "$device|$kind"; events[k] = (events[k] ?: 0) + 1 }
    @Synchronized fun onDeviceAppeared(description: String) { appeared += description }
    @Synchronized fun onAcl(address: String, connected: Boolean) { acl.getOrPut(address.uppercase(Locale.ROOT)) { IntArray(2) }[if (connected) 0 else 1]++ }

    @Synchronized fun summary(): String = buildString {
        appendLine("event per perangkat sumber: " + if (events.isEmpty()) "tidak ada" else events.entries.joinToString("; ") { (k, v) -> "${k.substringBefore('|')}: ${k.substringAfter('|')}=$v" })
        appendLine("perangkat input muncul sejak mulai: " + if (appeared.isEmpty()) "tidak ada" else appeared.joinToString("; "))
        append("ACL per alamat: " + if (acl.isEmpty()) "tidak ada" else acl.entries.joinToString("; ") { (a, c) -> "$a tersambung=${c[0]} terputus=${c[1]}" })
    }
}
