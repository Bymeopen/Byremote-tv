#!/usr/bin/env python3
"""Mengimpor berkas AC dari klon PENUH (riwayat lengkap) Lucaslhm/Flipper-IRDB ke ir-db/ac/ dan menambah PROVENANCE.json.

Lisensi CC0-1.0 repositori itu hanya mencakup commit SETELAH 2319685 (README repositori). Karena itu hanya berkas yang
pertama kali ditambahkan SETELAH commit itu yang diimpor; berkas lama dilewati (lisensinya tidak dinyatakan).
Pemakaian: import-flipper-ac.py <klon-Flipper-IRDB>   (klon: git clone --filter=blob:none, lalu git fetch --unshallow bila dangkal)
"""
import hashlib, json, pathlib, shutil, subprocess, sys

CUTOFF = "2319685f2cbf0cd3f809609622cade14d24fb819"
SOURCE = "https://github.com/Lucaslhm/Flipper-IRDB"

def git(clone, *args):
    return subprocess.run(["git", "-C", str(clone), *args], capture_output=True, text=True)

def main():
    if len(sys.argv) != 2: sys.exit(__doc__)
    clone = pathlib.Path(sys.argv[1])
    lic = (clone / "LICENSE").read_text()
    if "CC0 1.0 Universal" not in lic: sys.exit("LICENSE klon bukan CC0 1.0; hentikan dan periksa")
    if git(clone, "cat-file", "-t", CUTOFF).stdout.strip() != "commit": sys.exit("riwayat tidak lengkap (commit batas lisensi tak ada); jalankan git fetch --unshallow")
    head = git(clone, "rev-parse", "HEAD").stdout.strip()
    out = pathlib.Path(__file__).resolve().parent.parent / "ir-db"
    prov_path = out / "PROVENANCE.json"
    prov = {k: v for k, v in json.loads(prov_path.read_text()).items() if not k.startswith("ac/")}
    if (out / "ac").exists(): shutil.rmtree(out / "ac")
    kept = skipped = 0
    for f in sorted((clone / "ACs").rglob("*.ir")):
        rel_repo = f.relative_to(clone).as_posix()
        added = git(clone, "log", "--diff-filter=A", "--format=%H", "-1", "--", rel_repo).stdout.strip()
        covered = added and added != CUTOFF and git(clone, "merge-base", "--is-ancestor", CUTOFF, added).returncode == 0
        if not covered: skipped += 1; continue
        rel = f"ac/{f.parent.name.replace(' ', '_')}/{f.name.replace(' ', '_')}"
        dest = out / rel; dest.parent.mkdir(parents=True, exist_ok=True); dest.write_text(f.read_text(errors="replace"))
        prov[rel] = {"source": SOURCE, "path": rel_repo, "commit": added, "license": "CC0-1.0", "sha256": hashlib.sha256(dest.read_bytes()).hexdigest()}
        kept += 1
    (out / "LICENSES").mkdir(exist_ok=True)
    (out / "LICENSES" / "Lucaslhm-Flipper-IRDB-CC0.txt").write_text(lic)
    prov_path.write_text(json.dumps(prov, indent=1, sort_keys=True) + "\n")
    print(f"AC: {kept} diimpor, {skipped} dilewati (sebelum commit batas CC0); HEAD klon {head}")

main()
