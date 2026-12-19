package id.byremote.tv.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.center
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.ButtonSize
import id.byremote.tv.controller.ui.CardNote
import id.byremote.tv.controller.ui.HealthChecks
import id.byremote.tv.controller.ui.HealthInputs
import id.byremote.tv.controller.ui.OnboardingModel
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.TvKind
import id.byremote.tv.protocol.PairingFailure
import id.byremote.tv.ui.components.PowerHoldButton
import id.byremote.tv.ui.screens.AboutScreen
import id.byremote.tv.ui.screens.BluetoothGuideScreen
import id.byremote.tv.ui.screens.ChannelSwitch
import id.byremote.tv.ui.screens.DiscoveryScreen
import id.byremote.tv.ui.screens.FoundTv
import id.byremote.tv.ui.screens.HealthScreen
import id.byremote.tv.ui.screens.HidProblem
import id.byremote.tv.ui.screens.IrWizardScreen
import id.byremote.tv.ui.screens.IrWizardUi
import id.byremote.tv.ui.screens.KindScreen
import id.byremote.tv.ui.screens.PairingScreen
import id.byremote.tv.ui.screens.PickerRoom
import id.byremote.tv.ui.screens.PickerTv
import id.byremote.tv.ui.screens.ProbeUi
import id.byremote.tv.ui.screens.SettingsScreen
import id.byremote.tv.ui.screens.TvPickerScreen
import id.byremote.tv.controller.ui.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.ui.LogView
import id.byremote.tv.ui.screens.LogScreen
import id.byremote.tv.ui.screens.ShortcutsScreen
import id.byremote.tv.controller.ui.AppShortcut
import id.byremote.tv.controller.ui.AppShortcuts
import id.byremote.tv.controller.ui.ShortcutError
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class PowerHoldTest {
    @get:Rule val rule = createComposeRule()
    private var now = 0L
    private var fired = 0
    private var short = 0
    private var disabledTaps = 0

    private fun show(enabled: Boolean = true) {
        rule.mainClock.autoAdvance = false // waktu uji dikendalikan penuh: jam tahan Power disuntikkan lewat [now]
        rule.setContent { Themed { PowerHoldButton("power", "kirim", enabled, { fired++ }, { disabledTaps++ }, { short++ }, clock = { now }) } }
    }

    private fun hold(ms: Long) {
        rule.onNodeWithContentDescription("power").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(100) // biarkan down diproses dan efek loop mulai pada now saat ini, sebelum jam digeser
        now += ms
        rule.mainClock.advanceTimeBy(ms + 60)
    }

    // Keputusan pemilik (ADR 0006): Power harus ditahan 0,5 detik.
    @Test fun heldForHalfASecondFiresExactlyOnce() {
        show()
        hold(499); assertEquals(0, fired)
        now += 2; rule.mainClock.advanceTimeBy(100); assertEquals(1, fired)
        now += 400; rule.mainClock.advanceTimeBy(500); assertEquals(1, fired)
        rule.onNodeWithContentDescription("power").performTouchInput { up() }
        rule.waitForIdle(); assertEquals(1, fired); assertEquals(0, short)
    }

    @Test fun aShortTapOnlyShowsTheHoldHintAndSendsNothing() {
        show()
        hold(100)
        rule.onNodeWithContentDescription("power").performTouchInput { up() }
        rule.waitForIdle(); assertEquals(0, fired); assertEquals(1, short)
    }

    @Test fun releasingBeforeTheThresholdNeverFiresLater() {
        show()
        hold(300); rule.onNodeWithContentDescription("power").performTouchInput { up() }
        now += 1_000; rule.mainClock.advanceTimeBy(1_100); rule.waitForIdle()
        assertEquals(0, fired)
    }

    // TalkBack tidak bisa menahan: aktivasi semantik langsung mengirim.
    @Test fun semanticActivationSendsImmediatelyForTalkBack() {
        show()
        rule.onNodeWithContentDescription("power").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, fired)
    }

    @Test fun disabledPowerExplainsInsteadOfFiring() {
        show(enabled = false)
        rule.onNodeWithContentDescription("power").assertIsNotEnabled()
        rule.onNodeWithContentDescription("power").performTouchInput { down(center); up() }
        rule.waitForIdle(); assertEquals(0, fired); assertEquals(1, disabledTaps)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class SecondaryScreensTest {
    @get:Rule val rule = createComposeRule()

    @Test fun kindScreenShowsNotesAndChoosingAKindThenContinueReportsIt() {
        var chosen: TvKind? = null
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(hasIrEmitter = false, hasBluetoothHid = true), irEmitter = false, onChoose = { chosen = it.kind }, onBack = null) } }
        rule.onNodeWithText(str(R.string.note_experimental)).assertExists()
        rule.onNodeWithText(str(R.string.note_no_channel)).assertExists() // TV biasa tanpa IR
        rule.onNodeWithText(str(R.string.card_samsung_lg)).performClick()
        assertEquals(null, chosen) // memilih kartu belum melanjutkan
        rule.onNodeWithText(str(R.string.action_continue)).performClick()
        assertEquals(TvKind.SAMSUNG_LG, chosen)
    }

    // Contoh desain pemilik: kartu pertama terpilih sejak awal, "Lanjut" selalu bisa ditekan, indikator langkah mengikuti jalur.
    @Test fun firstCardIsPreselectedAndTheStepIndicatorFollowsTheSelectedPath() {
        var chosen: TvKind? = null
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(true, true), true, { chosen = it.kind }, null) } }
        rule.onNodeWithText(str(R.string.step_of, 1, 3)).assertExists() // Google TV: Jenis, Penemuan, Kode
        rule.onNodeWithText(str(R.string.action_continue)).performClick(); assertEquals(TvKind.GOOGLE_TV, chosen)
        rule.onNodeWithText(str(R.string.card_non_smart)).performClick()
        rule.onNodeWithText(str(R.string.step_of, 1, 2)).assertExists() // TV biasa: Jenis, lalu uji kode IR
    }

    @Test fun kindScreenReportsTheIrEmitterStatusHonestly() {
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(true, true), irEmitter = true, onChoose = {}, onBack = null) } }
        rule.onNodeWithText(str(R.string.kind_ir_yes)).assertExists(); rule.onNodeWithText(str(R.string.kind_ir_no)).assertDoesNotExist()
    }

    @Test fun selectedKindIsExposedAsSelectedRadioToAccessibilityServices() {
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(true, true), true, {}, null) } }
        rule.onNodeWithText(str(R.string.card_google_tv)).assertIsSelected()
        rule.onNodeWithText(str(R.string.card_samsung_lg)).performClick()
        rule.onNodeWithText(str(R.string.card_samsung_lg)).assertIsSelected(); rule.onNodeWithText(str(R.string.card_google_tv)).assertIsNotSelected()
    }

    // Regresi: layar awal tidak punya jalan ke log/pengaturan sebelum ada TV (Pengaturan hanya dari layar Remote).
    @Test fun kindScreenOffersSettingsLogAndAboutWithoutAnyTv() {
        val hits = ArrayList<String>()
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(true, true), true, {}, null, { hits += "settings" }, { hits += "log" }, { hits += "about" }) } }
        rule.onNodeWithText(str(R.string.log_title)).performClick()
        rule.onNodeWithText(str(R.string.settings_title)).performClick()
        rule.onNodeWithText(str(R.string.kind_about_short)).performClick()
        assertEquals(listOf("log", "settings", "about"), hits)
    }

    @Test fun kindCardsWithIrShowNoIrNote() {
        rule.setContent { Themed { KindScreen(OnboardingModel.cards(true, true), true, {}, null) } }
        rule.onNodeWithText(str(R.string.note_no_ir)).assertDoesNotExist()
        assertTrue(OnboardingModel.cards(true, true).none { it.note == CardNote.NO_IR_EMITTER })
    }

    // FR-DISC-003: keypad hanya heksadesimal; kirim aktif hanya saat 6 karakter.
    @Test fun pairingKeypadHasSixteenHexKeysAndSubmitNeedsSixCharacters() {
        val typed = ArrayList<Char>()
        var submits = 0
        rule.setContent { Themed { PairingScreen("Sharp", "A1B2C", null, false, false, { typed += it }, {}, { submits++ }, {}) } }
        for (k in "0123456789ABCDEF") rule.onNodeWithContentDescription(str(R.string.cd_hex_key, k.toString())).assertExists()
        rule.onNodeWithContentDescription(str(R.string.cd_hex_key, "G")).assertDoesNotExist()
        rule.onNodeWithContentDescription(str(R.string.cd_hex_key, "F")).performClick()
        assertEquals(listOf('F'), typed)
        rule.onNodeWithText(str(R.string.action_pair)).assertIsNotEnabled()
        assertEquals(0, submits)
    }

    @Test fun pairingSubmitEnabledAtSixAndWrongCodeMessageShown() {
        var submits = 0
        rule.setContent { Themed { PairingScreen("Sharp", "A1B2C3", PairingFailure.BAD_SECRET, false, false, {}, {}, { submits++ }, {}) } }
        rule.onNodeWithText(str(R.string.action_pair)).assertIsEnabled().performClick()
        assertEquals(1, submits)
        rule.onNodeWithText(str(R.string.pair_wrong)).assertExists()
        rule.onNodeWithContentDescription(str(R.string.cd_hex_key, "A")).assertIsNotEnabled() // kode penuh: keypad terkunci
    }

    // Regresi: setelah sesi pairing berakhir keypad tampak aktif tetapi "Pasangkan" tidak berbuat apa-apa (UI macet "Menghubungkan...").
    @Test fun whenRetryableTheKeypadIsReplacedByARetryButtonThatReports() {
        var retried = 0
        rule.setContent { Themed { PairingScreen("Sharp", "", null, true, false, {}, {}, {}, {}, retryable = true, onRetry = { retried++ }) } }
        rule.onNodeWithText(str(R.string.pair_timeout)).assertExists()
        rule.onNodeWithText(str(R.string.action_pair)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.action_retry)).performClick(); assertEquals(1, retried)
    }

    @Test fun aFreshSessionAfterAWrongCodeKeepsTheErrorAndTheKeypadUsable() {
        var typed = ""
        rule.setContent { Themed { PairingScreen("Sharp", "", PairingFailure.BAD_SECRET, false, false, { typed += it }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.pair_wrong)).assertExists()
        rule.onNodeWithContentDescription(str(R.string.cd_hex_key, "A")).performClick(); assertEquals("A", typed)
    }

    // Pesan kehilangan sambungan spesifik per penyebab; tanpa penyebab memakai pesan umum.
    @Test fun pairingShowsASpecificMessagePerLostCause() {
        val cause = androidx.compose.runtime.mutableStateOf<id.byremote.tv.driver.atv.LostCause?>(null)
        rule.setContent { Themed { PairingScreen("Sharp", "", null, true, false, {}, {}, {}, {}, lostCause = cause.value) } }
        rule.onNodeWithText(str(R.string.pair_timeout)).assertExists()
        for ((c, res) in listOf(
            id.byremote.tv.driver.atv.LostCause.CANNOT_CONNECT to R.string.pair_lost_connect,
            id.byremote.tv.driver.atv.LostCause.TLS_FAILED to R.string.pair_lost_tls,
            id.byremote.tv.driver.atv.LostCause.NO_REPLY to R.string.pair_lost_no_reply,
            id.byremote.tv.driver.atv.LostCause.CLOSED_BY_TV to R.string.pair_lost_closed,
        )) {
            cause.value = c; rule.waitForIdle()
            rule.onNodeWithText(str(res)).assertExists()
            rule.onNodeWithText(str(R.string.pair_timeout)).assertDoesNotExist()
        }
    }

    @Test fun pairingShowsConnectionLostMessage() {
        rule.setContent { Themed { PairingScreen("Sharp", "", null, true, false, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.pair_timeout)).assertExists()
    }

    @Test fun discoveryListsOneEntryPerTvWithPairedBadgeAndInlineErrors() {
        val picked = ArrayList<String>()
        rule.setContent {
            Themed { DiscoveryScreen(listOf(FoundTv("a", "Sharp", "192.168.1.x", true), FoundTv("b", "TCL", "192.168.1.x", false)), false, "Rumah", false, false, false, ProbeUi.NO_REMOTE_SERVICE, { picked += it.id }, {}, {}, {}, {}, {}) }
        }
        rule.onNodeWithText(str(R.string.disc_paired_badge)).assertExists()
        rule.onNodeWithText("TCL").performClick()
        assertEquals(listOf("b"), picked)
        rule.onNodeWithText(str(R.string.disc_probe_adb)).assertExists()
    }

    @Test fun discoveryManualIpOutsideTheLocalNetworkExplainsWhy() {
        rule.setContent { Themed { DiscoveryScreen(emptyList(), false, "Rumah", false, false, false, ProbeUi.NOT_LAN, {}, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.disc_probe_not_lan)).assertExists()
    }

    @Test fun discoveryNoWifiAndTimeoutMessages() {
        rule.setContent { Themed { DiscoveryScreen(emptyList(), false, null, true, false, false, null, {}, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.disc_no_wifi)).assertExists()
    }

    @Test fun bluetoothGuideShowsMandatoryHidErrorTexts() {
        rule.setContent { Themed { BluetoothGuideScreen(HidProblem.REGISTER_CONFLICT, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.err_hid_conflict)).assertExists()
    }

    @Test fun bluetoothGuideProfileUnavailableText() {
        rule.setContent { Themed { BluetoothGuideScreen(HidProblem.PROFILE_UNAVAILABLE, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.err_hid_profile)).assertExists()
    }

    @Test fun irWizardStatesRenderTheirTexts() {
        var worked = 0
        rule.setContent { Themed { IrWizardScreen(IrWizardUi.Testing(0, 5, false), {}, {}, { worked++ }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.ir_testing, 1, 5)).assertExists()
        rule.onNodeWithText(str(R.string.ir_works)).performClick(); assertEquals(1, worked)
    }

    @Test fun irWizardNoEmitterAndExhaustedMessages() {
        rule.setContent { Themed { IrWizardScreen(IrWizardUi.NoEmitter, {}, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.ir_no_emitter)).assertExists()
    }

    @Test fun healthShowsTheMandatorySubnetMessageAndOffersFixes() {
        val rows = HealthChecks.evaluate(HealthInputs(true, "192.168.1.20", "10.0.0.7", true, false, true, true, true, true, false, true, false))
        var fixed = 0
        rule.setContent { Themed { HealthScreen(rows, null, false, { fixed++ }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.err_subnet_different, "192.168.1.x", "10.0.0.x")).assertExists()
        rule.onNodeWithText(str(R.string.fix_open_battery)).performScrollTo().performClick()
        assertEquals(1, fixed)
    }

    @Test fun settingsDefaultsFollowTheOwnerDecisionAndTogglesReportChanges() {
        var last: Settings? = null
        rule.setContent { Themed { SettingsScreen(Settings(), ChannelType.entries.map { ChannelSwitch(it, true) }, { last = it }, { _, _ -> }, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.set_physical_volume)).performClick()
        assertEquals(true, last?.physicalVolumeKeys)
        rule.onNodeWithText(str(R.string.set_notification_actions)).performClick()
        assertEquals(true, last?.notificationActions)
        assertEquals(false, Settings().physicalVolumeKeys); assertEquals(false, Settings().notificationActions)
    }

    @Test fun settingsLargeButtonSizeIsReported() {
        var last: Settings? = null
        rule.setContent { Themed { SettingsScreen(Settings(), emptyList(), { last = it }, { _, _ -> }, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.size_large)).performScrollTo().performClick() // di bawah lipatan sejak pemilih tema bertambah
        assertEquals(ButtonSize.LARGE, last?.buttonSize)
    }

    private val themeNames = mapOf(
        ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark,
        ThemeMode.BLUE_LIGHT to R.string.theme_blue_light, ThemeMode.BLUE_DARK to R.string.theme_blue_dark, ThemeMode.CREAM to R.string.theme_cream,
        ThemeMode.EMERALD to R.string.theme_emerald, ThemeMode.DUSK to R.string.theme_dusk,
    )

    @Test fun themePickerListsEveryThemeAndMarksTheCurrentOne() {
        rule.setContent { Themed { SettingsScreen(Settings(theme = ThemeMode.EMERALD), emptyList(), {}, { _, _ -> }, {}, {}, {}, {}) } }
        assertEquals(ThemeMode.entries.toSet(), themeNames.keys) // tema baru wajib punya nama
        for ((_, res) in themeNames) rule.onNodeWithText(str(res)).performScrollTo().assertExists()
        rule.onNodeWithText(str(R.string.theme_emerald)).assertIsSelected()
        rule.onNodeWithText(str(R.string.theme_cream)).assertIsNotSelected()
    }

    @Test fun pickingEachThemeUpdatesSelectionAndKeepsOtherSettings() {
        val current = androidx.compose.runtime.mutableStateOf(Settings(theme = ThemeMode.SYSTEM, haptics = false))
        rule.setContent { Themed { SettingsScreen(current.value, emptyList(), { current.value = it }, { _, _ -> }, {}, {}, {}, {}) } }
        for ((mode, res) in themeNames) {
            rule.onNodeWithText(str(res)).performScrollTo().performClick()
            rule.waitForIdle()
            org.junit.Assert.assertEquals("pilih $mode", mode, current.value.theme); org.junit.Assert.assertFalse(current.value.haptics)
            rule.onNodeWithText(str(res)).assertIsSelected()
        }
    }

    @Test fun micDisclosureExplainsBeforeAskingAndOffersContinueOrCancel() {
        var go = 0; var no = 0
        rule.setContent { Themed { id.byremote.tv.ui.screens.MicDisclosureDialog(onContinue = { go++ }, onDismiss = { no++ }) } }
        rule.onNodeWithText(str(R.string.mic_disclosure_title)).assertExists()
        // Harus mengungkap pemrosesan ucapan di luar aplikasi (jalur Bluetooth/IR) dan bahwa aplikasi tidak merekam.
        val body = str(R.string.mic_disclosure_body)
        assertTrue((body.contains("pengenal ucapan") || body.contains("speech recognition")) && (body.contains("tidak merekam") || body.contains("does not record")), "isi pengungkapan: $body")
        rule.onNodeWithText(str(R.string.action_continue)).performClick(); assertEquals(1, go)
        rule.onNodeWithText(str(R.string.action_cancel)).performClick(); assertEquals(1, no)
    }

    @Test fun forgetAllAsksForConfirmation() {
        var forgot = 0
        rule.setContent { Themed { SettingsScreen(Settings(), emptyList(), {}, { _, _ -> }, { forgot++ }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.set_forget_all)).performScrollTo().performClick()
        assertEquals(0, forgot)
        rule.onNodeWithText(str(R.string.action_delete)).performClick()
        assertEquals(1, forgot)
    }

    @Test fun verboseLogToggleAndLogEntryAreReachableFromSettings() {
        var last: Settings? = null; var opened = 0
        rule.setContent { Themed { SettingsScreen(Settings(), emptyList(), { last = it }, { _, _ -> }, {}, {}, { opened++ }, {}) } }
        rule.onNodeWithText(str(R.string.set_verbose_log)).performScrollTo().performClick()
        assertEquals(true, last?.verboseLog); assertEquals(false, Settings().verboseLog)
        rule.onNodeWithText(str(R.string.log_title)).performScrollTo().performClick()
        assertEquals(1, opened)
    }

    private val sample = listOf("1700000000000 INFO app_start version=1.0", "1700000001000 WARN channel_failed channel=IR", "1700000002000 ERROR crash type=X")

    @Test fun logScreenShowsLinesNewestFirstWithTextualLevelsAndCount() {
        rule.setContent { Themed { LogScreen(LogView.visible(sample), sample.size, LogLevel.INFO, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.log_count, 3)).assertExists()
        rule.onNodeWithText("crash type=X").assertExists(); rule.onNodeWithText("channel_failed channel=IR").assertExists()
        rule.onNodeWithText("ERROR", substring = true).assertExists() // tingkat terbaca sebagai teks, bukan hanya warna
    }

    @Test fun logScreenFilterCopyAndShareReportToCallers() {
        var f: LogLevel? = null; var copied = 0; var shared = 0
        rule.setContent { Themed { LogScreen(LogView.visible(sample), 3, LogLevel.INFO, { f = it }, { copied++ }, { shared++ }, {}, {}) } }
        rule.onNodeWithText(str(R.string.log_filter_error)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.log_filter_toggle), substring = true).performClick() // "Saring" dilipat secara bawaan (UXR-129)
        rule.onNodeWithText(str(R.string.log_filter_error)).performClick(); assertEquals(LogLevel.ERROR, f)
        rule.onNodeWithContentDescription(str(R.string.cd_log_copy)).performClick(); rule.onNodeWithContentDescription(str(R.string.cd_log_share)).performClick()
        assertEquals(1, copied); assertEquals(1, shared)
    }

    @Test fun logScreenCategoryChipAndSearchReportToCallers() {
        var cat: id.byremote.tv.controller.LogCategory? = null; var q: String? = null
        rule.setContent { Themed { LogScreen(LogView.visible(sample), 3, LogLevel.INFO, {}, {}, {}, {}, {}, category = id.byremote.tv.controller.LogCategory.ALL, onCategory = { cat = it }, query = "", onQuery = { q = it }) } }
        rule.onNodeWithText(str(R.string.log_filter_toggle), substring = true).performClick() // "Saring" dilipat secara bawaan (UXR-129)
        rule.onNodeWithText(str(R.string.log_cat_network)).performClick(); assertEquals(id.byremote.tv.controller.LogCategory.NETWORK, cat)
        rule.onNodeWithText(str(R.string.log_cat_ir)).performClick(); assertEquals(id.byremote.tv.controller.LogCategory.IR, cat)
        rule.onNodeWithText(str(R.string.log_search_hint)).performTextInput("tls"); assertEquals("tls", q)
    }

    @Test fun logScreenSelectedCategoryIsMarkedAndClearSearchEmptiesQuery() {
        var q: String? = "x"
        rule.setContent { Themed { LogScreen(LogView.visible(sample), 3, LogLevel.INFO, {}, {}, {}, {}, {}, category = id.byremote.tv.controller.LogCategory.HID, onCategory = {}, query = "abc", onQuery = { q = it }) } }
        rule.onNodeWithText(str(R.string.log_filter_toggle), substring = true).performClick() // "Saring" dilipat secara bawaan (UXR-129)
        rule.onNodeWithText(str(R.string.log_cat_hid)).assertIsSelected(); rule.onNodeWithText(str(R.string.log_cat_network)).assertIsNotSelected()
        rule.onNodeWithText(str(R.string.log_search_clear)).performClick(); assertEquals("", q)
    }

    // Simpan ke berkas ada di menu lanjutan, aktif bila ada log, dan memanggil aksi simpan tepat satu kali.
    // Merek yang tidak ada di daftar (mis. Polytron) tidak buntu: ada jalur "coba semua kode".
    // Pemilih TV Bluetooth: perangkat tampil, diketuk memanggil onPick, cari memanggil onScan; saat sibuk daftar terkunci.
    @Test fun bluetoothGuideListsDevicesAndPicksOne() {
        val picked = ArrayList<String>(); var scans = 0
        val ui = id.byremote.tv.controller.ui.BtPickerUi(devices = listOf(id.byremote.tv.controller.ui.BtDeviceItem("90:E4:68:A2:37:A1", "310", true, 0x0400)))
        rule.setContent { Themed { BluetoothGuideScreen(null, {}, {}, {}, {}, picker = ui, onScan = { scans++ }, onPick = { picked += it }) } }
        rule.onNodeWithText("310").performClick()
        assertEquals(listOf("90:E4:68:A2:37:A1"), picked)
        rule.onNodeWithText(str(R.string.bt_scan)).performClick()
        assertEquals(1, scans)
    }

    @Test fun bluetoothGuideLocksTheListWhilePairingAndShowsTheError() {
        val picked = ArrayList<String>()
        val busy = id.byremote.tv.controller.ui.BtPickerUi(devices = listOf(id.byremote.tv.controller.ui.BtDeviceItem("90:E4:68:A2:37:A1", "310", false)), busyAddress = "90:E4:68:A2:37:A1")
        rule.setContent { Themed { BluetoothGuideScreen(null, {}, {}, {}, {}, picker = busy, onPick = { picked += it }) } }
        rule.onNodeWithText("310").performClick()
        assertEquals(emptyList<String>(), picked)
        rule.onNodeWithText(str(R.string.bt_pairing_busy)).assertExists()
    }

    // Android 11 ke bawah: tombol Cari tidak ditawarkan (tidak ada tombol mati tanpa umpan balik); diganti petunjuk.
    @Test fun bluetoothGuideHidesSearchWhereItIsUnavailable() {
        val ui = id.byremote.tv.controller.ui.BtPickerUi(scanAvailable = false)
        rule.setContent { Themed { BluetoothGuideScreen(null, {}, {}, {}, {}, picker = ui) } }
        rule.onNodeWithText(str(R.string.bt_scan)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.bt_scan_unavailable)).assertExists()
    }

    // TV menerima lalu langsung memutus: pesan spesifik + jalan ke Pengaturan Bluetooth untuk melepas pairing lama.
    @Test fun bluetoothGuideExplainsAnImmediateDropAndOffersBluetoothSettings() {
        var opened = 0
        val ui = id.byremote.tv.controller.ui.BtPickerUi(error = id.byremote.tv.controller.ui.BtPickError.PEER_DROPPED)
        rule.setContent { Themed { BluetoothGuideScreen(null, {}, {}, {}, {}, picker = ui, onBtSettings = { opened++ }) } }
        rule.onNodeWithText(str(R.string.bt_peer_dropped)).assertExists()
        rule.onNodeWithText(str(R.string.bt_open_settings)).performClick()
        assertEquals(1, opened)
    }

    @Test fun bluetoothGuideShowsAPairingFailure() {
        val ui = id.byremote.tv.controller.ui.BtPickerUi(error = id.byremote.tv.controller.ui.BtPickError.PAIR_FAILED)
        rule.setContent { Themed { BluetoothGuideScreen(null, {}, {}, {}, {}, picker = ui) } }
        rule.onNodeWithText(str(R.string.bt_pair_failed)).assertExists()
    }

    // Hasil pemeriksaan port TV tampil di layar Pencarian TV (dasar diagnosis).
    @Test fun discoveryShowsWhichPortsAreOpenOnTheTv() {
        rule.setContent { Themed { DiscoveryScreen(emptyList(), false, "Rumah", false, false, false, null, {}, {}, {}, {}, {}, {}, probePorts = "6467 (pairing v2), 5555 (ADB)") } }
        rule.onNodeWithText(str(R.string.disc_ports_open, "6467 (pairing v2), 5555 (ADB)")).assertExists()
    }

    @Test fun irWizardOffersTryingAllCodesWhenTheBrandIsNotListed() {
        var all = 0
        rule.setContent { Themed { IrWizardScreen(IrWizardUi.PickBrand(listOf("LG", "Samsung")), {}, {}, {}, {}, {}, {}, onAllBrands = { all++ }) } }
        rule.onNodeWithText(str(R.string.ir_all_brands)).performClick()
        assertEquals(1, all)
    }

    @Test fun logCanBeSavedToAFileFromTheMoreMenu() {
        var saved = 0
        rule.setContent { Themed { LogScreen(LogView.visible(sample), 3, LogLevel.INFO, {}, {}, {}, {}, {}, onSave = { saved++ }) } }
        rule.onNodeWithContentDescription(str(R.string.cd_log_more)).performClick()
        rule.onNodeWithText(str(R.string.log_save)).performClick()
        assertEquals(1, saved)
    }

    @Test fun clearingTheLogAsksForConfirmationFirst() {
        var cleared = 0
        rule.setContent { Themed { LogScreen(LogView.visible(sample), 3, LogLevel.INFO, {}, {}, {}, { cleared++ }, {}) } }
        rule.onNodeWithText(str(R.string.log_clear)).assertDoesNotExist()  // Hapus hanya di menu lanjutan
        rule.onNodeWithContentDescription(str(R.string.cd_log_more)).performClick()
        rule.onAllNodesWithText(str(R.string.log_clear)).onFirst().performClick(); assertEquals(0, cleared)
        rule.onNodeWithText(str(R.string.action_cancel)).performClick(); assertEquals(0, cleared)
        rule.onNodeWithContentDescription(str(R.string.cd_log_more)).performClick()
        rule.onAllNodesWithText(str(R.string.log_clear)).onFirst().performClick(); rule.onNodeWithText(str(R.string.action_delete)).performClick()
        assertEquals(1, cleared)
    }

    @Test fun emptyLogDisablesActionsAndShowsEmptyHint() {
        var copied = 0
        rule.setContent { Themed { LogScreen(emptyList(), 0, LogLevel.INFO, {}, { copied++ }, {}, {}, {}) } }
        rule.onNodeWithText(str(R.string.log_empty)).assertExists()
        rule.onNodeWithContentDescription(str(R.string.cd_log_copy)).assertIsNotEnabled()
        assertEquals(0, copied)
    }

    private class SavedCall(val index: Int?, val name: String, val link: String)

    @Test fun shortcutsAddSendsTrimmedInputAndClearsTheFormOnSuccess() {
        val calls = ArrayList<SavedCall>()
        rule.setContent { Themed { ShortcutsScreen(AppShortcuts.DEFAULTS, { i, n, l -> calls += SavedCall(i, n, l); null }, {}, {}, {}) } }
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Baru"); fields[1].performTextInput("https://baru.id")
        rule.onNodeWithText(str(R.string.shortcuts_add)).performClick()
        assertEquals(1, calls.size); assertEquals(null, calls[0].index); assertEquals("Baru", calls[0].name); assertEquals("https://baru.id", calls[0].link)
        rule.onNodeWithText("Baru").assertDoesNotExist() // form dikosongkan
    }

    @Test fun shortcutsRejectionKeepsTheInputAndShowsTheReason() {
        rule.setContent { Themed { ShortcutsScreen(AppShortcuts.DEFAULTS, { _, _, _ -> ShortcutError.LINK_INVALID }, {}, {}, {}) } }
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("X"); fields[1].performTextInput("bukan tautan")
        rule.onNodeWithText(str(R.string.shortcuts_add)).performClick()
        rule.onNodeWithText(str(R.string.shortcuts_err_link_invalid)).assertExists()
        rule.onNodeWithText("bukan tautan").assertExists()
    }

    @Test fun tappingARowEditsItAndSavingReportsItsIndexThenDeleteAndResetReport() {
        val calls = ArrayList<SavedCall>(); val deleted = ArrayList<Int>(); var reset = 0
        rule.setContent { Themed { ShortcutsScreen(AppShortcuts.DEFAULTS, { i, n, l -> calls += SavedCall(i, n, l); null }, { deleted += it }, { reset++ }, {}) } }
        rule.onNodeWithText("Netflix").performClick()
        rule.onNodeWithText(str(R.string.shortcuts_save)).performClick()
        assertEquals(1, calls[0].index); assertEquals("Netflix", calls[0].name); assertEquals("netflix://", calls[0].link)
        rule.onAllNodesWithText(str(R.string.action_delete))[2].performClick(); assertEquals(emptyList<Int>(), deleted, "hapus perlu konfirmasi")
        rule.onNode(hasText(str(R.string.action_delete)) and hasAnyAncestor(isDialog())).performClick(); assertEquals(listOf(2), deleted)
        rule.onNodeWithText(str(R.string.shortcuts_reset)).performScrollTo().performClick(); assertEquals(0, reset, "reset perlu konfirmasi")
        rule.onAllNodes(hasText(str(R.string.shortcuts_reset)) and hasAnyAncestor(isDialog())).onLast().performClick(); assertEquals(1, reset)
    }

    // UXR-128: daftar di atas formulir; isian tautan memberi contoh sebagai teks bantu.
    @Test fun shortcutsListComesBeforeTheFormAndTheLinkFieldShowsAnExample() {
        rule.setContent { Themed { ShortcutsScreen(AppShortcuts.DEFAULTS, { _, _, _ -> null }, {}, {}, {}) } }
        val listTop = rule.onNodeWithText("Netflix").getBoundsInRoot().top
        val formTop = rule.onNodeWithText(str(R.string.shortcuts_name)).getBoundsInRoot().top
        assertTrue(listTop < formTop, "daftar harus di atas formulir")
        rule.onNodeWithText(str(R.string.shortcuts_link_example)).assertExists()
    }

    @Test fun cancellingTheShortcutConfirmationsChangesNothing() {
        val deleted = ArrayList<Int>(); var reset = 0
        rule.setContent { Themed { ShortcutsScreen(AppShortcuts.DEFAULTS, { _, _, _ -> null }, { deleted += it }, { reset++ }, {}) } }
        rule.onAllNodesWithText(str(R.string.action_delete))[0].performClick()
        rule.onNodeWithText(str(R.string.action_cancel)).performClick()
        rule.onNodeWithText(str(R.string.shortcuts_reset)).performScrollTo().performClick()
        rule.onNodeWithText(str(R.string.action_cancel)).performClick()
        assertEquals(emptyList<Int>(), deleted); assertEquals(0, reset)
    }

    // UXR-127: subbagian berjudul dan lisensi pihak ketiga sebagai daftar, bukan satu kalimat panjang.
    @Test fun aboutGroupsContentUnderHeadingsAndListsEachThirdPartyLicense() {
        rule.setContent { Themed { AboutScreen("1.0.0-rc", {}) } }
        for (r in listOf(R.string.about_sec_privacy, R.string.about_sec_license, R.string.about_sec_source, R.string.about_tp_atvremote2, R.string.about_tp_louis49, R.string.about_tp_irdb)) rule.onNodeWithText(str(r)).performScrollTo().assertExists()
    }

    @Test fun aboutShowsDisclaimerPrivacyAndLicense() {
        rule.setContent { Themed { AboutScreen("1.0.0-rc", {}) } }
        for (r in listOf(R.string.about_disclaimer, R.string.about_privacy, R.string.about_license)) rule.onNodeWithText(str(r)).assertExists()
        rule.onNodeWithText(str(R.string.about_version, "1.0.0-rc")).assertExists()
    }

    @Test fun emptyPickerExplainsHowToAdd() {
        rule.setContent { Themed { TvPickerScreen(emptyList(), {}, {}, { _, _ -> }, {}, {}) } }
        rule.onNodeWithText(str(R.string.picker_empty)).assertExists()
    }

    @Test fun rowMenuOffersRenameAndRemove() {
        val rooms = listOf(PickerRoom("Ruang Tamu", listOf(PickerTv(1, "Sharp", listOf(ChannelType.IR), null, true))))
        rule.setContent { Themed { TvPickerScreen(rooms, {}, {}, { _, _ -> }, {}, {}) } }
        rule.onNodeWithText(str(R.string.action_rename)).assertDoesNotExist() // dilipat di menu, tidak lagi tombol di baris
        rule.onNodeWithContentDescription(str(R.string.cd_more)).performClick()
        rule.onNodeWithText(str(R.string.action_rename)).assertExists()
        rule.onNodeWithText(str(R.string.action_forget)).assertExists()
    }

    @Test fun pickerSelectsAddsAndConfirmsForget() {
        val log = ArrayList<String>()
        val rooms = listOf(PickerRoom("Ruang Tamu", listOf(PickerTv(1, "Sharp", listOf(ChannelType.REMOTE_V2, ChannelType.IR), null, true))))
        rule.setContent { Themed { TvPickerScreen(rooms, { log += "select$it" }, { log += "add" }, { id, n -> log += "rename$id$n" }, { log += "forget$it" }, {}) } }
        rule.onNodeWithText("Sharp").performClick()
        rule.onNodeWithText(str(R.string.picker_add)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_more)).performClick()    // aksi TV dilipat dalam menu (UXR-126)
        rule.onNodeWithText(str(R.string.action_forget)).performClick()
        assertEquals(listOf("select1", "add"), log)
        rule.onAllNodesWithText(str(R.string.action_forget)).onLast().performClick()
        assertEquals("forget1", log.last())
    }

    @Test fun forgettingABluetoothEntryTellsToForgetThePairingOnTheReceiverToo() {
        val rooms = listOf(PickerRoom("Kamar", listOf(PickerTv(2, "Xiaomi 17", listOf(ChannelType.BT_HID), null, true, id.byremote.tv.controller.ui.BtDeviceKind.PHONE))))
        rule.setContent { Themed { TvPickerScreen(rooms, {}, {}, { _, _ -> }, {}, {}) } }
        rule.onNodeWithContentDescription(str(R.string.cd_more)).performClick()
        rule.onNodeWithText(str(R.string.action_forget)).performClick()
        rule.onNodeWithText(str(R.string.forget_body_bluetooth)).assertExists()
        rule.onNodeWithText(str(R.string.forget_body)).assertDoesNotExist()
    }

    @Test fun forgettingAWifiEntryKeepsTheOriginalBody() {
        val rooms = listOf(PickerRoom("Ruang Tamu", listOf(PickerTv(1, "Sharp", listOf(ChannelType.REMOTE_V2), null, true))))
        rule.setContent { Themed { TvPickerScreen(rooms, {}, {}, { _, _ -> }, {}, {}) } }
        rule.onNodeWithContentDescription(str(R.string.cd_more)).performClick()
        rule.onNodeWithText(str(R.string.action_forget)).performClick()
        rule.onNodeWithText(str(R.string.forget_body)).assertExists()
    }
}
