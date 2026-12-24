package id.byremote.tv

import id.byremote.tv.controller.LogLevel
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
        if (pendingPermission == android.Manifest.permission.BLUETOOTH_CONNECT || pendingPermission == android.Manifest.permission.BLUETOOTH_ADVERTISE) vm.onBluetoothPermissionResult(granted)
        if (pendingPermission == android.Manifest.permission.BLUETOOTH_SCAN) vm.onBluetoothScanResult(granted)
        pendingPermission = null
        vm.refreshHealth()
    }
    private val saveLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri -> vm.writeLogTo(uri) }
    private val intentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.refreshHealth() }

    private val speechLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        vm.onSpeechDialogResult(result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Dialog izin bertahan saat Activity dibuat ulang (rotasi); tanpa ini hasilnya dibuang.
        pendingPermission = savedInstanceState?.getString(KEY_PENDING_PERMISSION)
        diag.log("activity_created", mapOf("restored" to (savedInstanceState != null), "launch_action" to (intent?.action ?: "none")))
        setContent { AppRoot(vm, ::handle) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PENDING_PERMISSION, pendingPermission)
    }

    private fun handle(e: UiEvent) {
        when (e) {
            is UiEvent.RequestPermission -> { pendingPermission = e.permission; permissionLauncher.launch(e.permission) }
            is UiEvent.Launch -> try { intentLauncher.launch(e.intent) } catch (_: android.content.ActivityNotFoundException) { /* perangkat tanpa layar pengaturan itu */ }
            is UiEvent.RecognizeSpeech -> try { speechLauncher.launch(e.intent) } catch (_: android.content.ActivityNotFoundException) { vm.onSpeechDialogUnavailable() }
            is UiEvent.CopyToClipboard -> getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("laporan", e.text))
            is UiEvent.SaveFile -> try { saveLauncher.launch(e.suggestedName) } catch (_: android.content.ActivityNotFoundException) { vm.shareLog() }
            is UiEvent.Message -> Unit
        }
    }

    override fun onDestroy() {
        diag.log("activity_destroyed", mapOf("finishing" to isFinishing, "changing_config" to isChangingConfigurations), LogLevel.DEBUG)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        diag.log("config_changed", mapOf("orientation" to newConfig.orientation, "night" to ((newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES),
            "font_scale" to newConfig.fontScale, "smallest_dp" to newConfig.smallestScreenWidthDp), LogLevel.DEBUG)
    }

    private val diag get() = (application as ByremoteApp).container.log

    override fun onStart() {
        super.onStart()
        (application as ByremoteApp).container.uiVisible = true
        diag.log("activity_started", level = LogLevel.DEBUG)
        (application as ByremoteApp).container.logEnvironment("foreground")
        vm.onAppStarted()
    }

    override fun onStop() {
        (application as ByremoteApp).container.uiVisible = false
        diag.log("activity_stopped", mapOf("changing_config" to isChangingConfigurations), LogLevel.DEBUG)
        if (!isChangingConfigurations) vm.onAppStopped() // FR-VOI-003: tidak merekam di latar (rotasi bukan ke latar: rekaman dan sambungan tidak diputus)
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

    private companion object { const val KEY_PENDING_PERMISSION = "pending_permission" }
}
