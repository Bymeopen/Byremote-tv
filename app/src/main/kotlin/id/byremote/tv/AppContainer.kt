package id.byremote.tv

import android.content.Context
import androidx.room.Room
import id.byremote.tv.android.AndroidCredentialStore
import id.byremote.tv.android.HidPlatformAdapter
import id.byremote.tv.android.IrTransmitterAdapter
import id.byremote.tv.android.NsdDiscovery
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.data.AppDatabase
import id.byremote.tv.driver.bthid.BtHidManager
import id.byremote.tv.driver.bthid.HidInput
import id.byremote.tv.driver.bthid.HidState
import id.byremote.tv.driver.ir.IrSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Injeksi dependensi manual (ADR 0001): satu graf objek untuk seluruh proses. */
class AppContainer(val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val log = DiagLog()
    val database: AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "byremote.db").build()
    val credentials = AndroidCredentialStore()
    val discovery = NsdDiscovery(context, log)

    val hidAdapter = HidPlatformAdapter(context, context.mainExecutor, log)
    val hidManager = BtHidManager(hidAdapter, scope).also { hidAdapter.manager = it }
    val hidInput = HidInput(hidAdapter, { (hidManager.state.value as? HidState.Connected)?.address })

    val irTransmitter = IrTransmitterAdapter(context)
    val irSender = IrSender(irTransmitter)

    val sessions = TvSessionManager(this)

    /** Diatur MainActivity; layanan latar berhenti sendiri bila UI tidak terlihat ≥5 menit. */
    @Volatile var uiVisible: Boolean = false
}
