package id.byremote.tv.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.ByremoteApp
import id.byremote.tv.R
import id.byremote.tv.android.BluetoothEventLogger
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.data.ChannelEntity
import id.byremote.tv.data.RoomEntity
import id.byremote.tv.data.TvEntity
import id.byremote.tv.ui.screens.AdbPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewModelLifecycleTest {
    /** Robolectric tidak punya AndroidKeyStore: cukup keystore kosong di memori supaya graf aplikasi bisa dibangun. */
    class EmptyKeyStore : java.security.KeyStoreSpi() {
        override fun engineLoad(stream: java.io.InputStream?, password: CharArray?) = Unit
        override fun engineStore(stream: java.io.OutputStream?, password: CharArray?) = Unit
        override fun engineGetKey(alias: String?, password: CharArray?): java.security.Key? = null
        override fun engineGetCertificateChain(alias: String?): Array<java.security.cert.Certificate>? = null
        override fun engineGetCertificate(alias: String?): java.security.cert.Certificate? = null
        override fun engineGetCreationDate(alias: String?): java.util.Date? = null
        override fun engineSetKeyEntry(alias: String?, key: java.security.Key?, password: CharArray?, chain: Array<out java.security.cert.Certificate>?) = Unit
        override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out java.security.cert.Certificate>?) = Unit
        override fun engineSetCertificateEntry(alias: String?, cert: java.security.cert.Certificate?) = Unit
        override fun engineDeleteEntry(alias: String?) = Unit
        override fun engineAliases(): java.util.Enumeration<String> = java.util.Collections.emptyEnumeration()
        override fun engineContainsAlias(alias: String?) = false
        override fun engineSize() = 0
        override fun engineIsKeyEntry(alias: String?) = false
        override fun engineIsCertificateEntry(alias: String?) = false
        override fun engineGetCertificateAlias(cert: java.security.cert.Certificate?): String? = null
    }

    @Before fun fakeKeyStore() {
        java.security.Security.addProvider(object : java.security.Provider("AndroidKeyStore", 1.0, "uji") {
            init { put("KeyStore.AndroidKeyStore", EmptyKeyStore::class.java.name) }
        })
    }

    @After fun removeKeyStore() = java.security.Security.removeProvider("AndroidKeyStore")

    private val app: ByremoteApp get() = ApplicationProvider.getApplicationContext()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 8_000
        while (!condition() && System.currentTimeMillis() < end) { idle(); Thread.sleep(20) }
    }

    // Kembali lewat gestur/tombol sistem hanya memanggil goBack(): sambungan yang menunggu izin tidak boleh jalan terus.
    @Test fun systemBackFromVendorPairingCancelsThePendingConnection() {
        val vm = AppViewModel(app)
        vm.go(Screen.VendorPair)
        vm.vendorPair("samsung", "192.168.255.254")
        assertTrue(vm.vendorPair.value.busy)
        vm.goBack()
        assertFalse(vm.vendorPair.value.busy)
    }

    // Keluar lalu masuk lagi ke layar log TV saat pengambilan masih berjalan: layar tidak boleh tampak diam (tombol jadi tidak berefek).
    @Test fun reopeningTheTvLogScreenKeepsTheRunningFetchVisible() {
        val vm = AppViewModel(app)
        vm.openAdbLog()
        vm.adbHost("192.168.255.254")
        vm.adbFetch()
        vm.goBack()
        vm.openAdbLog()
        assertEquals(AdbPhase.CONNECTING, vm.adbUi.value.phase)
    }

    // TV tanpa saluran Wi-Fi: perintah buka aplikasi tidak terkirim, jadi tidak boleh ada pesan seolah halaman sudah terbuka di TV.
    @Test fun launchingWithoutAWifiChannelReportsFailureNotSuccess() {
        val tvId = runBlocking {
            val db = app.container.database
            val room = db.rooms().insert(RoomEntity(name = "r"))
            db.tvs().insert(TvEntity(roomId = room, name = "BT", brand = "", os = "", lastIp = null, macWifi = null, macLan = null, mdnsId = null, certFingerprint = null))
                .also { db.channels().upsert(ChannelEntity(it, "BT_HID", 1, true, null, 0, "mac=AA:BB:CC:DD:EE:FF")) }
        }
        val vm = AppViewModel(app)
        val messages = mutableListOf<Int>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { vm.events.collect { if (it is UiEvent.Message) messages += it.res } }
        vm.selectTv(tvId)
        waitFor { app.container.sessions.controller.value != null }
        messages.clear()
        vm.launchApp("https://play.google.com/store/apps/details?id=com.netflix.ninja")
        waitFor { R.string.msg_app_launch_failed in messages || R.string.msg_app_store_page in messages }
        scope.cancel()
        assertTrue(R.string.msg_app_launch_failed in messages, "pesan: $messages")
        assertFalse(R.string.msg_app_store_page in messages)
    }

    // "Lupakan" pemasangan (disarankan panduan LE) tidak boleh menyisakan tombol "Buka remote sekarang" ke perangkat itu.
    @Test fun forgettingABondClearsTheLastBondedReceiver() {
        val logger = BluetoothEventLogger(app, DiagLog()).also { it.start() }
        val device = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("AA:BB:CC:DD:EE:FF")
        fun bond(state: Int) {
            app.sendBroadcast(Intent(BluetoothDevice.ACTION_BOND_STATE_CHANGED).putExtra(BluetoothDevice.EXTRA_DEVICE, device).putExtra(BluetoothDevice.EXTRA_BOND_STATE, state))
            idle()
        }
        bond(BluetoothDevice.BOND_BONDED)
        assertEquals(device.address, logger.lastBonded.value)
        bond(BluetoothDevice.BOND_NONE)
        assertNull(logger.lastBonded.value)
    }
}
