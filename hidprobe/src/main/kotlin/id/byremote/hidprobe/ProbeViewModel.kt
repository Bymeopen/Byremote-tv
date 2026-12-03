package id.byremote.hidprobe

import android.app.Application
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class InputInfo(val id: Int, val name: String, val vendor: Int, val product: Int, val sources: String, val virtual: Boolean, val remoteLike: Boolean)

/** Menampung log dan keadaan ketiga sisi penerima: event input sistem (HID klasik dan LE yang sudah terpasang), pemindai BLE, dan pemindai klasik. */
class ProbeViewModel(app: Application) : AndroidViewModel(app) {
    val log = MutableStateFlow<List<String>>(emptyList())
    val inputEvents = MutableStateFlow<List<String>>(emptyList())
    val devices = MutableStateFlow<List<InputInfo>>(emptyList())

    private val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private var lastHoverLogMs = 0L

    val ble = BleInspector(app) { addLog(it) }
    val classic = ClassicScanner(app) { addLog(it) }
    private val inputManager = app.getSystemService(InputManager::class.java)
    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) { addLog("Input: perangkat ditambah ${InputDevice.getDevice(deviceId)?.name} (id $deviceId)"); refreshDevices() }
        override fun onInputDeviceRemoved(deviceId: Int) { addLog("Input: perangkat dilepas (id $deviceId)"); refreshDevices() }
        override fun onInputDeviceChanged(deviceId: Int) { refreshDevices() }
    }

    init { inputManager.registerInputDeviceListener(listener, null); refreshDevices() }

    private fun stamp() = clock.format(Date())

    fun addLog(s: String) { log.update { (listOf("${stamp()} $s") + it).take(MAX_LINES) } }
    private fun addEvent(s: String) { val l = "${stamp()} $s"; inputEvents.update { (listOf(l) + it).take(MAX_LINES) }; addLog(s) }
    fun clearEvents() { inputEvents.value = emptyList() }

    fun refreshDevices() {
        devices.value = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }.map {
            InputInfo(it.id, it.name, it.vendorId, it.productId, InputSources.describe(it.sources), it.isVirtual, InputSources.isRemoteLike(it.sources))
        }.sortedByDescending { it.remoteLike && !it.virtual }
    }

    fun onKey(e: KeyEvent) {
        val dev = e.device
        addEvent("KEY ${if (e.action == KeyEvent.ACTION_DOWN) "tekan" else "lepas"} ${KeyEvent.keyCodeToString(e.keyCode)} scan=${e.scanCode} ulang=${e.repeatCount} dari ${dev?.name ?: "?"} (${InputSources.describe(e.source)})")
    }

    fun onMotion(e: MotionEvent) {
        if ((e.source and InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN) return
        val move = e.actionMasked == MotionEvent.ACTION_HOVER_MOVE || e.actionMasked == MotionEvent.ACTION_MOVE
        val now = System.currentTimeMillis()
        if (move && now - lastHoverLogMs < HOVER_LOG_INTERVAL_MS) return // gerak kursor/stik menghasilkan banyak event: dicatat berkala
        if (move) lastHoverLogMs = now
        val axes = listOf("X" to MotionEvent.AXIS_X, "Y" to MotionEvent.AXIS_Y, "Z" to MotionEvent.AXIS_Z, "RZ" to MotionEvent.AXIS_RZ, "HAT_X" to MotionEvent.AXIS_HAT_X,
            "HAT_Y" to MotionEvent.AXIS_HAT_Y, "LT" to MotionEvent.AXIS_LTRIGGER, "RT" to MotionEvent.AXIS_RTRIGGER, "SCROLL" to MotionEvent.AXIS_VSCROLL)
            .map { (n, a) -> n to e.getAxisValue(a) }.filter { it.second != 0f }
        addEvent("GERAK ${MotionEvent.actionToString(e.actionMasked)} ${axes.joinToString(" ") { "${it.first}=%.2f".format(it.second) }} tombol=${e.buttonState} dari ${e.device?.name ?: "?"} (${InputSources.describe(e.source)})")
    }

    override fun onCleared() {
        inputManager.unregisterInputDeviceListener(listener)
        ble.stopScan(); ble.close(); classic.stop()
    }

    private companion object { const val MAX_LINES = 500; const val HOVER_LOG_INTERVAL_MS = 250L }
}
