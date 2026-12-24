package id.byremote.tv.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Cadangan daftar TV ke JSON dan pemulihannya. Isi: ruang, TV (nama, merek, OS, IP, MAC, id mDNS, waktu pakai) dan saluran
 * (jenis, prioritas, aktif, konfigurasi). Tidak ikut: sidik jari sertifikat dan kunci pasangan Wi-Fi, karena identitas pasangan
 * tidak bisa dipulihkan tanpa kuncinya; TV Wi-Fi perlu dipasangkan ulang setelah impor.
 *
 * Impor hanya MENAMBAH: TV yang sudah ada (id mDNS sama, atau nama+merek sama dalam ruang yang sama, atau MAC Bluetooth sama) dilewati dan tidak pernah ditimpa atau dihapus.
 */
object TvBackup {
    const val FORMAT = "byremote-tv-backup"
    const val VERSION = 1
    const val MAX_BYTES = 1_000_000
    private const val MAX_TVS = 500

    data class ImportResult(val added: Int, val skipped: Int)
    class InvalidBackup(message: String) : Exception(message)

    suspend fun export(db: AppDatabase, nowMs: Long = System.currentTimeMillis()): Pair<String, Int> {
        var count = 0
        val rooms = JSONArray()
        for (room in db.rooms().all()) {
            val tvs = JSONArray()
            for (tv in db.tvs().byRoom(room.id)) {
                val channels = JSONArray()
                for (c in db.channels().forTv(tv.id)) {
                    channels.put(JSONObject().put("type", c.type).put("priority", c.priority).put("enabled", c.enabled).put("config", c.config ?: JSONObject.NULL))
                }
                tvs.put(JSONObject()
                    .put("name", tv.name).put("brand", tv.brand).put("os", tv.os)
                    .put("lastIp", tv.lastIp ?: JSONObject.NULL).put("macWifi", tv.macWifi ?: JSONObject.NULL).put("macLan", tv.macLan ?: JSONObject.NULL)
                    .put("mdnsId", tv.mdnsId ?: JSONObject.NULL).put("lastUsedAt", tv.lastUsedAt).put("channels", channels))
                count++
            }
            rooms.put(JSONObject().put("name", room.name).put("tvs", tvs))
        }
        val root = JSONObject().put("format", FORMAT).put("version", VERSION).put("exportedAt", nowMs).put("rooms", rooms)
        return root.toString(2) to count
    }

    /** Memvalidasi seluruh berkas dulu; bila apa pun tidak sah, tidak ada baris yang ditulis. */
    suspend fun import(db: AppDatabase, text: String): ImportResult {
        if (text.length > MAX_BYTES) throw InvalidBackup("terlalu besar")
        val root = try { JSONObject(text) } catch (e: JSONException) { throw InvalidBackup("bukan JSON") }
        if (root.optString("format") != FORMAT) throw InvalidBackup("format")
        if (root.optInt("version", -1) !in 1..VERSION) throw InvalidBackup("versi")
        val rooms = try { parse(root) } catch (e: JSONException) { throw InvalidBackup("isi rusak") }
        if (rooms.sumOf { it.tvs.size } > MAX_TVS) throw InvalidBackup("terlalu banyak TV")
        var added = 0; var skipped = 0
        db.withTransaction {
            for (r in rooms) {
                val existing = db.rooms().all().firstOrNull { it.name == r.name }
                val roomId = existing?.id ?: db.rooms().insert(RoomEntity(name = r.name))
                for (t in r.tvs) {
                    val everyTv = db.rooms().all().flatMap { db.tvs().byRoom(it.id) } // identitas (mDNS, MAC) berlaku lintas ruang
                    val btMacs = t.channels.filter { it.type == "BT_HID" }.mapNotNull { it.config?.takeIf { c -> c.startsWith("mac=") } }
                    val dup = everyTv.any { h ->
                        (t.mdnsId != null && h.mdnsId == t.mdnsId) ||
                            (btMacs.isNotEmpty() && db.channels().forTv(h.id).any { c -> c.type == "BT_HID" && c.config in btMacs }) ||
                            (h.roomId == roomId && h.name.trim().take(80) == t.name && h.brand == t.brand && (t.brand.isNotEmpty() || h.lastIp == t.lastIp))
                    }
                    if (dup) { skipped++; continue }
                    val id = db.tvs().insert(TvEntity(roomId = roomId, name = t.name, brand = t.brand, os = t.os, lastIp = t.lastIp, macWifi = t.macWifi, macLan = t.macLan, mdnsId = t.mdnsId, certFingerprint = null, lastUsedAt = t.lastUsedAt.coerceIn(0, System.currentTimeMillis())))
                    for (c in t.channels) db.channels().upsert(ChannelEntity(id, c.type, c.priority, c.enabled, null, 0, c.config))
                    added++
                }
            }
        }
        return ImportResult(added, skipped)
    }

    private class PRoom(val name: String, val tvs: List<PTv>)
    private class PTv(val name: String, val brand: String, val os: String, val lastIp: String?, val macWifi: String?, val macLan: String?, val mdnsId: String?, val lastUsedAt: Long, val channels: List<PChannel>)
    private class PChannel(val type: String, val priority: Int, val enabled: Boolean, val config: String?)

    private fun JSONObject.str(k: String): String? = if (isNull(k) || !has(k)) null else getString(k)

    private fun parse(root: JSONObject): List<PRoom> = root.getJSONArray("rooms").let { ra ->
        (0 until ra.length()).map { i ->
            val r = ra.getJSONObject(i)
            val name = r.getString("name").trim().take(80).ifEmpty { throw JSONException("ruang tanpa nama") }
            val ta = r.getJSONArray("tvs")
            PRoom(name, (0 until ta.length()).map { j ->
                val t = ta.getJSONObject(j)
                val ca = t.optJSONArray("channels") ?: JSONArray()
                PTv(
                    t.getString("name").trim().take(80).ifEmpty { throw JSONException("TV tanpa nama") }, t.optString("brand", ""), t.optString("os", ""),
                    t.str("lastIp"), t.str("macWifi"), t.str("macLan"), t.str("mdnsId"), t.optLong("lastUsedAt", 0),
                    (0 until ca.length()).map { k ->
                        val c = ca.getJSONObject(k)
                        PChannel(c.getString("type").also { ty -> if (ty !in KNOWN_CHANNELS) throw JSONException("saluran tak dikenal") }, c.optInt("priority", 0), c.optBoolean("enabled", true), c.str("config"))
                    },
                )
            })
        }
    }

    private val KNOWN_CHANNELS = setOf("REMOTE_V2", "BT_HID", "IR", "VENDOR_LAN")
}
