package id.byremote.tv.ui

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import id.byremote.tv.controller.ui.NavDirection
import id.byremote.tv.controller.ui.Motion
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import id.byremote.tv.BuildConfig
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.OnboardingModel
import id.byremote.tv.controller.ui.SessionRecovery
import id.byremote.tv.ui.screens.AboutScreen
import id.byremote.tv.ui.screens.InputCenterScreen
import id.byremote.tv.ui.screens.BluetoothGuideScreen
import id.byremote.tv.ui.screens.VendorPairScreen
import id.byremote.tv.ui.screens.ChannelSwitch
import id.byremote.tv.ui.screens.DiscoveryScreen
import id.byremote.tv.ui.screens.HealthScreen
import id.byremote.tv.ui.screens.IdentityChangedDialog
import id.byremote.tv.ui.screens.MicDisclosureDialog
import id.byremote.tv.ui.screens.IrWizardScreen
import id.byremote.tv.ui.screens.KindScreen
import id.byremote.tv.controller.ui.OnboardingStep
import id.byremote.tv.ui.screens.LogScreen
import id.byremote.tv.ui.screens.PairingScreen
import id.byremote.tv.ui.screens.RemoteScreen
import id.byremote.tv.ui.screens.SettingsScreen
import id.byremote.tv.ui.screens.ShortcutsScreen
import id.byremote.tv.ui.screens.TouchpadFullScreen
import id.byremote.tv.ui.screens.TvPickerScreen
import id.byremote.tv.ui.theme.ByremoteTheme
import id.byremote.tv.ui.theme.MotionSpec

private const val ACTION_MESSAGE_MS = 5_000L

/** Akar UI: tema, navigasi (back stack di ViewModel), snackbar alasan/galat, dan dialog identitas TV berubah. */
@Composable
fun AppRoot(vm: AppViewModel, onEvent: (UiEvent) -> Unit) {
    val settings by vm.settings.collectAsState()
    val stack by vm.stack.collectAsState()
    val screen = stack.last()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    val accessibility = androidx.compose.ui.platform.LocalAccessibilityManager.current
    LaunchedEffect(Unit) {
        var shown: kotlinx.coroutines.Job? = null
        vm.events.collect { e ->
            if (e is UiEvent.Message) {
                val text = resources.getString(e.res, *e.args.toTypedArray())
                // Pesan baru menggantikan yang lama (pembatalan menutup Snackbar); pewaktu mulai tepat saat pesan tampil.
                // Short bawaan M3 = 4 dtk, jadi durasi diatur sendiri: 1 dtk, diperpanjang bila pengguna memakai pengaturan waktu aksesibilitas (TalkBack).
                val ms = accessibility?.calculateRecommendedTimeoutMillis(Motion.MESSAGE_MS, containsIcons = false, containsText = true, containsControls = false) ?: Motion.MESSAGE_MS
                shown?.cancel()
                val actionLabel = e.actionRes?.let { resources.getString(it) }
                val showMs = if (actionLabel != null) maxOf(ms, ACTION_MESSAGE_MS) else ms
                shown = launch {
                    kotlinx.coroutines.withTimeoutOrNull(showMs) {
                        val r = snackbar.showSnackbar(text, actionLabel = actionLabel, duration = androidx.compose.material3.SnackbarDuration.Indefinite)
                        if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) e.action?.invoke()
                    }
                }
            } else onEvent(e)
        }
    }
    BackHandler(enabled = stack.size > 1) { vm.goBack() }

    ByremoteTheme(settings) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                // Transisi layar menurut arah tumpukan: maju geser masuk dari kanan, mundur dari kiri, ganti = pudar. ≤200 ms; mengikuti skala animasi sistem.
                AnimatedContent(
                    targetState = ScreenKey(stack.size, screen),
                    transitionSpec = {
                        // Layar masuk: ease-out; layar keluar: ease-in (satu sumber: MotionSpec).
                        val spec = MotionSpec.enter<Float>()
                        val slide = MotionSpec.enter<androidx.compose.ui.unit.IntOffset>()
                        val out = MotionSpec.exit<Float>()
                        val outSlide = MotionSpec.exit<androidx.compose.ui.unit.IntOffset>()
                        when (NavDirection.of(initialState.depth, targetState.depth)) {
                            NavDirection.FORWARD -> (slideInHorizontally(slide) { it / 5 } + fadeIn(spec)) togetherWith (slideOutHorizontally(outSlide) { -it / 8 } + fadeOut(out))
                            NavDirection.BACK -> (slideInHorizontally(slide) { -it / 5 } + fadeIn(spec)) togetherWith (slideOutHorizontally(outSlide) { it / 8 } + fadeOut(out))
                            NavDirection.REPLACE -> fadeIn(spec) togetherWith fadeOut(out)
                        }
                    },
                    label = "screen",
                ) { key -> Routes(vm, key.screen, canGoBack = key.depth > 1) }
                // Di bawah bilah atas (ruang kosong di atas cincin D-pad), bukan di bawah: di bawah pop up menimpa tab panel Ketik/Angka/Media.
                SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 112.dp))
                val changed by vm.identityChanged.collectAsState()
                changed?.let { IdentityChangedDialog(it.name, onRepair = vm::repairIdentity, onDismiss = vm::dismissIdentityChanged) }
                val lost by vm.pairingLost.collectAsState()
                lost?.let { id.byremote.tv.ui.screens.PairingLostDialog(it.name, onRepair = vm::repairPairingLost, onDismiss = vm::dismissPairingLost) }
                val micDisclosure by vm.micDisclosure.collectAsState()
                if (micDisclosure) MicDisclosureDialog(onContinue = vm::confirmMicDisclosure, onDismiss = vm::dismissMicDisclosure)
            }
        }
    }
}

