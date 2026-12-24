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

    // Tanpa TV Wi-Fi, tombol Suara membuka dialog dikte sistem (sekali), bukan pengenal tanpa tampilan.
    @Test fun voiceWithoutWifiTvOpensTheSystemDictationDialogOnce() {
        shadowOf(app as android.app.Application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val vm = AppViewModel(app)
        val seen = mutableListOf<UiEvent>()
        val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch { vm.events.collect { seen.add(it) } }
        vm.micDown(); idle(); vm.micUp(); vm.micDown(); idle()
        val dialogs = seen.filterIsInstance<UiEvent.RecognizeSpeech>()
        org.junit.Assert.assertEquals(1, dialogs.size)
        org.junit.Assert.assertEquals(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH, dialogs.single().intent.action)
        vm.onSpeechDialogResult(null)
        job.cancel()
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

    // Memasangkan headset tidak boleh menjadikannya "penerima" di panduan LE, dan tidak boleh menimpa TV yang sudah dipasangkan.
    @Test fun bondingAHeadsetDoesNotMakeItTheReceiver() {
        val logger = BluetoothEventLogger(app, DiagLog()).also { it.start() }
        val adapter = BluetoothAdapter.getDefaultAdapter()
        fun bond(address: String, deviceClass: Int): BluetoothDevice {
            val device = adapter.getRemoteDevice(address)
            val cls = android.bluetooth.BluetoothClass::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType).apply { isAccessible = true }.newInstance(deviceClass)
            shadowOf(device).setBluetoothClass(cls)
            app.sendBroadcast(Intent(BluetoothDevice.ACTION_BOND_STATE_CHANGED).putExtra(BluetoothDevice.EXTRA_DEVICE, device).putExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_BONDED))
            idle()
            return device
        }
        bond("AA:BB:CC:00:00:01", android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET)
        assertNull(logger.lastBonded.value)
        val tv = bond("AA:BB:CC:00:00:02", android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER)
        assertEquals(tv.address, logger.lastBonded.value)
        bond("AA:BB:CC:00:00:03", android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES)
        bond("AA:BB:CC:00:00:04", android.bluetooth.BluetoothClass.Device.WEARABLE_WRIST_WATCH)
        bond("AA:BB:CC:00:00:05", 0x0580) // periferal: keyboard + mouse
        assertEquals(tv.address, logger.lastBonded.value)
    }

    // Memasang ulang TV Samsung/LG di alamat yang sama memakai entri lama, bukan menambah entri kembar.
    @Test fun pairingTheSameVendorTvAgainReusesItsEntry() {
        val vm = AppViewModel(app)
        runBlocking {
            val first = vm.saveVendorTv("samsung", "192.168.1.20", "Samsung")
            assertEquals(first, vm.saveVendorTv("samsung", "192.168.1.20", "Samsung"))
            assertTrue(first != vm.saveVendorTv("samsung", "192.168.1.21", "Samsung"))
            assertEquals(2, app.container.database.tvs().count())
        }
    }

    // Log TV yang dibagikan tidak boleh memuat alamat penuh, surel, nama jaringan, atau rahasia.
    @Test fun sharedTvLogMasksSensitiveData() {
        val vm = AppViewModel(app)
        AppViewModel::class.java.getDeclaredField("adbLines").apply { isAccessible = true }.set(vm, listOf(
            "12-24 10:11:12.123 I wifi: ip=192.168.1.77 bssid=AA:BB:CC:11:22:33 SSID=\"Rumah Budi\"",
            "12-24 10:11:12.124 I acct: user budi.s@example.com token=abcDEF123456 password: hunter2",
        ))
        vm.adbShare()
        val file = java.io.File(app.cacheDir, "logs/tv-logcat.txt")
        waitFor { file.exists() && file.readText().contains("acct") }
        val text = file.readText()
        for (leak in listOf("192.168.1.77", "11:22:33", "Rumah Budi", "budi.s@example.com", "abcDEF123456", "hunter2")) assertFalse(leak in text, "bocor: $leak\n$text")
        assertTrue("12-24 10:11:12.123 I wifi:" in text, text)
    }

    class ThreadRecordingProvider : android.content.ContentProvider() {
        @Volatile var queriedOnMain: Boolean? = null
        override fun onCreate() = true
        override fun query(uri: android.net.Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): android.database.Cursor {
            queriedOnMain = Looper.myLooper() == Looper.getMainLooper()
            return android.database.MatrixCursor(arrayOf("_display_name", "_size")).apply { addRow(arrayOf<Any>("a.jpg", 3L)) }
        }
        override fun getType(uri: android.net.Uri) = "image/jpeg"
        override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri? = null
        override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?) = 0
        override fun update(uri: android.net.Uri, values: android.content.ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    }

    // Penyedia berkas bisa lambat (awan): metadata tidak boleh ditanyakan di thread utama.
    @Test fun sendingAFileOverBluetoothReadsItsMetadataOffTheMainThread() {
        val provider = org.robolectric.Robolectric.setupContentProvider(ThreadRecordingProvider::class.java, "uji.berkas")
        val vm = AppViewModel(app)
        var launched = false
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { vm.events.collect { if (it is UiEvent.Launch) launched = true } }
        vm.sendFileBluetooth(android.net.Uri.parse("content://uji.berkas/1"))
        waitFor { launched }
        scope.cancel()
        assertTrue(launched)
        assertEquals(false, provider.queriedOnMain)
    }
}
