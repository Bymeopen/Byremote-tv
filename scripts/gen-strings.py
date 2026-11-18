#!/usr/bin/env python3
"""Sumber tunggal string UI (ID default + EN). Menghasilkan app/src/main/res/values/strings.xml dan values-en/strings.xml.

Gagal bila: kunci dipakai kode tetapi tidak terdefinisi, kunci terdefinisi tetapi tidak dipakai, atau teks ID memuat kata ganti
(keputusan pemilik, ADR 0006: tanpa Anda/kamu/-mu/-ku/saya/aku). Pemakaian: gen-strings.py [--check]
"""
import pathlib, re, sys
from xml.sax.saxutils import escape

ROOT = pathlib.Path(__file__).resolve().parent.parent
S = {}
def s(key, idn, en): S[key] = (idn, en)

# --- umum
s("app_name", "Byremote TV", "Byremote TV")
s("tile_label", "Remote TV", "TV remote")
s("action_cancel", "Batal", "Cancel"); s("action_check", "Periksa", "Check"); s("action_delete", "Hapus", "Delete")
s("action_done", "Selesai", "Done"); s("action_forget", "Lupakan", "Forget"); s("action_pair", "Pasangkan", "Pair")
s("action_rename", "Ganti nama", "Rename"); s("action_repair", "Pair ulang", "Pair again"); s("action_retry", "Coba lagi", "Try again")
# --- notifikasi (FGS)
s("notif_channel_name", "Sesi remote", "Remote session"); s("notif_title", "Byremote TV terhubung", "Byremote TV connected")
s("notif_text", "Remote aktif di latar belakang", "Remote is active in the background")
s("action_vol_up", "Vol +", "Vol +"); s("action_vol_down", "Vol −", "Vol −")
s("action_play_pause", "Putar/Jeda", "Play/Pause"); s("action_disconnect", "Putuskan", "Disconnect")
s("action_send_power", "Kirim Power", "Send Power")
# --- layar Remote
s("chip_wifi", "Wi-Fi", "Wi-Fi"); s("chip_bluetooth", "Bluetooth", "Bluetooth"); s("chip_ir", "IR", "IR"); s("chip_disconnected", "Terputus", "Disconnected")
s("banner_disconnected", "Terputus dari TV", "Disconnected from the TV")
s("banner_reconnect", "Sambungkan ulang", "Reconnect"); s("banner_use_ir", "Pakai IR", "Use IR")
s("info_current_app", "Aplikasi aktif: %1$s", "Active app: %1$s")
s("cd_up", "Atas", "Up"); s("cd_down", "Bawah", "Down"); s("cd_left", "Kiri", "Left"); s("cd_right", "Kanan", "Right"); s("cd_ok", "OK", "OK")
s("cd_back", "Kembali", "Back"); s("cd_home", "Beranda", "Home"); s("cd_menu", "Menu", "Menu")
s("cd_mic", "Mikrofon, tahan untuk bicara", "Microphone, hold to speak")
s("cd_vol_up", "Volume naik", "Volume up"); s("cd_vol_down", "Volume turun", "Volume down"); s("cd_mute", "Bisukan", "Mute")
s("cd_power", "Power, tahan setengah detik", "Power, hold for half a second")
s("cd_settings", "Pengaturan", "Settings")
s("cd_tv_picker", "Pilih TV, sekarang %1$s", "Choose TV, currently %1$s")
s("cd_nav_to_touchpad", "Ganti ke touchpad", "Switch to touchpad"); s("cd_nav_to_dpad", "Ganti ke tombol arah", "Switch to D-pad")
s("cd_sheet_handle", "Panel lainnya, tombol", "More panel, button"); s("cd_sheet_toggle", "Tampilkan atau sembunyikan panel", "Show or hide the panel")
s("cd_backspace", "Hapus karakter", "Delete character"); s("cd_enter", "Enter", "Enter")
s("cd_digit", "Angka %1$s", "Digit %1$s"); s("cd_ch_up", "Kanal naik", "Channel up"); s("cd_ch_down", "Kanal turun", "Channel down")
s("cd_play_pause", "Putar atau jeda", "Play or pause"); s("cd_next", "Berikutnya", "Next"); s("cd_prev", "Sebelumnya", "Previous")
s("cd_rewind", "Mundur", "Rewind"); s("cd_ff", "Maju cepat", "Fast forward")
s("cd_guide", "Panduan", "Guide"); s("cd_info", "Info", "Info"); s("cd_input", "Input", "Input")
s("pad_mouse_mode", "Mode mouse (Bluetooth HID)", "Mouse mode (Bluetooth HID)")
s("pad_hint", "Geser untuk arah, ketuk untuk OK", "Swipe for direction, tap for OK")
# --- alasan kontrol nonaktif
s("reason_not_connected", "Belum terhubung ke TV", "Not connected to the TV")
s("reason_needs_wifi", "Hanya tersedia lewat Wi-Fi", "Only available over Wi-Fi")
s("reason_needs_bluetooth", "Butuh Bluetooth HID", "Needs Bluetooth HID")
s("reason_text_not_on_ir", "IR tidak mendukung teks", "IR does not support text")
s("reason_power_on_unavailable", "Menyalakan TV lewat saluran ini tidak tersedia; gunakan IR atau remote fisik", "Turning the TV on is not available on this channel; use IR or the physical remote")
s("reason_ir_code_missing", "Kode IR tombol ini belum ada", "No IR code for this key yet")
s("reason_key_unavailable", "Tombol ini tidak tersedia lewat saluran yang terhubung", "This key is not available on the connected channel")
# --- panel keyboard
s("tab_keyboard", "Keyboard", "Keyboard"); s("tab_numbers", "Angka dan kanal", "Numbers and channels"); s("tab_media", "Media", "Media"); s("tab_apps", "Aplikasi", "Apps")
s("kb_hint", "Ketik untuk dikirim ke TV", "Type to send to the TV"); s("kb_send", "Kirim", "Send")
s("kb_net_no_field", "TV belum meminta teks. Pilih kolom pencarian di TV dulu", "The TV has not asked for text. Select a search field on the TV first")
s("kb_hid_unconfirmed", "Terkirim lewat Bluetooth (tidak terkonfirmasi). Hanya karakter ASCII yang didukung", "Sent over Bluetooth (unconfirmed). Only ASCII characters are supported")
# --- penemuan / pairing
s("onb_title_kind", "Jenis TV", "TV type")
s("card_google_tv", "Google TV / Android TV", "Google TV / Android TV"); s("card_google_tv_sub", "Wi-Fi, opsi Bluetooth", "Wi-Fi, Bluetooth optional")
s("card_samsung_lg", "Samsung / LG smart TV", "Samsung / LG smart TV"); s("card_samsung_lg_sub", "IR dan Bluetooth", "IR and Bluetooth")
s("card_non_smart", "TV biasa (non-smart)", "Regular TV (non-smart)"); s("card_non_smart_sub", "IR", "IR")
s("card_unknown", "Tidak tahu", "Not sure"); s("card_unknown_sub", "Cari otomatis", "Detect automatically")
s("note_wifi_later", "Kontrol Wi-Fi Samsung/LG belum didukung (segera di v1.1)", "Samsung/LG Wi-Fi control is not supported yet (coming in v1.1)")
s("note_no_ir", "Ponsel ini tidak punya pemancar IR", "This phone has no IR emitter")
s("note_no_channel", "Tidak ada saluran yang bisa dipakai di ponsel ini", "No usable channel on this phone")
s("disc_title", "Cari TV", "Find TV"); s("disc_scanning", "Mencari di Wi-Fi %1$s…", "Searching on Wi-Fi %1$s…")
s("disc_none", "TV tidak ditemukan. Pastikan TV menyala (bukan standby)", "No TV found. Make sure the TV is on (not in standby)")
s("disc_no_wifi", "Sambungkan ke Wi-Fi yang sama dengan TV", "Connect to the same Wi-Fi as the TV")
s("disc_permission", "Izin perangkat sekitar diperlukan untuk mencari TV", "Nearby devices permission is needed to find TVs")
s("disc_grant", "Beri izin", "Grant permission"); s("disc_manual_ip", "Masukkan IP manual", "Enter IP manually"); s("disc_ip_hint", "Alamat IP TV", "TV IP address")
s("disc_use_bluetooth", "Gunakan Bluetooth", "Use Bluetooth"); s("disc_paired_badge", "Sudah dipasangkan", "Already paired")
s("disc_probe_reachable", "Dapat dijangkau", "Reachable"); s("disc_probe_sleeping", "Tidur (wake port)", "Asleep (wake port)")
s("disc_probe_adb", "TV ini tidak menyediakan layanan remote jaringan; gunakan IR.", "This TV offers no network remote service; use IR.")
s("disc_probe_unreachable", "Tidak dapat dijangkau", "Unreachable")
s("pair_title", "Pairing", "Pairing"); s("pair_instruction", "Masukkan kode yang muncul di TV", "Enter the code shown on the TV")
s("pair_wrong", "Kode tidak cocok", "Code does not match"); s("pair_malformed", "Kode harus 6 karakter 0–9 atau A–F", "The code must be 6 characters, 0–9 or A–F")
s("pair_rejected", "TV menolak pairing. Mulai lagi dari TV", "The TV rejected pairing. Start again from the TV")
s("pair_unexpected", "Balasan TV tidak dikenali. Coba lagi", "Unexpected reply from the TV. Try again")
s("pair_timeout", "TV tidak merespons. Coba lagi", "The TV did not respond. Try again"); s("pair_connecting", "Menghubungkan…", "Connecting…")
s("cd_pair_code", "Kode yang dimasukkan: %1$s", "Code entered: %1$s"); s("cd_hex_key", "Karakter %1$s", "Character %1$s")
s("room_title", "Nama ruangan", "Room name"); s("room_hint", "Ruang Tamu", "Living room")
s("bt_guide_title", "Pairing Bluetooth", "Bluetooth pairing")
s("bt_step1", "1. Di TV buka Pengaturan > Remote & Aksesori > Tambah", "1. On the TV open Settings > Remotes & Accessories > Add")
s("bt_step2", "2. Jadikan HP terlihat oleh perangkat lain", "2. Make the phone discoverable")
s("bt_step3", "3. Pilih HP pada daftar di TV", "3. Choose the phone in the TV list")
s("bt_make_discoverable", "Jadikan HP terlihat", "Make phone discoverable"); s("bt_mac_hint", "Alamat MAC TV (AA:BB:CC:DD:EE:FF)", "TV MAC address (AA:BB:CC:DD:EE:FF)")
s("bt_connect", "Sambungkan", "Connect")
s("err_hid_profile", "Profil HID tidak tersedia di HP ini.", "The HID profile is not available on this phone.")
s("err_hid_conflict", "Aplikasi lain sedang memakai fitur Bluetooth HID. Tutup aplikasi remote Bluetooth lain lalu coba lagi.", "Another app is using the Bluetooth HID feature. Close other Bluetooth remote apps and try again.")
s("perm_bluetooth_rationale", "Izin Bluetooth diperlukan untuk memasangkan TV lewat Bluetooth", "Bluetooth permission is needed to pair a TV over Bluetooth")
s("identity_changed_title", "Identitas TV berubah", "TV identity changed")
s("identity_changed_body", "Sertifikat %1$s tidak cocok dengan yang tersimpan. Pair ulang?", "The certificate of %1$s does not match the stored one. Pair again?")
# --- wizard IR
s("ir_title", "Kode IR", "IR codes"); s("ir_search_hint", "Cari merek", "Search brand")
s("ir_testing", "Kode %1$d dari %2$d", "Code %1$d of %2$d")
s("ir_hint_power", "Arahkan ponsel ke TV lalu kirim Power", "Point the phone at the TV and send Power"); s("ir_hint_volume", "Kirim Vol + untuk memastikan", "Send Vol + to confirm")
s("ir_send_power", "Kirim Power", "Send Power"); s("ir_send_volume", "Kirim Vol +", "Send Vol +")
s("ir_works", "Berfungsi", "It works"); s("ir_next", "Tidak, coba berikutnya", "No, try the next one")
s("ir_found", "Kode tersimpan", "Code saved")
s("ir_exhausted", "Tidak ada kode yang cocok. Kirim kode baru lewat GitHub", "No matching code. Submit a new code on GitHub")
s("ir_no_emitter", "Ponsel ini tidak punya pemancar IR", "This phone has no IR emitter")
# --- kesehatan
s("health_title", "Kesehatan koneksi", "Connection health")
s("health_wifi", "Wi-Fi", "Wi-Fi"); s("health_subnet", "Jaringan yang sama dengan TV", "Same network as the TV"); s("health_discovery", "TV ditemukan di jaringan", "TV found on the network")
s("health_notifications", "Izin notifikasi", "Notification permission"); s("health_bt_permission", "Izin Bluetooth", "Bluetooth permission")
s("health_microphone", "Izin mikrofon", "Microphone permission"); s("health_bt_enabled", "Bluetooth aktif", "Bluetooth enabled")
s("health_hid_profile", "Profil HID tersedia", "HID profile available"); s("health_hid_conflict", "Tanpa konflik aplikasi HID", "No HID app conflict")
s("health_ir", "Pemancar IR", "IR emitter"); s("health_battery", "Pengecualian hemat baterai", "Battery optimization exemption")
s("status_ok", "Baik", "OK"); s("status_warning", "Perlu perhatian", "Needs attention"); s("status_problem", "Bermasalah", "Problem")
s("fix_open_wifi", "Buka Wi-Fi", "Open Wi-Fi"); s("fix_open_bluetooth", "Buka Bluetooth", "Open Bluetooth"); s("fix_open_battery", "Kecualikan", "Exempt")
s("fix_run_discovery", "Cari TV", "Find TV"); s("fix_open_app_settings", "Buka pengaturan aplikasi", "Open app settings")
s("health_latency", "Rata-rata %1$d ms, p95 %2$d ms dari %3$d percobaan", "Average %1$d ms, p95 %2$d ms over %3$d attempts"); s("health_latency_none", "TV tidak dapat dijangkau untuk uji koneksi", "The TV could not be reached for the connection test")
s("health_test", "Uji koneksi", "Test connection"); s("health_copy", "Salin laporan", "Copy report")
s("err_subnet_different", "Ponsel dan TV berada di jaringan berbeda (%1$s vs %2$s).", "The phone and the TV are on different networks (%1$s vs %2$s).")
# --- pengaturan
s("settings_title", "Pengaturan", "Settings")
s("set_remote", "Remote", "Remote"); s("set_quick", "Akses cepat", "Quick access"); s("set_display", "Tampilan", "Display"); s("set_channels", "Saluran", "Channels"); s("set_data", "Data", "Data")
s("set_nav_default", "Navigasi bawaan", "Default navigation"); s("nav_dpad", "Tombol arah", "D-pad"); s("nav_touchpad", "Touchpad", "Touchpad")
s("set_physical_volume", "Tombol volume ponsel mengontrol TV", "Phone volume keys control the TV"); s("set_physical_volume_sub", "Hanya saat layar Remote terbuka", "Only while the Remote screen is open")
s("set_haptics", "Getar saat menekan", "Vibrate on press"); s("set_hold_repeat", "Tekan-tahan mengulang", "Hold to repeat")
s("set_enter_ok", "Enter sebagai OK", "Enter as OK"); s("set_enter_ok_sub", "Untuk TV yang tidak menerima Select", "For TVs that do not accept Select")
s("set_touchpad_sensitivity", "Sensitivitas touchpad", "Touchpad sensitivity")
s("set_notification_actions", "Tombol di notifikasi", "Notification buttons"); s("set_notification_actions_sub", "Vol +, Vol − dan Putar/Jeda; tombol Putuskan selalu ada", "Vol +, Vol − and Play/Pause; the Disconnect button is always shown")
s("set_theme", "Tema", "Theme"); s("theme_system", "Sistem", "System"); s("theme_light", "Terang", "Light"); s("theme_dark", "Gelap", "Dark")
s("set_button_size", "Ukuran tombol", "Button size"); s("size_standard", "Standar", "Standard"); s("size_large", "Besar", "Large")
s("set_high_contrast", "Kontras tinggi", "High contrast")
s("set_wake_port", "Eksperimental: bangunkan lewat port 6465", "Experimental: wake over port 6465"); s("set_wake_port_sub", "Mati secara default; belum terverifikasi di perangkat", "Off by default; not yet verified on devices")
s("set_forget_all", "Hapus semua pasangan", "Remove all pairings")
s("set_forget_all_body", "Kunci dan pin sertifikat semua TV dihapus. Pairing harus diulang.", "Keys and certificate pins of all TVs are deleted. Pairing must be repeated.")
# --- tentang
# --- log sistem (diagnostik lokal)
s("log_title", "Log sistem", "System log")
s("log_privacy", "Kode pairing, teks ketikan, dan alamat lengkap disamarkan. Isi tetap perlu diperiksa sebelum dibagikan.", "Pairing codes, typed text, and full addresses are masked. Still check the contents before sharing.")
s("log_filter_all", "Semua", "All"); s("log_filter_info", "Info", "Info"); s("log_filter_warn", "Peringatan", "Warning"); s("log_filter_error", "Galat", "Error")
s("log_copy", "Salin", "Copy"); s("log_share", "Bagikan", "Share"); s("log_clear", "Hapus", "Clear")
s("log_count", "%1$d baris", "%1$d lines"); s("log_empty", "Belum ada log pada filter ini.", "No log entries for this filter.")
s("log_clear_title", "Hapus semua log?", "Clear all logs?"); s("log_clear_body", "Log di perangkat dihapus dan tidak dapat dipulihkan.", "Logs on the device are deleted and cannot be restored.")
s("log_cleared", "Log dihapus", "Log cleared"); s("log_copied", "Laporan disalin", "Report copied"); s("log_share_title", "Bagikan log", "Share log"); s("log_share_failed", "Log gagal disiapkan", "Could not prepare the log")
s("set_diagnostics", "Diagnostik", "Diagnostics")
s("set_verbose_log", "Log rinci", "Verbose log"); s("set_verbose_log_sub", "Merekam tiap tombol dan perintah. Log menjadi lebih besar.", "Records every button and command. The log grows faster.")
s("about_title", "Tentang dan lisensi", "About and licenses"); s("about_version", "Versi %1$s", "Version %1$s")
s("about_privacy", "Tanpa iklan, tanpa pelacak, tanpa akun. Data hanya di perangkat.", "No ads, no trackers, no account. Data stays on the device.")
s("about_disclaimer", "Tidak berafiliasi dengan, dan tidak didukung oleh, merek TV mana pun. Nama merek dipakai hanya untuk deskripsi.", "Not affiliated with or endorsed by any TV brand. Brand names are used for description only.")
s("about_license", "Lisensi aplikasi: Apache-2.0", "App license: Apache-2.0")
s("about_third_party", "Protokol Remote v2 dari androidtvremote2 (Apache-2.0) dan louis49 (MIT); database IR dari flipperdevices/IRDB (MIT). Rincian di berkas NOTICE.", "Remote v2 protocol from androidtvremote2 (Apache-2.0) and louis49 (MIT); IR database from flipperdevices/IRDB (MIT). See the NOTICE file.")
s("about_source", "Kode sumber terbuka; laporan masalah dan kode IR baru diterima lewat repositori proyek.", "Open source; bug reports and new IR codes are welcome in the project repository.")
# --- pemilih TV
s("picker_title", "Pilih TV", "Choose TV"); s("picker_add", "Tambah TV", "Add TV")
s("forget_body", "Kunci dan pin sertifikat TV ini dihapus. Pairing harus diulang.", "The key and certificate pin of this TV are deleted. Pairing must be repeated.")
# --- pesan sementara (snackbar)
s("msg_power_hold", "Tahan setengah detik untuk mengirim Power", "Hold for half a second to send Power")
s("msg_send_failed", "Perintah gagal dikirim", "The command could not be sent")
s("msg_mic_permission", "Izin mikrofon diperlukan untuk bicara ke TV", "Microphone permission is needed to speak to the TV")
s("msg_voice_unavailable", "Asisten TV tidak merespons", "The TV assistant did not respond")
s("msg_voice_busy", "Sesi suara lain sedang berjalan", "Another voice session is running")
s("msg_hid_non_ascii", "Karakter ini tidak didukung via Bluetooth", "These characters are not supported over Bluetooth")

