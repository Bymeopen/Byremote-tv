package id.byremote.tv.ac

import android.content.res.AssetManager
import java.io.InputStream
import id.byremote.tv.driver.ir.BroadlinkIr
import org.json.JSONObject

/** Daftar model AC di aset `ac-smartir/<Merek>/<id>.json`. Hanya nama berkas dibaca sampai model dipilih. */
/** Sumber berkas (aset aplikasi di produksi, folder `ir-db` di tes). */
interface AcFiles {
    fun list(path: String): List<String>
    fun open(path: String): InputStream
}

class AssetAcFiles(private val assets: AssetManager) : AcFiles {
    override fun list(path: String): List<String> = assets.list(path)?.toList().orEmpty()
    override fun open(path: String): InputStream = assets.open(path)
}

class AcCatalog(private val files: AcFiles) {
    constructor(assets: AssetManager) : this(AssetAcFiles(assets))

    /** Merek → jalur berkas, merek urut abjad (tanpa membedakan kapital). */
    fun brands(): Map<String, List<String>> =
        files.list(ROOT).sortedBy { it.lowercase() }.associateWith { b -> files.list("$ROOT/$b").filter { it.endsWith(".json") }.sortedBy { it.removeSuffix(".json").toIntOrNull() ?: 0 }.map { "$ROOT/$b/$it" } }.filterValues { it.isNotEmpty() }

    fun load(path: String): AcModel? = runCatching { AcModel(path, JSONObject(files.open(path).bufferedReader().use { it.readText() })) }.getOrNull()

    /** Kandidat uji untuk [paths]: model dengan kode uji valid, kode identik hanya sekali (banyak model berbagi kode yang sama). */
    fun candidates(paths: List<String>): List<AcModel> {
        val seen = HashSet<String>(); val out = ArrayList<AcModel>()
        for (p in paths) {
            val m = load(p) ?: continue
            val code = m.trialCode() ?: continue
            if (BroadlinkIr.decode(code) == null) continue
            if (seen.add(code)) out += m
        }
        return out
    }

    companion object { const val ROOT = "ac-smartir" }
}
