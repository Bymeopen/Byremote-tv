#!/usr/bin/env python3
"""Sumber tunggal ikon Byremote TV. Menghasilkan vektor Android dan SVG dari satu geometri:
  app/src/main/res/mipmap-anydpi/ic_launcher.xml (+ _round), drawable/ic_launcher_{background,foreground,monochrome}.xml,
  drawable/ic_stat_remote.xml (notifikasi dan ubin), drawable/ic_action_*.xml (aksi notifikasi), docs/brand/icon.svg.
Konsep: cincin D-pad empat segmen (cincin klikpad Konsep A) dengan tombol OK oranye di tengah (warna Power/LED).
Pemakaian: gen-icons.py [--check]  (--check gagal bila berkas di repo berbeda dari hasil skrip)."""
import math, pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
OUT = {}

def pt(cx, cy, r, deg):  # derajat: 0 = atas, searah jarum jam
    a = math.radians(deg)
    return cx + r * math.sin(a), cy - r * math.cos(a)

def f(v): return ("%.2f" % v).rstrip("0").rstrip(".")

def ring_paths(cx, cy, r, trim_deg):
    """Empat busur (atas, kanan, bawah, kiri); tiap busur selebar 90° dikurangi trim di kedua ujung."""
    ds = []
    for c in (0, 90, 180, 270):
        x0, y0 = pt(cx, cy, r, c - 45 + trim_deg); x1, y1 = pt(cx, cy, r, c + 45 - trim_deg)
        ds.append(f"M{f(x0)},{f(y0)}A{f(r)},{f(r)} 0 0 1 {f(x1)},{f(y1)}")
    return ds

def circle(cx, cy, r): return f"M{f(cx - r)},{f(cy)}a{f(r)},{f(r)} 0 1 1 {f(2 * r)},0a{f(r)},{f(r)} 0 1 1 {f(-2 * r)},0z"

# --- geometri ikon peluncur (kanvas 108, zona aman 66)
C = 54; R = 25.25; W = 9.5; CAP = W / 2; OK_R = 10.5
TRIM = math.degrees((3.0 / 2 + CAP) / R)  # celah terlihat 3 satuan antar ujung membulat

HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Dihasilkan scripts/gen-icons.py; jangan diedit tangan. -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"'

def grad(kind, **kw):
    attrs = " ".join(f'android:{k}="{v}"' for k, v in kw.items())
    return f'<aapt:attr name="android:fillColor"><gradient android:type="{kind}" {attrs} /></aapt:attr>'

