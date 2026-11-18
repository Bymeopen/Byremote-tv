# Keterlacakan PRD → kode → tes
Status: `JVM` = lulus tes unit JVM · `MOCK` = lulus tes terhadap mock · `DEV` = PENDING-DEVICE · `TODO` = belum dikerjakan.

| ID PRD | Modul/berkas | Tes | Status |
|---|---|---|---|
| FR-DISC-003 (hex, kode salah lokal) | core-protocol `PairingSecret`, `PairingClientEngine` | `PairingSecretTest`, `PairingEngineTest` | JVM (verifikasi nyata di TV: DEV, S-01/S-02) |
| FR-DISC-001 (TXT `wp`) | core-protocol `MdnsTxt` | `MdnsTxtTest` | JVM (NsdManager: TODO M2) |
| Q-10 port (konstanta tunggal) | core-protocol `TvPorts` | `MdnsTxtTest.portsAreDefinedOnce` | JVM; nilai nyata DEV |
| FR-KBD-002 (counter IME, mode SNAPSHOT) | core-protocol `RemoteEngine`, `RemoteCommands.text` | `RemoteEngineTest` | JVM; TV nyata DEV (S-03) |
| FR-NET-001 (ping dibalas) | core-protocol `RemoteEngine` | `RemoteEngineTest.pingIsEchoed` | JVM; sesi persisten TODO M2 |
| FR-NET-003 (status volume/power/app) | core-protocol `RemoteEngine` | `RemoteEngineTest` | JVM |
| FR-VOI-001 (chunk suara) | core-protocol `RemoteCommands.voiceChunks` | `RemoteEngineTest` | JVM; audio nyata DEV (S-04) |
| FR-KBD-003 (event show request) | core-protocol `RemoteEvent.ImeShowRequested` | `RemoteEngineTest` | JVM; UI TODO M6 |
| FR-SEC-001 (tanpa pelacak) | `scripts/audit-deps.sh` | diuji manual pada input baik/buruk | skrip teruji; CI TODO |
| FR-IR-004 (provenance) | `scripts/check-ir-provenance.py` | diuji manual pada input baik/buruk | skrip teruji |
| NFR-PRV/§11 izin | `scripts/check-permissions.sh` | diuji dengan dump palsu | skrip teruji; APK nyata TODO |
| Semua FR lain Must/Should | — | — | TODO (lihat PROGRESS.md) |
