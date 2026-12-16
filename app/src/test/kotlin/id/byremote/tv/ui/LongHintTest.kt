package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.ui.components.LongHint
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) // ukuran teks nyata; mode lama mengukur semua teks satu baris
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class LongHintTest {
    @get:Rule val rule = createComposeRule()
    private fun str(r: Int) = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(r)

    @Test fun longTextCollapsesAndExpands() {
        val long = "kalimat panjang ".repeat(60)
        rule.setContent { Themed { LongHint(long) } }
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.more_text)).assertExists().performClick()
        rule.onNodeWithText(str(R.string.less_text)).assertExists().performClick()
        rule.onNodeWithText(str(R.string.more_text)).assertExists()
    }

    @Test fun shortTextHasNoToggle() {
        rule.setContent { Themed { LongHint("pendek") } }
        rule.onNodeWithText(str(R.string.more_text)).assertDoesNotExist()
    }
}
