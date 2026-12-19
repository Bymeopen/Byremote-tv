package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServiceIdlePolicyTest {
    @Test fun hidDiinginkanButuhSemuaSyarat() {
        assertTrue(ServiceIdlePolicy.hidWanted(hidAlwaysOn = true, hidRequested = true, bluetoothEnabled = true))
        assertFalse(ServiceIdlePolicy.hidWanted(false, true, true))
        assertFalse(ServiceIdlePolicy.hidWanted(true, false, true))
        assertFalse(ServiceIdlePolicy.hidWanted(true, true, false))
    }

    @Test fun hidDiinginkanTidakPernahBerhentiMeskiIdleLama() {
        val lama = ServiceIdlePolicy.IDLE_STOP_MS * 100
        assertFalse(ServiceIdlePolicy.shouldStop(lama, hidWanted = true, hasLiveLink = false, uiVisible = false))
        assertEquals(0L, ServiceIdlePolicy.nextIdleMs(lama, 30_000, uiVisible = false, hasLiveLink = false, hidWanted = true))
    }

    @Test fun tanpaHidDanTanpaTautanBerhentiSetelahBatas() {
        var idle = 0L
        repeat(9) { idle = ServiceIdlePolicy.nextIdleMs(idle, 30_000, false, false, false) }
        assertFalse(ServiceIdlePolicy.shouldStop(idle, false, false, false)) // 270 dtk
        idle = ServiceIdlePolicy.nextIdleMs(idle, 30_000, false, false, false)
        assertTrue(ServiceIdlePolicy.shouldStop(idle, false, false, false)) // 300 dtk
    }

    @Test fun uiTerlihatAtauTautanHidupMereset() {
        assertEquals(0L, ServiceIdlePolicy.nextIdleMs(240_000, 30_000, true, false, false))
        assertEquals(0L, ServiceIdlePolicy.nextIdleMs(240_000, 30_000, false, true, false))
        assertFalse(ServiceIdlePolicy.shouldStop(999_999, false, true, false))
        assertFalse(ServiceIdlePolicy.shouldStop(999_999, false, false, true))
    }

    @Test fun pemulihanHidButuhSakelarDanSaluranBt() {
        assertTrue(ServiceIdlePolicy.shouldRestoreHid(true, true))
        assertFalse(ServiceIdlePolicy.shouldRestoreHid(false, true))
        assertFalse(ServiceIdlePolicy.shouldRestoreHid(true, false))
    }

    @Test fun sakelarHidAlwaysOnDefaultNyala() {
        assertTrue(id.byremote.tv.controller.ui.Settings().hidAlwaysOn)
        val a = id.byremote.tv.controller.ui.Settings(); val b = a.copy(hidAlwaysOn = false)
        assertEquals(listOf("hidAlwaysOn"), b.changedFrom(a))
    }

    @Test fun niatHidTidakBergantungBluetooth() {
        assertTrue(ServiceIdlePolicy.hidIntended(true, true))
        assertFalse(ServiceIdlePolicy.hidIntended(false, true))
        assertFalse(ServiceIdlePolicy.hidIntended(true, false))
    }

    @Test fun bluetoothMatiLamaTidakMenambahIdle() {
        // Bluetooth mati 1 jam: niat HID tetap, idle selalu nol, layanan tidak berhenti.
        var idle = 0L
        repeat(120) { idle = ServiceIdlePolicy.nextIdleMs(idle, 30_000, false, false, ServiceIdlePolicy.hidIntended(true, true)) }
        assertEquals(0L, idle)
        assertFalse(ServiceIdlePolicy.shouldStop(idle, true, false, false))
    }

    @Test fun pemulihanSaatBluetoothMenyala() {
        assertTrue(ServiceIdlePolicy.shouldRecoverOnBluetoothOn(true, true, true))
        assertFalse(ServiceIdlePolicy.shouldRecoverOnBluetoothOn(false, true, true))
        assertFalse(ServiceIdlePolicy.shouldRecoverOnBluetoothOn(true, false, true))
        assertFalse(ServiceIdlePolicy.shouldRecoverOnBluetoothOn(true, true, false))
    }

    @Test fun keputusanStartHid() {
        assertTrue(ServiceIdlePolicy.shouldStartHid(manualPick = true, hidAlwaysOn = false, hidRequested = false)) // pilihan manual = niat
        assertFalse(ServiceIdlePolicy.shouldStartHid(false, false, false)) // pemulihan otomatis menghormati sakelar mati
        assertTrue(ServiceIdlePolicy.shouldStartHid(false, true, false))
        assertTrue(ServiceIdlePolicy.shouldStartHid(false, false, true)) // HID yang sedang diminta tidak dimatikan diam-diam
    }

    @Test fun entriOtomatisButuhHidDimintaDanBond() {
        assertTrue(ServiceIdlePolicy.mayAutoCreateEntry(true, true))
        assertFalse(ServiceIdlePolicy.mayAutoCreateEntry(false, true))
        assertFalse(ServiceIdlePolicy.mayAutoCreateEntry(true, false))
    }
}
