package id.byremote.tv.controller.ui

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelStatus
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.protocol.PairingFailure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyboardSheetModelTest {
    // FR-KBD-001
    @Test fun swipingTheHandleDownFromPeekHidesAndUpExpands() {
        val m = KeyboardSheetModel(SheetPosition.PEEK)
        m.onHandleDragEnd(+60f); assertEquals(SheetPosition.HIDDEN, m.position)
        m.onHandleDragEnd(-60f); assertEquals(SheetPosition.PEEK, m.position)
        m.onHandleDragEnd(-60f); assertEquals(SheetPosition.EXPANDED, m.position)
        m.onHandleDragEnd(+60f); assertEquals(SheetPosition.PEEK, m.position)
    }

    @Test fun smallDragsAreIgnored() {
        val m = KeyboardSheetModel(SheetPosition.PEEK)
        m.onHandleDragEnd(47f); m.onHandleDragEnd(-47f)
        assertEquals(SheetPosition.PEEK, m.position)
    }

    // Seretan dari touchpad tidak boleh menggeser panel.
    @Test fun dragsStartedOutsideTheHandleNeverMoveTheSheet() {
        for (start in SheetPosition.entries) {
            val m = KeyboardSheetModel(start)
            m.onDragOutsideHandle(-500f); m.onDragOutsideHandle(+500f)
            assertEquals(start, m.position)
        }
    }

    @Test fun tappingTheHandleCyclesThroughAllPositions() {
        val m = KeyboardSheetModel(SheetPosition.HIDDEN)
        val seen = List(4) { m.onHandleTap(); m.position }
        assertEquals(listOf(SheetPosition.PEEK, SheetPosition.EXPANDED, SheetPosition.HIDDEN, SheetPosition.PEEK), seen)
    }

    // FR-KBD-003 dan TalkBack
    @Test fun imeShowRequestRaisesOnlyAHiddenSheet() {
        val hidden = KeyboardSheetModel(SheetPosition.HIDDEN).also { it.onImeShowRequest() }
        val expanded = KeyboardSheetModel(SheetPosition.EXPANDED).also { it.onImeShowRequest() }
        assertEquals(SheetPosition.PEEK, hidden.position)
        assertEquals(SheetPosition.EXPANDED, expanded.position)
    }

    @Test fun pickingANonKeyboardTabRaisesAPeekingSheetOnly() {
        val peek = KeyboardSheetModel(SheetPosition.PEEK).also { it.onNonKeyboardTabSelected() }
        val expanded = KeyboardSheetModel(SheetPosition.EXPANDED).also { it.onNonKeyboardTabSelected() }
        val hidden = KeyboardSheetModel(SheetPosition.HIDDEN).also { it.onNonKeyboardTabSelected() }
        assertEquals(SheetPosition.EXPANDED, peek.position); assertEquals(SheetPosition.EXPANDED, expanded.position); assertEquals(SheetPosition.HIDDEN, hidden.position)
    }

    @Test fun accessibilityToggleShowsAndHides() {
        val m = KeyboardSheetModel(SheetPosition.EXPANDED)
        m.onAccessibilityToggle(); assertEquals(SheetPosition.HIDDEN, m.position)
        m.onAccessibilityToggle(); assertEquals(SheetPosition.PEEK, m.position)
    }
}

class PowerHoldModelTest {
    @Test fun shortTapNeverFires() {
        val m = PowerHoldModel(); m.press(0)
        assertFalse(m.tick(499)); m.release()
        assertFalse(m.tick(10_000)); assertFalse(m.isPressed)
    }

    @Test fun firesExactlyOncePerPressAtHalfASecond() {
        val m = PowerHoldModel(); m.press(1_000)
        assertFalse(m.tick(1_499)); assertTrue(m.tick(1_500)); assertFalse(m.tick(1_600)); assertFalse(m.tick(5_000))
        m.release(); m.press(6_000)
        assertTrue(m.tick(6_500)) // tekanan baru dapat memicu lagi
    }

    @Test fun progressRisesLinearlyAndResetsOnRelease() {
        val m = PowerHoldModel(); assertEquals(0f, m.progress(5))
        m.press(0)
        assertEquals(0.5f, m.progress(250), 0.001f); assertEquals(1f, m.progress(900))
        m.release(); assertEquals(0f, m.progress(900))
    }

    @Test fun hasFiredIsTrueOnlyAfterTheThresholdAndResetsOnRelease() {
        val m = PowerHoldModel(); m.press(0)
        assertFalse(m.hasFired); m.tick(500); assertTrue(m.hasFired)
        m.release(); assertFalse(m.hasFired)
    }

    @Test fun tickWithoutPressDoesNothing() = assertFalse(PowerHoldModel().tick(10_000))
}

class PairingCodeModelTest {
    @Test fun onlyHexCharactersAreAcceptedUpToSix() {
        val m = PairingCodeModel()
        assertFalse(m.append('G')); assertFalse(m.append('z')); assertFalse(m.append(' '))
        "a1B2c3".forEach { assertTrue(m.append(it)) }
        assertEquals("A1B2C3", m.code); assertTrue(m.isComplete)
        assertFalse(m.append('4')); assertEquals("A1B2C3", m.code)
    }

