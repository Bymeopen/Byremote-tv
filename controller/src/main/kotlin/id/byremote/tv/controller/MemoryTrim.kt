package id.byremote.tv.controller

/**
 * Level log untuk `onTrimMemory`. Hanya RUNNING_LOW (10) dan RUNNING_CRITICAL (15) berarti tekanan memori saat aplikasi di depan.
 * UI_HIDDEN (20) dan BACKGROUND (40) adalah sinyal rutin saat aplikasi masuk latar: bukan peringatan. MODERATE (60) dan COMPLETE (80)
 * berarti proses berpeluang dimatikan. Sebelumnya semua level >= 10 dicatat WARN sehingga log penuh peringatan palsu.
 */
object MemoryTrim {
    fun levelFor(trimLevel: Int): LogLevel = when {
        trimLevel == 10 || trimLevel == 15 -> LogLevel.WARN
        trimLevel >= 60 -> LogLevel.INFO
        else -> LogLevel.DEBUG
    }

    /** Nama konstanta untuk dibaca manusia di log; angka tak dikenal dikembalikan apa adanya. */
    fun nameOf(trimLevel: Int): String = when (trimLevel) {
        5 -> "RUNNING_MODERATE"; 10 -> "RUNNING_LOW"; 15 -> "RUNNING_CRITICAL"; 20 -> "UI_HIDDEN"; 40 -> "BACKGROUND"; 60 -> "MODERATE"; 80 -> "COMPLETE"
        else -> "LEVEL_$trimLevel"
    }
}
