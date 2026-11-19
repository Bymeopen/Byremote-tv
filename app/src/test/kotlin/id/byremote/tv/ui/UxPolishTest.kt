package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.dp
import kotlin.test.assertTrue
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
        rule.onNodeWithText(str(R.string.log_filter_toggle), substring = true).performClick()
        rule.onNodeWithText(str(R.string.log_filter_warn)).performScrollTo().performClick(); assertEquals(LogLevel.WARN, picked)
        rule.onNodeWithText(str(R.string.log_filter_error)).performScrollTo().performClick(); assertEquals(LogLevel.ERROR, picked)
    }

    // UXR-130: pada font 2,0 judul baris dengan aksi tidak menyusut ke lebar nol di samping tombol.
    private fun widthOf(text: String) = rule.onNodeWithText(text).getBoundsInRoot().let { it.right - it.left }

    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun rowTitlesWithActionsKeepTheirWidthAtLargeFontScale() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.ShortcutsScreen(id.byremote.tv.controller.ui.AppShortcuts.DEFAULTS, { _, _, _ -> null }, {}, {}, {}) } }
        assertTrue(widthOf("Netflix") >= 60.dp, "pintasan: judul menyusut")
    }

    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun tvPickerRowTitleKeepsItsWidthAtLargeFontScale() {
        val rooms = listOf(id.byremote.tv.ui.screens.PickerRoom("Ruang Tamu", listOf(id.byremote.tv.ui.screens.PickerTv(1, "Sharp", listOf(id.byremote.tv.controller.ChannelType.IR), null, true))))
        rule.setContent { Themed { id.byremote.tv.ui.screens.TvPickerScreen(rooms, {}, {}, { _, _ -> }, {}, {}) } }
        assertTrue(widthOf("Sharp") >= 60.dp, "pilih TV: judul menyusut")
    }

    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun healthRowTitleKeepsItsWidthAtLargeFontScale() {
        val rows = listOf(id.byremote.tv.controller.ui.HealthRow(id.byremote.tv.controller.ui.HealthItem.WIFI, id.byremote.tv.controller.ui.HealthStatus.PROBLEM, id.byremote.tv.controller.ui.FixAction.OPEN_WIFI_SETTINGS))
        rule.setContent { Themed { id.byremote.tv.ui.screens.HealthScreen(rows, null, false, {}, {}, {}, {}) } }
        // Aksi pindah ke bawah teks (tersusun vertikal), bukan di samping yang menjepit judul.
        val title = rule.onNodeWithText(str(R.string.health_wifi)).getBoundsInRoot()
        val action = rule.onNodeWithText(str(R.string.fix_open_wifi)).getBoundsInRoot()
        assertTrue(action.top >= title.bottom, "kesehatan: aksi harus di bawah judul pada font besar")
    }

    private fun hr(i: id.byremote.tv.controller.ui.HealthItem, st: id.byremote.tv.controller.ui.HealthStatus) = id.byremote.tv.controller.ui.HealthRow(i, st, id.byremote.tv.controller.ui.FixAction.NONE)

    // UXR-125: ringkasan keadaan di atas daftar.
    @Test fun healthScreenSummarisesProblemsAndWarningsAndSaysAllGoodWhenClean() {
                rule.setContent { Themed { id.byremote.tv.ui.screens.HealthScreen(listOf(hr(id.byremote.tv.controller.ui.HealthItem.WIFI, id.byremote.tv.controller.ui.HealthStatus.PROBLEM), hr(id.byremote.tv.controller.ui.HealthItem.NOTIFICATIONS, id.byremote.tv.controller.ui.HealthStatus.WARNING)), null, false, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.health_problems, 1) + " · " + str(R.string.health_warnings, 1)).assertIsDisplayed()
    }

    @Test fun healthScreenSaysAllGoodWhenEveryRowIsOk() {
                rule.setContent { Themed { id.byremote.tv.ui.screens.HealthScreen(listOf(hr(id.byremote.tv.controller.ui.HealthItem.WIFI, id.byremote.tv.controller.ui.HealthStatus.OK)), null, false, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.health_all_ok)).assertIsDisplayed()
    }
}