    @Test fun keypadLayoutFollowsTheDesignExample() = assertEquals("123A456B789CDEF0", PairingCodeModel.KEYS.joinToString(""))

    @Test fun keypadHasExactlySixteenHexKeys() {
        assertEquals(16, PairingCodeModel.KEYS.size)
        assertTrue(PairingCodeModel.KEYS.all { it in '0'..'9' || it in 'A'..'F' })
    }

    @Test fun backspaceAndSubmitState() {
        val m = PairingCodeModel(); "12345".forEach { m.append(it) }
        assertFalse(m.canSubmit)
        m.backspace(); assertEquals("1234", m.code)
        "56".forEach { m.append(it) }; assertTrue(m.canSubmit)
    }

    @Test fun rejectionShowsErrorAndClearsCodeThenTypingClearsTheError() {
        val m = PairingCodeModel(); "ABCDEF".forEach { m.append(it) }
        m.onRejected(PairingFailure.BAD_SECRET)
        assertEquals(PairingFailure.BAD_SECRET, m.error); assertEquals("", m.code)
        m.append('1'); assertNull(m.error)
    }
}

class TouchpadGestureModelTest {
    @Test fun veryLongSwipesAreCappedSoCommandsDoNotPileUpAfterLiftOff() {
        val m = TouchpadGestureModel()
        assertEquals(TouchpadGestureModel.MAX_REPEATS, m.repeats(100000f, 0f))
        assertTrue(m.repeats(40f, 0f) < TouchpadGestureModel.MAX_REPEATS)
    }

    private val m = TouchpadGestureModel()
    @Test fun swipesBelowThresholdAreIgnoredAndAboveMapToDirections() {
        assertNull(m.swipe(23f, 5f))
        assertEquals(RemoteKey.RIGHT, m.swipe(24f, 5f)); assertEquals(RemoteKey.LEFT, m.swipe(-30f, 10f))
        assertEquals(RemoteKey.DOWN, m.swipe(5f, 40f)); assertEquals(RemoteKey.UP, m.swipe(-5f, -40f))
    }
    @Test fun dominantAxisWinsAndTapIsOk() {
        assertEquals(RemoteKey.DOWN, m.swipe(30f, 31f)); assertEquals(RemoteKey.RIGHT, m.swipe(31f, 30f))
        assertEquals(RemoteKey.OK, m.tap())
    }
    @Test fun longSwipesRepeat() {
        assertEquals(0, m.repeats(24f, 0f)); assertEquals(0, m.repeats(47f, 0f)); assertEquals(1, m.repeats(48f, 0f)); assertEquals(3, m.repeats(0f, -96f))
        assertEquals(0, m.repeats(10f, 10f))
    }
}

class SettingsModelTest {
    // Keputusan pemilik (ADR 0006)
    @Test fun ownerDefaults() {
        val s = Settings()
        assertFalse(s.physicalVolumeKeys); assertFalse(s.notificationActions)
        assertEquals(ThemeMode.SYSTEM, s.theme); assertEquals(NavMode.DPAD, s.defaultNav); assertTrue(s.haptics)
    }
    @Test fun keyHeightNeverBelowTouchMinimum() {
        for (size in ButtonSize.entries) assertTrue(Settings(buttonSize = size).keyHeightDp() >= Sizes.MIN_TOUCH)
        assertTrue(Settings(buttonSize = ButtonSize.LARGE).keyHeightDp() > Settings().keyHeightDp())
    }
    @Test fun sensitivityMustBeInRange() {
        for (bad in listOf(0, 4, -1)) assertTrue(runCatching { Settings(touchpadSensitivity = bad) }.isFailure)
    }
}

class OnboardingModelTest {
    private fun card(kind: TvKind, ir: Boolean, hid: Boolean = true) = OnboardingModel.cards(ir, hid).first { it.kind == kind }

    @Test fun googleTvOffersNetworkThenBluetoothAndGoesToDiscovery() {
        val c = card(TvKind.GOOGLE_TV, ir = true)
        assertEquals(listOf(ChannelType.REMOTE_V2, ChannelType.BT_HID), c.channels)
        assertEquals(OnboardingStep.DISCOVERY, OnboardingModel.nextAfterKind(c))
    }
    @Test fun samsungLgOffersWifiAsAnExperimentThenIrAndBluetooth() {
        val c = card(TvKind.SAMSUNG_LG, ir = true)
        assertEquals(listOf(ChannelType.VENDOR_LAN, ChannelType.IR, ChannelType.BT_HID), c.channels); assertEquals(CardNote.EXPERIMENTAL, c.note)
        assertEquals(OnboardingStep.VENDOR_PAIR, OnboardingModel.nextAfterKind(c))
    }
    @Test fun withoutIrEmitterSamsungFallsBackToBluetoothAndNonSmartHasNoChannel() {
        val s = card(TvKind.SAMSUNG_LG, ir = false)
        assertEquals(listOf(ChannelType.VENDOR_LAN, ChannelType.BT_HID), s.channels); assertEquals(OnboardingStep.VENDOR_PAIR, OnboardingModel.nextAfterKind(s))
        val n = card(TvKind.NON_SMART, ir = false)
        assertTrue(n.channels.isEmpty()); assertEquals(CardNote.NO_USABLE_CHANNEL, n.note); assertEquals(OnboardingStep.KIND, OnboardingModel.nextAfterKind(n))
    }
    @Test fun stepCountMatchesThePathLengthAndNeverExceedsThree() {
        assertEquals(mapOf(TvKind.GOOGLE_TV to 3, TvKind.UNKNOWN to 3, TvKind.SAMSUNG_LG to 2, TvKind.NON_SMART to 2, TvKind.BLUETOOTH to 2), TvKind.entries.associateWith(OnboardingModel::totalSteps))
        assertTrue(TvKind.entries.all { OnboardingModel.totalSteps(it) <= 3 })
    }

