#!/usr/bin/env bash
# Membangun modul Magisk "Byremote BT HID Enabler": overlay statis yang menyalakan konfigurasi profile_supported_hid_device (dan nama lamanya
# profile_supported_hidd) pada aplikasi Bluetooth sistem. PERCOBAAN: ditulis dari sumber komunitas (Android 9-10); belum diuji di Android 17.
# Pemakaian: tools/bt-hid-enabler/build.sh   -> dist/byremote-bt-hid-enabler-magisk.zip
# Butuh: aapt2, apksigner, zipalign (Android SDK build-tools), keytool, zip.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"; root="$(cd "$here/../.." && pwd)"
SDK="${ANDROID_HOME:-/opt/android-sdk}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
JAR="$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)/android.jar"
work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT
mod="$work/module"; mkdir -p "$mod/system/product/overlay"
keytool -genkeypair -keystore "$work/k.jks" -storepass overlay -keypass overlay -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=byremote-overlay" >/dev/null 2>&1

# Dua target umum: aplikasi Bluetooth AOSP dan versi Google (Mainline). Overlay statis untuk paket yang tidak ada diabaikan sistem.
build_overlay() { # nama target
  local name="$1" target="$2" d="$work/$1"; mkdir -p "$d/res/values"
  cat > "$d/AndroidManifest.xml" <<XML
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="id.byremote.overlay.bthid.$name">
    <overlay android:targetPackage="$target" android:isStatic="true" android:priority="9999" />
    <application android:hasCode="false" />
</manifest>
XML
  cat > "$d/res/values/config.xml" <<XML
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <bool name="profile_supported_hid_device">true</bool>
    <bool name="profile_supported_hidd">true</bool>
</resources>
XML
  "$BT/aapt2" compile --dir "$d/res" -o "$d/res.zip"
  "$BT/aapt2" link -o "$d/unsigned.apk" --manifest "$d/AndroidManifest.xml" -I "$JAR" --min-sdk-version 28 --target-sdk-version 36 --auto-add-overlay "$d/res.zip"
  "$BT/zipalign" -f 4 "$d/unsigned.apk" "$d/aligned.apk"
  "$BT/apksigner" sign --v4-signing-enabled false --ks "$work/k.jks" --ks-pass pass:overlay --key-pass pass:overlay --out "$mod/system/product/overlay/ByremoteBtHid_$name.apk" "$d/aligned.apk"
}
build_overlay aosp com.android.bluetooth
build_overlay google com.google.android.bluetooth

cat > "$mod/module.prop" <<'PROP'
id=byremote_bt_hid_enabler
name=Byremote BT HID Enabler
version=0.1
versionCode=1
author=Byremote
description=Menyalakan profil Bluetooth HID Device (HP sebagai keyboard/mouse/gamepad) lewat overlay. PERCOBAAN; hapus modul untuk membatalkan.
PROP
mkdir -p "$root/dist"
out="$root/dist/byremote-bt-hid-enabler-magisk.zip"; rm -f "$out"
( cd "$mod" && zip -qr "$out" . )
echo "OK: $out"
for a in "$mod"/system/product/overlay/*.apk; do "$BT/apksigner" verify "$a" >/dev/null && echo "apksigner OK: $(basename "$a")"; "$BT/aapt2" dump overlay "$a" 2>/dev/null | head -3 || true; done
