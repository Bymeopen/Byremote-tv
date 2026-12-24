# Keterlacakan PRD → kode → tes
Status: `JVM` = lulus tes unit JVM · `MOCK` = lulus tes terhadap mock · `DEV` = PENDING-DEVICE · `TODO` = belum dikerjakan.

| ID PRD | Modul/berkas | Tes | Status |
|---|---|---|---|
| FR-DISC-003 (hex, kode salah lokal) | core-protocol `PairingSecret`, `PairingClientEngine` | `PairingSecretTest`, `PairingEngineTest` | JVM (verifikasi nyata di TV: DEV, S-01/S-02) |
| FR-DISC-001 (TXT `wp`) | core-protocol `MdnsTxt` | `MdnsTxtTest` | JVM; NsdManager ada di app (`NsdDiscovery`, belum teruji: DEV) |
| Q-10 port (konstanta tunggal) | core-protocol `TvPorts` | `MdnsTxtTest.portsAreDefinedOnce` | JVM; nilai nyata DEV |
| FR-KBD-002 (counter IME, mode SNAPSHOT) | core-protocol `RemoteEngine`, `RemoteCommands.text` | `RemoteEngineTest` | JVM; TV nyata DEV (S-03) |
| FR-NET-001 (ping dibalas) | core-protocol `RemoteEngine` | `RemoteEngineTest.pingIsEchoed` | JVM + MOCK (`ControlSession`); perangkat DEV |
| FR-NET-003 (status volume/power/app) | core-protocol `RemoteEngine` | `RemoteEngineTest` | JVM |
| FR-VOI-001 (chunk suara) | core-protocol `RemoteCommands.voiceChunks` | `RemoteEngineTest` | JVM; audio nyata DEV (S-04) |
| FR-KBD-003 (event show request) | core-protocol `RemoteEvent.ImeShowRequested` | `RemoteEngineTest` | JVM + UI (M6) |
| FR-SEC-001 (tanpa pelacak) | `scripts/audit-deps.sh` | diuji manual pada input baik/buruk | skrip teruji; di CI (`audit-deps.sh`) |
| FR-IR-004 (provenance) | `scripts/check-ir-provenance.py` | diuji manual pada input baik/buruk | skrip teruji |
| NFR-PRV/§11 izin | `scripts/check-permissions.sh` | diuji dengan dump palsu | skrip teruji; APK rilis nyata dicek di `audit-release.sh` |
| FR-DISC-002 (probe 6466→6467→6465, 5555 jujur) | driver-atv `RemoteServiceProbe`, `TcpProbe` | `DiscoveryTest` | JVM |
| FR-DISC-001 (dedup) | driver-atv `DiscoveryResults` | `DiscoveryTest` | JVM; `NsdDiscovery` + multicast lock hanya terkompilasi (DEV) |
| FR-DISC-003 (pairing nyata) | driver-atv `PairingSession` | `PairingSessionTest` (mock TLS) | MOCK; TV nyata DEV (S-01) |
| FR-NET-001 (sesi persisten) | driver-atv `ControlSession` | `ControlSessionTest` | MOCK; soak DEV (S-12) |
| FR-NET-002 (keyup di `finally`) | driver-atv `ControlSession.holdKey` | `ControlSessionTest` (+mutasi) | MOCK |
| FR-NET-006 (backoff, reset) | driver-atv `BackoffPolicy`, `Reconnector` | `ReconnectTest` (waktu virtual) | JVM; rangkaian IP-lalu-discovery ada di `TvSessionManager` tetapi tidak teruji (glue, DEV) |
| FR-SEC-002 (TOFU, tolak sertifikat berubah) | driver-atv `PinningTrustManager` | `TlsTest`, `ControlSessionTest`, `PairingSessionTest` (+mutasi) | MOCK; DEV (S-10) |
| FR-PWR-001 (power cerdas) | driver-atv `ControlSession.wake` | `ControlSessionTest` | MOCK |
| FR-PWR-002 (wake 6465, eksperimental) | driver-atv `WakePortClient` | `WakePortTest` | MOCK; isi pesan 6465 [Belum diverifikasi], DEV (S-11) |
| FR-VOI-001 (suara) | driver-atv `ControlSession.startVoice` | `ControlSessionTest` | MOCK; audio DEV (S-04) |
| FR-IR-002 (transmit di thread latar, <2 s, tekan-tahan) | driver-ir `IrSender`, `IrEncoder` | `IrSenderTest`, `IrEncoderRealDataTest` (+mutasi) | JVM; pengiriman fisik DEV (S-15) |
| FR-IR-003 (wizard coba kode) | driver-ir `CodeTrialWizard`, `IrCandidates` | `CodeTrialWizardTest` | JVM + UI (M6) |
| FR-IR-004 (DB offline + provenance) | `ir-db/`, `scripts/import-flipper-irdb.py`, `check-ir-provenance.py` | `FlipperIrParserTest.everyShippedIrFileParsesCleanlyAndEncodes` | JVM; ADR 0003 |
| FR-IR-005 (impor `.ir`, protokol tak dikenal ditolak) | driver-ir `FlipperIrParser`, `IrEncoder` | `FlipperIrParserTest`, `IrEncoderRealDataTest` | JVM; tidak ada UI impor berkas (parser hanya membaca aset APK; FR-IR-005 sebagian) |
| FR-IR-001 (deteksi emitter) | driver-ir `IrTransmitter.hasEmitter`; adaptor TODO M5 | `IrSenderTest.noEmitterSendsNothing` | sebagian; adaptor `IrTransmitterAdapter` hanya terkompilasi (DEV) |
| FR-BT-001 (state machine, callback basi, 15 s) | driver-bthid `BtHidManager` | `BtHidManagerTest` (+mutasi) | JVM; DEV (S-05) |
| FR-BT-002 (re-register otomatis) | `BtHidManager` | `BtHidManagerTest` | JVM; butuh FGS (M5); DEV (S-05, H-09) |
| FR-BT-003 (reconnect, backoff ≥2 s, menyerah) | `BtHidManager` | `BtHidManagerTest` | JVM; ADR 0004; DEV (S-07, S-08) |
| FR-BT-004 (konflik registerApp) | `BtHidManager` | `BtHidManagerTest` | JVM; DEV (S-05) |
| FR-BT-005 (profil tidak tersedia 5 s, pulih terlambat) | `BtHidManager` | `BtHidManagerTest` | JVM; DEV (S-06) |
| FR-BT-006 (descriptor, Consumer-only) | `HidDescriptors` | `HidDescriptorsTest` | JVM; DEV |
| FR-BT-007 (ASCII/US, non-ASCII dibuang) | `HidKeyboardText`, `HidInput` | `HidKeyboardTextTest`, `HidInputTest` | JVM |
| FR-BT-008 (HOGP) | — | — | Tidak-dikerjakan (v2, PRD) |
| FR-TP-002 (mouse HID relatif, bagian driver) | `HidInput.moveMouse` | `HidInputTest` | JVM + UI (M6) |
| FR-FB-001/002 (prioritas, histeresis, transparansi) | controller `RemoteController` | `RemoteControllerTest` (+mutasi) | JVM |
| FR-SET-002 (kill switch, eksperimental mati) | controller `DriverFlags` | `RemoteControllerTest` | JVM + UI (M6) |
| FR-SET-004 (Lupakan TV) | controller `ForgetTv`; `AndroidCredentialStore` | `ForgetTvTest` (fake); Keystore nyata DEV | JVM/DEV |
| FR-SEC-001 (redaksi log) | controller `DiagLog` | `DiagLogTest` (+mutasi, regresi IPv6) | JVM |
| FR-ROOM-001/002 (Ruang>TV>Saluran, TV terakhir) | data `AppDatabase` | `AppDatabaseTest` (Robolectric) | JVM (Robolectric) |
| FR-SVC-001 (FGS connectedDevice, tanpa crash bila ditolak) | app `ConnectionService` | lint + kompilasi; perilaku DEV | DEV (S-12, S-14) |
| FR-QS-001 (notifikasi + kontrol; deviasi: aksi Vol±/Play mati default, "Putuskan" selalu ada, ADR 0006) | app `ConnectionService` | kompilasi; `SettingsModelTest`; DEV | DEV |
| FR-QS-002 (tile) | app `RemoteTileService` | kompilasi; DEV | DEV |
| FR-IR-001 (deteksi emitter) | app `IrTransmitterAdapter` | kompilasi; DEV (S-15) | DEV |
| FR-DISC-001 (NSD + multicast lock ≤30 s) | app `NsdDiscovery` | kompilasi; DEV (S-01) | DEV |
| FR-NET-006 (IP terakhir lalu discovery) | app `TvSessionManager` | kompilasi; DEV (S-10) | DEV |
| FR-SET-003 (izin jaringan lokal/picker Android 17) | — | — | **Tidak dikerjakan**: hanya `targetSdk=36` yang menahan; alur izin belum ada |
| FR-PWR-002 (wake 6465, eksperimental) | driver-atv `WakePortClient` | `WakePortTest` | Pustaka saja. **Tidak terhubung ke aplikasi**; sakelar Pengaturan disembunyikan karena isi pesan 6465 belum terverifikasi (S-xx) |
| FR-HLT-001 butir Autostart + deep link pabrikan | — | — | **Tidak dikerjakan** |
| FR-KBD-005 (mode IR angka saja berlabel) | — | — | **Sebagian**: panel Angka ada, label khusus tidak |
| FR-VOI (suara Remote v2) | driver-atv `ControlSession.forApp` | `ControlSessionTest.theAppsSessionFactoryNegotiatesVoice` | MOCK; sebelumnya tidak pernah dinegosiasikan (diperbaiki); TV nyata DEV |
| FR-NET-002 (keyup selalu terkirim) | driver-atv `ControlSession.holdKey` | `cancellingWhileHeldStillSendsKeyUp`, `cancellationRightAfterStartLongWasDeliveredStillSendsKeyUp` | MOCK |
| FR-BT-003 (backoff 2-4-8 s setelah putus; menyerah pada kegagalan ke-3) | driver-bthid `BtHidManager` | `afterADropRetriesWaitTwoFourEightSecondsThenGiveUp`, `threeConsecutiveFailures...` | JVM (waktu virtual); TV nyata DEV (S-07) |
| FR-BT-002 (re-register + proxy hilang) | driver-bthid `BtHidManager` | `lostProxyAfterAReRegisterStillRebinds` | JVM; adaptor DEV |
| FR-SET-001 kontras tinggi | controller `PaletteHc`, `paletteFor`; app `Theme` | `highContrastSchemesMeetAaaForText`, `highContrastSwitchSelectsTheHighContrastPalette` | JVM/Robolectric |
| FR-TP-001/002 (touchpad penuh, mouse HID) | app `RemoteScreen` (tombol layar penuh), `TouchpadFullScreen` | `touchpadModeOffersTheFullScreenButtonAndItOpensIt` | Robolectric; mouse HID di TV DEV |
| NFR-A11Y (mikrofon untuk TalkBack, tata letak gulir) | app `KeyButton.a11yOnClick`, `RemoteScreen` | `micSemanticClickTogglesWhileTouchStaysPushToTalk`, `onAShortLandscapeScreenEveryControlIsReachableByScrolling` | Robolectric; TalkBack nyata DEV (S-16) |
| FR-KBD-001/003 (panel papan ketik) | controller `KeyboardSheetModel`; app `KeyboardSheet` | `KeyboardSheetModelTest`, `RemoteScreenTest` | JVM/Robolectric; IME nyata DEV |
| FR-TP (touchpad penuh) | controller `TouchpadGestureModel`; app `TouchpadSurface` | `TouchpadGestureModelTest`, `SecondaryScreensTest` | JVM/Robolectric; DEV |
| FR-ONB (onboarding) | controller `OnboardingModel`; app `Onboarding` | `OnboardingModelTest` | JVM |
| FR-HLT (kesehatan) | controller `HealthChecks` | `HealthChecksTest` | JVM + `TvPresence` (DiscoveryTest); mDNS nyata DEV |
| FR-SET (pengaturan, default keputusan pemilik) | controller `Settings`; app `Secondary` | `SettingsModelTest`, `SecondaryScreensTest` | JVM/Robolectric |
| Power ditahan 0,5 dtk (ADR 0006) | controller `PowerHoldModel`; app `PowerHoldButton` | `PowerHoldModelTest`, `PowerHoldTest` | JVM/Robolectric |
| Log sistem (ADR 0007; PRD §15) | controller `DiagLog`, `LogFile`, `SystemReport`, `CrashFormat`, `LogView`; app `AppLog`, `LogScreen`, `ByremoteApp` | `LogLevelTest`, `LogFileTest`, `SystemReportTest`, `CrashFormatTest`, `LogViewTest`, `AppLogTest`, `SecondaryScreensTest` | JVM/Robolectric; berkas dan berbagi di perangkat nyata DEV |
| FR-NET-004 (pintasan aplikasi dapat disunting; deviasi: galat "tidak terpasang" tampil di TV, tidak ada balasan protokol) | controller `AppShortcuts`; app `ShortcutsScreen`, `SettingsStore` | `AppShortcutsTest`, `SettingsStoreTest`, `SecondaryScreensTest`, `RemoteScreenTest` | JVM/Robolectric; perilaku TV S-03 DEV |
| FR-DISC-001 (dedup per nama instance + IP) | driver-atv `DiscoveryResults` | `DiscoveryTest` | JVM; sidik jari DEV |
| FR-HLT baris "TV ditemukan" | driver-atv `TvPresence`; app `computeHealth` | `DiscoveryTest` | JVM; mDNS nyata DEV |
| FR-BT-007 (peringatan karakter non-ASCII) | driver-bthid `HidKeyboardText.unsupported`; app `KeyboardSheet` | `HidKeyboardTextTest`, `RemoteScreenTest` | JVM/Robolectric |
| FR-SEC-001 (tanpa pelacak; log tanpa rahasia) | controller `DiagLog`; `scripts/audit-deps.sh`, `check-log-events.py` | `DiagLogTest`, `DiagLogLeakPropertyTest` | JVM; audit di `docs/audit-v1.md` |
| Izin INTERNET hanya untuk soket LAN (PRD §11) | core-protocol `LanAddress`; driver-atv `TlsConnector`, `TcpProbe` | `LanAddressTest`, `TlsTest` | JVM; tinjauan kode di audit §8 |
| NFR-SIZE-01 (ukuran APK) | `scripts/check-apk-size.sh`, `apk-size-baseline.txt` | skrip: `test-scripts.sh` | batas 15 MB diputuskan pemilik (24 Des 2026) |
| Backup dikecualikan (PRD §11) | `data_extraction_rules.xml`, `backup_rules.xml`; `check-manifest.py` | skrip + mutasi nyata | perilaku di perangkat DEV |
| FR-ONB-001 (≤3 langkah) | controller `OnboardingModel.totalSteps`; app `KindScreen`, `PairingScreen` | `stepCountMatchesThePathLengthAndNeverExceedsThree`, `firstCardIsPreselectedAndTheStepIndicatorFollowsTheSelectedPath` | JVM/Robolectric; alur nyata DEV |
| Gerak ≤200 ms (PRD §10.1) | controller `Motion`, `NavDirection`; app komponen | `touchTargetsAndMotionFollowThePrd`, `navigationDirectionFollowsStackDepth` | Batas teruji; kelancaran di perangkat DEV |


