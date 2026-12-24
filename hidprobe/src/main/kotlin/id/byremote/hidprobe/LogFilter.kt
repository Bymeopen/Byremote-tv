package id.byremote.hidprobe

/** Saringan TAMPILAN log. Salin, Simpan, dan Bagikan selalu memuat seluruh log. */
enum class LogFilter(val label: String) {
    ALL("Semua"), INPUT("Input"), BLE("BLE"), CLASSIC("Klasik"), SYSTEM("Sistem"), PROBLEM("Masalah");

    companion object {
        private val PROBLEM_WORDS = Regex("GAGAL|gagal|DITOLAK|ditolak|TIDAK DIJAWAB|TIDAK ADA|BELUM ada|TIDAK direkam|izin kurang|tidak tersedia")
        private val INPUT_PREFIXES = listOf("KEY ", "GERAK ", "SENTUH ", "Input:", "TERLIHAT:", "Pointer capture", "Daftar uji")
        private val SYSTEM_PREFIXES = listOf("BT:", "SYS:", "Izin:", "Siklus:", "Jendela:", "DIAGNOSA")

        /** Baris berisi kegagalan/penolakan. Penjelasan Inspeksi menyebut TIDAK DIJAWAB tetapi bukan kegagalan. */
        fun isProblem(line: String): Boolean = "BUKAN cacat" !in line && PROBLEM_WORDS.containsMatchIn(line)
        fun isMark(line: String): Boolean = "=== TANDA " in line

        /** [line] berbentuk "HH:mm:ss.SSS pesan". Baris TANDA lolos semua saringan agar tetap jadi patokan waktu. */
        fun matches(line: String, filter: LogFilter, query: String): Boolean {
            if (query.isNotBlank() && !line.contains(query.trim(), ignoreCase = true)) return false
            if (filter == ALL || isMark(line)) return true
            val message = line.substringAfter(' ')
            return when (filter) {
                ALL -> true
                INPUT -> INPUT_PREFIXES.any { message.startsWith(it) }
                BLE -> message.startsWith("BLE:") || message.startsWith("Inspeksi ")
                CLASSIC -> message.startsWith("Klasik:")
                SYSTEM -> SYSTEM_PREFIXES.any { message.startsWith(it) }
                PROBLEM -> isProblem(message)
            }
        }
    }
}
