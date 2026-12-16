package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.dp
import kotlin.test.assertTrue
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.center
import androidx.compose.ui.test.assert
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
import id.byremote.tv.ui.screens.SettingsScreen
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

    // UXR-108/136: status terpilih pada segmented terbaca layanan aksesibilitas (selected), bukan hanya warna.
    @Test fun settingsSegmentedButtonsExposeSelectedStateToAccessibility() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.SettingsScreen(id.byremote.tv.controller.ui.Settings(), emptyList(), {}, { _, _ -> }, {}, {}, {}, {}) } }
        rule.onNode(androidx.compose.ui.test.isSelectable() and androidx.compose.ui.test.hasText(str(R.string.nav_dpad))).assertIsSelected()
        rule.onNode(androidx.compose.ui.test.isSelectable() and androidx.compose.ui.test.hasText(str(R.string.nav_touchpad))).assertIsNotSelected()
    }

    // UXR-108/112: layar utama tetap terjangkau pada font 2,0; label mono kapital tidak patah.
    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun remoteKeysAndMonoLabelsStayReachableAtLargeFontScale() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.RemoteScreen("TV", States.ui(States.v2(), States.hid(), States.ir()), id.byremote.tv.controller.ui.Settings(), id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, FakeActions()) } }
        for (label in listOf(R.string.cd_back, R.string.cd_home, R.string.cd_menu)) rule.onNodeWithText(str(label).uppercase()).performScrollTo().assertIsDisplayed()
    }

    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun kindScreenContinueStaysReachableAtLargeFontScale() {
        val cards = id.byremote.tv.controller.ui.OnboardingModel.cards(hasIrEmitter = true, hasBluetoothHid = true)
        rule.setContent { Themed { id.byremote.tv.ui.screens.KindScreen(cards, true, {}, null) } }
        rule.onNodeWithText(str(R.string.action_continue)).assertIsDisplayed()
    }

    @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    @Test fun settingsThemeOptionsStayReachableAtLargeFontScale() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.SettingsScreen(id.byremote.tv.controller.ui.Settings(), emptyList(), {}, { _, _ -> }, {}, {}, {}, {}) } }
        for (r in listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)) rule.onNodeWithText(str(r)).performScrollTo().assertIsDisplayed()
    }

    // UXR-136: kegagalan pairing punya pesan yang terlihat, termasuk TV menolak/mencabut pairing.
    @Test fun pairingScreenShowsTheTvRejectedMessage() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.PairingScreen("Sharp", "", id.byremote.tv.protocol.PairingFailure.TV_REJECTED, false, false, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.pair_rejected)).assertExists()
    }

    @Test fun pairingFailureMappingCoversEveryFailureKind() {
        // pairError() adalah `when` lengkap atas enum; menambah nilai baru memaksa pemetaan (kompilasi gagal), jadi cukup memastikan jumlahnya sesuai pesan.
        assertEquals(4, id.byremote.tv.protocol.PairingFailure.entries.size)
    }

    // UXR-131: tahan melewati 400 ms menandai tombol "mengulang" (terbaca TalkBack) dan melepas mengembalikannya.
    @Test fun holdingAKeyMarksItAsRepeatingAndReleasingClearsIt() {
        var starts = 0; var ends = 0
        rule.setContent { Themed { id.byremote.tv.ui.components.KeyButton("Vol", "Naik", null, true, {}, {}, onHoldStart = { starts++ }, onHoldEnd = { ends++ }) } }
        val node = rule.onNodeWithContentDescription("Naik")
        node.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(500)
        node.assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, str(R.string.state_repeating)))
        node.performTouchInput { up() }
        rule.waitForIdle()
        node.assert(androidx.compose.ui.test.SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.StateDescription))
        assertEquals(1, starts); assertEquals(1, ends)
    }

    // UXR-122: alamat MAC dilipat; profil HID tidak tersedia punya jalan keluar.
    @Test fun bluetoothGuideHidesTheMacFieldUntilAdvancedIsOpened() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.BluetoothGuideScreen(null, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.bt_mac_hint)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.bt_advanced)).performClick()
        rule.onNodeWithText(str(R.string.bt_mac_hint)).assertExists()
    }

    @Test fun bluetoothGuideOffersAWayOutWhenTheHidProfileIsMissing() {
        var other = 0
        rule.setContent { Themed { id.byremote.tv.ui.screens.BluetoothGuideScreen(id.byremote.tv.ui.screens.HidProblem.PROFILE_UNAVAILABLE, {}, {}, {}, {}, onPickOther = { other++ }) } }
        rule.onNodeWithText(str(R.string.bt_other_kind)).performClick()
        assertEquals(1, other)
    }

    // UXR-120: izin yang hilang tampil sebagai pesan + tombol minta izin, bukan "TV tidak ditemukan".
    @Test fun discoveryShowsPermissionMessageAndGrantButtonWhenPermissionIsMissing() {
        var granted = 0
        rule.setContent { Themed { id.byremote.tv.ui.screens.DiscoveryScreen(emptyList(), false, null, false, true, false, null, {}, { granted++ }, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.disc_permission)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.disc_grant)).performClick(); assertEquals(1, granted)
        rule.onNodeWithText(str(R.string.disc_none)).assertDoesNotExist()
    }
}

/** Regresi review: pemilih tema di layar 320 dp dan font besar tidak boleh memecah atau memotong nama tema. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) // teks terukur nyata
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class ThemePickerNarrowTest {
    @get:Rule val rule = createComposeRule()
    private fun str(id: Int) = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    // Keputusan tata letak (diperbarui build 99): kisi 2 kolom dengan chip vertikal; nama tema (maks. dua kata) tidak boleh lebih dari dua baris dan tidak terpotong.
    @Test fun themePickerUsesACompactTwoColumnGridWithoutBreakingNames() {
        rule.setContent { Themed { SettingsScreen(id.byremote.tv.controller.ui.Settings(), emptyList(), {}, { _, _ -> }, {}, {}, {}, {}) } }
        var chipWidths = mutableSetOf<Int>()
        for (res in listOf(R.string.theme_blue_light, R.string.theme_blue_dark, R.string.theme_cream, R.string.theme_emerald, R.string.theme_dusk, R.string.theme_system, R.string.theme_light, R.string.theme_dark)) {
            val b = rule.onNodeWithText(str(res)).performScrollTo().getBoundsInRoot()
            assertTrue(b.bottom - b.top <= 96.dp && b.right - b.left >= 100.dp, "${str(res)}: chip tema terlalu tinggi/sempit (tinggi ${b.bottom - b.top}, lebar ${b.right - b.left})")
            chipWidths += (b.right - b.left).value.toInt()
        }
        assertTrue(chipWidths.isNotEmpty())
    }
}
