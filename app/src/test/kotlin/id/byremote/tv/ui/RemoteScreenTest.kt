package id.byremote.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.up
import androidx.compose.ui.test.center
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.KeyboardSheetModel
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.SheetPosition
import id.byremote.tv.controller.ui.VolumeLevel
import id.byremote.tv.ui.screens.RemoteScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import id.byremote.tv.controller.Health

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RemoteScreenTest {
    @get:Rule val rule = createComposeRule()
    private val actions = FakeActions()

    private fun show(state: RemoteUiState, nav: NavMode = NavMode.DPAD, sheet: KeyboardSheetModel = KeyboardSheetModel(), settings: Settings = Settings(), fieldRequested: Boolean = false, tick: Int = 0) {
        rule.setContent { Themed(settings) { RemoteScreen("Ruang Tamu", state, settings, nav, fieldRequested, tick, actions, sheetModel = sheet) } }
    }

    private val allUp = States.ui(States.v2(), States.hid(), States.ir(), volume = VolumeLevel(7, 15, false), app = "com.app")

    private val coreControls = listOf(
        R.string.cd_up, R.string.cd_down, R.string.cd_left, R.string.cd_right, R.string.cd_ok, R.string.cd_back, R.string.cd_home, R.string.cd_menu,
        R.string.cd_mic, R.string.cd_vol_up, R.string.cd_vol_down, R.string.cd_mute, R.string.cd_settings, R.string.cd_sheet_toggle, R.string.cd_nav_to_touchpad,
    )

    // NFR-A11Y-01: setiap kontrol inti ada, punya label, dapat diaktifkan secara semantik, dan ≥48 dp.
    @Test fun everyCoreControlHasALabelAClickActionAndAtLeast48dp() {
        show(allUp)
        for (res in coreControls) {
            rule.onNodeWithContentDescription(str(res)).assertExists().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        rule.onNodeWithContentDescription(str(R.string.cd_power)).assertExists().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        rule.onNodeWithContentDescription(str(R.string.cd_sheet_handle)).assertExists().assertHeightIsAtLeast(48.dp)
    }

    @Test fun dpadSegmentsAreAtLeast64dpAndOkAtLeast72dp() {
        show(allUp)
        for (res in listOf(R.string.cd_up, R.string.cd_down, R.string.cd_left, R.string.cd_right)) rule.onNodeWithContentDescription(str(res)).assertWidthIsAtLeast(64.dp).assertHeightIsAtLeast(64.dp)
        rule.onNodeWithContentDescription(str(R.string.cd_ok)).assertWidthIsAtLeast(72.dp).assertHeightIsAtLeast(72.dp)
    }

    @Test fun tappingEnabledControlsSendsTheirKeys() {
        show(allUp)
        mapOf(R.string.cd_up to RemoteKey.UP, R.string.cd_ok to RemoteKey.OK, R.string.cd_back to RemoteKey.BACK, R.string.cd_home to RemoteKey.HOME,
            R.string.cd_menu to RemoteKey.MENU, R.string.cd_vol_up to RemoteKey.VOL_UP, R.string.cd_vol_down to RemoteKey.VOL_DOWN, R.string.cd_mute to RemoteKey.MUTE,
        ).forEach { (res, key) -> rule.onNodeWithContentDescription(str(res)).performClick(); assertTrue(key in actions.pressed, "$key tidak terkirim") }
    }

    // Tekan-tahan pada D-pad: holdStart lalu holdEnd; ketukan tetap tercatat satu kali.
    @Test fun dpadPressReportsHoldStartThenEndThenTap() {
        show(allUp)
        rule.onNodeWithContentDescription(str(R.string.cd_up)).performClick()
        assertEquals(listOf("holdStart:UP", "holdEnd"), actions.calls.filter { it.startsWith("hold") })
        assertEquals(listOf(RemoteKey.UP), actions.pressed)
    }

    @Test fun holdToRepeatOffNeverReportsHolds() {
        show(allUp, settings = Settings(holdToRepeat = false))
        rule.onNodeWithContentDescription(str(R.string.cd_up)).performClick()
        assertTrue(actions.calls.none { it.startsWith("hold") }); assertEquals(listOf(RemoteKey.UP), actions.pressed)
    }

    // Kontrol tak tersedia: tetap tampil, nonaktif, dan menjelaskan alasannya saat diketuk (tidak diam-diam gagal).
    @Test fun unavailableControlsAreDisabledAndExplainWhenTapped() {
        show(States.ui(States.ir(), active = ChannelType.IR))
        rule.onNodeWithContentDescription(str(R.string.cd_home)).assertIsNotEnabled().performClick()
        assertEquals(listOf(DisabledReason.IR_CODE_MISSING), actions.reasons)
        assertTrue(actions.pressed.isEmpty())
        rule.onNodeWithContentDescription(str(R.string.cd_vol_up)).assertIsEnabled().performClick()
        assertEquals(listOf(RemoteKey.VOL_UP), actions.pressed)
    }

    // Foto 15 Des: TV "Mencari aksesori" tetapi HP tidak terlihat. Terputus + ada saluran Bluetooth = tawarkan "Tampil di TV".
    @Test fun disconnectedWithBluetoothOffersShowToTv() {
        show(States.ui(States.v2(Health.FAILED), States.hid(Health.FAILED), active = null))
        rule.onNodeWithText(str(R.string.banner_show_to_tv)).performClick()
        assertTrue("makeDiscoverable" in actions.calls)
    }

    @Test fun showToTvIsHiddenWithoutABluetoothChannel() {
        show(States.ui(States.v2(Health.FAILED), States.ir(Health.FAILED), active = null))
        rule.onNodeWithText(str(R.string.banner_show_to_tv)).assertDoesNotExist()
    }

    @Test fun disconnectedShowsBannerWithReconnectAndOptionalIrAlternative() {
        show(States.ui(States.v2(Health.FAILED), States.ir(Health.FAILED), active = null))
        rule.onNodeWithText(str(R.string.banner_disconnected)).assertExists()
        rule.onNodeWithText(str(R.string.chip_disconnected).uppercase()).assertExists() // label status tampil mono kapital
        rule.onNodeWithText(str(R.string.banner_reconnect)).performClick()
        rule.onNodeWithText(str(R.string.banner_use_ir)).performClick()
        assertEquals(listOf("reconnect", "useIr"), actions.calls.filter { it == "reconnect" || it == "useIr" })
    }

    @Test fun noIrAlternativeWhenThereIsNoIrChannel() {
        show(States.ui(States.v2(Health.FAILED), active = null))
        rule.onNodeWithText(str(R.string.banner_use_ir)).assertDoesNotExist()
    }

    @Test fun chipAndAppInfoFollowTheActiveChannel() {
        show(allUp)
        rule.onNodeWithText(str(R.string.chip_wifi).uppercase()).assertExists().performClick()
        assertTrue("health" in actions.calls)
        rule.onNodeWithText(str(R.string.info_current_app, "com.app")).assertExists()
    }

    @Test fun appInfoIsHiddenWithoutNetworkChannel() {
        show(States.ui(States.v2(Health.FAILED), States.ir(), active = ChannelType.IR, app = "com.app"))
        rule.onNodeWithText(str(R.string.info_current_app, "com.app")).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.chip_ir).uppercase()).assertExists()
    }

    @Test fun topBarOpensPickerAndSettings() {
        show(allUp)
        rule.onNodeWithContentDescription(str(R.string.cd_tv_picker, "Ruang Tamu")).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_settings)).performClick()
        assertEquals(listOf("picker", "settings"), actions.calls.filter { it == "picker" || it == "settings" })
    }

    @Test fun micReportsHoldStartAndEnd() {
        show(allUp)
        rule.onNodeWithContentDescription(str(R.string.cd_mic)).performClick()
        assertEquals(listOf("micDown", "micUp"), actions.calls.filter { it.startsWith("mic") })
    }

    // Regresi: TalkBack/Switch Access tidak bisa menahan; aksi semantik harus mulai/berhenti merekam, sedangkan sentuhan tetap tahan-bicara (tanpa micToggle ganda).
    @Test fun micSemanticClickTogglesWhileTouchStaysPushToTalk() {
        show(allUp)
        rule.onNodeWithContentDescription(str(R.string.cd_mic)).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(listOf("micToggle"), actions.calls.filter { it.startsWith("mic") })
        actions.calls.clear()
        rule.onNodeWithContentDescription(str(R.string.cd_mic)).performClick() // sentuhan
        assertEquals(listOf("micDown", "micUp"), actions.calls.filter { it.startsWith("mic") })
    }

    // Regresi: touchpad layar penuh (dan mode mouse HID) tidak punya pintu masuk.
    @Test fun touchpadFullScreenIsReachableOnlyFromTouchpadMode() {
        show(allUp, nav = NavMode.DPAD)
        rule.onNodeWithContentDescription(str(R.string.cd_touchpad_fullscreen)).assertDoesNotExist()
    }

    @Test fun touchpadModeOffersTheFullScreenButtonAndItOpensIt() {
        show(allUp, nav = NavMode.TOUCHPAD)
        rule.onNodeWithContentDescription(str(R.string.cd_touchpad_fullscreen)).performClick()
        assertTrue("touchpad" in actions.calls)
    }

    // Regresi: sesi dinonaktifkan layanan (Putuskan / idle 5 menit) → layar tidak boleh kosong; banner terputus + sambung ulang tetap ada.
    @Test fun withoutAnyChannelTheScreenStillOffersReconnect() {
        show(id.byremote.tv.controller.ui.RemoteUiState.from(emptyList(), null, null, null))
        rule.onNodeWithText(str(R.string.banner_disconnected)).assertExists()
        rule.onNodeWithText(str(R.string.banner_reconnect)).performClick()
        assertTrue("reconnect" in actions.calls)
    }

    // Regresi: di mode PEEK ketikan tidak punya jalan ke TV.
    @Test fun peekModeCanSendTextByImeActionAndByTheSendButton() {
        val sheet = KeyboardSheetModel(SheetPosition.PEEK)
        show(allUp, sheet = sheet)
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick() // kolom teks hanya bila keyboard HP dipilih sendiri
        rule.onNode(hasSetTextAction()).performTextInput("halo")
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("halo"), actions.texts)
        // Draf dikosongkan setelah terkirim; ketik lagi untuk jalur tombol Kirim.
        rule.onNode(hasSetTextAction()).performTextInput("halo")
        rule.onNodeWithContentDescription(str(R.string.kb_send)).performClick()
        assertEquals(listOf("halo", "halo"), actions.texts)
    }

    @Test fun peekSendButtonIsDisabledForEmptyText() {
        show(allUp, sheet = KeyboardSheetModel(SheetPosition.PEEK))
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick()
        rule.onNodeWithContentDescription(str(R.string.kb_send)).assertIsNotEnabled()
    }

    // Regresi: mengetuk tab selain Keyboard saat PEEK terasa tanpa efek karena isinya tidak terlihat.
    @Test fun tappingANonKeyboardTabWhilePeekingExpandsTheSheetAndShowsItsContent() {
        val sheet = KeyboardSheetModel(SheetPosition.PEEK)
        show(allUp, sheet = sheet)
        rule.onNodeWithContentDescription(str(R.string.tab_numbers)).performClick()
        rule.waitForIdle()
        assertEquals(SheetPosition.EXPANDED, sheet.position)
        rule.onNodeWithContentDescription(str(R.string.cd_digit, "5")).assertExists()
    }

    // Regresi (log nyata): TV mengirim ime_show setelah tiap angka PIN; panel loncat ke tab Ketik di tengah pengisian.
    @Test fun anImeRequestWhileOnTheNumbersTabDoesNotJumpToTheKeyboardTab() {
        val tick = androidx.compose.runtime.mutableIntStateOf(0)
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        rule.setContent { Themed(Settings()) { RemoteScreen("Ruang Tamu", allUp, Settings(), NavMode.DPAD, false, tick.intValue, actions, sheetModel = sheet) } }
        rule.onNodeWithContentDescription(str(R.string.tab_numbers)).performClick()
        rule.waitForIdle()
        repeat(3) { tick.intValue++; rule.waitForIdle() }
        rule.onNodeWithContentDescription(str(R.string.cd_digit, "5")).assertExists()
    }

    // Regresi (laporan pemilik): keyboard HP muncul padahal papan ketik aplikasi seharusnya bawaan.
    @Test fun peekModeOffersTheAppKeyboardAndNoPhoneKeyboardField() {
        val sheet = KeyboardSheetModel(SheetPosition.PEEK)
        show(allUp, sheet = sheet)
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onNodeWithText(str(R.string.kb_open_inapp)).performClick()
        rule.waitForIdle()
        assertEquals(SheetPosition.EXPANDED, sheet.position)
        rule.onNodeWithText(str(R.string.kb_inapp_hint)).assertExists()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test fun aTvKeyboardRequestOpensTheAppKeyboardWithoutThePhoneKeyboardField() {
        val tick = androidx.compose.runtime.mutableIntStateOf(0)
        val sheet = KeyboardSheetModel(SheetPosition.HIDDEN)
        rule.setContent { Themed(Settings()) { RemoteScreen("Ruang Tamu", allUp, Settings(), NavMode.DPAD, false, tick.intValue, actions, sheetModel = sheet) } }
        tick.intValue++; rule.waitForIdle()
        assertEquals(SheetPosition.EXPANDED, sheet.position)
        rule.onNodeWithText(str(R.string.kb_inapp_hint)).assertExists()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test fun theBannerBlamesTheWifiWhenThePhoneIsNotOnWifi() {
        val off = States.ui(States.v2(h = id.byremote.tv.controller.Health.FAILED), States.hid(), States.ir(), volume = null, app = null).let { it.copy(banner = id.byremote.tv.controller.ui.ConnectionBanner(irAlternative = false, phoneOffWifi = true)) }
        show(off)
        rule.onNodeWithText(str(R.string.banner_no_wifi)).assertExists()
    }

    // UXR-105 (kriteria disesuaikan dengan hasil ukur): cincin 300-320 dp, tombol remote punya area sentuh >= 48 dp walau gambarnya 44 dp.
    @Test fun remoteGeometryKeepsTheRingWithin320dpAndKeysAtLeast48dpTall() {
        show(allUp)
        val ring = rule.onNodeWithTag("dpad_ring").getBoundsInRoot()
        val ringH = ring.bottom - ring.top
        assertTrue(ringH in 300.dp..320.dp, "tinggi cincin $ringH")
        val back = rule.onNodeWithContentDescription(str(R.string.cd_back)).getBoundsInRoot()
        assertTrue(back.bottom - back.top >= 48.dp, "area sentuh Back ${back.bottom - back.top}")
    }

    // Permintaan pemilik: keyboard bisa dilihat dan dicoba walau TV belum terhubung. Kolom aktif (bisa diketik), pengiriman tetap terkunci.
    @Test fun textFieldIsUsableWhileDisconnectedButSendingStaysLocked() {
        show(States.ui(States.v2(Health.FAILED), States.hid(Health.FAILED), States.ir(Health.FAILED), active = null), sheet = KeyboardSheetModel(SheetPosition.PEEK))
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick() // kolom keyboard HP hanya bila dipilih sendiri
        val field = rule.onNode(hasSetTextAction())
        field.assertIsEnabled()                       // bisa difokuskan → keyboard HP muncul
        field.performTextInput("halo")
        field.performImeAction()                      // tombol Kirim di keyboard tidak mengirim saat terputus
        assertTrue(actions.texts.isEmpty(), "teks terkirim saat TV belum terhubung: ${actions.texts}")
        rule.onNodeWithContentDescription(str(R.string.kb_send)).assertIsNotEnabled() // tombol Kirim di panel tetap terkunci
    }

    // Regresi review: terputus + mode touchpad tidak boleh meninggalkan permukaan touchpad tanpa jalan kembali; D-pad dipaksa tampil.
    @Test fun disconnectedWhileInTouchpadModeShowsTheDpadAgain() {
        show(States.ui(States.v2(Health.FAILED), States.hid(Health.FAILED), States.ir(Health.FAILED), active = null), nav = NavMode.TOUCHPAD)
        rule.onNodeWithTag("dpad_ring").assertExists()
        rule.onNodeWithText(str(R.string.banner_reconnect)).assertExists()
    }

    // Regresi review: draf tidak boleh terkirim dua kali (mis. draf yang diketik saat terputus, lalu Kirim setelah tersambung).
    @Test fun sendingClearsTheDraftSoItIsNotSentTwice() {
        show(allUp, sheet = KeyboardSheetModel(SheetPosition.PEEK))
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("halo")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.onNode(hasSetTextAction()).performImeAction() // draf sudah kosong: tidak mengirim lagi
        assertEquals(listOf("halo"), actions.texts)
    }

    // UXR-134: banner terputus satu baris pada 360 dp; D-pad tidak bergeser karena slot status berukuran tetap.
    @Test fun disconnectedBannerStaysOnOneLineWithReconnectAndIrActions() {
        show(States.ui(States.v2(Health.FAILED), States.ir(Health.FAILED), active = null))
        val bounds = rule.onNodeWithText(str(R.string.banner_disconnected)).getBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top <= 28.dp, "banner membungkus lebih dari satu baris: ${bounds.bottom - bounds.top}")
        rule.onNodeWithText(str(R.string.banner_reconnect)).assertExists()
    }

    // Dugaan reviewer: kanvas cincin dan zona OK sama-sama memiliki pointerInput sehingga ketukan di OK bisa memicu OK dan satu arah. Dibuktikan di sini.
    @Test fun tappingTheCenterPressesOnlyOkAndTappingASegmentPressesOnlyThatDirection() {
        show(allUp)
        rule.onNodeWithContentDescription(str(R.string.cd_ok)).performClick()
        assertEquals(listOf(RemoteKey.OK), actions.pressed.toList(), "ketuk OK memicu: ${actions.pressed}")
        val before = actions.pressed.size
        for ((res, key) in listOf(R.string.cd_up to RemoteKey.UP, R.string.cd_down to RemoteKey.DOWN, R.string.cd_left to RemoteKey.LEFT, R.string.cd_right to RemoteKey.RIGHT)) {
            val n = actions.pressed.size
            rule.onNodeWithContentDescription(str(res)).performClick()
            assertEquals(listOf(key), actions.pressed.drop(n), "ketuk ${str(res)} memicu: ${actions.pressed.drop(n)}")
        }
        assertEquals(before + 4, actions.pressed.size)
    }

    // Sudut cincin (di luar kotak segmen) menekan arah terdekat dari sudut sentuh terhadap pusat; sebelumnya sentuhan di sana diam.
    @Test fun touchingTheRingCornersPressesTheNearestDirection() {
        show(allUp)
        fun tapAt(fx: Float, fy: Float) = rule.onNodeWithTag("dpad_ring").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * fx, height * fy)) }
        tapAt(0.20f, 0.30f); assertTrue(RemoteKey.LEFT in actions.pressed)   // sudut kiri-atas, condong ke kiri
        tapAt(0.80f, 0.70f); assertTrue(RemoteKey.RIGHT in actions.pressed)  // sudut kanan-bawah, condong ke kanan
        tapAt(0.30f, 0.20f); assertTrue(RemoteKey.UP in actions.pressed)     // sudut kiri-atas, condong ke atas
        tapAt(0.70f, 0.80f); assertTrue(RemoteKey.DOWN in actions.pressed)   // sudut kanan-bawah, condong ke bawah
        val before = actions.pressed.size
        tapAt(0.02f, 0.02f); assertEquals(before, actions.pressed.size)      // di luar lingkaran: tidak menekan apa pun
    }

    // Regresi: pada layar pendek D-pad (≥192 dp) menimpa baris di bawahnya; seluruh kolom harus bisa digulir.
    @Test fun onAShortLandscapeScreenEveryControlIsReachableByScrolling() {
        rule.setContent { Box(Modifier.size(700.dp, 300.dp)) { Themed { RemoteScreen("TV", allUp, Settings(), NavMode.DPAD, false, 0, actions) } } }
        rule.onNodeWithContentDescription(str(R.string.cd_ok)).assertExists()
        rule.onNodeWithContentDescription(str(R.string.cd_vol_up)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.cd_vol_up)).performClick()
        assertTrue(RemoteKey.VOL_UP in actions.pressed)
    }

    // ---- panel keyboard (FR-KBD-001/003)
    @Test fun handleTapCyclesPeekExpandedHiddenAndTheToggleButtonRestoresIt() {
        val sheet = KeyboardSheetModel(SheetPosition.PEEK)
        show(allUp, sheet = sheet)
        rule.onNodeWithText(str(R.string.kb_open_inapp)).assertExists() // mengintip: tombol ke papan ketik aplikasi, bukan kolom keyboard HP
        rule.onNodeWithContentDescription(str(R.string.cd_sheet_handle)).performClick()
        rule.waitForIdle(); assertEquals(SheetPosition.EXPANDED, sheet.position)
        rule.onNodeWithText(str(R.string.kb_inapp_hint)).assertExists() // papan ketik aplikasi adalah isi bawaan tab Ketik
        rule.onNodeWithContentDescription(str(R.string.cd_sheet_handle)).performClick()
        rule.waitForIdle(); assertEquals(SheetPosition.HIDDEN, sheet.position)
        rule.onNodeWithContentDescription(str(R.string.cd_sheet_toggle)).performClick()
        rule.waitForIdle(); assertEquals(SheetPosition.PEEK, sheet.position)
    }

    @Test fun draggingTheHandleDownHidesTheSheetFromPeek() {
        val sheet = KeyboardSheetModel(SheetPosition.PEEK)
        show(allUp, sheet = sheet)
        rule.onNodeWithContentDescription(str(R.string.cd_sheet_handle)).performTouchInput { down(center); moveBy(Offset(0f, 300f)); up() }
        rule.waitForIdle(); assertEquals(SheetPosition.HIDDEN, sheet.position)
    }

    // Seretan pada touchpad (di luar handle) tidak menggeser panel dan menghasilkan arah D-pad.
    @Test fun swipingTheTouchpadNeverMovesTheSheet() {
        val sheet = KeyboardSheetModel(SheetPosition.PEEK)
        show(allUp, nav = NavMode.TOUCHPAD, sheet = sheet)
        rule.onNodeWithContentDescription(str(R.string.pad_hint)).performTouchInput { down(center); moveBy(Offset(300f, 0f)); up() }
        rule.waitForIdle()
        assertEquals(SheetPosition.PEEK, sheet.position)
        assertTrue(actions.pressed.isNotEmpty() && actions.pressed.all { it == RemoteKey.RIGHT }, "arah salah: ${actions.pressed}") // sapuan panjang mengulang
    }

    @Test fun touchpadTapIsOkAndTalkBackHasDirectionalActions() {
        show(allUp, nav = NavMode.TOUCHPAD)
        rule.onNodeWithContentDescription(str(R.string.pad_hint)).performClick()
        assertEquals(listOf(RemoteKey.OK), actions.pressed)
        rule.onNodeWithContentDescription(str(R.string.cd_nav_to_dpad)).performClick()
        assertTrue("nav:DPAD" in actions.calls)
    }

    @Test fun imeShowRequestRaisesAHiddenSheetToPeek() {
        val sheet = KeyboardSheetModel(SheetPosition.HIDDEN)
        show(allUp, sheet = sheet, tick = 1)
        rule.waitForIdle(); assertEquals(SheetPosition.PEEK, sheet.position)
    }

    @Test fun textFieldIsDisabledWithTheIrReasonWhenOnlyIrIsConnected() {
        show(States.ui(States.ir(), active = ChannelType.IR)) // tanpa saluran jaringan/HID yang dikonfigurasi
        rule.onNodeWithText(str(R.string.reason_text_not_on_ir)).assertExists()
    }

    @Test fun networkWithoutRequestedFieldShowsTheHint() {
        show(allUp, fieldRequested = false)
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick() // petunjuk ini milik kolom keyboard HP
        rule.onNodeWithText(str(R.string.kb_net_no_field)).assertExists()
    }

    @Test fun expandedPanelsExposeNumbersMediaAndApps() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        show(allUp, sheet = sheet)
        rule.onNodeWithContentDescription(str(R.string.tab_numbers)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_digit, "5")).assertExists().performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_ch_up)).performClick()
        assertTrue(RemoteKey.DIGIT_5 in actions.pressed && RemoteKey.CHANNEL_UP in actions.pressed)
        rule.onNodeWithContentDescription(str(R.string.tab_media)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_rewind)).performClick()
        assertTrue(RemoteKey.REWIND in actions.pressed)
        rule.onNodeWithContentDescription(str(R.string.tab_apps)).performClick()
        rule.onNodeWithText("YouTube").performClick()
        assertEquals(listOf("vnd.youtube://"), actions.apps)
    }

    @Test fun channelKeysOverBluetoothAreDisabledWithTheirReason() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        show(States.ui(States.hid(), active = ChannelType.BT_HID), sheet = sheet)
        rule.onNodeWithContentDescription(str(R.string.tab_numbers)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_ch_up)).assertIsNotEnabled().performClick()
        assertEquals(listOf(DisabledReason.KEY_UNAVAILABLE), actions.reasons)
    }

    @Test fun bluetoothTextWarnsInlineWhichCharactersCannotBeTypedAndAsciiDoesNot() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        show(States.ui(States.hid(), active = ChannelType.BT_HID), sheet = sheet)
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("halo wörld 😀")
        rule.onNodeWithText(str(R.string.kb_hid_unsupported, "ö 😀")).assertExists()
    }

    @Test fun bluetoothAsciiTextShowsNoUnsupportedWarning() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        show(States.ui(States.hid(), active = ChannelType.BT_HID), sheet = sheet)
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Halo, dunia! 123")
        rule.onNodeWithText(str(R.string.kb_hid_unsupported, "")).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.kb_hid_unconfirmed)).assertExists()
    }

    @Test fun inAppKeyboardSendsEachTapAsTypedKeysWithoutTheSystemKeyboardAndSwitchesLayers() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        show(allUp, sheet = sheet)
        rule.onNode(hasSetTextAction()).assertDoesNotExist() // tidak ada kolom teks sistem
        rule.onNodeWithContentDescription(str(R.string.kb_key_char, "q")).performClick()
        rule.onNodeWithContentDescription(str(R.string.kb_space)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_enter_hold)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_backspace)).performClick()
        rule.onNodeWithText(str(R.string.kb_layer_symbols)).performClick()
        rule.onNodeWithContentDescription(str(R.string.kb_key_char, "7")).performClick()
        assertEquals(listOf("q", " ", "\n", "\b", "7"), actions.typed) // Backspace ikut antrean ketikan: urutan terhadap huruf terjaga
    }

    @Test fun phoneKeyboardIsStillAvailableAsAnOptionAndCanGoBack() {
        show(allUp, sheet = KeyboardSheetModel(SheetPosition.EXPANDED))
        rule.onNodeWithText(str(R.string.kb_use_phone)).performClick()
        rule.onNode(hasSetTextAction()).assertExists()
        rule.onNodeWithText(str(R.string.kb_use_inapp)).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.kb_inapp_hint)).assertExists()
    }

    @Test fun appsPanelShowsTheSavedShortcutsNotTheDefaultsAndOffersEditing() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        val mine = listOf(id.byremote.tv.controller.ui.AppShortcut("Aplikasiku", "myapp://buka"))
        rule.setContent { Themed { RemoteScreen("TV", allUp, Settings(), NavMode.DPAD, false, 0, actions, sheetModel = sheet, shortcuts = mine) } }
        rule.onNodeWithContentDescription(str(R.string.tab_apps)).performClick()
        rule.onNodeWithText("Aplikasiku").performClick(); assertEquals(listOf("myapp://buka"), actions.apps)
        rule.onNodeWithText("YouTube").assertDoesNotExist()
        rule.onNodeWithText(str(R.string.shortcuts_sent_hint)).assertExists()
        rule.onNodeWithText(str(R.string.shortcuts_edit)).performClick(); assertTrue("shortcuts" in actions.calls)
    }

    @Test fun emptyShortcutListExplainsHowToAddOne() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        rule.setContent { Themed { RemoteScreen("TV", allUp, Settings(), NavMode.DPAD, false, 0, actions, sheetModel = sheet, shortcuts = emptyList()) } }
        rule.onNodeWithContentDescription(str(R.string.tab_apps)).performClick()
        rule.onNodeWithText(str(R.string.shortcuts_empty)).assertExists()
    }

    @Test fun appsAreDisabledWithTheWifiReasonOnIr() {
        val sheet = KeyboardSheetModel(SheetPosition.EXPANDED)
        show(States.ui(States.ir(), active = ChannelType.IR), sheet = sheet)
        rule.onNodeWithContentDescription(str(R.string.tab_apps)).performClick()
        rule.onNodeWithText(str(R.string.reason_needs_wifi)).assertExists()
    }

    // Saluran jaringan ada tetapi putus: pesannya "belum terhubung", bukan "tidak didukung" (selaras ControlAvailability).
    @Test fun textOverADisconnectedNetworkChannelSaysNotConnected() {
        show(States.ui(States.v2(Health.FAILED), States.ir(), active = ChannelType.IR))
        rule.onNodeWithText(str(R.string.reason_not_connected)).assertExists()
    }

    // Skala font 200%: kontrol inti tetap ada.
    @Test fun coreControlsSurviveFontScaleTwo() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                Themed { RemoteScreen("Ruang Tamu", allUp, Settings(), NavMode.DPAD, false, 0, actions) }
            }
        }
        for (res in listOf(R.string.cd_power, R.string.cd_sheet_handle, R.string.cd_back, R.string.cd_vol_up, R.string.cd_ok)) rule.onNodeWithContentDescription(str(res)).assertExists()
    }

    // Layar besar dipaksa adaptif di Android 16 (batasan orientasi/resizable diabaikan ≥600 dp): kontrol inti tetap ada di lebar sempit dan lebar.
    @Test fun layoutRendersAtNarrowWidth() {
        rule.setContent { Box(Modifier.size(320.dp, 560.dp)) { Themed { RemoteScreen("TV", allUp, Settings(), NavMode.DPAD, false, 0, actions) } } }
        for (res in listOf(R.string.cd_ok, R.string.cd_power, R.string.cd_vol_up, R.string.cd_sheet_handle)) rule.onNodeWithContentDescription(str(res)).assertExists()
    }

    @Test fun layoutRendersAtWideWidth() {
        rule.setContent { Box(Modifier.size(840.dp, 480.dp)) { Themed { RemoteScreen("TV", allUp, Settings(), NavMode.DPAD, false, 0, actions) } } }
        for (res in listOf(R.string.cd_ok, R.string.cd_power, R.string.cd_vol_up, R.string.cd_sheet_handle)) rule.onNodeWithContentDescription(str(res)).assertExists()
    }
}
