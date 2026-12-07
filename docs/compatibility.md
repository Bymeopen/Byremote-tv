# Kompatibilitas per sistem (riset 7 Des 2026)

Status: **riset literatur dan pembandingan dengan kode**. Tidak satu pun sistem di bawah ini sudah diuji di perangkat nyata kecuali yang tertulis "terbukti".

## Yang sudah cocok dengan syarat dasar HOGP (dari kode, dibandingkan dengan sumber di bawah)

| Syarat | Kode Byremote | Status |
|---|---|---|
| Layanan HID, Battery, Device Information | 0x1812, 0x180F, 0x180A (`BleHidPlatform`) | ada |
| Report ID bukan nol bila ada lebih dari satu report | KEYBOARD=1, CONSUMER=2, MOUSE=3, GAMEPAD=4 | sesuai |
| Report Reference (0x2908) per Report, CCCD, Protocol Mode, Control Point, HID Information | semua ada; izin baca terenkripsi | sesuai |
| Tidak ada karakteristik tulis-dengan-respons untuk Output report | deskriptor tidak punya Output report | aman untuk Windows |
| Ukuran Report Map di bawah 512 byte | profil Semua 219 byte | sesuai |
| Pairing terenkripsi (keamanan level 2) | READ_ENCRYPTED | sesuai |

## Per sistem

- **Android (Xiaomi 17)**: terbukti terhubung dan menerima panah, teks, konsumen. Android biasanya otomatis menyambung ke perangkat HOGP setelah bond; setelah pasangan baru log menunjukkan host tidak memulai sendiri, jadi Byremote 68 memutus sekali agar host menyambung ulang (belum terbukti).
- **Windows 10/11**: pembahasan komunitas menyebut Windows ketat soal Report ID dan deskriptor yang harus lolos parse (Code 10 bila ada item tak dikenal), serta menolak field output berjenis tulis-dengan-respons. Kode tidak melanggar keduanya. Bila tidak dikenali, periksa Event Viewer > Kernel-PnP. Belum diuji.
- **macOS/iOS**: Apple tidak menerbitkan syarat HID over GATT khusus (jawaban DTS di forum Apple: hanya Accessory Design Guidelines). Pairing memakai BLE aman standar. Belum diuji, dan tidak ada sumber resmi untuk dikutip.
- **Linux (BlueZ)**: hog-lib butuh Report Reference per report dan Protocol Mode; keduanya ada. Belum diuji.
- **Smart TV / set-top box (Samsung, LG, dll.)**: riset tidak menemukan sumber yang menyatakan TV tertentu menerima keyboard/mouse dari ponsel. Hasil sebelumnya menyebut sebagian merek (mis. Sony) menolak perangkat seluler. Tidak bisa dijamin.
- **Catatan Android**: blog pihak ketiga (bukan dokumentasi resmi) menyebut mendaftarkan `BluetoothHidDevice` menonaktifkan peran HID host pada ponsel yang sama. Belum diverifikasi.

## Batas yang diketahui

- Class of Device (klasik) dan Appearance (LE) tidak bisa diatur aplikasi biasa; host yang memfilter berdasarkan itu mungkin mengabaikan Byremote.
- Wi-Fi (Remote v2) tidak membawa pengubah Ctrl/Alt/Shift/Win.

## Cara menguji per sistem

Pasangkan, lalu jalankan Daftar uji di Probe (Android) atau ketik/tekan semua tombol di Pusat Input dan catat mana yang sampai. Kirim hasilnya agar status di atas bisa diubah dari "belum diuji" menjadi "terbukti".

## Sumber

- [Forum STM32: HOGP gagal dikenali Windows 10 (Report ID)](https://community.st.com/interface-and-connectivity-ics-52/embedded-hogp-profile-fails-to-pair-with-windows-10-90157)
- [Microsoft Q&A: field WriteWithResponse pada HID over GATT](https://learn.microsoft.com/en-us/answers/questions/5900047/is-it-possible-to-support-writewithresponse-fields)
- [Forum Apple: syarat HID over GATT untuk iOS](https://www.developer.apple.com/forums/thread/773065)
- [Bluetooth SIG: HID over GATT Profile](https://files.bluetooth.com/download/hid-over-gatt-profile)
- [BlueZ hog-lib.c](https://sources.debian.org/src/bluez/5.83-1~exp1/profiles/input/hog-lib.c)
- [Android: BluetoothHidDevice](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
