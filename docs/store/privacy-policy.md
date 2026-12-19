# Kebijakan privasi Byremote (draf)

> Draf untuk ditinjau pemilik. Sebelum dipakai di Play Console, harus dihosting di URL publik yang stabil (belum ada URL resmi proyek, lihat UXR-127) dan diterjemahkan ke bahasa Inggris bila toko memerlukannya. Setiap klaim di bawah dicocokkan ke kode pada commit penyusunan; ubah draf ini bila perilaku aplikasi berubah.

**Ringkas:** Byremote tidak memiliki server, akun, iklan, analitik, atau pelacak. Pengembang tidak menerima data apa pun dari aplikasi.

## Data yang ada di perangkat
- Daftar TV/perangkat yang ditambahkan pengguna (nama, alamat IP lokal, pengenal jaringan) dan pengaturan aplikasi, disimpan lokal. Perangkat Bluetooth yang tersambung di luar alur pairing otomatis mendapat entri sendiri (bernama perangkat itu) di daftar lokal ini.
- Preferensi Android (SharedPreferences) privat aplikasi, hanya di HP dan tidak dikirim ke mana pun: `ble_hid_hosts` (alamat Bluetooth perangkat penerima/host yang pernah tersambung lewat Bluetooth LE, agar bisa dipulihkan otomatis saat tersambung ulang) dan `bt_device_kinds` (alamat perangkat Bluetooth beserta jenis yang dipilih pengguna: TV, HP, komputer, dll.). Alamat di dua berkas ini disimpan utuh (tidak disamarkan) karena diperlukan untuk menyambung; jenis yang dikembalikan ke Otomatis menghapus catatan `bt_device_kinds`-nya, satu alamat di `ble_hid_hosts` dibuang saat host itu terdeteksi sudah tidak terpasang (bond) di sistem, dan semua data aplikasi hilang saat aplikasi dicopot atau datanya dihapus di Pengaturan Android. *(Pemilik: tentukan apakah penghapusan `ble_hid_hosts` perlu tombol sendiri; saat ini tidak ada selain menghapus data aplikasi atau memutus pairing di Bluetooth sistem.)*
- Kunci dan sertifikat pairing: kunci klien berupa kunci perangkat lunak yang disimpan terenkripsi, kunci pembungkusnya di Android Keystore (ADR 0013); sidik jari sertifikat TV disimpan lokal untuk memastikan tersambung ke TV yang sama.
- TV Samsung/LG (percobaan): token izin dari TV dan sidik jari sertifikat TV disimpan terenkripsi di penyimpanan privat aplikasi yang tidak ikut cadangan, sama seperti kunci pairing. Dihapus bersama TV lewat Hapus TV.
- Log diagnostik di penyimpanan privat aplikasi. Kode pairing, teks ketikan, dan alamat disamarkan: alamat IP hanya tiga bagian pertama, alamat Bluetooth hanya tiga oktet pertama (pabrikan), mis. `AA:BB:CC:xx:xx:xx`. Log hanya keluar dari perangkat bila pengguna memilih Bagikan.
- Tombol Salin log menyalin teks log ke clipboard Android atas perintah pengguna (aplikasi tidak pernah membaca clipboard).
- Backup Android dimatikan; data aplikasi tidak ikut cadangan atau transfer perangkat.

## Data yang dikirim
- Pencarian TV (tombol Cari): aplikasi mencoba terhubung ke alamat lain di subnet Wi-Fi HP pada beberapa port umum TV untuk mengenali merek TV. Pencarian hanya berjalan saat tombol diketuk, hanya di jaringan lokal HP, dan hasilnya tidak disimpan kecuali TV dipilih pengguna.
- Mode "Coba tanpa TV": TV demo di dalam aplikasi, tanpa koneksi jaringan atau Bluetooth; perintah hanya tercatat di log lokal.
- Perintah remote dikirim hanya ke TV atau perangkat yang dipilih pengguna, lewat jaringan lokal (Wi-Fi), Bluetooth, atau inframerah. Tidak ada koneksi ke server pengembang atau pihak ketiga.
- Mikrofon: bila tombol Suara dipakai dan izin diberikan, pada sambungan jaringan Android TV audio dikirim ke TV selama perekaman (tombol ditahan, atau terkunci setelah ketukan singkat, maksimal 12 detik). **Pada saluran Bluetooth atau IR, atau bila pengaturan "suara lewat HP" aktif**, aplikasi memakai pengenalan ucapan bawaan sistem Android (`SpeechRecognizer`) untuk mengubah ucapan menjadi teks yang lalu dikirim ke TV; tergantung pengaturan dan penyedia di ponsel (mis. layanan Google), audio dapat diproses di server penyedia itu, di luar kendali aplikasi. Aplikasi sendiri tidak menyimpan audio; pada jalur ke TV, audio hanya dialirkan. Log hanya mencatat jumlah byte, jumlah pesan, dan puncak amplitudo audio, bukan isinya, dan teks hasil pengenalan ucapan tidak dicatat (hanya jumlah karakter). *(Pemilik: konfirmasi perilaku ini pada build rilis sebelum dikirim ke toko.)*

