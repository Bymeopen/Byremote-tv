# Kebijakan privasi Byremote TV (draf)

> Draf untuk ditinjau pemilik. Sebelum dipakai di Play Console, harus dihosting di URL publik yang stabil (belum ada URL resmi proyek, lihat UXR-127) dan diterjemahkan ke bahasa Inggris bila toko memerlukannya. Setiap klaim di bawah dicocokkan ke kode pada commit penyusunan; ubah draf ini bila perilaku aplikasi berubah.

**Ringkas:** Byremote TV tidak memiliki server, akun, iklan, analitik, atau pelacak. Pengembang tidak menerima data apa pun dari aplikasi.

## Data yang ada di perangkat
- Daftar TV yang ditambahkan pengguna (nama, alamat IP lokal, pengenal jaringan) dan pengaturan aplikasi, disimpan lokal.
- Kunci dan sertifikat pairing: kunci klien berupa kunci perangkat lunak yang disimpan terenkripsi, kunci pembungkusnya di Android Keystore (ADR 0013); sidik jari sertifikat TV disimpan lokal untuk memastikan tersambung ke TV yang sama.
- Log diagnostik di penyimpanan privat aplikasi. Kode pairing, teks ketikan, dan alamat lengkap disamarkan. Log hanya keluar dari perangkat bila pengguna memilih Bagikan.
- Tombol Salin log menyalin teks log ke clipboard Android atas perintah pengguna (aplikasi tidak pernah membaca clipboard).
- Backup Android dimatikan; data aplikasi tidak ikut cadangan atau transfer perangkat.

## Data yang dikirim
- Perintah remote dikirim hanya ke TV atau perangkat yang dipilih pengguna, lewat jaringan lokal (Wi-Fi), Bluetooth, atau inframerah. Tidak ada koneksi ke server pengembang atau pihak ketiga.
- Mikrofon: bila tombol Suara dipakai dan izin diberikan, pada sambungan jaringan Android TV audio dikirim ke TV selama perekaman (tombol ditahan, atau terkunci setelah ketukan singkat, maksimal 12 detik). **Pada saluran Bluetooth atau IR, atau bila pengaturan "suara lewat HP" aktif**, aplikasi memakai pengenalan ucapan bawaan sistem Android (`SpeechRecognizer`) untuk mengubah ucapan menjadi teks yang lalu dikirim ke TV; tergantung pengaturan dan penyedia di ponsel (mis. layanan Google), audio dapat diproses di server penyedia itu, di luar kendali aplikasi. Aplikasi sendiri tidak menyimpan audio; pada jalur ke TV, audio hanya dialirkan. Log hanya mencatat jumlah byte, jumlah pesan, dan puncak amplitudo audio, bukan isinya, dan teks hasil pengenalan ucapan tidak dicatat (hanya jumlah karakter). *(Pemilik: konfirmasi perilaku ini pada build rilis sebelum dikirim ke toko.)*

## Izin dan alasannya
| Izin | Untuk |
|---|---|
| INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE | Soket ke TV di jaringan lokal dan mengetahui apakah Wi-Fi tersedia |
| CHANGE_WIFI_MULTICAST_STATE | Penemuan TV (mDNS) di jaringan lokal |
| BLUETOOTH_CONNECT (BLUETOOTH, BLUETOOTH_ADMIN hanya Android 11 ke bawah) | Menyambung sebagai remote Bluetooth ke TV yang sudah dipasangkan |
| BLUETOOTH_SCAN (tanpa lokasi, Android 12 ke atas) | Mencari TV di sekitar untuk dipasangkan saat tombol Cari diketuk; hasil pencarian tidak disimpan dan tidak dikirim ke luar HP |
| TRANSMIT_IR | Mengirim kode inframerah dari pemancar IR HP |
| RECORD_AUDIO | Perintah suara, hanya saat tombol Suara ditahan |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE | Menjaga koneksi ke TV selama remote dipakai (selalu ada notifikasi; tombol aksi cepat pada notifikasi bersifat opsional di Pengaturan) |
| POST_NOTIFICATIONS | Menampilkan notifikasi layanan di atas |

Tidak ada izin baru pada pembaruan jaringan, suara, dan Bluetooth terbaru. Log jaringan memuat kekuatan sinyal Wi-Fi (rssi, kecepatan tautan, frekuensi) dan apakah TV satu subnet, tanpa nama jaringan (SSID) maupun BSSID; log tetap lokal. Tautan pintasan aplikasi dengan skema `javascript`, `intent`, `file`, `content`, `data`, dan `vbscript` ditolak.

Aplikasi tidak meminta izin lokasi, kontak, penyimpanan, kamera, telepon, SMS, aksesibilitas, atau tampilan di atas aplikasi lain.

## Anak-anak, perubahan, kontak
Aplikasi tidak mengumpulkan data pribadi dari siapa pun. Perubahan kebijakan dicatat di CHANGELOG. Kontak keamanan: lihat `SECURITY.md`.

## Bluetooth LE (percobaan)

Bila transport Bluetooth LE dinyalakan di Pengaturan, aplikasi meminta izin Perangkat Bluetooth sekitar (iklan) agar HP terlihat oleh TV saat dipasangkan. Iklan memuat nama perangkat HP dan jenis layanan HID. Tidak ada data yang dikirim ke server.