    // Permintaan pemilik: kartu Pairing Bluetooth tepat di bawah kartu Wi-Fi (Google TV) dan langsung membuka panduan Bluetooth.
    @Test fun bluetoothPairingCardSitsRightBelowTheWifiCardAndOpensTheBluetoothGuide() {
        val cards = OnboardingModel.cards(hasIrEmitter = true, hasBluetoothHid = true)
        assertEquals(TvKind.GOOGLE_TV, cards[0].kind); assertEquals(TvKind.BLUETOOTH, cards[1].kind)
        assertEquals(listOf(ChannelType.BT_HID), cards[1].channels)
        assertEquals(OnboardingStep.BLUETOOTH_GUIDE, OnboardingModel.nextAfterKind(cards[1]))
    }
    @Test fun bluetoothPairingCardExplainsItselfWhenThePhoneHasNoBluetooth() {
        val c = card(TvKind.BLUETOOTH, ir = true, hid = false)
        assertTrue(c.channels.isEmpty()); assertEquals(CardNote.NO_USABLE_CHANNEL, c.note)
    }

    @Test fun nonSmartWithIrGoesToTheWizard() = assertEquals(OnboardingStep.IR_WIZARD, OnboardingModel.nextAfterKind(card(TvKind.NON_SMART, ir = true)))
    @Test fun noBluetoothHidRemovesHidEverywhere() {
        for (c in OnboardingModel.cards(hasIrEmitter = true, hasBluetoothHid = false)) assertFalse(ChannelType.BT_HID in c.channels)
    }
    @Test fun fiveCardsAndGoogleTvPathIsAtMostThreeInteractiveScreens() {
        assertEquals(5, OnboardingModel.cards(true, true).size) // Wi-Fi, Pairing Bluetooth, Samsung/LG, TV biasa, tidak tahu
        assertTrue(OnboardingModel.googleTvPath().count { it != OnboardingStep.DONE } <= 3)
    }
}

class HealthChecksTest {
    private fun ok() = HealthInputs(true, "192.168.1.20", "192.168.1.50", true, true, true, true, true, true, false, true, true)
    private fun row(i: HealthInputs, item: HealthItem) = HealthChecks.evaluate(i).first { it.item == item }

    @Test fun powerSaveModeIsAWarningWithAFix() {
        val on = row(ok().copy(powerSaveActive = true), HealthItem.POWER_SAVE)
        assertEquals(HealthStatus.WARNING, on.status); assertEquals(FixAction.OPEN_POWER_SAVE_SETTINGS, on.fix)
        val off = row(ok(), HealthItem.POWER_SAVE)
        assertEquals(HealthStatus.OK, off.status); assertEquals(FixAction.NONE, off.fix)
        assertNull(HealthChecks.channelOf(HealthItem.POWER_SAVE)) // berlaku untuk semua saluran
    }

