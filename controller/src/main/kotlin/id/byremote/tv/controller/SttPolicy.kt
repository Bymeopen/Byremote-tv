package id.byremote.tv.controller

/**
 * Keputusan dikte suara di HP (SpeechRecognizer) sebagai fungsi murni, supaya bisa diuji tanpa perangkat.
 * Dasar: log nyata POCO, dua dari tiga percobaan gagal seketika dengan error 7 tanpa `ready`, satu `speech_begin` lalu error 7.
 */
object SttPolicy {
    // Kode error SpeechRecognizer (nilai tetap dari Android SDK; modul ini tidak bergantung pada Android).
    const val ERROR_CLIENT = 5
    const val ERROR_SPEECH_TIMEOUT = 6
    const val ERROR_NO_MATCH = 7
    const val ERROR_RECOGNIZER_BUSY = 8
    const val ERROR_INSUFFICIENT_PERMISSIONS = 9
    const val ERROR_SERVER_DISCONNECTED = 11

    /** Gagal sebelum ini dan tanpa `ready` dianggap "seketika": layanan belum siap, bukan ucapan yang tidak dikenali. */
    const val INSTANT_FAIL_MS = 1_500L

    /** Tombol ditahan sekurangnya selama ini (dan layanan sudah siap) baru dilepas = berhenti mendengarkan. */
    const val MIN_HOLD_MS = 1_500L

    /** Paket aplikasi Google yang menyediakan layanan pengenal ucapan. */
    const val GOOGLE_PACKAGE = "com.google.android.googlequicksearchbox"

    enum class Message { PERMISSION, NOT_RECOGNISED, UNAVAILABLE }

    sealed interface Decision {
        /** Hasil akhir kosong, tetapi ada teks sementara: pakai itu. */
        data class UsePartial(val text: String) : Decision
        /** Coba lagi; [explicitGoogle] = buat pengenal dari layanan Google secara eksplisit. */
        data class Retry(val explicitGoogle: Boolean) : Decision
        data class Show(val message: Message) : Decision
        /** Suara tidak bisa diandalkan: arahkan ke keyboard HP (ikon mikrofon keyboard) bila ada saluran teks. */
        data object FallbackKeyboard : Decision
    }

    /**
     * @param attempt percobaan otomatis ke-berapa dalam satu tekanan (0 = pertama)
     * @param consecutiveFailures kegagalan berturut-turut antar tekanan, termasuk yang sedang diputuskan (>= 1)
     * @param explicitGoogleAvailable layanan Google ditemukan di sistem, bukan yang sedang dipakai, dan belum dicoba
     */
    data class Failure(
        val error: Int,
        val readySeen: Boolean,
        val elapsedMs: Long,
        val partial: String?,
        val attempt: Int,
        val consecutiveFailures: Int,
        val explicitGoogleAvailable: Boolean,
    )

    fun decide(f: Failure): Decision {
        val noMatch = f.error == ERROR_NO_MATCH || f.error == ERROR_SPEECH_TIMEOUT
        val partial = f.partial?.takeIf { it.isNotBlank() }
        if (noMatch && partial != null) return Decision.UsePartial(partial)
        if (f.error == ERROR_INSUFFICIENT_PERMISSIONS) return Decision.Show(Message.PERMISSION)
        val instant = !f.readySeen && f.elapsedMs < INSTANT_FAIL_MS
        val retriable = instant && f.error in RETRIABLE
        if (retriable && f.attempt == 0) return Decision.Retry(explicitGoogle = false)
        if (retriable && f.attempt == 1 && f.explicitGoogleAvailable) return Decision.Retry(explicitGoogle = true)
        // Percobaan habis. Ucapan yang tidak dikenali setelah layanan siap hanya perlu pesan, kecuali sudah berulang.
        val serviceProblem = !f.readySeen || !noMatch
        if (serviceProblem || f.consecutiveFailures >= 2) return Decision.FallbackKeyboard
        return Decision.Show(Message.NOT_RECOGNISED)
    }

    /** Pesan bila cadangan keyboard HP tidak bisa dipakai (tidak ada saluran teks aktif). */
    fun messageWithoutFallback(f: Failure): Message =
        if ((f.error == ERROR_NO_MATCH || f.error == ERROR_SPEECH_TIMEOUT) && f.readySeen) Message.NOT_RECOGNISED else Message.UNAVAILABLE

    sealed interface Release {
        /** Ketukan singkat: tetap mendengarkan, ketukan kedua yang mengakhiri. */
        data object Latch : Release
        /** Tahan-bicara: lepas = berhenti mendengarkan dan hasil ditunggu. */
        data object StopListening : Release
    }

    /** Lepas tombol Suara pada jalur dikte: sebelum layanan siap atau setelah ketukan singkat jangan membatalkan sesi. */
    fun onRelease(readySeen: Boolean, heldMs: Long): Release =
        if (!readySeen || heldMs < MIN_HOLD_MS) Release.Latch else Release.StopListening

    /** [component] dari Settings.Secure voice_recognition_service ("paket/kelas"); kosong atau bukan Google = bukan Google. */
    fun isGoogleService(component: String?): Boolean = component?.substringBefore('/')?.trim() == GOOGLE_PACKAGE

    private val RETRIABLE = setOf(ERROR_CLIENT, ERROR_NO_MATCH, ERROR_RECOGNIZER_BUSY, ERROR_SERVER_DISCONNECTED)
}
