package id.byremote.tv.driver.atv

import remote.Remotemessage.RemoteKeyCode

/** Peta karakter ke tombol Android untuk mengetik huruf demi huruf; null = tidak bisa diketik dengan satu tombol. */
object TypingKeys {
    fun codeFor(ch: Char): RemoteKeyCode? = when (val c = ch.lowercaseChar()) {
        in 'a'..'z' -> RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_A_VALUE + (c - 'a'))
        in '0'..'9' -> RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_0_VALUE + (c - '0'))
        ' ' -> RemoteKeyCode.KEYCODE_SPACE
        '\n' -> RemoteKeyCode.KEYCODE_ENTER
        '.' -> RemoteKeyCode.KEYCODE_PERIOD
        '-' -> RemoteKeyCode.KEYCODE_MINUS
        ',' -> RemoteKeyCode.KEYCODE_COMMA
        '/' -> RemoteKeyCode.KEYCODE_SLASH
        '@' -> RemoteKeyCode.KEYCODE_AT
        ';' -> RemoteKeyCode.KEYCODE_SEMICOLON
        '\'' -> RemoteKeyCode.KEYCODE_APOSTROPHE
        '=' -> RemoteKeyCode.KEYCODE_EQUALS
        '+' -> RemoteKeyCode.KEYCODE_PLUS
        '*' -> RemoteKeyCode.KEYCODE_STAR
        '#' -> RemoteKeyCode.KEYCODE_POUND
        '\\' -> RemoteKeyCode.KEYCODE_BACKSLASH
        else -> null
    }
}
