package id.byremote.tv.ac

/** Pengaturan AC yang dipilih pengguna; [AcModel.command] memetakannya ke satu kode IR. Selalu dinormalkan terhadap model. */
data class AcState(val mode: String, val fan: String, val temp: Int?) {
    fun normalize(m: AcModel): AcState {
        val mode = this.mode.takeIf { it in m.modes } ?: m.modes.firstOrNull() ?: return this
        val fans = m.fans(mode)
        val fan = this.fan.takeIf { it in fans } ?: (if ("auto" in fans) "auto" else fans.firstOrNull()) ?: return copy(mode = mode)
        val temps = m.temps(mode, fan)
        val temp = if (temps.isEmpty()) null else (this.temp?.takeIf { it in temps } ?: temps.minByOrNull { kotlin.math.abs(it - (this.temp ?: defaultTemp(m))) })
        return AcState(mode, fan, temp)
    }

    fun withMode(m: AcModel, mode: String) = copy(mode = mode).normalize(m)
    fun withFan(m: AcModel, fan: String) = copy(fan = fan).normalize(m)

    /** Naik/turun satu langkah di antara suhu yang punya kode; tidak berubah di ujung rentang atau bila mode tanpa suhu. */
    fun stepTemp(m: AcModel, up: Boolean): AcState {
        val temps = m.temps(mode, fan); val cur = temp ?: return this
        val next = if (up) temps.firstOrNull { it > cur } else temps.lastOrNull { it < cur }
        return if (next == null) this else copy(temp = next)
    }

    fun command(m: AcModel): String? = m.command(mode, fan, temp)

    companion object {
        fun initial(m: AcModel) = AcState(m.modes.firstOrNull() ?: "cool", "auto", null).normalize(m)
        private fun defaultTemp(m: AcModel) = if (m.fahrenheit) 75 else 24
    }
}
