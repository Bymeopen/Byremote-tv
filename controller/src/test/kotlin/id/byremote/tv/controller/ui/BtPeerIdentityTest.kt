package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BtPeerIdentityTest {
    private val tv = BtPeerIdentity.Candidate(6, "102 Polytron TV (Bluetooth)", setOf("44:A9:72:B4:2F:0B"))
    private val phone = BtPeerIdentity.Candidate(7, "Xiaomi 17 ultra (Bluetooth)", setOf("5E:7B:0A:11:22:33"))

    @Test fun aDifferentDeviceNeverReusesTheTvEntry() {
        assertNull(BtPeerIdentity.find(listOf(tv), "5E:7B:0A:11:22:33", "Xiaomi 17 ultra"))
    }

    @Test fun sameAddressReusesTheEntryIgnoringCase() {
        assertEquals(7L, BtPeerIdentity.find(listOf(tv, phone), "5e:7b:0a:11:22:33", null))
    }

    @Test fun sameNameWithAnotherAddressReusesTheEntry() { // satu HP: alamat LE acak berganti, nama tetap
        assertEquals(7L, BtPeerIdentity.find(listOf(tv, phone), "A4:C7:88:00:00:01", "xiaomi 17 ULTRA"))
    }

    @Test fun unknownNameAndAddressIsNew() {
        assertNull(BtPeerIdentity.find(listOf(tv, phone), "AA:BB:CC:DD:EE:FF", null))
        assertNull(BtPeerIdentity.find(emptyList(), "AA:BB:CC:DD:EE:FF", "POCO F4 GT"))
    }
}
