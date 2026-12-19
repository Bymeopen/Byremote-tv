package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.FailReasons
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.MouseMove
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.TvDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Tombol logis → report HID: consumer control bila ada usage-nya, selain itu tombol keyboard (panah/Enter/digit). */
object HidKeyMap {
    sealed interface Target {
        data class Consumer(val usage: Int) : Target
        data class Keyboard(val usage: Int) : Target
        /** Percobaan: tombol gamepad ([buttons], bit 0 = A) dan/atau arah hat. */
        data class Gamepad(val buttons: Int, val hat: Int) : Target
    }

    /** Dalam profil GAMEPAD, panah dan OK jadi hat/tombol A; tombol keyboard (digit) tidak ada di deskriptor sehingga tidak didukung. */
    fun targetFor(key: RemoteKey, profile: HidProfile): Target? {
        if (profile == HidProfile.MOUSE) return null // touchpad murni: tidak ada tombol, hanya gerakan dan klik
        if (profile != HidProfile.GAMEPAD) return targetFor(key)
        return when (key) {
            RemoteKey.UP -> Target.Gamepad(0, HidDescriptors.HAT_UP)
            RemoteKey.DOWN -> Target.Gamepad(0, HidDescriptors.HAT_DOWN)
            RemoteKey.LEFT -> Target.Gamepad(0, HidDescriptors.HAT_LEFT)
            RemoteKey.RIGHT -> Target.Gamepad(0, HidDescriptors.HAT_RIGHT)
            RemoteKey.OK -> Target.Gamepad(HidDescriptors.GAMEPAD_BUTTON_A, HidDescriptors.HAT_NEUTRAL)
            else -> targetFor(key).takeIf { it is Target.Consumer }
        }
    }

    private const val KEY_RIGHT = 0x4F
    private const val KEY_LEFT = 0x50
    private const val KEY_DOWN = 0x51
    private const val KEY_UP = 0x52
    private const val KEY_ENTER = 0x28

    fun targetFor(key: RemoteKey): Target? = when (key) {
        RemoteKey.POWER -> Target.Consumer(ConsumerUsage.POWER)
        RemoteKey.MUTE -> Target.Consumer(ConsumerUsage.MUTE)
        RemoteKey.VOL_UP -> Target.Consumer(ConsumerUsage.VOLUME_UP)
        RemoteKey.VOL_DOWN -> Target.Consumer(ConsumerUsage.VOLUME_DOWN)
        RemoteKey.HOME -> Target.Consumer(ConsumerUsage.HOME)
        RemoteKey.BACK -> Target.Consumer(ConsumerUsage.BACK)
        RemoteKey.MENU -> Target.Consumer(ConsumerUsage.MENU)
        RemoteKey.PLAY_PAUSE -> Target.Consumer(ConsumerUsage.PLAY_PAUSE)
        RemoteKey.NEXT -> Target.Consumer(ConsumerUsage.NEXT)
        RemoteKey.PREVIOUS -> Target.Consumer(ConsumerUsage.PREVIOUS)
        RemoteKey.REWIND -> Target.Consumer(ConsumerUsage.REWIND)
        RemoteKey.FAST_FORWARD -> Target.Consumer(ConsumerUsage.FAST_FORWARD)
        RemoteKey.STOP -> Target.Consumer(ConsumerUsage.STOP)
        RemoteKey.UP -> Target.Keyboard(KEY_UP)
        RemoteKey.DOWN -> Target.Keyboard(KEY_DOWN)
        RemoteKey.LEFT -> Target.Keyboard(KEY_LEFT)
        RemoteKey.RIGHT -> Target.Keyboard(KEY_RIGHT)
        RemoteKey.OK -> Target.Keyboard(KEY_ENTER)
        RemoteKey.BACKSPACE -> Target.Keyboard(HidKeys.BACKSPACE) // log 7 Des: dulu null, sehingga Hapus di papan ketik tidak mengirim apa pun
        RemoteKey.DIGIT_0 -> HidKeyboardText.strokeFor('0')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_1 -> HidKeyboardText.strokeFor('1')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_2 -> HidKeyboardText.strokeFor('2')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_3 -> HidKeyboardText.strokeFor('3')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_4 -> HidKeyboardText.strokeFor('4')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_5 -> HidKeyboardText.strokeFor('5')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_6 -> HidKeyboardText.strokeFor('6')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_7 -> HidKeyboardText.strokeFor('7')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_8 -> HidKeyboardText.strokeFor('8')?.let { Target.Keyboard(it.keyCode) }
        RemoteKey.DIGIT_9 -> HidKeyboardText.strokeFor('9')?.let { Target.Keyboard(it.keyCode) }
        // Tidak ada usage consumer yang dipakai v1 untuk tombol berikut; UI menampilkannya nonaktif dengan alasan.
        RemoteKey.CHANNEL_UP, RemoteKey.CHANNEL_DOWN,
        RemoteKey.GUIDE, RemoteKey.INPUT, RemoteKey.INFO, RemoteKey.RED, RemoteKey.GREEN, RemoteKey.YELLOW, RemoteKey.BLUE, RemoteKey.SETTINGS -> null
    }
}

