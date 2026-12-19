package id.byremote.tv

import android.content.Context
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.DriverFlags
import id.byremote.tv.controller.Experimental
import id.byremote.tv.controller.ui.AppShortcut
import id.byremote.tv.controller.ui.AppShortcuts
import id.byremote.tv.controller.ui.ButtonSize
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.ThemeMode

/** Penyimpanan pengaturan di SharedPreferences (tanpa dependensi baru). Nilai tak dikenal jatuh ke default (aman terhadap versi lain). */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Penjelasan mikrofon sudah ditampilkan sebelum permintaan izin sistem (sekali; bukan bagian Settings pengguna). */
    fun micDisclosed(): Boolean = prefs.getBoolean("micDisclosed", false)
    fun setMicDisclosed() { prefs.edit().putBoolean("micDisclosed", true).apply() }

    private inline fun <reified E : Enum<E>> enumOf(key: String, default: E): E =
        prefs.getString(key, null)?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default

    fun load(): Settings {
        val d = Settings()
        return Settings(
            theme = enumOf("theme", d.theme), buttonSize = enumOf("buttonSize", d.buttonSize), defaultNav = enumOf("defaultNav", d.defaultNav),
            haptics = prefs.getBoolean("haptics", d.haptics), holdToRepeat = prefs.getBoolean("holdToRepeat", d.holdToRepeat),
            enterAsOk = prefs.getBoolean("enterAsOk", d.enterAsOk), physicalVolumeKeys = prefs.getBoolean("physicalVolumeKeys", d.physicalVolumeKeys),
            notificationActions = prefs.getBoolean("notificationActions", d.notificationActions),
            touchpadSensitivity = prefs.getInt("touchpadSensitivity", d.touchpadSensitivity).coerceIn(1, 3),
            swipeThresholdDp = prefs.getFloat("swipeThresholdDp", d.swipeThresholdDp), highContrast = prefs.getBoolean("highContrast", d.highContrast),
            verboseLog = prefs.getBoolean("verboseLog", d.verboseLog || id.byremote.tv.BuildConfig.DEBUG), // build debug: log lengkap bawaan (ctl_cmd, atv_rx/tx)
            btCompat = prefs.getBoolean("btCompat", d.btCompat),
            voicePhone = prefs.getBoolean("voicePhone", d.voicePhone),
            btHostConnect = prefs.getBoolean("btHostConnect", d.btHostConnect),
            hidAlwaysOn = prefs.getBoolean("hidAlwaysOn", d.hidAlwaysOn),
            btTransport = prefs.getString("btTransport", d.btTransport)?.takeIf { it == "CLASSIC" || it == "BLE" } ?: d.btTransport,
            btSubclass = prefs.getString("btSubclass", d.btSubclass)?.takeIf { it in setOf("REMOTE", "COMBO", "KEYBOARD", "UNCATEGORIZED", "GAMEPAD", "TOUCHPAD", "ALL") } ?: d.btSubclass,
        )
    }

    fun save(s: Settings) {
        prefs.edit()
            .putString("theme", s.theme.name).putString("buttonSize", s.buttonSize.name).putString("defaultNav", s.defaultNav.name)
            .putBoolean("haptics", s.haptics).putBoolean("holdToRepeat", s.holdToRepeat).putBoolean("enterAsOk", s.enterAsOk)
            .putBoolean("physicalVolumeKeys", s.physicalVolumeKeys).putBoolean("notificationActions", s.notificationActions)
            .putInt("touchpadSensitivity", s.touchpadSensitivity).putFloat("swipeThresholdDp", s.swipeThresholdDp).putBoolean("highContrast", s.highContrast).putBoolean("verboseLog", s.verboseLog).putBoolean("btCompat", s.btCompat).putBoolean("voicePhone", s.voicePhone).putString("btSubclass", s.btSubclass).putBoolean("btHostConnect", s.btHostConnect).putString("btTransport", s.btTransport).putBoolean("hidAlwaysOn", s.hidAlwaysOn)
            .apply()
    }

    /** Pintasan aplikasi; null di prefs = belum pernah disunting → bawaan. */
    fun loadShortcuts(): List<AppShortcut> = AppShortcuts.decode(prefs.getString("shortcuts", null))
    fun saveShortcuts(list: List<AppShortcut>) { prefs.edit().putString("shortcuts", AppShortcuts.encode(list)).apply() }
    fun resetShortcuts() { prefs.edit().remove("shortcuts").apply() }

    /** Kill switch per saluran dan fitur eksperimental; eksperimental mati default (FR-SET-002). */
    fun loadFlags(): DriverFlags {
        val channels = ChannelType.entries.filter { prefs.getBoolean("channel_${it.name}", true) }.toSet()
        val experimental = Experimental.entries.filter { prefs.getBoolean("exp_${it.name}", false) }.toSet()
        return DriverFlags(channels, experimental)
    }

    fun saveFlags(f: DriverFlags) {
        val e = prefs.edit()
        for (c in ChannelType.entries) e.putBoolean("channel_${c.name}", f.isEnabled(c))
        for (x in Experimental.entries) e.putBoolean("exp_${x.name}", f.isOn(x))
        e.apply()
    }
}
