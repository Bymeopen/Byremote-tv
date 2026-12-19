package id.byremote.tv.driver.bthid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HidProfilesTest {
    @Test fun comboBleMemakaiProfilLengkapDenganGamepad() {
        assertEquals(HidProfile.ALL, HidProfiles.forSubclass("COMBO", "BLE"))
    }

    @Test fun comboKlasikTetapFull() { assertEquals(HidProfile.FULL, HidProfiles.forSubclass("COMBO", "CLASSIC")) }

    @Test fun pilihanEksplisitTidakBerubahMenurutTransport() {
        for (tr in listOf("BLE", "CLASSIC")) {
            assertEquals(HidProfile.GAMEPAD, HidProfiles.forSubclass("GAMEPAD", tr))
            assertEquals(HidProfile.MOUSE, HidProfiles.forSubclass("TOUCHPAD", tr))
            assertEquals(HidProfile.ALL, HidProfiles.forSubclass("ALL", tr))
            assertEquals(HidProfile.FULL, HidProfiles.forSubclass("KEYBOARD", tr))
            assertEquals(HidProfile.FULL, HidProfiles.forSubclass("REMOTE", tr))
            assertEquals(HidProfile.FULL, HidProfiles.forSubclass("UNCATEGORIZED", tr))
        }
    }

    @Test fun profilAllMemuatSemuaReportIdTermasukGamepad() {
        val ids = HidDescriptors.reportIds(HidDescriptors.descriptor(HidProfile.ALL))
        assertTrue(ids.containsAll(listOf(ReportId.KEYBOARD, ReportId.CONSUMER, ReportId.MOUSE, ReportId.GAMEPAD)), "ID report: $ids")
    }
}