    @Test fun allGoodIsAllOk() {
        val rows = HealthChecks.evaluate(ok())
        assertTrue(rows.all { it.status == HealthStatus.OK && it.fix == FixAction.NONE }, rows.toString())
        assertEquals(HealthStatus.OK, HealthChecks.overall(rows))
    }
    @Test fun differentSubnetIsAProblemWithMaskedDetail() {
        val r = row(ok().copy(tvIp = "10.0.0.7"), HealthItem.SAME_SUBNET)
        assertEquals(HealthStatus.PROBLEM, r.status); assertEquals("192.168.1.x / 10.0.0.x", r.detail)
    }
    @Test fun subnetHelperHandlesGarbage() {
        assertEquals(true, HealthChecks.sameSubnet24("192.168.1.2", "192.168.1.200")); assertEquals(false, HealthChecks.sameSubnet24("192.168.1.2", "192.168.2.2"))
        assertNull(HealthChecks.sameSubnet24(null, "1.2.3.4")); assertNull(HealthChecks.sameSubnet24("fe80::1", "1.2.3.4")); assertNull(HealthChecks.sameSubnet24("300.1.1.1", "1.1.1.1"))
    }
    @Test fun missingPermissionsAreWarningsWithAGrantAction() {
        val i = ok().copy(notificationsGranted = false, bluetoothPermissionGranted = false, microphoneGranted = false)
        for (item in listOf(HealthItem.NOTIFICATIONS, HealthItem.BLUETOOTH_PERMISSION, HealthItem.MICROPHONE)) {
            assertEquals(HealthStatus.WARNING, row(i, item).status); assertEquals(FixAction.REQUEST_PERMISSION, row(i, item).fix)
        }
    }
    @Test fun hidProfileMissingAndConflictAreProblems() {
        assertEquals(HealthStatus.PROBLEM, row(ok().copy(hidProfileAvailable = false), HealthItem.HID_PROFILE).status)
        assertEquals(HealthStatus.WARNING, row(ok().copy(hidProfileAvailable = null), HealthItem.HID_PROFILE).status)
        assertEquals(HealthStatus.PROBLEM, row(ok().copy(hidRegisterConflict = true), HealthItem.HID_CONFLICT).status)
    }
    @Test fun wifiBatteryAndIrRows() {
        assertEquals(FixAction.OPEN_WIFI_SETTINGS, row(ok().copy(wifiConnected = false), HealthItem.WIFI).fix)
        assertEquals(FixAction.OPEN_BATTERY_SETTINGS, row(ok().copy(batteryOptimizationIgnored = false), HealthItem.BATTERY_OPTIMIZATION).fix)
        assertEquals(HealthStatus.WARNING, row(ok().copy(irEmitterPresent = false), HealthItem.IR_EMITTER).status)
        assertEquals(FixAction.RUN_DISCOVERY, row(ok().copy(tvFoundByDiscovery = false), HealthItem.DISCOVERY).fix)
    }
    @Test fun overallIsTheWorstStatus() {
        assertEquals(HealthStatus.PROBLEM, HealthChecks.overall(HealthChecks.evaluate(ok().copy(wifiConnected = false))))
        assertEquals(HealthStatus.WARNING, HealthChecks.overall(HealthChecks.evaluate(ok().copy(irEmitterPresent = false))))
        assertEquals(HealthStatus.OK, HealthChecks.overall(emptyList()))
    }
    @Test fun oneRowPerItem() = assertEquals(HealthItem.entries.size, HealthChecks.evaluate(ok()).size)
}

class ShortcutMoveTest {
    private val l = listOf(AppShortcut("A", "a://"), AppShortcut("B", "b://"), AppShortcut("C", "c://"))
    @Test fun movesUpAndDownByOne() {
        assertEquals(listOf("B", "A", "C"), AppShortcuts.move(l, 1, -1).map { it.name })
        assertEquals(listOf("A", "C", "B"), AppShortcuts.move(l, 1, 1).map { it.name })
    }
    @Test fun movesAtTheEdgesOrOutOfRangeChangeNothing() {
        assertEquals(l, AppShortcuts.move(l, 0, -1)); assertEquals(l, AppShortcuts.move(l, 2, 1)); assertEquals(l, AppShortcuts.move(l, 5, 1)); assertEquals(l, AppShortcuts.move(l, 1, 0))
    }
}

