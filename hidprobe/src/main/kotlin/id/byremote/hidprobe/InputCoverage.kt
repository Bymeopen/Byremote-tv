package id.byremote.hidprobe

import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/** Kemampuan input yang diuji; urutannya menjadi urutan daftar uji di layar. */
enum class Feature(val group: String, val label: String) {
    MOUSE_MOVE("Mouse", "Gerak kursor"), CLICK_LEFT("Mouse", "Klik kiri"), CLICK_RIGHT("Mouse", "Klik kanan"), CLICK_MIDDLE("Mouse", "Klik tengah"),
    CLICK_BACK("Mouse", "Tombol mundur"), CLICK_FORWARD("Mouse", "Tombol maju"), DRAG("Mouse", "Seret (tombol kiri ditahan sambil gerak)"),
    SCROLL_V("Mouse", "Gulir vertikal"), SCROLL_H("Mouse", "Gulir horizontal"),
    KEY_LETTER("Keyboard", "Huruf"), KEY_DIGIT("Keyboard", "Angka"), KEY_ENTER("Keyboard", "Enter"), KEY_EDIT("Keyboard", "Backspace/Delete"),
    KEY_SPECIAL("Keyboard", "Esc/Tab/Spasi"), KEY_ARROW("Keyboard", "Panah"), KEY_NAV("Keyboard", "Home/End/PgUp/PgDn/Insert"), KEY_FUNCTION("Keyboard", "F1-F12"),
    KEY_MODIFIER("Keyboard", "Ctrl/Alt/Shift/Win"), KEY_COMBO("Keyboard", "Kombinasi (mis. Ctrl+C)"),
    KEY_MEDIA("Media", "Tombol media/sistem"),
    PAD_BUTTON("Gamepad", "Tombol (A/B/X/Y/bahu/Start)"), PAD_DPAD("Gamepad", "D-pad (hat)"), PAD_STICK_LEFT("Gamepad", "Stik kiri"),
    PAD_STICK_RIGHT("Gamepad", "Stik kanan"), PAD_TRIGGER("Gamepad", "Pelatuk analog"),
}

/**
 * Mencatat kemampuan input yang SUDAH terlihat dari perangkat input Bluetooth, sehingga hasil uji Byremote terbaca sekilas
 * (✓ terlihat, ○ belum) tanpa membaca log. Murni logika: tidak memegang objek Android, jadi bisa diuji di JVM.
 */
class InputCoverage {
    private val seen = LinkedHashSet<Feature>()
    private var lastX = Float.NaN; private var lastY = Float.NaN

    val observed: Set<Feature> get() = seen.toSet()

    /** Mengembalikan fitur yang BARU terlihat pada event ini (kosong bila tidak ada yang baru). */
    fun onKey(keyCode: Int, down: Boolean, meta: Int, fromGamepad: Boolean): List<Feature> {
        if (!down) return emptyList()
        val found = ArrayList<Feature>()
        when (keyCode) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> found += Feature.KEY_LETTER
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9, in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> found += Feature.KEY_DIGIT
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> found += Feature.KEY_ENTER
            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> found += Feature.KEY_EDIT
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_SPACE -> found += Feature.KEY_SPECIAL
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> found += if (fromGamepad) Feature.PAD_DPAD else Feature.KEY_ARROW
            KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_INSERT -> found += Feature.KEY_NAV
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> found += Feature.KEY_FUNCTION
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT, KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT, KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> found += Feature.KEY_MODIFIER
            in KeyEvent.KEYCODE_BUTTON_A..KeyEvent.KEYCODE_BUTTON_MODE -> found += Feature.PAD_BUTTON
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_STOP,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_BRIGHTNESS_UP, KeyEvent.KEYCODE_BRIGHTNESS_DOWN, KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_CALCULATOR, KeyEvent.KEYCODE_EXPLORER, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_SLEEP, KeyEvent.KEYCODE_WAKEUP -> found += Feature.KEY_MEDIA
        }
        val isModifier = Feature.KEY_MODIFIER in found
        val comboMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_ALT_ON or KeyEvent.META_META_ON
        if (!isModifier && (meta and comboMeta) != 0 && keyCode !in KeyEvent.KEYCODE_BUTTON_A..KeyEvent.KEYCODE_BUTTON_MODE) found += Feature.KEY_COMBO
        return record(found)
    }

    /** [joystick]: sumber event berupa joystick/gamepad (bukan mouse). Sumbu bernilai 0 bila tidak ada. [relative]: x/y adalah delta (pointer capture), bukan posisi. */
    fun onMotion(
        actionMasked: Int, buttonState: Int, joystick: Boolean, x: Float, y: Float, z: Float, rz: Float, hatX: Float, hatY: Float,
        lTrigger: Float, rTrigger: Float, vScroll: Float, hScroll: Float,
        relative: Boolean = false,
    ): List<Feature> {
        val found = ArrayList<Feature>()
        if (joystick) {
            if (abs(x) > STICK_DEADZONE || abs(y) > STICK_DEADZONE) found += Feature.PAD_STICK_LEFT
            if (abs(z) > STICK_DEADZONE || abs(rz) > STICK_DEADZONE) found += Feature.PAD_STICK_RIGHT
            if (hatX != 0f || hatY != 0f) found += Feature.PAD_DPAD
            if (lTrigger > STICK_DEADZONE || rTrigger > STICK_DEADZONE) found += Feature.PAD_TRIGGER
        } else {
            if (vScroll != 0f) found += Feature.SCROLL_V
            if (hScroll != 0f) found += Feature.SCROLL_H
            if ((buttonState and MotionEvent.BUTTON_PRIMARY) != 0) found += Feature.CLICK_LEFT
            if ((buttonState and MotionEvent.BUTTON_SECONDARY) != 0) found += Feature.CLICK_RIGHT
            if ((buttonState and MotionEvent.BUTTON_TERTIARY) != 0) found += Feature.CLICK_MIDDLE
            if ((buttonState and MotionEvent.BUTTON_BACK) != 0) found += Feature.CLICK_BACK
            if ((buttonState and MotionEvent.BUTTON_FORWARD) != 0) found += Feature.CLICK_FORWARD
            val moved = if (relative) (actionMasked == MotionEvent.ACTION_MOVE || actionMasked == MotionEvent.ACTION_HOVER_MOVE) && (x != 0f || y != 0f)
                else (actionMasked == MotionEvent.ACTION_HOVER_MOVE || actionMasked == MotionEvent.ACTION_MOVE) && !lastX.isNaN() && (x != lastX || y != lastY)
            if (moved) { found += Feature.MOUSE_MOVE; if ((buttonState and MotionEvent.BUTTON_PRIMARY) != 0) found += Feature.DRAG }
            if (!relative) { lastX = x; lastY = y }
        }
        return record(found)
    }

    fun reset() { seen.clear(); lastX = Float.NaN; lastY = Float.NaN }

    private fun record(found: List<Feature>): List<Feature> = found.filter { seen.add(it) }

    private companion object { const val STICK_DEADZONE = 0.15f }
}
