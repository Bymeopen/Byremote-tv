package id.byremote.tv.driver.ir

/** Satu berkas AC: [label] "Merek/Model", sinyal-sinyalnya, dan sinyal uji (perintah nyala). */
class AcProfile(val label: String, val signals: List<IrSignal>, val trial: IrSignal?) {
    /** Nama tombol unik sesuai urutan berkas. */
    val buttons: List<String> get() = signals.map { it.name }.distinct()
    fun signal(name: String): IrSignal? = signals.firstOrNull { it.name == name }
}

/**
 * Profil AC dari berkas `.ir` (database/ac). Berbeda dengan TV, berkas AC memuat satu sinyal per KEADAAN
 * (mode, suhu, kipas), jadi aplikasi hanya meneruskan sinyal yang direkam; tidak ada encoder terstruktur.
 */
object AcProfiles {
    private val POWER_ON = listOf("power_on", "poweron", "on", "power", "on_off", "power_toggle")

    /** Sinyal uji: nama dikenali sebagai "nyala"; bila tidak ada, sinyal pertama yang bisa di-encode. */
    fun trialSignal(signals: List<IrSignal>): IrSignal? {
        val ok = signals.filter { (IrEncoder.encode(it) as? EncodeResult.Encoded) != null }
        val byName = POWER_ON.firstNotNullOfOrNull { n -> ok.firstOrNull { it.name.lowercase().replace(" ", "_") == n } }
        return byName ?: ok.firstOrNull()
    }

    /** Berkas tanpa sinyal yang bisa di-encode dilewati. [priority] membuat merek tertentu diuji lebih awal (stabil untuk sisanya). */
    fun from(files: List<Pair<String, ParseResult>>, priority: List<String> = emptyList()): List<AcProfile> =
        files.mapNotNull { (label, parsed) -> trialSignal(parsed.signals)?.let { AcProfile(label, parsed.signals, it) } }
            .sortedBy { p -> priority.indexOfFirst { p.label.contains(it, ignoreCase = true) }.let { if (it < 0) priority.size else it } }

    fun pattern(signal: IrSignal): IrPattern? = (IrEncoder.encode(signal) as? EncodeResult.Encoded)?.pattern
}
