package id.byremote.tv.driver.ir

import id.byremote.tv.controller.RemoteKey

/** Satu set kode yang diuji: Power lalu Vol+. */
class IrCandidate(
    val label: String,
    val power: IrPattern,
    val volUp: IrPattern,
    /** Sinyal asal; bila ada, wizard meng-encode ulang dengan toggle RC5 bergantian pada tiap pengiriman. */
    val powerSignal: IrSignal? = null,
    val volUpSignal: IrSignal? = null,
)

object IrCandidates {
    /**
     * Membangun kandidat dari berkas (label berkas → hasil parse). Berkas tanpa Power/Vol+ yang dapat di-encode dilewati;
     * kandidat dengan pasangan pola identik hanya muncul sekali, supaya pengguna tidak menguji kode yang sama dua kali.
     * Nama sinyal dikenali lewat [IrKeyNames] (satu daftar alias); bila ada beberapa sinyal bernama sama, yang pertama
     * yang bisa di-encode dipakai.
     */
    fun from(files: List<Pair<String, ParseResult>>): List<IrCandidate> {
        val seen = HashSet<Pair<IrPattern, IrPattern>>()
        val out = ArrayList<IrCandidate>()
        for ((label, parsed) in files) {
            val (power, powerSignal) = encodable(parsed, RemoteKey.POWER) ?: continue
            val (volUp, volUpSignal) = encodable(parsed, RemoteKey.VOL_UP) ?: continue
            if (seen.add(power to volUp)) out += IrCandidate(label, power, volUp, powerSignal, volUpSignal)
        }
        return out
    }

    private fun encodable(parsed: ParseResult, key: RemoteKey): Pair<IrPattern, IrSignal>? =
        parsed.signals.firstNotNullOfOrNull { s ->
            if (IrKeyNames.keyFor(s.name) != key) null else (IrEncoder.encode(s) as? EncodeResult.Encoded)?.let { it.pattern to s }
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

    private var sends = 0

    /**
     * Pola yang harus dikirim sekarang, atau null bila wizard selesai. Setiap pemanggilan dianggap satu penekanan baru:
     * bit toggle RC5 berganti, supaya pengiriman ulang pada langkah yang sama tidak diabaikan TV.
     */
    fun currentPattern(): IrPattern? = (state as? State.Testing)?.let {
        val c = candidates[it.candidateIndex]
        val toggle = sends++ % 2 == 1
        val (pattern, signal) = if (it.step == Step.POWER) c.power to c.powerSignal else c.volUp to c.volUpSignal
        (signal?.let { s -> IrEncoder.encode(s, toggle) as? EncodeResult.Encoded })?.pattern ?: pattern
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