def used_keys():
    keys = set()
    for p in list((ROOT / "app/src/main").rglob("*.kt")) + list((ROOT / "app/src/main").rglob("*.xml")):
        t = p.read_text()
        if p.suffix == ".kt":
            keys |= set(re.findall(r"R\.string\.([a-z0-9_]+)", t))
        elif p.name != "strings.xml":
            keys |= set(re.findall(r"@string/([a-z0-9_]+)", t))
    return keys

PRONOUN = re.compile(r"\b(anda|kamu|saya|aku|engkau|dirimu|-?mu|-?ku)\b", re.I)

def xml(idx):
    out = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    for k, v in S.items():
        text = escape(v[idx]).replace("'", "\\'")
        out.append(f'    <string name="{k}">{text}</string>')
    out.append("</resources>"); return "\n".join(out) + "\n"

def main():
    errs = []
    used = used_keys()
    missing = sorted(used - set(S)); unused = sorted(set(S) - used)
    if missing: errs.append(f"dipakai tetapi tidak terdefinisi: {missing}")
    if unused: errs.append(f"terdefinisi tetapi tidak dipakai: {unused}")
    for k, (idn, en) in S.items():
        if PRONOUN.search(re.sub(r"%\d\$[sd]", "", idn)): errs.append(f"kata ganti pada teks ID '{k}': {idn}")
        if len(re.findall(r"%\d\$[sd]", idn)) != len(re.findall(r"%\d\$[sd]", en)): errs.append(f"placeholder ID/EN beda: {k}")
    if errs: print("\n".join(errs)); sys.exit(1)
    if "--check" not in sys.argv:
        (ROOT / "app/src/main/res/values").mkdir(parents=True, exist_ok=True); (ROOT / "app/src/main/res/values-en").mkdir(parents=True, exist_ok=True)
        (ROOT / "app/src/main/res/values/strings.xml").write_text(xml(0)); (ROOT / "app/src/main/res/values-en/strings.xml").write_text(xml(1))
    print(f"OK: {len(S)} string ID+EN, tanpa kata ganti pada teks ID.")

main()
