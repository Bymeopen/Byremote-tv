# ADR 0011: targetSdk tetap 36; izin jaringan lokal Android 17 disiapkan tanpa diaktifkan

Status: diterima (2026-11-28). Dasar: riset `reports/Standar global aplikasi remote TV.md` (bagian "Izin jaringan lokal Android 17"), dokumen resmi https://developer.android.com/privacy-and-security/local-network-permission.

## Keputusan
- `targetSdk` **tetap 36** (`compileSdk` 37 hanya untuk menyusun terhadap API terbaru).
- **Jangan** menambahkan `ACCESS_LOCAL_NETWORK` ke manifest selama target SDK ≤ 36: dokumentasi resmi menyatakan izin itu hanya untuk target 37 ke atas, dan akses LAN pada target 36 tetap lewat izin `INTERNET`.
- Kesiapan teknis target 37 sudah ada di kode tetapi tidak aktif: `DiscoveryPermissions.required(deviceSdk, targetSdk)` mengembalikan daftar izin kosong untuk target 36, dan jalur UI + ViewModel (`discoveryPermissionMissing/grantDiscoveryPermission`) sudah tersambung (lihat ADR 0010, butir 120).

## Mengapa
Pada target 37, pemindaian mDNS/`NsdManager` dan koneksi TCP/UDP ke LAN diblokir sampai izin runtime `ACCESS_LOCAL_NETWORK` diberikan; kegagalan tampak sebagai timeout TCP atau EPERM. Menaikkan target tanpa alur izin yang teruji di perangkat akan memutus pencarian dan koneksi ke TV.

## Syarat untuk meninjau ulang (naik ke target 37)
1. Tanggal wajib target 37 di Google Play diverifikasi dari sumber resmi (belum ditemukan saat riset).
2. Cabang uji target 37 lulus di perangkat atau emulator Android 17: izin diberikan, ditolak, dicabut; mDNS menemukan TV; pairing (6467) dan perintah (6466) berjalan; kegagalan timeout ditangani dengan pesan jelas dan tombol ke Pengaturan.
3. Jalur cadangan picker NSD (`DiscoveryRequest.FLAG_SHOW_PICKER`) dinilai; picker kurang cocok untuk daftar multi-TV dan IP manual (opini hasil riset), jadi izin runtime lebih mungkin dipakai.
4. Dialog penjelasan izin sebelum permintaan sistem, dan status "izin ditolak" dengan jalan ke pengaturan, tersedia.

## Belum terverifikasi
Tanggal wajib Play untuk target 37; cara uji resmi target 37; apakah perangkat dengan target 36 tetap dapat peringatan Play Protect bila target terlalu jauh di bawah API perangkat.
