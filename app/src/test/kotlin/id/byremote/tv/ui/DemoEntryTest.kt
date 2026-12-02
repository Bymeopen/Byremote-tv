package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.controller.ui.OnboardingModel
import id.byremote.tv.ui.screens.KindScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Pintu masuk "tanpa TV" di layar awal: dipakai reviewer toko dan pengguna yang belum punya TV. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class DemoEntryTest {
    @get:Rule val rule = createComposeRule()

    @Test fun demoLinkIsShownAndStartsTheDemo() {
        var started = 0
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(hasIrEmitter = false, hasBluetoothHid = true), irEmitter = false, onChoose = {}, onBack = null, onDemo = { started++ }) } }
        // Build uji (DEBUG) memakai label uji; build rilis memakai "Coba tanpa TV". Keduanya memulai demo yang sama.
        val label = if (id.byremote.tv.BuildConfig.DEBUG) R.string.demo_start else R.string.demo_try
        rule.onNodeWithText(str(label)).performClick()
        assertEquals(1, started)
    }

    @Test fun noDemoLinkWhenNoHandlerIsGiven() {
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(hasIrEmitter = false, hasBluetoothHid = true), irEmitter = false, onChoose = {}, onBack = null) } }
        rule.onNodeWithText(str(R.string.demo_start)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.demo_try)).assertDoesNotExist()
    }
}
