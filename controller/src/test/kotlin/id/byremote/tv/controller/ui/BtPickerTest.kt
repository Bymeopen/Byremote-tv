package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BtPickerTest {
    private val tv = BtDeviceItem("90:E4:68:A2:37:A1", "310", bonded = false, majorClass = BtPicker.MAJOR_AUDIO_VIDEO)

    @Test fun scanResultDoesNotOverrideBondedStatusAndAddressesAreMerged() {
        val out = BtPicker.arrange(listOf(tv.copy(bonded = true), tv.copy(address = "90:e4:68:a2:37:a1", bonded = false)))
        assertEquals(1, out.size)
        assertTrue(out.single().bonded)
        assertEquals("90:E4:68:A2:37:A1", out.single().address)
    }

    @Test fun namedTvsComeFirstThenBondedThenName() {
        val phone = BtDeviceItem("A4:C7:88:84:9B:51", "Xiaomi", bonded = true, majorClass = 0x0200)
        val watch = BtDeviceItem("54:82:1D:61:AE:99", "Galaxy Watch7", bonded = false, majorClass = 0x0700)
        val anon = BtDeviceItem("11:22:33:44:55:66", null, bonded = true)
        val out = BtPicker.arrange(listOf(anon, watch, phone, tv))
        assertEquals(listOf("310", "Xiaomi", "Galaxy Watch7", null), out.map { it.name })
    }

    @Test fun blankNameIsTreatedAsNoNameAndLaterNameFillsIn() {
        val out = BtPicker.arrange(listOf(BtDeviceItem("AA:AA:AA:AA:AA:AA", " ", false), BtDeviceItem("AA:AA:AA:AA:AA:AA", "TV Ruang", false)))
        assertEquals("TV Ruang", out.single().name)
        assertNull(BtPicker.arrange(listOf(BtDeviceItem("AA:AA:AA:AA:AA:AA", "", false))).single().name)
    }

    @Test fun shortAddressShowsOnlyTheLastThreeBytes() {
        assertEquals("A2:37:A1", BtPicker.shortAddress("90:E4:68:A2:37:A1"))
    }
}
