# ADR 0014: Soket TV diikat ke jaringan Wi-Fi, TCP_NODELAY, dan keepalive pendek

Status: diterima (percobaan; efek di TV nyata belum terbukti).

## Konteks
Bukti berasal dari log diagnostik yang dibawa pemilik dari uji di TV Polytron (Android TV 14); berkas log mentah tidak ada di repositori,
sehingga angka di bawah adalah catatan commit dan pesan pemilik, bukan data yang bisa diperiksa ulang dari repo:
- Sambungan ke alamat pribadi TV kadang gagal dengan `EHOSTUNREACH` walau TV menyala. Dugaan: Android memilih jaringan lain (data seluler,
  atau "Wi-Fi assistant") untuk soket yang tidak diikat. Dugaan ini belum dibuktikan sebagai penyebab.
- Sesi kontrol putus tiap beberapa menit pada log berdurasi 73 menit; sambungan ulang berjalan tetapi menunggu jeda backoff.
- Pada log TV bermasalah, waktu sambung TCP ke port kontrol memiliki p90 218 ms (di LAN sehat biasanya beberapa ms).
- Linux membiarkan sambungan mati terdeteksi sampai 2 jam tanpa keepalive; satu-satunya pendeteksi di aplikasi adalah batas diam (ADR 0016).

## Keputusan
- `WifiBinding` (`app/.../android/WifiBinding.kt`) memilih jaringan dengan transport Wi-Fi dan memanggil `Network.bindSocket` sebelum `connect`.
  Dipasang lewat `TlsConnector.socketBinder` (driver-atv tetap JVM murni, ADR 0002) dan dipakai juga oleh probe port dan sampel uji koneksi (`Discovery.kt`).
  Tanpa Wi-Fi atau gagal mengikat: log `net_bind` (`no_wifi` atau `failed`) dan soket tetap dipakai dengan jaringan bawaan; tidak fatal.
- `TCP_NODELAY` aktif. Keepalive aktif dengan `TCP_KEEPIDLE` 4 dtk, `TCP_KEEPINTVL` 2 dtk, `TCP_KEEPCNT` 3, artinya sambungan mati terdeteksi
  dalam sekitar 10 dtk. Hasil dicatat di log `net_tune`; gagal tidak fatal.
- Log tambahan: `atv_target` (sumber alamat stored/mdns, keluarga v4/v6, `same_subnet`, serta `rssi_dbm`, `link_mbps`, `freq_mhz` bila API 29 ke atas; tanpa SSID/BSSID)
  dan `errno` pada `tls_failed` (`TlsConnector.errnoName`).
- Sambung ulang (`Reconnector`, driver-atv): parameter `maxWaitMs` membatasi jeda; `TvSessionManager.UI_MAX_WAIT_MS` = 4 dtk selama layar aplikasi terlihat.
  `nudge()` memotong jeda yang sedang berjalan dan dipicu saat transport berpindah ke Wi-Fi dan saat aplikasi dibuka kembali.
  Backoff bawaan 1-2-4-8-16-30 dtk (FR-NET-006) tetap berlaku saat layar tidak terlihat.

## Konsekuensi
- Tidak ada izin baru (`ACCESS_NETWORK_STATE` sudah ada); `scripts/allowed-permissions.txt` tidak berubah.
- Keepalive pendek menambah lalu lintas ACK kecil dan sedikit konsumsi baterai selama sesi hidup; belum diukur.
- Jeda sambung ulang 4 dtk berarti percobaan lebih sering saat layar terlihat dan TV mati; beban pada TV belum diukur.
- Bila HP sengaja memakai jaringan non-Wi-Fi ke TV (mis. VPN LAN), pengikatan ke Wi-Fi bisa keliru; belum diuji.
- Pengecekan subnet hanya IPv4 dan mengembalikan null bila tidak dapat ditentukan.

## Belum terbukti
- Bahwa `EHOSTUNREACH` disebabkan pemilihan jaringan oleh Android, dan bahwa pengikatan menghilangkannya. Tes JVM hanya memeriksa `sameSubnetV4`; `bindSocket` dan opsi soket tidak teruji di luar perangkat.
- Bahwa keepalive 4/2/3 memperpendek putus nyata di TV Polytron, atau tidak membuat TV memutus sesi.
- Penyebab putus tiap beberapa menit (Wi-Fi, mode hemat daya TV, atau TV sendiri) belum diketahui; ADR ini hanya mempercepat deteksi dan pemulihan.
