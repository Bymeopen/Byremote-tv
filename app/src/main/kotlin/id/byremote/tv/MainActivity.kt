package id.byremote.tv

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.ui.AppRoot
import id.byremote.tv.ui.AppViewModel
import id.byremote.tv.ui.Screen
import id.byremote.tv.ui.UiEvent

/** Satu-satunya Activity. Edge-to-edge (wajib untuk targetSdk 36), tombol volume fisik (opsional), dan efek sistem dari ViewModel. */
class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private var pendingPermission: String? = null

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingPermission?.let { vm.onPermissionResult(it, granted) }
        if (pendingPermission == android.Manifest.permission.BLUETOOTH_CONNECT) vm.onBluetoothPermissionResult(granted)
        pendingPermission = null
        vm.refreshHealth()
    }
    private val intentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.refreshHealth() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AppRoot(vm, ::handle) }
    }

    private fun handle(e: UiEvent) {
        when (e) {
            is UiEvent.RequestPermission -> { pendingPermission = e.permission; permissionLauncher.launch(e.permission) }
            is UiEvent.Launch -> try { intentLauncher.launch(e.intent) } catch (_: android.content.ActivityNotFoundException) { /* perangkat tanpa layar pengaturan itu */ }
            is UiEvent.CopyToClipboard -> getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("laporan", e.text))
            is UiEvent.Message -> Unit
        }
    }

    override fun onStart() {
        super.onStart()
        (application as ByremoteApp).container.uiVisible = true
        vm.onAppStarted()
    }

    override fun onStop() {
        (application as ByremoteApp).container.uiVisible = false
        vm.onAppStopped() // FR-VOI-003: tidak merekam di latar
        super.onStop()
    }

    /** Volume fisik → TV hanya bila diaktifkan (mati default) dan layar Remote terlihat. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (vm.settings.value.physicalVolumeKeys && vm.screen == Screen.Remote && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.repeatCount == 0) vm.press(if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) RemoteKey.VOL_UP else RemoteKey.VOL_DOWN)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (vm.settings.value.physicalVolumeKeys && vm.screen == Screen.Remote && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) return true
        return super.onKeyUp(keyCode, event)
    }
}