class RemoteUiStateTest {
    private val all = Cap.entries.toSet()
    private fun v2(h: Health = Health.OK) = ChannelStatus(ChannelType.REMOTE_V2, all - Cap.MOUSE - Cap.VOICE, RemoteKey.entries.toSet(), h, true)
    private fun ir(h: Health = Health.OK) = ChannelStatus(ChannelType.IR, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.POWER_ON), setOf(RemoteKey.POWER, RemoteKey.VOL_UP), h, true)

    private fun bt(h: Health = Health.OK) = ChannelStatus(ChannelType.BT_HID, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF), setOf(RemoteKey.HOME, RemoteKey.VOL_UP), h, true)

    // Log 19 Des: HP berpemancar IR (saluran IR "enabled") menyembunyikan pesan "menunggu penerima menyambung lewat BLE" dan menampilkan "Tidak terhubung ke TV".
    @Test fun bluetoothLeWaitingBannerIgnoresAnIrEmitterButNotWifi() {
        val onlyBt = RemoteUiState.from(listOf(bt(Health.FAILED), ir(Health.FAILED)), null, null, null, bleTransport = true).banner
        assertEquals(true, onlyBt?.bleWaiting)
        val withWifi = RemoteUiState.from(listOf(v2(Health.FAILED), bt(Health.FAILED)), null, null, null, bleTransport = true).banner
        assertEquals(false, withWifi?.bleWaiting)
        val classic = RemoteUiState.from(listOf(bt(Health.FAILED), ir(Health.FAILED)), null, null, null, bleTransport = false).banner
        assertEquals(false, classic?.bleWaiting)
    }

    // Tidak boleh ada chip gabungan "Wi-Fi + BT": chip selalu satu jalur, mengikuti saluran navigasi aktif.
    @Test fun wifiAndBluetoothAreNeverShownAsOneCombinedLink() {
        assertEquals(ChipKind.WIFI, RemoteUiState.from(listOf(v2(), bt()), ChannelType.REMOTE_V2, null, null).chip)
        assertEquals(ChipKind.BLUETOOTH, RemoteUiState.from(listOf(v2(), bt()), ChannelType.BT_HID, null, null).chip)
        assertTrue(ChipKind.entries.none { it.name.contains("_") && it.name.contains("WIFI") && it.name.contains("BLUETOOTH") })
        // Salah satu putus: chip menunjukkan jalur yang masih hidup (jujur).
        assertEquals(ChipKind.BLUETOOTH, RemoteUiState.from(listOf(v2(Health.FAILED), bt()), ChannelType.BT_HID, null, null).chip)
        assertEquals(ChipKind.WIFI, RemoteUiState.from(listOf(v2(), bt(Health.FAILED)), ChannelType.REMOTE_V2, null, null).chip)
    }

    @Test fun wifiChipAndVolumeBarOnlyWithV2() {
        val s = RemoteUiState.from(listOf(v2(), ir()), ChannelType.REMOTE_V2, VolumeLevel(7, 15, false), "com.app")
        assertEquals(ChipKind.WIFI, s.chip); assertNull(s.banner); assertEquals(VolumeLevel(7, 15, false), s.volume); assertEquals("com.app", s.currentApp)
        val ir = RemoteUiState.from(listOf(v2(Health.FAILED), ir()), ChannelType.IR, VolumeLevel(7, 15, false), "com.app")
        assertEquals(ChipKind.IR, ir.chip); assertNull(ir.volume); assertNull(ir.currentApp)
    }
    @Test fun bannerCarriesTheReconnectAttemptAndRetryTimeOnlyWhileDisconnected() {
        val off = RemoteUiState.from(listOf(v2(Health.FAILED)), null, null, null, reconnectAttempt = 4, retryAtElapsedMs = 9_000L)
        assertEquals(4, off.banner?.attempt); assertEquals(9_000L, off.banner?.retryAtElapsedMs)
        val up = RemoteUiState.from(listOf(v2()), ChannelType.REMOTE_V2, null, null, reconnectAttempt = 4, retryAtElapsedMs = 9_000L)
        assertNull(up.banner)
    }
    @Test fun bannerSaysSoWhenThePhoneItselfIsNotOnWifi() {
        val s = RemoteUiState.from(listOf(v2(Health.FAILED)), null, null, null, phoneOnWifi = false)
        assertEquals(true, s.banner?.phoneOffWifi)
        assertEquals(false, RemoteUiState.from(listOf(v2(Health.FAILED)), null, null, null).banner?.phoneOffWifi)
    }
    @Test fun disconnectedShowsBannerWithIrAlternativeWhenAvailable() {
        val s = RemoteUiState.from(listOf(v2(Health.FAILED), ir(Health.FAILED)), null, null, null)
        assertEquals(ChipKind.DISCONNECTED, s.chip); assertEquals(ConnectionBanner(irAlternative = true), s.banner)
        assertEquals(ConnectionBanner(irAlternative = false), RemoteUiState.from(listOf(v2(Health.FAILED)), null, null, null).banner)
        assertEquals(DisabledReason.NOT_CONNECTED, s.key(RemoteKey.VOL_UP).reason)
    }
    @Test fun connectingShowsAChipInsteadOfTheDisconnectedBannerAndNeverHidesARealConnection() {
        val down = listOf(v2(Health.FAILED), ir(Health.FAILED))
        val trying = RemoteUiState.from(down, null, null, null, connecting = true)
        assertEquals(ChipKind.CONNECTING, trying.chip); assertNull(trying.banner)
        // Sambungan nyata menang atas "menyambung": IR tetap terlihat sebagai IR.
        assertEquals(ChipKind.IR, RemoteUiState.from(listOf(v2(Health.FAILED), ir()), ChannelType.IR, null, null, connecting = true).chip)
        assertEquals(ChipKind.DISCONNECTED, RemoteUiState.from(down, null, null, null, connecting = false).chip)
    }
    @Test fun everyKeyAndCapabilityHasAStateWithAReasonWhenDisabled() {
        val s = RemoteUiState.from(listOf(ir()), ChannelType.IR, null, null)
        assertEquals(RemoteKey.entries.toSet(), s.keys.keys); assertEquals(Cap.entries.toSet(), s.capabilities.keys)
        for (c in s.keys.values + s.capabilities.values) assertEquals(!c.enabled, c.reason != null)
        assertEquals(DisabledReason.TEXT_NOT_ON_IR, s.cap(Cap.TEXT).reason); assertEquals(DisabledReason.IR_CODE_MISSING, s.key(RemoteKey.HOME).reason)
        assertTrue(s.key(RemoteKey.VOL_UP).enabled); assertEquals(ChannelType.IR, s.key(RemoteKey.VOL_UP).via)
    }
    @Test fun staleActiveChannelFallsBackToAConnectedOne() {
        assertEquals(ChipKind.IR, RemoteUiState.from(listOf(v2(Health.FAILED), ir()), ChannelType.REMOTE_V2, null, null).chip)
    }
}

class LogViewTest {
    private val utc = java.time.ZoneId.of("UTC")

