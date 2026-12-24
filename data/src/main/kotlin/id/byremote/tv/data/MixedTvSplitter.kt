package id.byremote.tv.data

import androidx.room.withTransaction

/**
 * Memisahkan TV lama yang memuat saluran Bluetooth BERSAMA saluran lain (Wi-Fi/vendor/IR) menjadi dua entri: TV asli tanpa Bluetooth dan
 * entri Bluetooth baru bernama "<nama> (<label>)". Wi-Fi dan Bluetooth satu TV tidak boleh bercampur (permintaan pengguna 16 Des; gabungan merusak).
 * Tidak menghapus apa pun: saluran Bluetooth dipindah (konfigurasi `mac=` utuh), TV asli tetap ada.
 */
class MixedTvSplitter(private val db: AppDatabase) {
    /** @return jumlah TV yang dipisah. */
    suspend fun split(bluetoothLabel: String): Int = db.withTransaction { // proses mati/gagal tulis di tengah: tidak boleh tersisa entri setengah jadi
        var n = 0
        for (room in db.rooms().all()) for (tv in db.tvs().byRoom(room.id)) {
            val channels = db.channels().forTv(tv.id)
            val bt = channels.firstOrNull { it.type == BT_TYPE } ?: continue
            if (channels.none { it.type != BT_TYPE }) continue
            val newId = db.tvs().insert(TvEntity(roomId = tv.roomId, name = "${tv.name.trim()} ($bluetoothLabel)", brand = "", os = "", lastIp = null, macWifi = null, macLan = null, mdnsId = null, certFingerprint = null))
            db.channels().upsert(bt.copy(tvId = newId))
            db.channels().deleteType(tv.id, BT_TYPE)
            n++
        }
        n
    }

    private companion object { const val BT_TYPE = "BT_HID" }
}
