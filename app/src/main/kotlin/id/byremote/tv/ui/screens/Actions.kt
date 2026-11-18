package id.byremote.tv.ui.screens

import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.NavMode

/** Seluruh aksi layar Remote. Layar bersifat stateless terhadap ini sehingga dapat diuji dengan implementasi palsu. */
interface RemoteActions {
    fun press(key: RemoteKey)
    fun holdStart(key: RemoteKey)
    fun holdEnd()
    fun powerFire()
    fun powerShortTap()
    fun micDown()
    fun micUp()
    fun reconnect()
    fun useIr()
    fun showReason(reason: DisabledReason)
    fun sendText(text: String)
    fun launchApp(link: String)
    fun openTvPicker()
    fun openHealth()
    fun openSettings()
    fun openTouchpad()
    fun setNavMode(mode: NavMode)
    fun mouseMove(dx: Int, dy: Int)
    fun mouseClick()
}

/** Pintasan aplikasi (FR-NET-004). Tautan adalah dugaan umum dan [Belum diverifikasi] terhadap TV nyata (S-03). */
class AppShortcut(val name: String, val link: String)

val DefaultAppShortcuts = listOf(
    AppShortcut("YouTube", "https://www.youtube.com"),
    AppShortcut("Netflix", "https://www.netflix.com"),
    AppShortcut("Prime Video", "https://app.primevideo.com"),
    AppShortcut("Disney+ Hotstar", "https://www.hotstar.com"),
    AppShortcut("Vidio", "https://www.vidio.com"),
    AppShortcut("Spotify", "https://open.spotify.com"),
)
