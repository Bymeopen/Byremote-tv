package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.controller.HidSupportReport
import id.byremote.tv.controller.HidSupportUi
import id.byremote.tv.controller.HidSupportVerdict
import id.byremote.tv.ui.screens.HidSupportScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class HidSupportScreenTest {
    @get:Rule val rule = createComposeRule()

    private var checks = 0; private var grants = 0; private var opens = 0

    private fun show(ui: HidSupportUi) {
        rule.setContent { Themed { HidSupportScreen(ui, { checks++ }, { grants++ }, { opens++ }, {}) } }
    }

    private fun done(v: HidSupportVerdict, live: Boolean = false) = HidSupportUi.Done(HidSupportReport(v, 33, "Uji", live))

    @Test fun idleStateOffersToStartTheCheck() {
        show(HidSupportUi.Idle)
        rule.onNodeWithText(str(R.string.hidsup_run)).performClick()
        assertEquals(1, checks)
    }

    @Test fun runningStateShowsProgressInsteadOfButtons() {
        show(HidSupportUi.Running)
        rule.onNodeWithText(str(R.string.hidsup_running)).assertExists()
        rule.onNodeWithText(str(R.string.hidsup_run)).assertDoesNotExist()
    }

    @Test fun supportedShowsPositiveResultAndHonestLimit() {
        show(done(HidSupportVerdict.SUPPORTED))
        rule.onNodeWithText(str(R.string.hidsup_t_supported)).assertExists()
        rule.onNodeWithText(str(R.string.hidsup_d_supported)).assertExists()
        rule.onNodeWithText(str(R.string.hidsup_rerun)).performClick()
        assertEquals(1, checks)
    }

    @Test fun missingPermissionOffersGrantAction() {
        show(done(HidSupportVerdict.PERMISSION_MISSING))
        rule.onNodeWithText(str(R.string.hidsup_grant)).performClick()
        assertEquals(1, grants)
    }

    @Test fun bluetoothOffOffersOpeningBluetoothSettings() {
        show(done(HidSupportVerdict.BLUETOOTH_OFF))
        rule.onNodeWithText(str(R.string.fix_open_bluetooth)).performClick()
        assertEquals(1, opens)
    }

    @Test fun refusedProfileHasNoFixButtonAndLiveNoteAppearsOnlyForLiveResults() {
        show(done(HidSupportVerdict.PROFILE_REFUSED, live = true))
        rule.onNodeWithText(str(R.string.hidsup_t_refused)).assertExists()
        rule.onNodeWithText(str(R.string.hidsup_grant)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.fix_open_bluetooth)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.hidsup_live)).assertExists()
    }
}
