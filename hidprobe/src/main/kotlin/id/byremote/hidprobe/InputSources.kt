package id.byremote.hidprobe

import android.view.InputDevice

/** Menerjemahkan bit sumber input Android ke nama yang bisa dibaca. */
object InputSources {
    private val FLAGS = listOf(
        InputDevice.SOURCE_KEYBOARD to "keyboard", InputDevice.SOURCE_DPAD to "dpad", InputDevice.SOURCE_GAMEPAD to "gamepad",
        InputDevice.SOURCE_JOYSTICK to "joystick", InputDevice.SOURCE_MOUSE to "mouse", InputDevice.SOURCE_MOUSE_RELATIVE to "mouse-relatif",
        InputDevice.SOURCE_TOUCHPAD to "touchpad", InputDevice.SOURCE_TRACKBALL to "trackball", InputDevice.SOURCE_TOUCHSCREEN to "layar-sentuh",
        InputDevice.SOURCE_STYLUS to "stylus",
    )

    /** Bit yang lebih spesifik dulu; sumber yang tidak dikenal dilaporkan sebagai angka heksadesimal. */
    fun describe(sources: Int): String {
        val names = FLAGS.filter { (sources and it.first) == it.first }.map { it.second }
        return if (names.isEmpty()) "0x%X".format(sources) else names.joinToString("+")
    }

    /** Sumber yang berarti "perangkat input yang dikendalikan lewat Bluetooth": bukan layar sentuh biasa. */
    fun isRemoteLike(sources: Int): Boolean = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD ||
        (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
        (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK || (sources and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
}