@Composable
private fun Routes(vm: AppViewModel, screen: Screen, canGoBack: Boolean) {
    val settings by vm.settings.collectAsState()
    val nav by vm.nav.collectAsState()
    val ui by vm.remoteUi.collectAsState()
    when (screen) {
        Screen.Remote -> {
            val tvName by vm.tvName.collectAsState()
            val tick by vm.imeRequestTick.collectAsState()
            val phoneKbTick by vm.phoneKeyboardRequestTick.collectAsState()
            val field by vm.networkFieldRequested.collectAsState()
            val shortcuts by vm.shortcuts.collectAsState()
            val hasTv by vm.hasTv.collectAsState()
            // Sesi dinonaktifkan layanan (Putuskan / idle 5 menit) → controller null. Tampilkan keadaan "terputus" dengan tombol sambung ulang, bukan layar kosong.
            val state = SessionRecovery.remoteState(ui, hasTv)
            if (state != null) { val peer by vm.activePeer.collectAsState(); RemoteScreen(tvName, state, settings, nav, field, tick, vm, shortcuts = shortcuts, peer = peer, phoneKeyboardTick = phoneKbTick) }
        }
        Screen.InputCenter -> ui?.let { InputCenterScreen(it, settings, vm, onBack = { vm.goBack() }) }
        Screen.Touchpad -> ui?.let { TouchpadFullScreen(it, settings, vm, onBack = { vm.goBack() }) }
        Screen.Picker -> {
            val rooms by vm.pickerRooms.collectAsState()
            val exportTvs = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(vm::exportTvs) }
            val importTvs = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importTvs) }
            TvPickerScreen(rooms, onSelect = vm::selectTv, onAdd = vm::startAddFlow, onRename = vm::renameTv, onForget = vm::forgetTv, onBack = { vm.goBack() }, onMoveTop = vm::moveTvToTop, onExport = { exportTvs.launch("byremote-tv-daftar.json") }, onImport = { importTvs.launch(arrayOf("application/json", "text/plain", "*/*")) })
        }
        Screen.Kind -> KindScreen(vm.kindCards(), vm.hasIrEmitter(), vm::chooseKind, onBack = if (canGoBack) ({ vm.goBack() }) else null,
            onSettings = { vm.go(Screen.Settings) }, onLog = { vm.go(Screen.Log) }, onAbout = { vm.go(Screen.About) },
            onDemo = { vm.startDemo() })
        Screen.Discovery -> {
            val found by vm.found.collectAsState(); val scanning by vm.scanning.collectAsState(); val timedOut by vm.timedOut.collectAsState(); val probe by vm.probe.collectAsState(); val probePorts by vm.probePorts.collectAsState()
            DiscoveryScreen(found, scanning, vm.ssid(), noWifi = !vm.wifiConnected(), permissionMissing = vm.discoveryPermissionMissing.collectAsState().value, timedOut = timedOut, probe = probe, probePorts = probePorts,
                onPick = vm::pickFound, onGrant = vm::grantDiscoveryPermission, onRetry = vm::startDiscovery, onProbeIp = vm::probeIp, onBluetooth = { vm.btAttachTvId = null; vm.go(Screen.BluetoothGuide) }, onBack = { vm.goBack() },
                irAvailable = vm.hasIrEmitter(), onIr = vm::useIrInstead, step = vm.stepOf(OnboardingStep.DISCOVERY))
        }
        Screen.Pairing -> {
            val p by vm.pairing.collectAsState()
            PairingScreen(p.tvName, p.code, p.error, p.connectionLost, p.busy, vm::pairingKey, vm::pairingBackspace, vm::pairingSubmit, onCancel = { vm.goBack() }, retryable = p.retryable, onRetry = vm::retryPairing, lostCause = p.lostCause)
        }
        Screen.VendorPair -> {
            val ui by vm.vendorPair.collectAsState(); val scan by vm.scan.collectAsState()
            VendorPairScreen(ui, vm::vendorPair, scan = scan, onScan = vm::scanNetwork, onUseGoogleTv = { vm.vendorPairCancel(); vm.kindCards().firstOrNull { it.kind == id.byremote.tv.controller.ui.TvKind.GOOGLE_TV }?.let(vm::chooseKind) }, onBack = { vm.vendorPairCancel(); vm.goBack() }, onUseIr = { vm.vendorPairCancel(); vm.useIrInstead() }, onUseBluetooth = { vm.vendorPairCancel(); vm.btAttachTvId = null; vm.go(Screen.BluetoothGuide) }, step = vm.stepOf(OnboardingStep.VENDOR_PAIR))
        }
        Screen.BluetoothGuide -> {
            val problem by vm.hidProblem.collectAsState()
            // HP didaftarkan sebagai remote HID selama panduan terbuka, supaya TV yang memasangkan langsung terhubung.
            val activity = androidx.compose.ui.platform.LocalContext.current.findActivity()
            // Rotasi layar membongkar komposisi tanpa mengakhiri panduan: jangan membatalkan pemilihan/pairing yang sedang berjalan.
            // Kembali dari Pengaturan Bluetooth sistem (atau dari aplikasi lain): daftar perangkat terpasang disegarkan, bukan basi.
            androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { vm.btRefresh() }
            androidx.compose.runtime.DisposableEffect(Unit) { vm.startBluetoothPairing(); vm.btRefresh(); onDispose { if (activity?.isChangingConfigurations != true) vm.stopBluetoothPairing() } }
            val picker by vm.btPicker.collectAsState()
            val lePeer by vm.lePeer.collectAsState()
            BluetoothGuideScreen(problem, vm::requestDiscoverable, vm::grantBluetooth, vm::connectBluetooth, onBack = { vm.goBack() }, step = vm.stepOf(OnboardingStep.BLUETOOTH_GUIDE), onPickOther = vm::backToKind, picker = picker, onScan = vm::btScan, onPick = vm::btPick, onBtSettings = vm::btOpenSettings, deviceType = settings.btSubclass.takeIf { it in setOf("REMOTE", "KEYBOARD", "COMBO", "TOUCHPAD", "GAMEPAD") } ?: "REMOTE", onDeviceType = { vm.updateSettings(settings.copy(btSubclass = it)) }, onTryLe = if (settings.btTransport != "BLE") vm::tryBluetoothLe else null, onKind = vm::btSetKind, leMode = settings.btTransport == "BLE", lePeer = lePeer)
        }
        Screen.Demo -> {
            val up by vm.demoChannels.collectAsState(); val fail by vm.demoFailSends.collectAsState()
            id.byremote.tv.ui.screens.DemoScreen(up, fail, vm::demoSetChannel, vm::demoSetFailSends, vm::demoImeRequest, { vm.go(Screen.Log) }, onBack = { vm.goBack() })
        }
        Screen.IrWizard -> {
            val wiz by vm.irWizard.collectAsState()
            IrWizardScreen(wiz, vm::irBrand, vm::irSend, vm::irWorked, vm::irNext, vm::irFinish, onBack = { vm.goBack() }, onRestart = vm::irRestart, onAllBrands = vm::irAllBrands, step = vm.stepOf(OnboardingStep.IR_WIZARD))
        }
        Screen.Health -> {
            val rows by vm.health.collectAsState(); val latency by vm.latency.collectAsState(); val running by vm.testRunning.collectAsState()
            LaunchedEffect(Unit) { vm.refreshHealth() }
            HealthScreen(id.byremote.tv.controller.ui.HealthChecks.visible(rows, vm.activeChannelTypes()), latency, running, vm::fix, vm::testConnection, vm::copyReport, onBack = { vm.goBack() })
        }
        Screen.Settings -> {
            val flags by vm.flags.collectAsState()
            SettingsScreen(settings, ChannelType.entries.filter { it != ChannelType.VENDOR_LAN || vm.activeChannelTypes()?.contains(ChannelType.VENDOR_LAN) == true }.map { ChannelSwitch(it, flags.isEnabled(it)) },
                vm::updateSettings, vm::setChannelEnabled, vm::forgetAll, onAbout = { vm.go(Screen.About) }, onLog = { vm.go(Screen.Log) }, onBack = { vm.goBack() },
                onDemo = if (vm.demoEnabled) ({ vm.go(Screen.Demo) }) else null,
                onTvList = vm::openTvPicker, onInputCenter = vm::openInputCenter, onAc = vm::openAcRemote, onSendFile = vm::openSendFile, onShortcuts = vm::openShortcuts, onAdbLog = vm::openAdbLog,
                onBluetoothSettings = { vm.go(Screen.BluetoothSettings) })
        }
        Screen.BluetoothSettings -> id.byremote.tv.ui.screens.BluetoothSettingsScreen(settings, vm::updateSettings, onBluetoothSetup = vm::startBluetoothForActiveTv, onHidSupport = { vm.resetHidSupport(); vm.go(Screen.HidSupport) }, onHidAlwaysOn = vm::setHidAlwaysOn, onBack = { vm.goBack() })
        Screen.HidSupport -> {
            val ui by vm.hidSupport.collectAsState()
            val rootUi by vm.rootUi.collectAsState()
            id.byremote.tv.ui.screens.HidSupportScreen(ui, vm::checkHidSupport, vm::requestHidSupportPermission, vm::btOpenSettings, onBack = { vm.goBack() },
                root = if (vm.rootSupported) rootUi else null, onRootDiagnose = vm::rootDiagnose, onRootEnable = vm::rootEnable, onRootRestore = vm::rootRestore)
        }
        Screen.Log -> {
            var filter by rememberSaveable { androidx.compose.runtime.mutableStateOf(id.byremote.tv.controller.LogLevel.INFO) }
            var category by rememberSaveable { androidx.compose.runtime.mutableStateOf(id.byremote.tv.controller.LogCategory.ALL) }
            var query by rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
            var raw by remember { androidx.compose.runtime.mutableStateOf(emptyList<String>()) }
            // Log hidup: disegarkan berkala selama layar terlihat.
            LaunchedEffect(filter) { while (true) { raw = vm.logLines(filter); kotlinx.coroutines.delay(2_000) } }
            val lines = remember(raw, category, query) { id.byremote.tv.controller.ui.LogView.filter(raw, filter, category, query) }
            LogScreen(id.byremote.tv.controller.ui.LogView.visible(lines), lines.size, filter, { filter = it }, vm::copyReport, vm::shareLog, vm::clearLog, onBack = { vm.goBack() },
                onSave = vm::saveLog, category = category, onCategory = { category = it }, query = query, onQuery = { query = it })
        }
        Screen.Shortcuts -> {
            val shortcuts by vm.shortcuts.collectAsState()
            ShortcutsScreen(shortcuts, vm::saveShortcut, vm::deleteShortcut, vm::resetShortcuts, onBack = { vm.goBack() }, onMove = vm::moveShortcut)
        }
        Screen.SendFile -> {
            val sharing by vm.fileShareActive.collectAsState()
            val pickWifi = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::sendFileWifi) }
            val pickBt = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::sendFileBluetooth) }
            id.byremote.tv.ui.screens.SendFileScreen(sharing, onPickWifi = { pickWifi.launch(arrayOf("*/*")) }, onPickBluetooth = { pickBt.launch(arrayOf("*/*")) }, onStop = vm::stopFileShare, onBack = { vm.goBack() })
        }
        Screen.AdbLog -> {
            val adb by vm.adbUi.collectAsState()
            id.byremote.tv.ui.screens.AdbLogScreen(adb, onHost = vm::adbHost, onFetch = vm::adbFetch, onFilter = vm::adbFilter, onShare = vm::adbShare, onBack = { vm.goBack() })
        }
        Screen.AcRemote -> {
            val ac by vm.acUi.collectAsState()
            id.byremote.tv.ui.screens.AcRemoteScreen(ac, id.byremote.tv.ui.screens.AcActions(
                onPickBrand = vm::acPickBrand, onToggleScan = vm::acToggleScan, onSendTrial = vm::acSendTrial, onStep = vm::acStep, onWorked = vm::acWorked, onBrands = vm::acBackToBrands,
                onMode = vm::acMode, onFan = vm::acFan, onTemp = vm::acTemp, onSendState = vm::acSendState, onOff = vm::acOff, onReset = vm::acReset), onBack = { vm.goBack() })
        }
        Screen.About -> AboutScreen("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", onBack = { vm.goBack() })
    }
}

/** Kunci transisi: layar + kedalaman tumpukan (kedalaman menentukan arah geser). */
private data class ScreenKey(val depth: Int, val screen: Screen)

/** Activity di balik konteks Compose (konteks bisa dibungkus ContextWrapper); null bila tidak ada. */
private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
