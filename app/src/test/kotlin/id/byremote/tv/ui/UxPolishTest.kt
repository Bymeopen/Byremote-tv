package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import id.byremote.tv.R
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.ui.screens.IrWizardScreen
import id.byremote.tv.ui.screens.IrWizardUi
import id.byremote.tv.ui.screens.LogScreen
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class UxPolishTest {
    @get:Rule val rule = createComposeRule()
    private fun str(id: Int, vararg a: Any) = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id, *a)

    @Test fun exhaustedIrWizardOffersAWayOutInsteadOfADeadEnd() {
        var restarted = 0; var back = 0
        rule.setContent { Themed { IrWizardScreen(IrWizardUi.Exhausted, {}, {}, {}, {}, {}, onBack = { back++ }, onRestart = { restarted++ }) } }
        rule.onNodeWithText(str(R.string.ir_other_brand)).performClick(); assertEquals(1, restarted)
        rule.onNodeWithText(str(R.string.ir_skip)).performClick(); assertEquals(1, back)
    }

    @Test fun testingStepShowsProgressAndTheClearerNegativeLabel() {
        rule.setContent { Themed { IrWizardScreen(IrWizardUi.Testing(2, 10, false), {}, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.ir_testing, 3, 10)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.ir_next)).assertIsDisplayed()
    }

    // Font 2.0: baris tombol ditumpuk penuh lebar; semua tingkat log tetap terbaca dan bisa diketuk.
    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun logLevelButtonsStayReachableAtLargeFontScale() {
        var picked: LogLevel? = null
        rule.setContent { Themed { LogScreen(emptyList(), 0, LogLevel.INFO, { picked = it }, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.log_filter_warn)).performScrollTo().performClick(); assertEquals(LogLevel.WARN, picked)
        rule.onNodeWithText(str(R.string.log_filter_error)).performScrollTo().performClick(); assertEquals(LogLevel.ERROR, picked)
    }
}
