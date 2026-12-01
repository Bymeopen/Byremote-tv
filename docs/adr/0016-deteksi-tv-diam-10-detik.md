# ADR 0016: Deteksi TV diam 10 detik

Status: diterima; ambang berdasarkan satu log, belum divalidasi luas.

## Konteks
Klien Remote v2 lain menunggu 16 dtk saat idle (TV mengirim ping tiap sekitar 5 dtk; lihat `reports/Protokol remote TV semua merk.md`), dan `IDLE_TIMEOUT_MS` aplikasi
semula 16 dtk. Pada log berdurasi 73 menit (dibawa pemilik; berkas tidak ada di repo) sesi kontrol putus berulang, dan 16 dtk terasa lama: layar tampak
tersambung tetapi tombol tidak sampai. Dengan ping TV tiap sekitar 5 dtk, 10 dtk setara dua ping terlewat.

## Keputusan
- `ControlSession.IDLE_TIMEOUT_MS` = 10_000 (dari 16_000), dipasang sebagai `soTimeout` baca. Habis waktu mencatat `atv_idle_timeout` dan memicu `Reconnector`.
- Uji koneksi (`AppViewModel.testConnection`, `ConnectionDiagnosis`) memberi kesimpulan dari 8 sampel sambung TCP (batas 1,5 dtk, jeda 200 ms) ditambah mDNS dan subnet:
  HEALTHY, SLOW (p90 di atas 150 ms atau maks di atas 200 ms), INTERMITTENT, TV_SILENT, SERVICE_DOWN (ECONNREFUSED), TV_NOT_FOUND, DIFFERENT_SUBNET.
  Hasil dicatat sebagai `conn_diag`. Kesimpulan hanya yang terukur dari HP, bukan penyebab pasti.

## Konsekuensi
- Pemulihan lebih cepat, tetapi jalur lambat sesaat (mis. TV sibuk, Wi-Fi padat) lebih mudah dianggap putus dan memicu sambung ulang yang tidak perlu.
- Ambang SLOW didasarkan satu TV bermasalah (p90 218 ms) dan LAN sehat; bisa memberi hasil keliru pada jaringan lain.

## Belum terbukti
- Bahwa 10 dtk tidak menimbulkan putus palsu di berbagai TV dan Wi-Fi; belum ada pengukuran jumlah putus palsu.
- Bahwa TV memang mengirim ping tiap sekitar 5 dtk pada TV Polytron (angka dari sumber pustaka lain, bukan diukur di TV ini).
- Ketepatan kesimpulan uji koneksi di luar kasus uji JVM (`ConnectionDiagnosisTest`).
