#!/usr/bin/env python3
"""Mengimpor subset terkurasi berkas TV dari klon flipperdevices/IRDB (MIT) ke ir-db/ dan menulis PROVENANCE.json.

Pemakaian: import-flipper-irdb.py <klon-IRDB> [--per-brand N]
Syarat berkas: ada sinyal Power dan Vol_up (bentuk 'parsed') dan SEMUA sinyal 'parsed' memakai protokol yang
didukung encoder (berkas campuran dilewati agar wizard konsisten).
Lisensi diambil dari LICENSE klon (harus MIT); commit dari `git rev-parse HEAD` klon.
"""
import argparse, hashlib, json, pathlib, shutil, subprocess, sys

SUPPORTED = {"NEC", "NECext", "Samsung32", "RC5", "SIRC", "SIRC15", "SIRC20"}
BRANDS = ["Samsung", "LG", "Sharp", "TCL", "Polytron", "Xiaomi", "Hisense", "Sony", "Panasonic", "Toshiba",
          "Changhong", "Skyworth", "Philips", "Haier", "Konka", "Aqua", "Coocaa"]
POWER = {"power"}
VOL_UP = {"vol_up", "volume_up", "vol+", "vol_plus", "volup"}
SOURCE = "https://github.com/flipperdevices/IRDB"

def blocks(text):
    out, cur = [], {}
    for line in text.splitlines():
        line = line.strip()
        if line.startswith("#") or not line:
            if cur: out.append(cur); cur = {}
            continue
        if ":" in line:
            k, v = line.split(":", 1)
            if k.strip() == "name" and cur: out.append(cur); cur = {}
            cur[k.strip()] = v.strip()
    if cur: out.append(cur)
    return [b for b in out if "name" in b]

def eligible(text):
    parsed = [b for b in blocks(text) if b.get("type") == "parsed"]
    if not parsed or any(b.get("protocol") not in SUPPORTED for b in parsed):
        return False
    names = {b["name"].lower() for b in parsed}
    return bool(names & POWER) and bool(names & VOL_UP)

def main():
    ap = argparse.ArgumentParser(); ap.add_argument("clone"); ap.add_argument("--per-brand", type=int, default=8)
    a = ap.parse_args()
    clone = pathlib.Path(a.clone)
    lic = (clone / "LICENSE").read_text()
    if not lic.lstrip().startswith("MIT License"):
        sys.exit("LICENSE klon bukan MIT; hentikan dan periksa (Q-17)")
    commit = subprocess.run(["git", "-C", str(clone), "rev-parse", "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
    out = pathlib.Path(__file__).resolve().parent.parent / "ir-db"
    if (out / "tv").exists(): shutil.rmtree(out / "tv")
    prov = {k: v for k, v in json.loads((out / "PROVENANCE.json").read_text()).items() if not k.startswith("tv/")} if (out / "PROVENANCE.json").exists() else {}  # entri ac/ tetap
    for brand in BRANDS:
        base = clone / "database/categories/TVs" / brand
        picked = 0
        for f in (sorted(base.rglob("*.ir")) if base.exists() else []):
            if picked >= a.per_brand: break
            text = f.read_text(errors="replace")
            if not eligible(text): continue
            rel = f"tv/{brand}/{f.name}"
            dest = out / rel; dest.parent.mkdir(parents=True, exist_ok=True); dest.write_text(text)
            prov[rel] = {"source": SOURCE, "path": str(f.relative_to(clone)), "commit": commit, "license": "MIT",
                         "sha256": hashlib.sha256(dest.read_bytes()).hexdigest()}
            picked += 1
        print(f"{brand}: {picked} berkas")
    (out / "LICENSES").mkdir(exist_ok=True)
    (out / "LICENSES" / "flipperdevices-IRDB-MIT.txt").write_text(lic)
    (out / "PROVENANCE.json").write_text(json.dumps(prov, indent=1, sort_keys=True) + "\n")
    print(f"Total {len(prov)} berkas, commit {commit}")

main()
