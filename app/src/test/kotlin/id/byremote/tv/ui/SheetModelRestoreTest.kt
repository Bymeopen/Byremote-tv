package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import id.byremote.tv.controller.ui.KeyboardSheetModel
import id.byremote.tv.controller.ui.SheetPosition
import id.byremote.tv.ui.screens.rememberKeyboardSheetModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SheetModelRestoreTest {
    @get:Rule val rule = createComposeRule()

    @Test fun posisiPanelBertahanSaatRotasi() {
        val tester = StateRestorationTester(rule)
        var model: KeyboardSheetModel? = null
        tester.setContent { model = rememberKeyboardSheetModel() }
        rule.runOnIdle { model?.onHandleTap() }
        tester.emulateSavedInstanceStateRestore()
        rule.runOnIdle { assertEquals(SheetPosition.EXPANDED, model?.position) }
    }
}
