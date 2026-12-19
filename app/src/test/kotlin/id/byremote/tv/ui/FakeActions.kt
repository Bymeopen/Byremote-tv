package id.byremote.tv.ui

import id.byremote.tv.controller.ChannelStatus
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.VolumeLevel
import id.byremote.tv.ui.screens.RemoteActions

/** Aksi palsu yang mencatat panggilan; layar stateless diuji tanpa ViewModel. */
class FakeActions : RemoteActions {
    val pressed = ArrayList<RemoteKey>()
    val reasons = ArrayList<DisabledReason>()
    val calls = ArrayList<String>()
    val texts = ArrayList<String>()
    val apps = ArrayList<String>()
    override fun press(key: RemoteKey) { pressed += key }
    val gridPressed = mutableListOf<RemoteKey>()
    var gridResets = 0
    override fun pressGrid(key: RemoteKey) { gridPressed += key }
    override fun resetGrid() { gridResets++ }
    override fun openShortcuts() { calls += "shortcuts" }
    override fun openInputCenter() { calls += "openInputCenter" }
    override fun micToggle() { calls += "micToggle" }
    override fun holdStart(key: RemoteKey) { calls += "holdStart:$key" }
    override fun holdEnd() { calls += "holdEnd" }
    override fun powerFire() { calls += "powerFire" }
    override fun powerShortTap() { calls += "powerShortTap" }
    override fun micDown() { calls += "micDown" }
    override fun micUp() { calls += "micUp" }
    override fun reconnect() { calls += "reconnect" }
    override fun makeDiscoverable() { calls += "makeDiscoverable" }
    override fun useIr() { calls += "useIr" }
    override fun showReason(reason: DisabledReason) { reasons += reason }
    override fun sendText(text: String): Boolean { texts += text; return true }
    val typed = ArrayList<String>()
    override fun typeKeys(text: String) { typed += text }
    override fun launchApp(link: String) { apps += link }
    override fun openTvPicker() { calls += "picker" }
    override fun openHealth() { calls += "health" }
    override fun openSettings() { calls += "settings" }
    override fun openTouchpad() { calls += "touchpad" }
    override fun setNavMode(mode: NavMode) { calls += "nav:$mode" }
    override fun mouseMove(dx: Int, dy: Int) { calls += "mouse:$dx,$dy" }
    override fun mouseClick() { calls += "mouseClick" }
    override fun mouseRightClick() { calls += "mouseRightClick" }
    override fun openBluetoothSettings() { calls += "openBluetoothSettings" }
}

object States {
    private val all = Cap.entries.toSet()
    fun v2(h: Health = Health.OK) = ChannelStatus(ChannelType.REMOTE_V2, all - Cap.MOUSE - Cap.VOICE, RemoteKey.entries.toSet(), h, true)
    fun hid(h: Health = Health.OK) = ChannelStatus(
        ChannelType.BT_HID, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.TEXT, Cap.MOUSE),
        RemoteKey.entries.filter { it !in setOf(RemoteKey.CHANNEL_UP, RemoteKey.CHANNEL_DOWN, RemoteKey.REWIND, RemoteKey.FAST_FORWARD, RemoteKey.GUIDE, RemoteKey.INPUT, RemoteKey.INFO) }.toSet(), h, true,
    )
    fun ir(h: Health = Health.OK) = ChannelStatus(ChannelType.IR, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.POWER_ON), setOf(RemoteKey.POWER, RemoteKey.VOL_UP, RemoteKey.VOL_DOWN, RemoteKey.MUTE), h, true)

    fun ui(vararg s: ChannelStatus, active: ChannelType? = ChannelType.REMOTE_V2, volume: VolumeLevel? = null, app: String? = null) =
        RemoteUiState.from(s.toList(), active, volume, app)
}
