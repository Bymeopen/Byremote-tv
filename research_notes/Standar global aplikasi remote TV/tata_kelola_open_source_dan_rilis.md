# Tata kelola open source, lisensi, distribusi, dan rilis untuk Byremote TV (per 27 Nov 2026)

Label: [V] terverifikasi dari halaman primer yang dibaca sesi ini; [K] kesimpulan/inferensi saya; [TV] tidak terverifikasi. Nomor kriteria tidak dikarang: hanya ID kriteria yang tampil di halaman resmi yang disebut.

## 1. Kriteria OpenSSF Best Practices (passing) dan Scorecard yang paling mudah dan bernilai tinggi

### Takeaway
Badge Best Practices level passing sebagian besar dipenuhi dengan dokumen dan CI yang sudah dimiliki proyek (lisensi, tes, rilis bernomor, SECURITY.md); celah utamanya biasanya analisis statis, kebijakan penambahan tes, dan bukti respons laporan. Pada Scorecard, hasil terbesar per usaha: Token-Permissions, Pinned-Dependencies, Dependency-Update-Tool, Security-Policy, SAST, Signed-Releases/provenance, SBOM, Branch-Protection.

### Cited Findings
- Daftar resmi check Scorecard beserta tingkat risiko: Dangerous-Workflow dan Webhooks (Critical); Binary-Artifacts, Branch-Protection, Code-Review, Dependency-Update-Tool, Maintained, Signed-Releases, Token-Permissions, Vulnerabilities (High); Fuzzing, Packaging, Pinned-Dependencies, SAST, SBOM, Security-Policy (Medium); CI-Tests, CII-Best-Practices, Contributors, License (Low) [V] — [Scorecard checks](https://github.com/ossf/scorecard/blob/main/docs/checks.md)
- Binary-Artifacts: tidak ada executable biner hasil generate di repo (penting: gradle-wrapper.jar, .so, APK ter-commit akan terhitung/perlu dicek) [V untuk aturan umum] — sumber sama
- Signed-Releases: artefak rilis ditandatangani, file provenance memberi skor tertinggi [V] — sumber sama
- CII-Best-Practices check memberi skor bila memiliki badge passing/silver/gold [V] — sumber sama
- Kriteria passing (ID resmi) yang relevan, MUST: description_good, interact, contribution, floss_license, license_location, documentation_basics, documentation_interface, sites_https, discussion, maintained, repo_public, repo_track, repo_interim, version_unique, release_notes, release_notes_vulns, report_process, report_responses, report_archive, vulnerability_report_process, vulnerability_report_private (bila ada pelaporan privat), vulnerability_report_response (respons awal <=14 hari), build, test, test_policy, tests_are_added, warnings, warnings_fixed, know_secure_design, know_common_errors, delivery_mitm, delivery_unsigned, vulnerabilities_fixed_60_days, no_leaked_credentials, static_analysis, static_analysis_fixed, dynamic_analysis_fixed [V] — [Kriteria](https://www.bestpractices.dev/en/criteria/0)
- SUGGESTED/SHOULD yang murah: version_semver, version_tags, test_continuous_integration, static_analysis_common_vulnerabilities, report_tracker, build_floss_tools, floss_license_osi [V] — sumber sama
- Kriteria crypto_* bisa N/A bila proyek tidak menerapkan kripto sendiri (ada kolom N/A di halaman), tetapi Byremote memakai TLS/pairing ATV: [K] jelaskan memakai pustaka standar (crypto_call) dan jangan menulis kripto sendiri.
- Kriteria silver (ID resmi): governance, roles_responsibilities, code_of_conduct, dco, build_repeatable (build bit-identik), signed_releases (terdokumentasi cara verifikasi, kunci privat tidak di situs distribusi), bus_factor (>=2), assurance_case, hardening [V] — [Kriteria level 1](https://www.bestpractices.dev/en/criteria/1)
- Silver "bus factor 2" sulit untuk proyek pemilik tunggal [K]. Level gold tidak saya baca: [TV].
- Rekomendasi hardening GitHub Actions: pin action ke SHA commit penuh (pastikan SHA dari repo asli, bukan fork); GITHUB_TOKEN default read-only dan naikkan per job; hindari script injection dengan menaruh ekspresi tak tepercaya (mis. judul PR) ke variabel lingkungan perantara; taruh .github/workflows di CODEOWNERS [V] — [GitHub Actions hardening](https://docs.github.com/en/actions/security-for-github-actions/security-guides/security-hardening-for-github-actions)
- Pelaporan kerentanan privat GitHub: dinyalakan oleh owner/admin repo publik; pelapor memakai tombol "Report a vulnerability" di tab Security; formulir meminta ringkasan, detail, PoC, dampak; batas default repo 10 laporan/24 jam [V] — [Dokumen GitHub](https://docs.github.com/en/code-security/security-advisories/guidance-on-reporting-and-writing-information-about-vulnerabilities/privately-reporting-a-security-vulnerability)

### Inferences
- [K] Urutan kerja berbiaya rendah: (1) `permissions: contents: read` tingkat workflow; (2) pin semua action ke SHA + Dependabot untuk `github-actions` dan `gradle`; (3) SECURITY.md dengan kontak + aktifkan private vulnerability reporting; (4) CodeQL (Kotlin/Java) atau lint/detekt sebagai bukti static_analysis; (5) branch protection + CODEOWNERS (termasuk workflows); (6) git tag SemVer + release notes; (7) daftar badge passing di bestpractices.dev.
- [K] Code-Review dan Contributors (Scorecard) akan rendah pada proyek pemilik tunggal; terima skor itu, jangan memalsukan reviu.
- [K] Skrip audit kustom (izin, manifest, pola terlarang) dapat dijadikan bukti `warnings`/`static_analysis` hanya jika dijelaskan; bukan pengganti alat analisis statis umum.

### Gaps
- Kriteria gold, dan apakah template issue/PR, CODEOWNERS, DCO diwajibkan di passing: DCO ada di silver; CONTRIBUTING tidak ditemukan sebagai ID tersendiri di passing (inti: contribution, contribution_requirements). Skor Scorecard aktual repo: tidak dihitung (repo belum publik).
- Cakupan dan perilaku pasti skoring tiap check (tier Branch-Protection): [TV] hanya tabel ringkas dibaca.

## 2. Persyaratan teknis F-Droid yang bisa bertabrakan dan cara memeriksa lebih awal

### Takeaway
Apache-2.0 diterima, tetapi F-Droid menolak SDK pelacak/proprietary (Firebase, Play Services, Crashlytics), toolchain non-FLOSS, dan biner prebuilt di luar sumber yang disetujui; build harus bisa dibangun ulang dari sumber. Periksa dengan menjalankan `fdroid build`/scanner lokal dan memeriksa grafik dependensi Gradle sebelum mengajukan.

### Cited Findings
- App harus FLOSS (contoh GPL/Apache); aset seni dan font perlu lisensi valid; F-Droid memeriksa sumber dan membangunnya sendiri [V] — [Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/)
- Pelacakan, iklan, analitik dilarang; Google Play Services, Firebase, Crashlytics disebut "strictly forbidden"; JDK Oracle (alat build proprietary) dilarang; biner prebuilt hanya dari sumber disetujui (Debian main, Maven repo tertentu, SDK Android) dan harus berlisensi bebas; app tidak boleh mengunduh executable tanpa persetujuan opt-in [V] — sumber sama
- Anti-Features resmi yang relevan: NonFreeNet ("Non-Free Network Services"), NonFreeDep, NonFreeAssets (mis. CC NC/ND), Tracking (tidak berlaku bila opt-in dengan persetujuan), TetheredNet, KnownVuln, Ads, NSFW tidak dibaca. Wajib diungkap; anti-feature tak diungkap menyebabkan penolakan [V] — [Anti-Features](https://f-droid.org/docs/Anti-Features/) dan Inclusion Policy
- Build metadata: `scanignore`/`scandelete` (perlu alasan kuat di MR), `gradle` (flavor), `prebuild`, `AllowedAPKSigningKeys` (SHA-256 lowercase sertifikat), `AutoUpdateMode`, `UpdateCheckMode` (Tags/RepoManifest/HTTP), `Binaries` [V] — [Build Metadata Reference](https://f-droid.org/docs/Build_Metadata_Reference/)
- Reproducible builds: F-Droid menyalin tanda tangan pengembang ke APK tak bertanda tangan hasil build sendiri dan memverifikasi; dengan upstream-signed hanya APK developer yang diterbitkan jika identik; sumber nondeterminisme: timestamp, path build, urutan ZIP, strip native, PNG crunching, R8, jumlah CPU; versi build-tools/JDK harus sama; library NDK perlu dukungan page 16 KB [V] — [Reproducible Builds](https://f-droid.org/docs/Reproducible_Builds/)
- Metadata fastlane: lokasi `fastlane/metadata/<locale>/` (atau per flavor) [V, hanya path]; isi/format gambar [TV].

### Inferences
- [K] Pemeriksaan dini: (a) `./gradlew :app:dependencies` + cek semua koordinat Maven berasal dari Google Maven/Maven Central (diizinkan F-Droid? Google Maven/ AndroidX umumnya dipakai, tetapi ketentuan persisnya [TV]); (b) pastikan tidak ada `com.google.android.gms`, `firebase`, `play-services`; (c) tolak plugin Gradle yang mengunduh biner proprietary; (d) lakukan build dua kali di dua mesin/path dan bandingkan dengan `diffoscope`/`apksigcopier`; (e) matikan `dependenciesInfo` (proyek sudah punya tugas "dependenciesInfo" sebelumnya) karena blok info dependensi berterkenik terenkripsi bertentangan dengan reproducibility [TV untuk bagian F-Droid; halaman tidak membahas].
- [K] Jika data IR (Flipper-IRDB/irdb) disertakan sebagai aset, F-Droid bisa menandai NonFreeAssets bila lisensi tidak bebas; CC0 aman, "irdb bersyarat" harus dipastikan.
- [K] Fitur jaringan lokal ke TV bukan layanan proprietary; kemungkinan tanpa NonFreeNet. Jika ada cloud suara/asisten Google di jalur suara: berpotensi NonFreeNet/NonFreeDep [TV].

### Gaps
- Kebijakan Google Maven/AndroidX di F-Droid dan perilaku scanner terhadap `META-INF/services` atau blob: tidak dibaca.
- Kriteria inklusi IzzyOnDroid: README repo GitLab diarsipkan dan merujuk wiki; kriteria [TV] — [IzzyOnDroid README](https://gitlab.com/IzzyOnDroid/repo/-/blob/master/README.md)

## 3. Praktik rilis yang menjaga kepercayaan (checksum, tanda tangan, provenance, changelog, verifikasi)

### Takeaway
Gabungkan: tag SemVer + CHANGELOG Keep a Changelog, APK ditandatangani kunci rilis pemilik, SHA-256 dan tanda tangan terpisah (PGP/minisign) di Release, attestasi provenance GitHub (diverifikasi dengan `gh attestation verify`), serta SBOM CycloneDX/SPDX; dokumentasikan fingerprint sertifikat APK untuk `apksigner verify`.

### Cited Findings
- Keep a Changelog 1.1.0: untuk manusia; tipe perubahan Added/Changed/Deprecated/Removed/Fixed/Security; bagian Unreleased; tanggal ISO 8601; tandai `[YANKED]`; nyatakan mengikuti SemVer [V] — [keepachangelog.com](https://keepachangelog.com/en/1.1.0/)
- Attestasi provenance GitHub: langkah setelah build dengan `subject-path`; izin `id-token: write`, `contents: read`, `attestations: write`; verifikasi `gh attestation verify PATH -R ORG/REPO`; dapat melampirkan SBOM via `sbom-path`; halaman memakai `actions/attest@v4` dan tidak menyatakan level SLSA [V] — [Artifact attestations](https://docs.github.com/en/actions/security-for-github-actions/using-artifact-attestations/using-artifact-attestations-to-establish-provenance-for-builds)
- SLSA v1.0 Build L1 (provenance ada), L2 (platform build terhosting, provenance bertanda tangan), L3 (build terisolasi, kunci tanda tangan tak dapat diakses langkah build pengguna) [V] — [SLSA levels](https://slsa.dev/spec/v1.0/levels)
- Obtainium: melacak rilis dari halaman rilis (termasuk GitHub), menampilkan hash sertifikat penanda tangan dan kunci PGP untuk verifikasi hash APK milik mereka sendiri [V]; detail developer (penamaan APK, pre-release) ada di wiki mereka, tidak dibaca [TV] — [Obtainium](https://github.com/ImranR98/Obtainium)
- Rilis harus punya release notes manusiawi dan nomor versi unik (kriteria passing) [V] — [Kriteria](https://www.bestpractices.dev/en/criteria/0)
- Play: staged rollout hanya untuk update; persentase tidak naik otomatis; bisa halt/resume [V] — [Play Help](https://support.google.com/googleplay/android-developer/answer/6346149). Akun pengembang personal baru (dibuat setelah 13 Nov 2023) perlu >=12 penguji opt-in selama 14 hari berturut sebelum akses produksi [V] — [Play Help](https://support.google.com/googleplay/android-developer/answer/14151465)

### Inferences
- [K] Provenance GitHub untuk build di runner terhosting kira-kira setara SLSA L2-L3 menurut dokumen GitHub lain; halaman ini tidak menyatakan level, jadi jangan klaim level tertentu tanpa verifikasi.
- [K] Pengguna memverifikasi APK: (1) `sha256sum -c SHA256SUMS`; (2) `apksigner verify --print-certs app.apk` dan bandingkan SHA-256 sertifikat dengan nilai di README/SECURITY; (3) `gh attestation verify`; (4) opsional verifikasi tanda tangan pada file checksum. Satu kunci yang sama harus dipakai di GitHub, Play (App Signing berbeda!) dan F-Droid agar update lintas kanal tidak gagal: [TV, perlu keputusan kunci; F-Droid mendukung AllowedAPKSigningKeys].
- [K] CHANGELOG sudah ada; sinkronkan release notes GitHub dari bagian versi, dan catat Deprecated/Removed untuk kebijakan versi Android.

### Gaps
- Format signature file (minisign vs GPG) dan SBOM CycloneDX: spesifikasi tidak diambil; hanya Scorecard menyebut SBOM sebagai artefak rilis [V sumber pada bagian 1].
- Persyaratan Play terbaru (target API level, data safety) per 2026: tidak diverifikasi [TV]. Tabel API Android: Android 17 = API 37, Android 16 = API 36 [V] — [uses-sdk](https://developer.android.com/guide/topics/manifest/uses-sdk-element)

## 4. Lisensi dan kepatuhan (REUSE, SPDX, kompatibilitas)

### Cited Findings
- REUSE 3.3: tiap file memiliki `SPDX-License-Identifier` (ekspresi SPDX valid) dan notice hak cipta (`SPDX-FileCopyrightText`); teks lisensi di `LICENSES/<id>.txt`, tanpa file lain/tak terpakai; `REUSE.toml` (version = 1, `[[annotations]]`) menggantikan `.reuse/dep5` yang deprecated, jangan pakai keduanya; file biner memakai `.license` pendamping atau REUSE.toml [V] — [REUSE 3.3](https://reuse.software/spec-3.3/)
- Apache-2.0 kompatibel satu arah dengan GPLv3 (kode Apache boleh masuk proyek GPLv3, tidak sebaliknya); FSF tidak menganggap Apache-2.0 kompatibel dengan GPLv2 [V] — [ASF](https://www.apache.org/licenses/GPL-compatibility.html)
- Flipper-IRDB: lisensi CC0-1.0; kontribusi disetujui di bawah CC0; commit sebelum 2319685 tidak tercakup [V] — [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB)

### Inferences
- [K] CC0 dapat digabung ke proyek Apache-2.0 dan didaftar di NOTICE/REUSE sebagai `CC0-1.0` untuk direktori data. Karena commit lama tak tercakup, ambil snapshot dari commit setelah 2319685 dan catat hash commit.
- [K] Menautkan pustaka GPL ke APK berarti APK turunan wajib GPL: hindari GPL (terutama GPLv2) sebagai dependensi; LGPL boleh dengan syarat (link dinamis/penggantian) yang sulit di Android: [TV], butuh tinjauan hukum.
- [K] Kewajiban Apache-2.0: sertakan salinan lisensi, pertahankan NOTICE; dokumen bernilai audit: daftar lisensi dependensi (sudah ada).

### Gaps
- Lisensi "irdb" (probonogeek/irdb) bersyarat: tidak diverifikasi di sesi ini [TV]. Kewajiban atribusi kompatibilitas LGPL/GPL, MIT: hanya pengetahuan umum, tanpa sumber.

## 5. Dokumentasi, pengujian perangkat nyata, kebijakan versi Android, metrik tanpa telemetri, privasi

### Takeaway
Bagian ini hanya sebagian didukung sumber yang dibaca; sisanya adalah rekomendasi [K] yang perlu riset lanjutan.

### Cited Findings
- Tidak ada sumber primer yang saya baca tentang matriks perangkat TV, uji beta komunitas untuk remote/IoT, templat laporan, atau halaman "Data dan privasi". Hanya terverifikasi: Play closed testing >=12 penguji/14 hari untuk akun personal baru [V] (lihat bagian 3); `release_notes`, `report_process`, `report_responses` sebagai kriteria badge [V].
- Syarat F-Droid: Tracking tidak ditandai bila opt-in dengan persetujuan; crash report/cek update tanpa izin dihitung Tracking [V] — [Anti-Features](https://f-droid.org/docs/Anti-Features/)

### Inferences
- [K] Matriks perangkat: kolom = merek/model TV (Android TV/Google TV, Fire TV bila didukung, Sony/TCL/Xiaomi/Philips), versi OS/API, protokol (ATV Remote v2, IR, BT HID), hasil per fitur (pairing, D-pad, suara, teks, wake, IR learning); lembar uji manual berisi langkah, hasil diharapkan, versi app, firmware TV.
- [K] Pelaporan tanpa telemetri: tombol "Bagikan log diagnostik" yang menyusun log lokal (yang sudah dibuat proyek), menyamarkan IP/MAC/nama TV, lalu dibagikan lewat share sheet ke issue GitHub; template issue memakai form YAML (model TV, firmware, versi app, langkah, log).
- [K] Metrik tanpa telemetri: unduhan GitHub Releases, bintang, issue rasio buka/tutup, matriks "didukung/dilaporkan bekerja" dari laporan komunitas, hasil CI.
- [K] Kebijakan Android: min SDK tetap dinyatakan di README; deprecation diumumkan di CHANGELOG (Deprecated) satu rilis minor sebelum dihapus; `maxSdkVersion` tidak disarankan [V, dari dokumen uses-sdk] — [uses-sdk](https://developer.android.com/guide/topics/manifest/uses-sdk-element)
- [K] Halaman "Data dan privasi" di app: daftar data yang tersimpan lokal, tidak ada telemetri, izin dan alasannya (selaras audit izin), tautan SECURITY/kebijakan.

### Gaps
- Riset terpisah diperlukan: standar remote TV pihak ketiga (Google TV Remote, Sideload/Obtainium komunitas), praktik beta Play internal/closed, pedoman a11y TV. Tidak ada sumber yang dibaca; jangan dikutip sebagai fakta.
- Cakupan keseluruhan sesi: sekitar 17 tool call; sumber Scorecard dibaca dari ringkasan, bukan setiap check mendetail.
