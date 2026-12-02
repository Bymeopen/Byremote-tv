package id.byremote.tv.android

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.HidSupport
import id.byremote.tv.controller.HidSupportVerdict
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor

/**
 * Menguji apakah HP ini benar-benar bisa menjadi perangkat HID: mengikat profil HID Device, mendaftar dengan SDP minimal, lalu
 * melepas lagi. Tidak menyentuh sesi Bluetooth aplikasi, jadi hanya boleh dijalankan saat sesi itu diam (pemanggil memeriksa).
 * Tidak ada TV yang terlibat: hasil hanya menjawab "HP mendukung", bukan "TV mau menerima".
 */
@SuppressLint("MissingPermission")
class HidSupportProbe(private val context: Context, private val executor: Executor, private val log: DiagLog) {

    suspend fun run(): HidSupportVerdict {
        val sdk = Build.VERSION.SDK_INT
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val permission = !HidSupport.needsRuntimePermission(sdk) ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        val enabled = permission && try { adapter?.isEnabled == true } catch (e: SecurityException) { log.log("hid_probe_denied", mapOf("op" to "isEnabled")); false }
        HidSupport.precheck(context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH), adapter != null, sdk, enabled, permission)
            ?.let { return done(it) }
        adapter ?: return done(HidSupportVerdict.NO_BLUETOOTH)

        val proxyReady = CompletableDeferred<BluetoothHidDevice>()
        val appRegistered = CompletableDeferred<Boolean>()
        val lock = Any()
        var finished = false
        var held: BluetoothHidDevice? = null
        var registeredOk = false
        try {
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, p: BluetoothProfile) {
                    if (profile != BluetoothProfile.HID_DEVICE) return
                    val proxy = p as BluetoothHidDevice
                    // Jawaban terlambat (setelah probe selesai/timeout): langsung dilepas, kalau tidak ikatan layanan bocor.
                    val late = synchronized(lock) { if (finished) true else { held = proxy; false } }
                    if (late) closeProxy(adapter, proxy) else proxyReady.complete(proxy)
                }
                override fun onServiceDisconnected(profile: Int) { /* proxy hilang setelah selesai: tidak ada tindakan */ }
            }
            val started = adapter.getProfileProxy(context, listener, BluetoothProfile.HID_DEVICE)
            log.log("hid_probe_bind", mapOf("started" to started))
            if (!started) return done(HidSupportVerdict.PROFILE_REFUSED)
            val proxy = withTimeoutOrNull(STEP_TIMEOUT_MS) { proxyReady.await() } ?: return done(HidSupportVerdict.PROXY_TIMEOUT)

            val callback = object : BluetoothHidDevice.Callback() {
                override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                    log.log("hid_probe_app_status", mapOf("registered" to registered), LogLevel.DEBUG)
                    if (registered) synchronized(lock) { registeredOk = true }
                    appRegistered.complete(registered)
                }
            }
            val sdp = BluetoothHidDeviceAppSdpSettings("Byremote TV", "Cek dukungan", "Byremote",
                BluetoothHidDevice.SUBCLASS2_REMOTE_CONTROL, HidDescriptors.descriptor(HidProfile.CONSUMER_ONLY))
            val accepted = proxy.registerApp(sdp, null, null, executor, callback)
            log.log("hid_probe_register", mapOf("accepted" to accepted))
            if (!accepted) return done(HidSupportVerdict.REGISTER_REJECTED)
            return when (withTimeoutOrNull(STEP_TIMEOUT_MS) { appRegistered.await() }) {
                true -> done(HidSupportVerdict.SUPPORTED)
                false -> done(HidSupportVerdict.REGISTER_REJECTED)
                null -> done(HidSupportVerdict.REGISTER_TIMEOUT)
            }
        } catch (e: SecurityException) {
            log.log("hid_probe_denied", mapOf("op" to "probe"))
            return done(HidSupportVerdict.PERMISSION_MISSING)
        } catch (e: IllegalStateException) {
            log.log("hid_probe_unavailable", level = LogLevel.WARN)
            return done(HidSupportVerdict.PROFILE_REFUSED)
        } finally {
            // Selalu dilepas, juga saat dibatalkan atau timeout: proxy yang datang terlambat ditutup oleh listener (finished=true).
            val (proxyToClose, wasRegistered) = synchronized(lock) { finished = true; held to registeredOk }
            withContext(NonCancellable) { release(adapter, proxyToClose, wasRegistered) }
        }
    }

    /** unregisterApp hanya bila probe sendiri yang berhasil mendaftar: kalau pendaftaran ditolak, registrasi milik sesi lain jangan disentuh. */
    private fun release(adapter: android.bluetooth.BluetoothAdapter, proxy: BluetoothHidDevice?, registered: Boolean) {
        if (proxy == null) return
        if (registered) try { proxy.unregisterApp() } catch (e: SecurityException) { log.log("hid_probe_denied", mapOf("op" to "unregister")) } catch (e: IllegalStateException) { log.log("hid_probe_unavailable", mapOf("op" to "unregister"), LogLevel.DEBUG) }
        closeProxy(adapter, proxy)
    }

    private fun closeProxy(adapter: android.bluetooth.BluetoothAdapter, proxy: BluetoothHidDevice) {
        try { adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) } catch (e: SecurityException) { log.log("hid_probe_denied", mapOf("op" to "close")) } catch (e: IllegalStateException) { log.log("hid_probe_unavailable", mapOf("op" to "close"), LogLevel.DEBUG) }
    }

    private fun done(v: HidSupportVerdict): HidSupportVerdict {
        log.log("hid_probe_result", mapOf("verdict" to v.name, "sdk" to Build.VERSION.SDK_INT), if (v == HidSupportVerdict.SUPPORTED) LogLevel.INFO else LogLevel.WARN)
        return v
    }

    private companion object { const val STEP_TIMEOUT_MS = 4_000L }
}
