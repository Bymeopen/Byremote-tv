# Riset: remote, mouse, keyboard, dan gamepad nirkabel (Bluetooth HID) dan hubungan Byremote–Probe

Tanggal: 19 Des 2026. Label: **[sumber]** = ada di hasil pencarian yang dikutip; **[sekunder]** = kutipan forum/vendor, bukan teks spesifikasi; **[belum]** = tidak ditemukan sumber, jangan dianggap fakta.

## 1. Cara kerja (ringkas)
- Remote/mouse/keyboard/gamepad Bluetooth memakai salah satu dari dua profil: **HID klasik (BR/EDR)** atau **HID over GATT (HOGP, BLE)**. Perangkat 2,4 GHz dengan dongle USB memakai radio sendiri dan tidak dapat ditiru oleh aplikasi HP.
- **HOGP**: perangkat HID = peran GAP Peripheral dan GATT server; host = Central dan GATT client **[sumber: TI AN SWRA715, ringkasan pencarian]**. Perangkat wajib memuat layanan HID, Battery (BAS), dan Device Information (DIS); Scan Parameters opsional **[sumber]**. Perangkat harus mendukung Security Level 2 atau 3 dan sebaiknya memakai Peripheral Security Request **[sumber]**.
- **CCCD**: nilai Client Characteristic Configuration harus **tetap (persisten) lintas sambungan untuk perangkat terpasang** (Core Spec Vol 3 Part G §3.3.3.3, dikutip pengembang) **[sekunder]**; host seperti Windows tidak menulis CCCD ulang saat menyambung kembali karena mengandalkan nilai yang tersimpan **[sekunder: ST community]**. Ikatan yang dihapus berarti nilai lama tidak berlaku **[sekunder: Nordic DevZone]**.
- **HID klasik**: kanal kontrol L2CAP PSM 0x11 dan interupsi PSM 0x13 **[sekunder: forum TI/FreeBSD]**; perangkat mengiklankan rekaman SDP HID (UUID 0x1124). Siapa yang memulai sambung-ulang dan urutan pembukaan kanal: **[belum]** (butuh HID Profile v1.1.2 Bagian 5).
- **Android sebagai perangkat HID klasik** (`BluetoothHidDevice`): `registerApp` mendaftar SDP/QoS dan callback; GET_REPORT dari host harus dibalas lewat `replyReport`, SET_REPORT yang tidak valid dibalas `reportError`; `sendReport` mengirim laporan input lewat kanal interupsi; butuh `BLUETOOTH_CONNECT` (API 31+) **[sumber: developer.android.com]**.

## 2. Batas platform Android (tidak bisa diubah aplikasi biasa)
- Aplikasi tidak bisa mengatur kelas perangkat (CoD) atau ikon perangkat di Pengaturan Bluetooth; itu dari sistem.
- Aplikasi tidak bisa mengirim *Peripheral Security Request* atau iklan terarah (directed advertising) lewat API publik; keamanan dipicu dengan atribut berizin terenkripsi dan iklan dimulai ulang setelah putus.
- Aplikasi biasa dipaksa memakai HID host milik sistem; Android memblokir pembacaan karakteristik HID lewat GATT klien aplikasi (itu sebabnya "Coba baca karakteristik HID" di Probe sering diblokir) **[belum: sumber resmi tidak ditemukan; berdasarkan log Probe sebelumnya]**.
- Apakah `notifyCharacteristicChanged` mengirim bila CCCD belum ditulis host: **[belum]** (dokumentasi API tidak menyebut; sumber pembelajaran menunjukkan aplikasi yang harus menegakkannya).

## 3. Audit implementasi Byremote (pengirim) terhadap temuan
| Butir | Keadaan kode | Status |
|---|---|---|
| HOGP: HID + Battery + DIS | `hidService/batteryService/deviceInfoService` | Sesuai |
| Keamanan level 2/3 | semua karakteristik HID `*_ENCRYPTED` | Sesuai (tanpa Security Request eksplisit: batas platform) |
| CCCD per laporan + Report Reference | ada untuk tiap Report ID | Sesuai |
| CCCD persisten untuk perangkat terpasang | sebelumnya TIDAK (status "tersambung" hanya dari CCCD) | **Diperbaiki build 119** (`ble_cccd_restored`, `ble_host_forgotten`); belum diuji di perangkat |
| Iklan ulang setelah putus | `startAdvertising(restart = true)` | Sesuai |
| Banner "menunggu penerima" mode BLE | gagal saat HP punya pemancar IR | **Diperbaiki build 119** (+ tes) |
| Teks panduan netral perangkat (TV/komputer/HP) | masih berbunyi "TV" | **Diperbaiki build 119** |
| HID klasik: balas GET/SET_REPORT | non-compat: `replyReport`/`reportError`; compat: dibiarkan | Sesuai API; mode compat sengaja tidak membalas (belum terbukti perlu) |
| HID klasik di POCO F4 GT (Android 17) | sistem tidak menjawab `registerApp` | Buntu tanpa root; jalur BLE sebagai alihan otomatis |

## 4. Hubungan Byremote ↔ Probe (bukti log 19 Des)
- Terbukti: bond LE, pembacaan DIS/HID Information/Report Map (141 B), CCCD report 1–3, `hid_state Connected`, dan Pengaturan Bluetooth kedua HP menandai "Terhubung".
- Belum terbukti: laporan input benar-benar sampai dan diproses host (Probe belum mencatat perangkat input baru dari POCO), dan perilaku setelah sambung ulang tanpa tulis CCCD (yang diuji build 119).

## Sumber
- TI, Application Note HOGP: https://www.ti.com/lit/an/swra715/swra715.pdf
- Microchip, BLE HID over GATT service: https://onlinedocs.microchip.com/oxy/GUID-99E91F8E-E9F7-4C2C-B98A-E9662A2ABA50-en-US-3/GUID-67C1A32A-0376-41E0-8EFC-4EBBCCE76225.html
- ST community, CCCD persisten dan Windows: https://community.st.com/t5/interface-and-connectivity-ics/are-there-any-way-i-can-set-cccd-0x2902-value-on-ble-server/m-p/373964
- Nordic DevZone, CCCD lama setelah ikatan dihapus: https://devzone.nordicsemi.com/f/nordic-q-a/121067/ble-stack-loads-old-cccd-values-after-removing-bonds-on-client-side-and-reconnect/534788
- Zephyr issue 54770, CCC tidak tersimpan sebelum bond: https://github.com/zephyrproject-rtos/zephyr/issues/54770
- Bluetooth SIG, HID Profile v1.1.2: https://files.bluetooth.com/download/hid_v1-1-2
- Android, BluetoothHidDevice: https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice
- Android, BluetoothGattServer: https://developer.android.com/reference/android/bluetooth/BluetoothGattServer