class HidTvDriver(private val manager: BtHidManager, private val input: HidInput, scope: CoroutineScope) : TvDriver {
    override val channel = ChannelType.BT_HID
    private val gamepad get() = manager.profile == HidProfile.GAMEPAD
    // Profil GAMEPAD tidak punya deskriptor keyboard dan mouse, jadi ketik teks dan touchpad tidak ditawarkan.
    private val mouseOnly get() = manager.profile == HidProfile.MOUSE
    override val capabilities get() = when {
        mouseOnly -> setOf(Cap.MOUSE)
        gamepad -> setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF)
        else -> setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.TEXT, Cap.MOUSE)
    }
    override val supportedKeys: Set<RemoteKey> get() = RemoteKey.entries.filter { HidKeyMap.targetFor(it, manager.profile) != null }.toSet()
    private val mutableHealth = MutableStateFlow(Health.FAILED)
    override val health: StateFlow<Health> get() = mutableHealth

    private val watcher: Job = scope.launch {
        manager.state.collect {
            // Hanya CONNECTED yang bisa mengirim. DEGRADED akan lolos filter orkestrator dan memblokir fallback ke IR.
            mutableHealth.value = if (it is HidState.Connected) Health.OK else Health.FAILED
        }
    }

    fun close() = watcher.cancel()

    override suspend fun send(command: Command): CommandResult {
        if (gamepad && (command.cap == Cap.TEXT || command.cap == Cap.MOUSE)) return CommandResult.Unsupported
        if (mouseOnly && command.cap != Cap.MOUSE) return CommandResult.Unsupported
        val result = when (command.cap) {
            Cap.TEXT -> input.typeText(command.payload as? String ?: return CommandResult.Unsupported)
            Cap.MOUSE -> if (command.name == "click") input.clickMouse(((command.payload as? MouseMove)?.buttons ?: 1).takeIf { it in 1..7 } ?: 1) else (command.payload as? MouseMove ?: return CommandResult.Unsupported).let { input.moveMouse(it.dx, it.dy, it.buttons) }
            Cap.NAV, Cap.VOLUME, Cap.POWER_OFF -> when (val t = HidKeyMap.targetFor(command.payload as? RemoteKey ?: return CommandResult.Unsupported, manager.profile)) {
                is HidKeyMap.Target.Consumer -> input.pressConsumer(t.usage)
                is HidKeyMap.Target.Keyboard -> input.pressKeyboardKey(t.usage)
                is HidKeyMap.Target.Gamepad -> input.pressGamepad(t.buttons, t.hat)
                null -> return CommandResult.Unsupported
            }
            else -> return CommandResult.Unsupported
        }
        return when (result) {
            is InputResult.Sent -> CommandResult.Ok
            InputResult.NotConnected -> CommandResult.Failed(FailReasons.NOT_CONNECTED)
            InputResult.SendFailed -> CommandResult.Failed(FailReasons.REPORT_REJECTED)
        }
    }
}
