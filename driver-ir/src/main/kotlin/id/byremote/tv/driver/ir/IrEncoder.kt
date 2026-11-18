package id.byremote.tv.driver.ir

/**
 * Konversi sinyal ke pola µs. Waktu protokol berasal dari spesifikasi publik yang dibaca [Perkiraan] dan
 * dicek terhadap tangkapan raw nyata di IrEncoderRealDataTest; perilaku di TV sebenarnya = PENDING-DEVICE (S-15).
 */
object IrEncoder {
    /**
     * @param rc5Toggle bit toggle RC5: harus berganti pada setiap penekanan baru dan tetap sama selama ditahan; bila tidak,
     * penerima menganggap tekanan berikutnya sebagai pengulangan dan mengabaikannya. Diabaikan oleh protokol lain.
     */
    fun encode(signal: IrSignal, rc5Toggle: Boolean = false): EncodeResult = when (signal) {
        is IrSignal.Raw -> raw(signal)
        is IrSignal.Parsed -> parsed(signal, rc5Toggle)
    }

    private fun raw(s: IrSignal.Raw): EncodeResult {
        val pattern = IrPattern(s.frequencyHz, s.durationsUs)
        return if (pattern.totalUs >= IrPattern.MAX_TOTAL_US) {
            EncodeResult.Invalid("Pola ${pattern.totalUs / 1000} ms melebihi batas 2 detik")
        } else EncodeResult.Encoded(pattern)
    }

    private fun parsed(s: IrSignal.Parsed, rc5Toggle: Boolean): EncodeResult = when (s.protocol) {
        "NEC" -> pulseDistance(38_000, NEC, bytes(s.address and 0xFF, (s.address and 0xFF).inv() and 0xFF, s.command and 0xFF, (s.command and 0xFF).inv() and 0xFF))
        "NECext" -> pulseDistance(38_000, NEC, bytes(s.address and 0xFF, (s.address shr 8) and 0xFF, s.command and 0xFF, (s.command shr 8) and 0xFF))
        "Samsung32" -> pulseDistance(38_000, SAMSUNG, bytes(s.address and 0xFF, s.address and 0xFF, s.command and 0xFF, (s.command and 0xFF).inv() and 0xFF))
        "RC5" -> rc5(s, rc5Toggle)
        "SIRC" -> sirc(s, addressBits = 5)
        "SIRC15" -> sirc(s, addressBits = 8)
        "SIRC20" -> sirc(s, addressBits = 13)
        else -> EncodeResult.Unsupported(s.protocol) // NEC42, Kaseikyo, RC6, RC5X, RCA, Pioneer, dll.: belum diimplementasikan
    }

    private fun bytes(vararg v: Long): List<Int> = v.map { it.toInt() }

    private class PulseDistance(val headerMark: Int, val headerSpace: Int, val bitMark: Int, val zeroSpace: Int, val oneSpace: Int)

    private val NEC = PulseDistance(9_000, 4_500, 560, 560, 1_690)
    private val SAMSUNG = PulseDistance(4_500, 4_500, 550, 550, 1_650)

    /** Bit dikirim LSB dulu per byte; diakhiri satu mark penutup. */
    private fun pulseDistance(carrier: Int, t: PulseDistance, data: List<Int>): EncodeResult {
        val out = ArrayList<Int>(2 + data.size * 16 + 1)
        out += t.headerMark; out += t.headerSpace
        for (byte in data) for (bit in 0 until 8) {
            out += t.bitMark
            out += if ((byte shr bit) and 1 == 1) t.oneSpace else t.zeroSpace
        }
        out += t.bitMark
        return EncodeResult.Encoded(IrPattern(carrier, out.toIntArray()))
    }

    private const val RC5_HALF_US = 889
    private const val RC5_ADDRESS_BITS = 5
    private const val RC5_COMMAND_BITS = 6

    private fun rc5(s: IrSignal.Parsed, toggle: Boolean): EncodeResult {
        if (s.address >= (1L shl RC5_ADDRESS_BITS)) return EncodeResult.Invalid("Alamat RC5 melebihi 5 bit")
        if (s.command >= (1L shl RC5_COMMAND_BITS)) return EncodeResult.Invalid("Perintah RC5 melebihi 6 bit (RC5X tidak didukung)")
        // S1=1, S2=1 (field), toggle, alamat 5 bit MSB dulu, perintah 6 bit MSB dulu.
        val bits = ArrayList<Int>().apply {
            add(1); add(1); add(if (toggle) 1 else 0)
            for (i in RC5_ADDRESS_BITS - 1 downTo 0) add(((s.address shr i) and 1).toInt())
            for (i in RC5_COMMAND_BITS - 1 downTo 0) add(((s.command shr i) and 1).toInt())
        }
        // Manchester: 1 = mati lalu menyala, 0 = menyala lalu mati. Gabungkan setengah-bit sejenis; buang ruang awal.
        val levels = bits.flatMap { if (it == 1) listOf(false, true) else listOf(true, false) }
        val out = ArrayList<Int>()
        var current = levels.first()
        var run = 0
        for (level in levels) {
            if (level == current) run += RC5_HALF_US else { out += run; current = level; run = RC5_HALF_US }
        }
        out += run
        val firstIsSpace = !levels.first()
        val trimmed = if (firstIsSpace) out.drop(1) else out
        return EncodeResult.Encoded(IrPattern(36_000, trimmed.toIntArray()))
    }

    private const val SIRC_COMMAND_BITS = 7
    private const val SIRC_FRAME_PERIOD_US = 45_000
    private const val SIRC_FRAMES = 3 // perangkat Sony biasanya butuh ≥2 pengulangan frame [Perkiraan]

    private fun sirc(s: IrSignal.Parsed, addressBits: Int): EncodeResult {
        if (s.command >= (1L shl SIRC_COMMAND_BITS)) return EncodeResult.Invalid("Perintah SIRC melebihi 7 bit")
        if (s.address >= (1L shl addressBits)) return EncodeResult.Invalid("Alamat SIRC melebihi $addressBits bit")
        val frame = ArrayList<Int>().apply {
            add(2_400); add(600)
            val value = s.command or (s.address shl SIRC_COMMAND_BITS)
            for (i in 0 until SIRC_COMMAND_BITS + addressBits) {
                add(if ((value shr i) and 1L == 1L) 1_200 else 600)
                add(600)
            }
            removeAt(lastIndex) // ruang penutup bukan bagian dari frame; jeda antar-frame dihitung terpisah
        }
        val frameUs = frame.sumOf { it.toLong() }
        val gap = (SIRC_FRAME_PERIOD_US - frameUs).coerceAtLeast(600).toInt()
        val out = ArrayList<Int>()
        repeat(SIRC_FRAMES) { n -> if (n > 0) out += gap; out += frame }
        return EncodeResult.Encoded(IrPattern(40_000, out.toIntArray()))
    }
}
