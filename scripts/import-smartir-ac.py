#!/usr/bin/env python3
"""Mengimpor kode AC Broadlink (Base64) dari klon SmartIR (smartHomeHub/SmartIR, MIT) ke ir-db/ac-smartir/ dan menambah PROVENANCE.json.

Pemakaian: import-smartir-ac.py <klon-SmartIR>   (klon: git clone --filter=blob:none --sparse, lalu sparse-checkout set codes/climate)
Berkas dimampatkan (JSON ringkas; koma tertinggal di sumber dibuang). Hanya supportedController=Broadlink dan commandsEncoding=Base64.
Lisensi MIT dari LICENSE klon (wajib berawalan 'MIT License'); teks disalin ke ir-db/LICENSES.
"""
import hashlib, json, pathlib, re, shutil, subprocess, sys

SOURCE = "https://github.com/smartHomeHub/SmartIR"

def lenient(path):
    t = path.read_text(encoding="utf-8", errors="replace")
    return json.loads(re.sub(r",\s*([}\]])", r"\1", t))

def safe(s):
    return re.sub(r"[^A-Za-z0-9._-]+", "_", s.strip()) or "Lainnya"

def main():
    if len(sys.argv) != 2: sys.exit(__doc__)
    clone = pathlib.Path(sys.argv[1])
    lic = (clone / "LICENSE").read_text()
    if not lic.lstrip().startswith("MIT License"): sys.exit("LICENSE klon bukan MIT; hentikan dan periksa")
    commit = subprocess.run(["git", "-C", str(clone), "rev-parse", "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
    out = pathlib.Path(__file__).resolve().parent.parent / "ir-db"
    prov_path = out / "PROVENANCE.json"
    prov = {k: v for k, v in json.loads(prov_path.read_text()).items() if not k.startswith("ac-smartir/")}
    if (out / "ac-smartir").exists(): shutil.rmtree(out / "ac-smartir")
    kept = skipped = 0
    for f in sorted((clone / "codes/climate").glob("*.json"), key=lambda p: int(p.stem) if p.stem.isdigit() else 0):
        try: d = lenient(f)
        except Exception: skipped += 1; continue
        if d.get("supportedController") != "Broadlink" or d.get("commandsEncoding") != "Base64" or not isinstance(d.get("commands"), dict): skipped += 1; continue
        rel = f"ac-smartir/{safe(str(d.get('manufacturer', 'Lainnya')))}/{f.stem}.json"
        dest = out / rel; dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(json.dumps(d, separators=(",", ":"), ensure_ascii=False))
        prov[rel] = {"source": SOURCE, "path": f"codes/climate/{f.name}", "commit": commit, "license": "MIT", "sha256": hashlib.sha256(dest.read_bytes()).hexdigest()}
        kept += 1
    (out / "LICENSES").mkdir(exist_ok=True)
    (out / "LICENSES" / "smartHomeHub-SmartIR-MIT.txt").write_text(lic)
    prov_path.write_text(json.dumps(prov, indent=1, sort_keys=True) + "\n")
    print(f"SmartIR AC: {kept} diimpor, {skipped} dilewati (bukan Broadlink Base64 atau tak terbaca); commit {commit}")

main()
