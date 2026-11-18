package id.byremote.tv.driver.ir

/** Satu set kode yang diuji: Power lalu Vol+. */
class IrCandidate(val label: String, val power: IrPattern, val volUp: IrPattern)

object IrCandidates {
    private val POWER_NAMES = setOf("power")
    private val VOL_UP_NAMES = setOf("vol_up", "volume_up", "vol+", "vol_plus", "volup")

    /**
     * Membangun kandidat dari berkas (label berkas → hasil parse). Berkas tanpa Power/Vol+ yang dapat di-encode dilewati;
     * kandidat dengan pasangan pola identik hanya muncul sekali, supaya pengguna tidak menguji kode yang sama dua kali.
     */
    fun from(files: List<Pair<String, ParseResult>>): List<IrCandidate> {
        val seen = HashSet<Pair<IrPattern, IrPattern>>()
        val out = ArrayList<IrCandidate>()
        for ((label, parsed) in files) {
            val power = pattern(parsed, POWER_NAMES) ?: continue
            val volUp = pattern(parsed, VOL_UP_NAMES) ?: continue
            if (seen.add(power to volUp)) out += IrCandidate(label, power, volUp)
        }
        return out
    }

    private fun pattern(parsed: ParseResult, names: Set<String>): IrPattern? {
        val signal = parsed.signals.firstOrNull { it.name.lowercase() in names } ?: return null
        return (IrEncoder.encode(signal) as? EncodeResult.Encoded)?.pattern
    }
}

/**
 * Wizard "coba kode" (FR-IR-003): menguji tiap kandidat berurutan (Power, lalu Vol+). Set pertama yang
 * keduanya dikonfirmasi berhasil menjadi [State.Found]. Bila semua gagal: [State.Exhausted] (arahkan ke "kirim kode via GitHub").
 */
class CodeTrialWizard(private val candidates: List<IrCandidate>) {
    enum class Step { POWER, VOL_UP }

    sealed interface State {
        data class Testing(val candidateIndex: Int, val step: Step, val total: Int) : State
        data class Found(val candidate: IrCandidate) : State
        data object Exhausted : State
    }

    var state: State = if (candidates.isEmpty()) State.Exhausted else State.Testing(0, Step.POWER, candidates.size)
        private set

    /** Pola yang harus dikirim sekarang, atau null bila wizard selesai. */
    fun currentPattern(): IrPattern? = (state as? State.Testing)?.let {
        val c = candidates[it.candidateIndex]
        if (it.step == Step.POWER) c.power else c.volUp
    }

    /** Jawaban pengguna untuk langkah yang sedang diuji. Tidak berefek setelah wizard selesai. */
    fun answer(worked: Boolean) {
        val s = state as? State.Testing ?: return
        state = when {
            !worked -> advance(s.candidateIndex + 1)
            s.step == Step.POWER -> s.copy(step = Step.VOL_UP)
            else -> State.Found(candidates[s.candidateIndex])
        }
    }

    private fun advance(next: Int): State =
        if (next >= candidates.size) State.Exhausted else State.Testing(next, Step.POWER, candidates.size)
}
