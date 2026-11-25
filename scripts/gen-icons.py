#!/usr/bin/env python3
"""Sumber tunggal ikon Byremote TV. Menghasilkan vektor Android dan SVG dari satu geometri:
  app/src/main/res/mipmap-anydpi/ic_launcher.xml (+ _round), drawable/ic_launcher_{background,foreground,monochrome}.xml,
  drawable/ic_stat_remote.xml (notifikasi dan ubin), drawable/ic_action_*.xml (aksi notifikasi), docs/brand/icon.svg.
Konsep: D-pad empat segmen melengkung berujung lurus mengelilingi tombol bulat oranye berisi segitiga putar; datar dengan garis tepi graphite di atas latar krem.
Pemakaian: gen-icons.py [--check]  (--check gagal bila berkas di repo berbeda dari hasil skrip)."""
import math, pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
OUT = {}

def pt(cx, cy, r, deg):  # derajat: 0 = atas, searah jarum jam
    a = math.radians(deg)
    return cx + r * math.sin(a), cy - r * math.cos(a)

def f(v): return ("%.2f" % v).rstrip("0").rstrip(".")

def circle(cx, cy, r): return f"M{f(cx - r)},{f(cy)}a{f(r)},{f(r)} 0 1 1 {f(2 * r)},0a{f(r)},{f(r)} 0 1 1 {f(-2 * r)},0z"

# --- geometri ikon peluncur (kanvas 108, zona aman 66 => jari-jari 33 termasuk garis tepi)
# Konsep: D-pad (empat segmen melengkung dengan ujung potongan lurus) mengelilingi tombol bulat berisi segitiga putar. Datar, bergaris tepi tegas.
# Palet "gelap + aksen oranye": latar hampir hitam, segmen krem, tombol tengah oranye cerah dengan segitiga gelap; garis tepi sewarna latar (memperhalus segmen).
C = 54; R_OUT = 30.5; R_IN = 21.0; SPAN = 70.0   # SPAN: lebar sudut tiap segmen (derajat)
CENTER_R = 13.5; STROKE = 4.2
BGC = "#FF15161A"; INK = BGC; CREAM = "#FFF4F0E6"; CENTER = "#FFFF6A2B"; TRI = "#FF15161A"
SEG_COLORS = [CREAM] * 4

def sector(cx, cy, r_in, r_out, a0, a1):
    x0, y0 = pt(cx, cy, r_out, a0); x1, y1 = pt(cx, cy, r_out, a1); x2, y2 = pt(cx, cy, r_in, a1); x3, y3 = pt(cx, cy, r_in, a0)
    return f"M{f(x0)},{f(y0)}A{f(r_out)},{f(r_out)} 0 0 1 {f(x1)},{f(y1)}L{f(x2)},{f(y2)}A{f(r_in)},{f(r_in)} 0 0 0 {f(x3)},{f(y3)}z"

def segments(cx, cy, r_in, r_out, span):
    return "".join(sector(cx, cy, r_in, r_out, c - span / 2, c + span / 2) for c in (0, 90, 180, 270))

def seg_list(cx, cy, r_in, r_out, span):
    return [sector(cx, cy, r_in, r_out, c - span / 2, c + span / 2) for c in (0, 90, 180, 270)]

def triangle(cx, cy, k):  # segitiga putar, sedikit ke kanan agar tampak seimbang secara optik
    return f"M{f(cx - 3.6*k)},{f(cy - 7.2*k)}L{f(cx + 8.4*k)},{f(cy)}L{f(cx - 3.6*k)},{f(cy + 7.2*k)}z"

HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Dihasilkan scripts/gen-icons.py; jangan diedit tangan. -->\n'
SEG = segments(C, C, R_IN, R_OUT, SPAN)
OUT[RES / "drawable/ic_launcher_background.xml"] = HEAD + f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z" android:fillColor="{BGC}" />
</vector>
'''
SEG_XML = "".join(f'''    <path android:pathData="{d}" android:fillColor="{col}" android:strokeColor="{INK}" android:strokeWidth="{f(STROKE)}" android:strokeLineJoin="round" />\n''' for d, col in zip(seg_list(C, C, R_IN, R_OUT, SPAN), SEG_COLORS))
OUT[RES / "drawable/ic_launcher_foreground.xml"] = HEAD + f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
{SEG_XML}    <path android:pathData="{circle(C, C, CENTER_R)}" android:fillColor="{CENTER}" android:strokeColor="{INK}" android:strokeWidth="{f(STROKE)}" />
    <path android:pathData="{triangle(C, C, 1.0)}" android:fillColor="{TRI}" android:strokeColor="{TRI}" android:strokeWidth="3" android:strokeLineJoin="round" />
</vector>
'''
OUT[RES / "drawable/ic_launcher_monochrome.xml"] = HEAD + f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="{SEG}" android:fillColor="#FF000000" android:strokeColor="#FF000000" android:strokeWidth="{f(STROKE)}" android:strokeLineJoin="round" />
    <path android:pathData="{circle(C, C, CENTER_R + STROKE / 2)}{triangle(C, C, 1.0)}" android:fillType="evenOdd" android:fillColor="#FF000000" />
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

# --- ikon kecil monokrom 24dp (notifikasi, ubin): empat segmen terisi + tombol tengah berlubang segitiga putar
K = 24 / 108.0 * 1.55   # skala: ikon kecil memakai bentuk lebih besar dalam kanvasnya
SC = 12
OUT[RES / "drawable/ic_stat_remote.xml"] = HEAD + f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:pathData="{segments(SC, SC, 7.3, 11.0, 66)}" android:fillColor="#FFFFFFFF" />
    <path android:pathData="{circle(SC, SC, 4.9)}{triangle(SC, SC, 0.36)}" android:fillType="evenOdd" android:fillColor="#FFFFFFFF" />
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

# --- SVG master (kanvas 108 penuh, tanpa topeng): dipakai untuk render PNG 512 dan pratinjau
def svg(rounded=0):
    sw = f(STROKE); hx = lambda c: "#" + c[3:]
    segs = "".join(f'<path d="{d}" fill="{hx(col)}" stroke="{hx(INK)}" stroke-width="{sw}" stroke-linejoin="round"/>' for d, col in zip(seg_list(C, C, R_IN, R_OUT, SPAN), SEG_COLORS))
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="512" height="512">
<rect width="108" height="108" rx="{rounded}" fill="{hx(BGC)}"/>
{segs}
<circle cx="{C}" cy="{C}" r="{CENTER_R}" fill="{hx(CENTER)}" stroke="{hx(INK)}" stroke-width="{sw}"/>
<path d="{triangle(C, C, 1.0)}" fill="{hx(TRI)}" stroke="{hx(TRI)}" stroke-width="3" stroke-linejoin="round"/>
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