    @Test fun parsesTimeLevelAndBody() {
        val v = LogView.parse("1700000000123 WARN channel_failed channel=IR", utc)
        assertEquals(id.byremote.tv.controller.LogLevel.WARN, v.level); assertEquals("11-14 22:13:20.123", v.time); assertEquals("channel_failed channel=IR", v.body)
    }
    @Test fun markerAndGarbageAreShownVerbatimWithoutLevel() {
        for (l in listOf(id.byremote.tv.controller.DiagLog.PREVIOUS_SESSION_MARKER, "bukan log")) {
            val v = LogView.parse(l, utc); assertNull(v.level); assertNull(v.time); assertEquals(l, v.body)
        }
    }
    @Test fun visibleIsNewestFirstAndBounded() {
        val lines = (1..(LogView.MAX_VISIBLE + 50)).map { "$it INFO e$it" }
        val v = LogView.visible(lines, utc)
        assertEquals(LogView.MAX_VISIBLE, v.size); assertEquals("e${LogView.MAX_VISIBLE + 50}", v.first().body); assertEquals("e51", v.last().body)
    }
}

class SettingsChangeTest {
    @Test fun verboseLogIsOffByDefaultAndChangesAreNamedWithoutValues() {
        val a = Settings(); assertFalse(a.verboseLog)
        assertEquals(emptyList(), a.changedFrom(a))
        assertEquals(listOf("verboseLog", "haptics"), a.copy(verboseLog = true, haptics = false).changedFrom(a).sortedBy { if (it == "verboseLog") 0 else 1 })
    }
}

class AppShortcutsTest {
    private val d = AppShortcuts.DEFAULTS

    @Test fun defaultsAreValidAndUnique() {
        for ((i, s) in d.withIndex()) assertNull(AppShortcuts.validate(d, i, s.name, s.link), s.name)
        assertEquals(d.size, d.map { it.name.lowercase() }.toSet().size)
    }

    @Test fun validationRejectsEachBadInputWithItsOwnReason() {
        fun v(n: String, l: String, e: Int? = null) = AppShortcuts.validate(d, e, n, l)
        assertEquals(ShortcutError.NAME_EMPTY, v("  ", "https://a.b"))
        assertEquals(ShortcutError.NAME_TOO_LONG, v("x".repeat(25), "https://a.b"))
        assertEquals(ShortcutError.LINK_EMPTY, v("A", " "))
        for (bad in listOf("youtube.com", "https://", "ht tp://a", "://a", "https://a b", "1abc://x", "https://a\nb")) assertEquals(ShortcutError.LINK_INVALID, v("A", bad), bad)
        assertEquals(ShortcutError.LINK_INVALID, v("A", "https://" + "a".repeat(AppShortcuts.MAX_LINK)))
        assertEquals(ShortcutError.DUPLICATE_NAME, v("youtube", "https://a.b"))
        assertNull(v("YouTube", "https://a.b", e = 0)) // menyunting dirinya sendiri bukan duplikat
        assertNull(v("App", "market://details?id=x")); assertEquals(ShortcutError.LINK_INVALID, v("App", "intent://x")) // sengaja ditolak: bisa memulai aktivitas sembarang di TV
    }

    @Test fun tooManyOnlyBlocksAdditionsNotEdits() {
        val full = (1..AppShortcuts.MAX_ITEMS).map { AppShortcut("n$it", "https://x/$it") }
        assertEquals(ShortcutError.TOO_MANY, AppShortcuts.validate(full, null, "baru", "https://y/z"))
        assertNull(AppShortcuts.validate(full, 0, "diubah", "https://y/z"))
    }

    @Test fun upsertTrimsAddsEditsAndLeavesListUntouchedOnError() {
        val (added, e1) = AppShortcuts.upsert(d, null, "  Baru  ", " https://baru.id ")
        assertNull(e1); assertEquals(AppShortcut("Baru", "https://baru.id"), added.last()); assertEquals(d.size + 1, added.size)
        val (edited, e2) = AppShortcuts.upsert(d, 1, "Netflix", "https://netflix.example")
        assertNull(e2); assertEquals("https://netflix.example", edited[1].link); assertEquals(d.size, edited.size)
        val (same, e3) = AppShortcuts.upsert(d, null, "", "https://x.y")
        assertEquals(ShortcutError.NAME_EMPTY, e3); assertEquals(d, same)
    }

    @Test fun removeIgnoresOutOfRange() {
        assertEquals(d.size - 1, AppShortcuts.remove(d, 0).size); assertEquals(d, AppShortcuts.remove(d, 99)); assertEquals(d, AppShortcuts.remove(d, -1))
    }

    @Test fun encodeDecodeRoundTripAndNullMeansDefaultsEmptyMeansNone() {
        val list = listOf(AppShortcut("A b", "https://a.b/c?d=e&f=g"), AppShortcut("Ünï", "app://x"))
        assertEquals(list, AppShortcuts.decode(AppShortcuts.encode(list)))
        assertEquals(d, AppShortcuts.decode(null)); assertEquals(emptyList(), AppShortcuts.decode(""))
    }

