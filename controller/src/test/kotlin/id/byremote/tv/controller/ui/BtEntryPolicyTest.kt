package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BtEntryPolicyTest {
    @Test fun bleTidakMenungguStabil() { assertFalse(BtEntryPolicy.requiresStableLink("BLE")); assertFalse(BtEntryPolicy.requiresStableLink("ble")) }
    @Test fun klasikMenungguStabil() { assertTrue(BtEntryPolicy.requiresStableLink("CLASSIC")); assertTrue(BtEntryPolicy.requiresStableLink(null)) }
    @Test fun macOfMembacaKonfigurasi() {
        assertEquals("AA:BB", BtEntryPolicy.macOf("mac=AA:BB"))
        assertNull(BtEntryPolicy.macOf("mac="))
        assertNull(BtEntryPolicy.macOf("ir=x"))
        assertNull(BtEntryPolicy.macOf(null))
    }
    @Test fun perangkatBaruBukanEntriTvLama() {
        val tv = BtPeerIdentity.Candidate(6, "102 Polytron TV (Bluetooth)", setOf("11:11"))
        assertNull(BtPeerIdentity.find(listOf(tv), "22:22", "Xiaomi 17 ultra"))
        assertEquals(6L, BtPeerIdentity.find(listOf(tv), "11:11", null))
    }
    @Test fun peerHanyaUntukBtTanpaWifi() {
        val p = BtEntryPolicy.peerFor("Xiaomi 17 ultra (Bluetooth)", "Xiaomi 17 ultra", BtDeviceKind.PHONE, listOf("BT_HID"), "AA:BB", "aa:bb")
        assertEquals(RemotePeer("Xiaomi 17 ultra", BtDeviceKind.PHONE, true), p)
        assertNull(BtEntryPolicy.peerFor("TV", null, BtDeviceKind.TV, listOf("BT_HID", "REMOTE_V2"), "AA:BB", "AA:BB"))
        assertNull(BtEntryPolicy.peerFor("TV", null, BtDeviceKind.TV, listOf("IR"), null, null))
    }
    @Test fun peerTidakTersambungBilaAlamatBeda() {
        val p = BtEntryPolicy.peerFor("Entri", null, BtDeviceKind.OTHER, listOf("BT_HID"), "AA:BB", "CC:DD")!!
        assertEquals("Entri", p.name); assertFalse(p.connected)
        assertFalse(BtEntryPolicy.peerFor("E", null, BtDeviceKind.OTHER, listOf("BT_HID"), "AA:BB", null)!!.connected)
    }

    @Test fun rencanaEntriPakaiUlangAtauBuat() {
        assertEquals(BtEntryPolicy.EntryPlan.Reuse(6), BtEntryPolicy.planEntry(6, "Xiaomi"))
        assertEquals(BtEntryPolicy.EntryPlan.Reuse(6), BtEntryPolicy.planEntry(6, null))
        assertEquals(BtEntryPolicy.EntryPlan.Create(true), BtEntryPolicy.planEntry(null, "Xiaomi 17"))
        assertEquals(BtEntryPolicy.EntryPlan.Create(false), BtEntryPolicy.planEntry(null, null))
        assertEquals(BtEntryPolicy.EntryPlan.Create(false), BtEntryPolicy.planEntry(null, "  "))
    }
    @Test fun entriOtomatisHanyaBleTersambungTanpaPairing() {
        assertTrue(BtEntryPolicy.shouldAutoEntry(true, "BLE", false))
        assertFalse(BtEntryPolicy.shouldAutoEntry(false, "BLE", false))
        assertFalse(BtEntryPolicy.shouldAutoEntry(true, "CLASSIC", false))
        assertFalse(BtEntryPolicy.shouldAutoEntry(true, null, false))
        assertFalse(BtEntryPolicy.shouldAutoEntry(true, "BLE", true))
    }
    @Test fun entriOtomatisTidakPeduliKapitalTransport() {
        assertTrue(BtEntryPolicy.shouldAutoEntry(true, "ble", false))
    }
    @Test fun entriBaruDiaktifkanHanyaDariRemoteAtauPanduan() {
        assertTrue(BtEntryPolicy.shouldActivateEntry(true, true))
        assertFalse(BtEntryPolicy.shouldActivateEntry(true, false))
        assertFalse(BtEntryPolicy.shouldActivateEntry(false, true))
    }
}
