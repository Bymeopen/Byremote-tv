package id.byremote.tv.ui.screens

/** Aksi Pusat Input: laporan HID langsung (keyboard, mouse, gamepad, media) tanpa lewat perintah remote TV. Diimplementasikan ViewModel. */
interface InputActions {
    /** Menekan [keys] bersama pengubah [modifier] (bit HidKeys.CTRL, SHIFT, ALT, GUI) lalu melepasnya. */
    fun inputChord(modifier: Int, keys: List<Int>)
    /** Mengetik [text]; bila [modifier] bukan 0, tiap karakter dikirim sebagai kombinasi (mis. Ctrl+C). */
    fun inputText(text: String, modifier: Int = 0)
    fun inputConsumer(usage: Int)
    fun inputMouseMove(dx: Int, dy: Int)
    /** Menahan (bit tombol) atau melepas (0) tombol mouse; gerak berikutnya ikut menyeret. */
    fun inputMouseButtons(buttons: Int)
    fun inputMouseClick(buttons: Int)
    fun inputScroll(wheel: Int, pan: Int)
    fun inputGamepad(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int)
}
