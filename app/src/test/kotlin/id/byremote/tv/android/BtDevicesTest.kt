package id.byremote.tv.android

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.controller.DiagLog
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BtDevicesTest {
    // Siaran datang dari proses Bluetooth (bukan UID sistem): receiver NOT_EXPORTED tidak pernah menerimanya di perangkat nyata.
    @Test fun bondStateReceiverIsExportedSoTheBluetoothProcessCanReachIt() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        shadowOf(app.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter.getRemoteDevice("AA:BB:CC:DD:EE:FF")).setCreatedBond(true) // tanpa ini pairing langsung gagal dan receiver dilepas
        val job = launch(start = CoroutineStart.UNDISPATCHED) { BtDevices(app, DiagLog()).pair("AA:BB:CC:DD:EE:FF").collect() }
        testScheduler.runCurrent()
        val flags = shadowOf(app).registeredReceivers.filter { it.intentFilter.hasAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED) }.map { it.flags and Context.RECEIVER_EXPORTED }
        job.cancelAndJoin()
        assertEquals(listOf(Context.RECEIVER_EXPORTED), flags)
    }
}
