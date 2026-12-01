package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import id.byremote.tv.R
import id.byremote.tv.controller.ui.VendorPairError
import id.byremote.tv.controller.ui.VendorPairUi
import id.byremote.tv.ui.screens.VendorPairScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class VendorPairScreenTest {
    @get:Rule val rule = createComposeRule()
    private fun str(id: Int, vararg a: Any) = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id, *a)

    @Test fun connectIsDisabledUntilAnAddressIsTypedThenReportsTheChosenBrand() {
        var got: Pair<String, String>? = null
        rule.setContent { Themed { VendorPairScreen(VendorPairUi(), { b, h -> got = b to h }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.vendor_connect)).assertIsNotEnabled()
        rule.onNodeWithText(str(R.string.vendor_name_lg)).performClick()
        rule.onNodeWithText(str(R.string.vendor_ip_label)).performTextInput("192.168.1.20")
        rule.onNodeWithText(str(R.string.vendor_connect)).assertIsEnabled().performClick()
        assertEquals("lg" to "192.168.1.20", got)
    }

    @Test fun errorsAndTheExperimentNoticeAreShownAndThereAreWaysOutToIrAndBluetooth() {
        var ir = 0; var bt = 0
        rule.setContent { Themed { VendorPairScreen(VendorPairUi(error = VendorPairError.REJECTED), { _, _ -> }, {}, { ir++ }, { bt++ }) } }
        rule.onNodeWithText(str(R.string.vendor_experimental)).assertExists()
        rule.onNodeWithText(str(R.string.vendor_err_rejected)).assertExists()
        rule.onNodeWithText(str(R.string.vendor_use_ir)).performScrollTo().performClick()
        rule.onNodeWithText(str(R.string.vendor_use_bt)).performScrollTo().performClick()
        assertEquals(1 to 1, ir to bt)
    }

    @Test fun tappingASupportedScanResultFillsTheBrandAndAddressWhileUnsupportedOnesAreOnlyInformative() {
        var got: Pair<String, String>? = null
        val scan = id.byremote.tv.controller.ui.ScanUi(done = true, results = listOf(
            id.byremote.tv.controller.ui.ScanResult("192.168.1.30", "LG_WEBOS", certain = false, supported = true),
            id.byremote.tv.controller.ui.ScanResult("192.168.1.40", "ROKU", certain = false, supported = false)))
        rule.setContent { Themed { VendorPairScreen(VendorPairUi(), { b, h -> got = b to h }, {}, {}, {}, scan = scan) } }
        rule.onNodeWithText(str(R.string.scan_unsupported, "192.168.1.40")).assertExists()
        rule.onNodeWithText(str(R.string.scan_maybe, "192.168.1.30")).performClick()
        rule.onNodeWithText(str(R.string.vendor_connect)).assertIsEnabled().performClick()
        assertEquals("lg" to "192.168.1.30", got)
    }

    @Test fun whileBusyTheButtonShowsWaitingAndIsDisabled() {
        rule.setContent { Themed { VendorPairScreen(VendorPairUi(busy = true), { _, _ -> }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.vendor_waiting)).assertIsNotEnabled()
    }
}
