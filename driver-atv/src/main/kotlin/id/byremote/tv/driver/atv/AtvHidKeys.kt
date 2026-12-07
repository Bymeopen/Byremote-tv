package id.byremote.tv.driver.atv

import remote.Remotemessage.RemoteKeyCode

/**
 * Peta usage keyboard HID (halaman 0x07) ke tombol Android untuk Remote v2, supaya Pusat Input bisa mengirim F1-F12, Esc, Tab,
 * Home/End, PgUp/PgDn, Insert, Delete dan panah lewat Wi-Fi. Remote v2 hanya membawa satu tombol per pesan, tanpa pengubah (Ctrl/Alt/Shift/Win).
 */
object AtvHidKeys {
    fun codeFor(usage: Int): RemoteKeyCode? = when (usage) {
        in 0x3A..0x45 -> RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_F1_VALUE + (usage - 0x3A)) // F1..F12
        0x28 -> RemoteKeyCode.KEYCODE_ENTER
        0x29 -> RemoteKeyCode.KEYCODE_ESCAPE
        0x2A -> RemoteKeyCode.KEYCODE_DEL
        0x2B -> RemoteKeyCode.KEYCODE_TAB
        0x2C -> RemoteKeyCode.KEYCODE_SPACE
        0x49 -> RemoteKeyCode.KEYCODE_INSERT
        0x4A -> RemoteKeyCode.KEYCODE_MOVE_HOME
        0x4B -> RemoteKeyCode.KEYCODE_PAGE_UP
        0x4C -> RemoteKeyCode.KEYCODE_FORWARD_DEL
        0x4D -> RemoteKeyCode.KEYCODE_MOVE_END
        0x4E -> RemoteKeyCode.KEYCODE_PAGE_DOWN
        0x4F -> RemoteKeyCode.KEYCODE_DPAD_RIGHT
        0x50 -> RemoteKeyCode.KEYCODE_DPAD_LEFT
        0x51 -> RemoteKeyCode.KEYCODE_DPAD_DOWN
        0x52 -> RemoteKeyCode.KEYCODE_DPAD_UP
        else -> null
    }
}
