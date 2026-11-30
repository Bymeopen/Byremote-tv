package id.byremote.tv.ui

import android.content.Intent
import androidx.annotation.StringRes

/** Layar aplikasi. Susunan back stack dipegang ViewModel; Activity menangani tombol kembali/gesture prediktif. */
sealed interface Screen {
    data object Remote : Screen
    data object Picker : Screen
    data object Touchpad : Screen
    data object Health : Screen
    data object Settings : Screen
    data object About : Screen
    data object Log : Screen
    data object Shortcuts : Screen
    data object Kind : Screen
    data object Discovery : Screen
    data object Pairing : Screen
    data object BluetoothGuide : Screen
    data object IrWizard : Screen
    data object Demo : Screen
}

/** Efek sekali jalan yang hanya bisa dilakukan Activity. */
sealed interface UiEvent {
    data class Message(@StringRes val res: Int, val args: List<Any> = emptyList()) : UiEvent
    data class RequestPermission(val permission: String) : UiEvent
    data class Launch(val intent: Intent) : UiEvent
    data class CopyToClipboard(val text: String) : UiEvent
    /** Buka pemilih berkas sistem (SAF) untuk menyimpan log; tanpa izin penyimpanan. */
    data class SaveFile(val suggestedName: String) : UiEvent
}