    @Test fun decodeDropsCorruptAndDuplicateLinesInsteadOfCrashing() {
        val raw = "Ok\thttps://ok.id\nrusak tanpa tab\nBad\tnotalink\nok\thttps://dup.id\n\t\nA\tB\tC\nTiga\thttps://tiga.id"
        assertEquals(listOf("Ok", "Tiga"), AppShortcuts.decode(raw).map { it.name })
    }

    @Test fun decodeCapsTheNumberOfItems() {
        val raw = (1..40).joinToString("\n") { "n$it\thttps://x/$it" }
        assertEquals(AppShortcuts.MAX_ITEMS, AppShortcuts.decode(raw).size)
    }
}

class RecoveryTest {
    @Test fun rejectedAfterTheCodeWasSubmittedRestartsAutomaticallyButBeforeItOffersRetry() {
        assertEquals(PairingRecovery.Action.RESTART_SESSION, PairingRecovery.afterTvRejected(codeSubmitted = true))
        assertEquals(PairingRecovery.Action.OFFER_RETRY, PairingRecovery.afterTvRejected(codeSubmitted = false)) // mencegah putaran tanpa henti
        assertEquals(PairingRecovery.Action.OFFER_RETRY, PairingRecovery.afterConnectionLost())
    }

    // Regresi: setelah Putuskan / idle 5 menit layar Remote kosong dan tidak bisa pulih.
    @Test fun remoteScreenShowsADisconnectedStateInsteadOfNothingWhenATvIsKnown() {
        val s = SessionRecovery.remoteState(null, hasTv = true)!!
        assertEquals(ChipKind.DISCONNECTED, s.chip); assertEquals(ConnectionBanner(irAlternative = false), s.banner)
        assertNull(SessionRecovery.remoteState(null, hasTv = null)) // masih memuat
        assertNull(SessionRecovery.remoteState(null, hasTv = false)) // tanpa TV: alur onboarding, bukan layar Remote
        val live = RemoteUiState.from(emptyList(), null, null, null)
        assertTrue(SessionRecovery.remoteState(live, hasTv = false) === live) // keadaan nyata selalu menang
    }

    @Test fun sessionIsReactivatedOnlyWhenNoneIsActiveAndATvIsKnown() {
        assertTrue(SessionRecovery.shouldReactivate(activeTvId = null, hasKnownTv = true))
        assertFalse(SessionRecovery.shouldReactivate(activeTvId = 5L, hasKnownTv = true))
        assertFalse(SessionRecovery.shouldReactivate(activeTvId = null, hasKnownTv = false))
        assertFalse(SessionRecovery.shouldReactivate(activeTvId = 5L, hasKnownTv = false))
    }
}

class ForgetFlowTest {
    private fun run(block: suspend () -> Unit) = kotlinx.coroutines.runBlocking { block() }

    // Regresi T-02: forget sebelum deactivate membiarkan loop sambung ulang membuat ulang kunci yatim.
    @Test fun anActiveTvIsDeactivatedBeforeItsCredentialsAreForgotten() = run {
        val order = ArrayList<String>()
        val ok = ForgetFlow.forgetSafely(7, isActive = true, deactivate = { order += "deactivate" }, forget = { order += "forget:$it" }, onFailure = { order += "gagal" })
        assertTrue(ok); assertEquals(listOf("deactivate", "forget:7"), order)
    }

    @Test fun anInactiveTvIsNotDeactivated() = run {
        val order = ArrayList<String>()
        ForgetFlow.forgetSafely(7, isActive = false, deactivate = { order += "deactivate" }, forget = { order += "forget" }, onFailure = {})
        assertEquals(listOf("forget"), order)
    }

    @Test fun failuresAreReportedNotThrownAndTheSessionStaysStopped() = run {
        for (boom in listOf<Throwable>(IllegalStateException("kredensial masih ada"), java.security.KeyStoreException("galat keystore"))) {
            val failures = ArrayList<Throwable>(); var deactivated = 0
            val ok = ForgetFlow.forgetSafely(1, isActive = true, deactivate = { deactivated++ }, forget = { throw boom }, onFailure = { failures += it })
            assertFalse(ok); assertEquals(listOf(boom), failures); assertEquals(1, deactivated)
        }
    }

    @Test fun cancellationPropagatesEvenThoughItIsAnIllegalStateException() {
        assertTrue(kotlinx.coroutines.CancellationException() is IllegalStateException) // alasan penjagaan ini ada
        val e = runCatching { run { ForgetFlow.forgetSafely(1, true, {}, { throw kotlinx.coroutines.CancellationException("batal") }, { error("tidak boleh dianggap gagal") }) } }.exceptionOrNull()
        assertTrue(e is kotlinx.coroutines.CancellationException, e.toString())
    }
}

