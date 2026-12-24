package id.byremote.hidprobe

import android.app.Application
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class ClearLogConfirmTest {
    @get:Rule val rule = createComposeRule()

    private fun tap(text: String) {
        rule.onNode(hasText(text) and hasClickAction()).performClick()
        rule.waitForIdle()
    }

    @Test fun logHanyaTerhapusSetelahDikonfirmasi() {
        val vm = ProbeViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.store.add("baris uji")
        rule.setContent { ProbeTheme { ProbeApp(vm, onCapture = {}, onShare = {}, onSave = {}) } }
        tap("Log")

        tap("Bersihkan")
        tap("Batal")
        assertTrue(vm.store.snapshot().any { it == "baris uji" })

        tap("Bersihkan")
        tap("Hapus")
        assertEquals(0, vm.store.snapshot().count { it == "baris uji" })
    }
}