## UI/UX v2 (docs/PRD-UIUX-v2.md)

| ID | Modul/berkas | Tes | Status |
|---|---|---|---|
| UXR-101..114 | `controller/.../ui/DesignTokens.kt`, `app/.../ui/theme/Theme.kt`, `ui/components/{Components,Tactile,Dpad}.kt` | `TactileTokensTest`, `DesignTokensTest`, `RemoteScreenTest`, `UxPolishTest` | JVM/Robolectric; perangkat: DEV |
| UXR-120..136 | `DiscoveryPermissions`, `HealthChecks`, `OnboardingModel.stepOf`, `EnvDedup`, layar Onboarding/Secondary/Log/Shortcuts | `DiscoveryPermissionsTest`, `HealthVisibleTest`, `OnboardingStepTest`, `EnvDedupTest`, `UxPolishTest`, `SecondaryScreensTest` | JVM/Robolectric; 127 sebagian (ADR 0010) |

## Pembaruan jaringan, suara, dan HID (ADR 0014-0016)

| ID | Modul/berkas | Tes | Status |
|---|---|---|---|
| FR-NET-007 (ikat Wi-Fi, keepalive) | app `WifiBinding`; driver-atv `TlsConnector.socketBinder` | `WifiBindingTest` (hanya `sameSubnetV4`), `TlsTest` (errno) | JVM; `bindSocket` dan opsi soket DEV |
| FR-NET-007 (deteksi diam 10 dtk) | driver-atv `ControlSession.IDLE_TIMEOUT_MS` | tidak ada tes khusus yang ditemukan untuk nilai 10 dtk | konstanta saja; putus palsu di TV nyata DEV |
| FR-NET-006/007 (`maxWaitMs`, `nudge`) | driver-atv `Reconnector`; app `TvSessionManager`, `AppContainer` | `ReconnectTest.maxWaitCapsTheBackoffWhileTheScreenIsVisible`, `nudgeCutsTheCurrentWaitShort` | JVM (waktu virtual); pemicu `nudgeReconnect` tanpa tes (glue), DEV |
| Uji koneksi (kesimpulan) | controller `ConnectionDiagnosis`; app `AppViewModel.testConnection` | `ConnectionDiagnosisTest` | JVM; pengukuran di jaringan nyata DEV |
| FR-VOI-004 (suara) | app `AppViewModel.streamToTv`, `startSpeechToText` | tidak ada tes khusus yang dicatat di sini | DEV; audio, ekor hening, kunci mikrofon belum terbukti di TV |
| FR-KBD-004 (antrean tombol, kisi PIN) | controller `PinGrid`; app `AppViewModel.pressQueue`, `pressGrid`, `KeyboardSheet` | `PinGridTest` | JVM untuk perencana; antrean dan panel Angka tanpa tes yang diverifikasi, DEV |
| FR-BT-009 (opsi HID) | controller `SettingsModel`; app `HidPlatformAdapter`, `SettingsStore` | `SettingsStoreTest` (simpan/muat `btSubclass`, `voicePhone`) | JVM; efek di TV DEV |
| Skema tautan berbahaya diblokir | controller `AppShortcuts.BLOCKED_SCHEMES` | `UiModelsTest` (kasus javascript, intent, file, content, data) | JVM |
