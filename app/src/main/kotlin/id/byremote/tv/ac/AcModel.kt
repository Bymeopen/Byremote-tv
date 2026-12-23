package id.byremote.tv.ac

import org.json.JSONObject

/**
 * Satu model AC dari basis data SmartIR (MIT): setiap kombinasi mode/kipas/suhu punya SATU kode (keadaan lengkap), jadi aplikasi
 * hanya memilih kode yang sesuai pengaturan; tidak ada encoder. Kode berformat Broadlink Base64 ([id.byremote.tv.driver.ir.BroadlinkIr]).
 */
class AcModel(val path: String, private val json: JSONObject) {
    val brand: String = json.optString("manufacturer").trim()
    val models: String = json.optJSONArray("supportedModels")?.let { a -> (0 until a.length()).joinToString(", ") { a.optString(it) } }.orEmpty()
    val minTemp: Int = json.optInt("minTemperature", 16)
    val maxTemp: Int = json.optInt("maxTemperature", 30)
    /** SmartIR tidak menyebut satuan; suhu ≥ 50 pada rentang dianggap Fahrenheit. */
    val fahrenheit: Boolean get() = minTemp >= 50
    val step: Int = json.optDouble("precision", 1.0).let { if (it >= 1.0) it.toInt() else 1 }.coerceAtLeast(1)
    private val commands: JSONObject = json.optJSONObject("commands") ?: JSONObject()

    /** Mode yang punya kode, urut tetap (cool, heat, dry, fan_only, auto). */
    val modes: List<String> = MODE_ORDER.filter { commands.optJSONObject(it) != null }

    fun off(): String? = code(commands.opt("off"))

    fun fans(mode: String): List<String> = commands.optJSONObject(mode)?.keys()?.asSequence()?.toList().orEmpty().let { keys -> FAN_ORDER.filter { it in keys } + keys.filter { it !in FAN_ORDER } }

    /** Suhu yang punya kode untuk mode+kipas (kosong bila mode itu tanpa suhu, mis. fan_only). */
    fun temps(mode: String, fan: String): List<Int> =
        commands.optJSONObject(mode)?.optJSONObject(fan)?.keys()?.asSequence()?.mapNotNull { it.toIntOrNull() }?.sorted()?.toList().orEmpty()

    fun command(mode: String, fan: String, temp: Int?): String? {
        val node = commands.optJSONObject(mode)?.opt(fan) ?: return null
        return when (node) {
            is JSONObject -> temp?.let { code(node.opt(it.toString())) }
            else -> code(node)
        }
    }

    /** Hanya teks berisi yang merupakan kode. JSON `null` dan jenis lain dibuang (optString akan mengubahnya menjadi teks "null" lalu dikirim sebagai IR). */
    private fun code(v: Any?): String? = (v as? String)?.takeIf { it.isNotBlank() }

    /** Kode uji: dingin, kipas otomatis (atau pertama yang ada), suhu terdekat 24 °C (75 °F). Menyalakan AC yang sedang mati. */
    fun trialCode(): String? {
        val mode = if ("cool" in modes) "cool" else modes.firstOrNull() ?: return null
        val fan = fans(mode).let { f -> if ("auto" in f) "auto" else f.firstOrNull() } ?: return null
        val target = if (fahrenheit) 75 else 24
        val t = temps(mode, fan).minByOrNull { kotlin.math.abs(it - target) }
        return command(mode, fan, t)
    }

    companion object {
        val MODE_ORDER = listOf("cool", "heat", "dry", "fan_only", "auto")
        val FAN_ORDER = listOf("auto", "low", "mid", "medium", "high", "turbo")
    }
}