# latar: graphite
OUT[RES / "drawable/ic_launcher_background.xml"] = HEAD + f'''<vector {NS} android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108" android:startColor="#FF383A40" android:endColor="#FF17181B" /></aapt:attr>
    </path>
</vector>
'''
ring = "".join(ring_paths(C, C, R, TRIM))
OUT[RES / "drawable/ic_launcher_foreground.xml"] = HEAD + f'''<vector {NS} android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="{ring}" android:strokeWidth="{f(W)}" android:strokeLineCap="round" android:fillColor="#00000000">
        <aapt:attr name="android:strokeColor"><gradient android:type="linear" android:startX="54" android:startY="24" android:endX="54" android:endY="84" android:startColor="#FFFAF7F0" android:endColor="#FFD9D4C8" /></aapt:attr>
    </path>
    <path android:pathData="{circle(C, C, OK_R)}">
        <aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="54" android:startY="43.5" android:endX="54" android:endY="64.5" android:startColor="#FFFF7A42" android:endColor="#FFDB4F1B" /></aapt:attr>
    </path>
</vector>
'''
OUT[RES / "drawable/ic_launcher_monochrome.xml"] = HEAD + f'''<vector {NS} android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="{ring}" android:strokeWidth="{f(W)}" android:strokeLineCap="round" android:strokeColor="#FF000000" android:fillColor="#00000000" />
    <path android:pathData="{circle(C, C, OK_R)}" android:fillColor="#FF000000" />
</vector>
'''
ADAPTIVE = HEAD + '''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''
OUT[RES / "mipmap-anydpi/ic_launcher.xml"] = ADAPTIVE
OUT[RES / "mipmap-anydpi/ic_launcher_round.xml"] = ADAPTIVE

# --- ikon kecil monokrom 24dp (notifikasi, ubin): cincin 4 segmen + titik OK
SC = 12; SR = 8.1; SW = 2.7; SOK = 3.1
STRIM = math.degrees((1.0 / 2 + SW / 2) / SR)
sring = "".join(ring_paths(SC, SC, SR, STRIM))
OUT[RES / "drawable/ic_stat_remote.xml"] = HEAD + f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:pathData="{sring}" android:strokeWidth="{f(SW)}" android:strokeLineCap="round" android:strokeColor="#FFFFFFFF" android:fillColor="#00000000" />
    <path android:pathData="{circle(SC, SC, SOK)}" android:fillColor="#FFFFFFFF" />
</vector>
'''
# --- ikon aksi notifikasi (24dp, putih): dibuat dari bentuk dasar sendiri
def icon24(body): return HEAD + f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n{body}</vector>\n'
fill = lambda d: f'    <path android:pathData="{d}" android:fillColor="#FFFFFFFF" />\n'
stroke = lambda d, w=2: f'    <path android:pathData="{d}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:strokeColor="#FFFFFFFF" android:fillColor="#00000000" />\n'
speaker = "M3,9.5h3.5l4.5,-4v13l-4.5,-4h-3.5z"
OUT[RES / "drawable/ic_action_vol_up.xml"] = icon24(fill(speaker) + stroke("M14.5,9a4,4 0 0 1 0,6") + stroke("M17.2,6.3a8,8 0 0 1 0,11.4"))
OUT[RES / "drawable/ic_action_vol_down.xml"] = icon24(fill(speaker) + stroke("M14.5,9a4,4 0 0 1 0,6"))
OUT[RES / "drawable/ic_action_play_pause.xml"] = icon24(fill("M3.5,5.5v13l7.5,-6.5z") + fill("M13.5,5.5h2.4v13h-2.4z") + fill("M18,5.5h2.4v13h-2.4z"))
OUT[RES / "drawable/ic_action_disconnect.xml"] = icon24(stroke("M12,3.5v8.5") + stroke("M7.2,6.6a7.5,7.5 0 1 0 9.6,0", 2))

# --- SVG pratinjau (kanvas 108 penuh, tanpa topeng): dipakai untuk render PNG 512 dan lembar pratinjau
def svg(rounded=0):
    segs = "".join(f'<path d="{d}"/>' for d in ring_paths(C, C, R, TRIM))
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="512" height="512">
<defs>
<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#383A40"/><stop offset="1" stop-color="#17181B"/></linearGradient>
<linearGradient id="rg" gradientUnits="userSpaceOnUse" x1="54" y1="24" x2="54" y2="84"><stop offset="0" stop-color="#FAF7F0"/><stop offset="1" stop-color="#D9D4C8"/></linearGradient>
<linearGradient id="ok" gradientUnits="userSpaceOnUse" x1="54" y1="43.5" x2="54" y2="64.5"><stop offset="0" stop-color="#FF7A42"/><stop offset="1" stop-color="#DB4F1B"/></linearGradient>
</defs>
<rect width="108" height="108" rx="{rounded}" fill="url(#bg)"/>
<g fill="none" stroke="url(#rg)" stroke-width="{f(W)}" stroke-linecap="round">{segs}</g>
<circle cx="{C}" cy="{C}" r="{OK_R}" fill="url(#ok)"/>
</svg>
'''
OUT[ROOT / "docs/brand/icon.svg"] = svg(0)

if __name__ == "__main__":
    check = "--check" in sys.argv
    bad = 0
    for path, text in OUT.items():
        if check:
            if not path.exists() or path.read_text() != text: print("BERBEDA:", path.relative_to(ROOT)); bad = 1
        else:
            path.parent.mkdir(parents=True, exist_ok=True); path.write_text(text)
    if check: print("OK: ikon sinkron dengan skrip." if not bad else "GAGAL"); sys.exit(bad)
    print(f"{len(OUT)} berkas ikon dihasilkan.")