## Izin dan alasannya
| Izin | Untuk |
|---|---|
| INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE | Soket ke TV di jaringan lokal dan mengetahui apakah Wi-Fi tersedia |
| CHANGE_WIFI_MULTICAST_STATE | Penemuan TV (mDNS) di jaringan lokal |
| BLUETOOTH_CONNECT (BLUETOOTH, BLUETOOTH_ADMIN hanya Android 11 ke bawah) | Menyambung sebagai remote/keyboard/mouse Bluetooth (klasik atau LE) ke TV atau perangkat lain yang sudah dipasangkan |
| BLUETOOTH_SCAN (tanpa lokasi, Android 12 ke atas) | Mencari TV di sekitar untuk dipasangkan saat tombol Cari diketuk; hasil pencarian tidak disimpan dan tidak dikirim ke luar HP |
| BLUETOOTH_ADVERTISE (Android 12 ke atas) | Bila transport Bluetooth LE dipakai: membuat HP terlihat oleh TV/perangkat penerima saat dipasangkan dan saat HID selalu aktif |
| TRANSMIT_IR | Mengirim kode inframerah dari pemancar IR HP |
| RECORD_AUDIO | Perintah suara, hanya saat tombol Suara ditahan |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE | Menjaga koneksi ke TV/perangkat selama remote dipakai, dan menjaga HID Bluetooth tetap hidup selama sakelar "HID Bluetooth selalu aktif" menyala (selalu ada notifikasi; dimatikan lewat Pengaturan atau tombol Matikan HID di notifikasi) |
| POST_NOTIFICATIONS | Menampilkan notifikasi layanan di atas |

Izin BLUETOOTH_ADVERTISE dipakai oleh transport Bluetooth LE. Log jaringan memuat kekuatan sinyal Wi-Fi (rssi, kecepatan tautan, frekuensi) dan apakah TV satu subnet, tanpa nama jaringan (SSID) maupun BSSID; log tetap lokal. Tautan pintasan aplikasi dengan skema `javascript`, `intent`, `file`, `content`, `data`, dan `vbscript` ditolak.

Aplikasi tidak meminta izin lokasi, kontak, penyimpanan, kamera, telepon, SMS, aksesibilitas, atau tampilan di atas aplikasi lain.

## Anak-anak, perubahan, kontak
Aplikasi tidak mengumpulkan data pribadi dari siapa pun. Perubahan kebijakan dicatat di CHANGELOG. Kontak keamanan: lihat `SECURITY.md`.

## Bluetooth LE dan HID selalu aktif

Bluetooth LE adalah transport yang dipakai nyata (dipilih di Pengaturan > Bluetooth). Saat dipakai, aplikasi meminta izin Perangkat Bluetooth sekitar (iklan) agar HP terlihat oleh TV/perangkat penerima. Iklan memuat nama perangkat HP dan jenis layanan HID; siapa pun yang berada dalam jangkauan Bluetooth dapat melihat iklan itu selama menyala. Tidak ada data yang dikirim ke server.

Selama sakelar "HID Bluetooth selalu aktif" menyala dan HID sudah dimulai pengguna, layanan latar TIDAK berhenti karena aplikasi tidak dibuka (tanpa batas 5 menit) dan HP tetap beriklan agar perangkat penerima bisa menyambung kapan saja; notifikasi tetap tampil. Pengguna dapat mematikannya kapan saja lewat sakelar di Pengaturan atau tombol Matikan HID di notifikasi. *(Pemilik: konfirmasi bahwa perilaku latar yang permanen ini diungkapkan sesuai kebijakan Play dan bahwa teks sakelar sudah cukup jelas.)*

## Nama aplikasi
Aplikasi bernama "Byremote" (sebelumnya "Byremote TV"); nama paket teknis `id.byremote.tv` tetap. *(Pemilik: sesuaikan nama pada halaman toko dan URL kebijakan.)*
