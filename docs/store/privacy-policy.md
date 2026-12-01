# Kebijakan privasi Byremote TV (draf)

> Draf untuk ditinjau pemilik. Sebelum dipakai di Play Console, harus dihosting di URL publik yang stabil (belum ada URL resmi proyek, lihat UXR-127) dan diterjemahkan ke bahasa Inggris bila toko memerlukannya. Setiap klaim di bawah dicocokkan ke kode pada commit penyusunan; ubah draf ini bila perilaku aplikasi berubah.

**Ringkas:** Byremote TV tidak memiliki server, akun, iklan, analitik, atau pelacak. Pengembang tidak menerima data apa pun dari aplikasi.

## Data yang ada di perangkat Anda
- Daftar TV yang Anda tambahkan (nama, alamat IP lokal, pengenal jaringan) dan pengaturan aplikasi, disimpan lokal.
- Kunci dan sertifikat pairing: kunci klien di Android Keystore; sidik jari sertifikat TV disimpan lokal untuk memastikan Anda tersambung ke TV yang sama.
- Log diagnostik di penyimpanan privat aplikasi. Kode pairing, teks ketikan, dan alamat lengkap disamarkan. Log hanya keluar dari perangkat bila Anda memilih Bagikan.
- Tombol Salin log menyalin teks log ke clipboard Android atas perintah Anda (aplikasi tidak pernah membaca clipboard).
- Backup Android dimatikan; data aplikasi tidak ikut cadangan atau transfer perangkat.

## Data yang dikirim
- Perintah remote dikirim hanya ke TV atau perangkat yang Anda pilih, lewat jaringan lokal (Wi-Fi), Bluetooth, atau inframerah. Tidak ada koneksi ke server pengembang atau pihak ketiga.
- Mikrofon: bila Anda memakai tombol Suara dan memberi izin, pada sambungan jaringan Android TV audio dikirim ke TV Anda selama tombol ditahan. **Pada saluran Bluetooth atau IR**, aplikasi memakai pengenalan ucapan bawaan sistem Android (`SpeechRecognizer`) untuk mengubah ucapan menjadi teks yang lalu dikirim ke TV; tergantung pengaturan dan penyedia di ponsel (mis. layanan Google), audio dapat diproses di server penyedia itu, di luar kendali aplikasi. Aplikasi sendiri tidak merekam atau menyimpan audio. *(Pemilik: konfirmasi perilaku ini pada build rilis sebelum dikirim ke toko.)*

## Izin dan alasannya
| Izin | Untuk |
|---|---|
| INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE | Soket ke TV di jaringan lokal dan mengetahui apakah Wi-Fi tersedia |
| CHANGE_WIFI_MULTICAST_STATE | Penemuan TV (mDNS) di jaringan lokal |
| BLUETOOTH_CONNECT (BLUETOOTH, BLUETOOTH_ADMIN hanya Android 11 ke bawah) | Menyambung sebagai remote Bluetooth ke TV yang sudah dipasangkan |
| BLUETOOTH_SCAN (tanpa lokasi, Android 12 ke atas) | Mencari TV di sekitar untuk dipasangkan saat Anda mengetuk Cari; hasil pencarian tidak disimpan dan tidak dikirim ke luar HP |
| TRANSMIT_IR | Mengirim kode inframerah dari pemancar IR HP |
| RECORD_AUDIO | Perintah suara, hanya saat tombol Suara ditahan |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE | Menjaga koneksi ke TV selama remote dipakai (selalu ada notifikasi; tombol aksi cepat pada notifikasi bersifat opsional di Pengaturan) |
| POST_NOTIFICATIONS | Menampilkan notifikasi layanan di atas |

Aplikasi tidak meminta izin lokasi, kontak, penyimpanan, kamera, telepon, SMS, aksesibilitas, atau tampilan di atas aplikasi lain.

## Anak-anak, perubahan, kontak
Aplikasi tidak mengumpulkan data pribadi dari siapa pun. Perubahan kebijakan dicatat di CHANGELOG. Kontak keamanan: lihat `SECURITY.md`.
