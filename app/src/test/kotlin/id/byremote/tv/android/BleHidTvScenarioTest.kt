package id.byremote.tv.android

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.driver.bthid.BtHidManager
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidProfile
import id.byremote.tv.driver.bthid.ReportId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowBluetoothGattServer
import org.robolectric.shadows.ShadowBluetoothManager
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TV = "AA:BB:CC:DD:EE:FF"

/** Sambungan TV yang masih hidup dilaporkan segera saat server GATT dibuka, sebelum openGattServer kembali. */
@Implements(BluetoothManager::class)
class LinkedTvManagerShadow : ShadowBluetoothManager() {
    @Implementation(minSdk = 31)
    override fun openGattServer(context: Context, callback: BluetoothGattServerCallback, transport: Int, eattSupport: Boolean): BluetoothGattServer {
        val server = super.openGattServer(context, callback, transport, eattSupport)
        val dev = ApplicationProvider.getApplicationContext<Application>().getSystemService(BluetoothManager::class.java).adapter.getRemoteDevice(TV)
        callback.onConnectionStateChange(dev, 0, BluetoothProfile.STATE_CONNECTED)
        return server
    }
}

/** Bayangan Robolectric tidak memanggil onServiceAdded sendiri. */
@Implements(BluetoothGattServer::class)
class ServiceAddedShadow : ShadowBluetoothGattServer() {
    @Implementation
    override fun addService(service: BluetoothGattService): Boolean {
        val ok = super.addService(service)
        gattServerCallback.onServiceAdded(BluetoothGatt.GATT_SUCCESS, service)
        return ok
    }
}

/** Nama HP terlalu panjang: sistem menolak iklan yang menyertakan nama (batas 31 byte). */
@Implements(BluetoothLeAdvertiser::class)
class LongNameAdvertiserShadow {
    @Implementation
    fun startAdvertising(settings: AdvertiseSettings, data: AdvertiseData, scanResponse: AdvertiseData, callback: AdvertiseCallback) {
        if (scanResponse.includeDeviceName) callback.onStartFailure(AdvertiseCallback.ADVERTISE_FAILED_DATA_TOO_LARGE) else callback.onStartSuccess(settings)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BleHidTvScenarioTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val log = DiagLog(clock = System::currentTimeMillis)

    @Before fun permissions() {
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
    }

    @After fun stop() = scope.cancel()

    private fun platform(): BleHidPlatform = BleHidPlatform(app, { it.run() }, log).also { it.manager = BtHidManager(it, scope, log = log) }

    @Test @Config(shadows = [LinkedTvManagerShadow::class])
    fun tvStillLinkedWhenTheServerReopensGetsItsSubscriptionsBack() {
        app.getSharedPreferences("ble_hid_hosts", Context.MODE_PRIVATE).edit().putStringSet("addresses", setOf(TV)).commit()
        val dev = app.getSystemService(BluetoothManager::class.java).adapter.getRemoteDevice(TV)
        shadowOf(dev).setBondState(BluetoothDevice.BOND_BONDED)
        val p = platform()
        p.register(1, HidDescriptors.descriptor(HidProfile.ALL))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(p.sendReport(TV, ReportId.CONSUMER, HidDescriptors.consumerReport(0)))
    }

    @Test @Config(shadows = [LongNameAdvertiserShadow::class, ServiceAddedShadow::class])
    fun longPhoneNameStillAdvertisesWithoutTheName() {
        val p = platform()
        p.register(1, HidDescriptors.descriptor(HidProfile.ALL))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, log.lines().count { "ble_adv_started" in it })
    }
}