class AppShortcutsMigrationTest {
    @Test fun untouchedOldDefaultsGainPlayStoreButCustomListsDoNot() {
        val old = AppShortcuts.DEFAULTS.dropLast(1)
        assertEquals(AppShortcuts.DEFAULTS, AppShortcuts.decode(AppShortcuts.encode(old)))
        val custom = listOf(AppShortcut("A", "https://a.example"))
        assertEquals(custom, AppShortcuts.decode(AppShortcuts.encode(custom)))
    }

    // Bawaan lama (alamat web v21 dan market:// v22-23) tidak dibuka sebagai aplikasi; tersimpan di HP pengguna lama harus pindah.
    @Test fun legacyDefaultsFromBothOldVersionsAreMigratedAndCustomOnesAreKept() {
        val stored = AppShortcuts.encode(listOf(
            AppShortcut("Netflix", "https://www.netflix.com"),
            AppShortcut("YouTube", "market://launch?id=com.google.android.youtube.tv"),
            AppShortcut("Spotify", "https://www.spotify.example/saya"), // disunting pengguna: tidak diubah
            AppShortcut("Saya", "https://contoh.id"),
        ))
        val out = AppShortcuts.decode(stored)
        assertEquals("netflix://", out.first { it.name == "Netflix" }.link)
        assertEquals("vnd.youtube://", out.first { it.name == "YouTube" }.link)
        assertEquals("https://www.spotify.example/saya", out.first { it.name == "Spotify" }.link)
        assertEquals("https://contoh.id", out.first { it.name == "Saya" }.link)
    }

    @Test fun defaultsAreValidAppLinksAndNoneIsAMarketLinkWhichTheTvRejects() {
        assertTrue(AppShortcuts.DEFAULTS.all { AppShortcuts.validate(emptyList(), null, it.name, it.link) == null })
        assertTrue(AppShortcuts.DEFAULTS.none { it.link.startsWith("market://") })
    }

    // Tautan tempelan tidak boleh memicu aktivitas sembarang atau membaca berkas di TV.
    @Test fun dangerousSchemesAreRejected() {
        for (bad in listOf("javascript://%0aalert(1)", "intent://x#Intent;end", "file:///sdcard/a", "content://x/y", "data://x", "JavaScript://x")) {
            assertEquals(ShortcutError.LINK_INVALID, AppShortcuts.validate(emptyList(), null, "A", bad), bad)
        }
        assertEquals(null, AppShortcuts.validate(emptyList(), null, "A", "netflix://"))
    }

    @Test fun alternativesCycleAndUnknownLinksHaveNone() {
        assertEquals("vnd.youtube.launch://", AppShortcuts.nextAlternative("vnd.youtube://"))
        assertEquals("vnd.youtube://", AppShortcuts.nextAlternative("https://www.youtube.com")) // melingkar
        assertEquals(null, AppShortcuts.nextAlternative("spotify://")) // satu tautan saja
        assertEquals(null, AppShortcuts.nextAlternative("https://contoh.id"))
    }
}

class TouchpadContinuousSwipeTest {
    private val th = 24f

    @Test fun belowThresholdSendsNothingAndKeepsTheDistance() {
        val s = TouchpadGestureModel.steps(10f, 5f, th)
        assertEquals(emptyList<RemoteKey>(), s.keys); assertEquals(10f, s.remainderDx); assertEquals(5f, s.remainderDy)
    }

    @Test fun crossingTheThresholdSendsOneArrowNowAndCarriesTheRemainder() {
        val s = TouchpadGestureModel.steps(30f, 4f, th)
        assertEquals(listOf(RemoteKey.RIGHT), s.keys); assertEquals(6f, s.remainderDx); assertEquals(0f, s.remainderDy) // sumbu minor dikuras saat panah terkirim
    }

    @Test fun smallSideDriftDuringALongHorizontalSwipeNeverBecomesAnUnwantedVerticalArrow() {
        var dx = 0f; var dy = 0f; val sent = ArrayList<RemoteKey>()
        repeat(40) { val r = TouchpadGestureModel.steps(dx + 12f, dy + 2f, th); sent += r.keys; dx = r.remainderDx; dy = r.remainderDy }
        assertTrue(sent.isNotEmpty() && sent.all { it == RemoteKey.RIGHT })
    }

    @Test fun longSwipesSendSeveralButNeverMoreThanTheCapPerEvent() {
        val s = TouchpadGestureModel.steps(0f, -200f, th)
        assertEquals(List(TouchpadGestureModel.MAX_STEPS_PER_EVENT) { RemoteKey.UP }, s.keys)
        // sisa jarak tetap besar: kejadian berikutnya melanjutkan
        assertEquals(-200f + 3 * th, s.remainderDy)
    }

    @Test fun dominantAxisDecidesAndAllFourDirectionsWork() {
        assertEquals(RemoteKey.LEFT, TouchpadGestureModel.steps(-30f, 10f, th).keys.single())
        assertEquals(RemoteKey.DOWN, TouchpadGestureModel.steps(5f, 40f, th).keys.single())
        assertEquals(RemoteKey.UP, TouchpadGestureModel.steps(-5f, -40f, th).keys.single())
        assertEquals(RemoteKey.RIGHT, TouchpadGestureModel.steps(40f, 5f, th).keys.single())
    }
}

