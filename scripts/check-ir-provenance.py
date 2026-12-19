#!/usr/bin/env python3
"""Gagal bila ada berkas di ir-db/ tanpa provenance lengkap/valid (FR-IR-004).

Hanya dua pengecualian sempit: README.md di akar ir-db dan LICENSES/*.txt di akar ir-db.
Entri wajib: source (https), path, commit (hex 7-40), license (di daftar), dan sha256 isi berkas (diverifikasi).
"""
import hashlib, json, pathlib, re, sys

ALLOWED_LICENSES = {"CC0-1.0", "MIT"}
REQUIRED = ("source", "path", "commit", "license", "sha256")

def exempt(rel: pathlib.PurePosixPath) -> bool:
    return str(rel) in ("PROVENANCE.json", "README.md") or (len(rel.parts) == 2 and rel.parts[0] == "LICENSES" and rel.suffix == ".txt")

def check(root: pathlib.Path) -> list[str]:
    if not root.is_dir():
        return [f"{root} bukan direktori"]
    prov_path = root / "PROVENANCE.json"
    if not prov_path.exists():
        return [f"{prov_path} tidak ada"]
    try:
        entries = json.loads(prov_path.read_text())
    except json.JSONDecodeError as e:
        return [f"PROVENANCE.json bukan JSON valid: {e}"]
    if not isinstance(entries, dict):
        return ["PROVENANCE.json harus berupa objek {path: {...}}"]
    errors = []
    files = sorted(str(pathlib.PurePosixPath(p.relative_to(root).as_posix())) for p in root.rglob("*")
                   if p.is_file() and ".claude" not in p.relative_to(root).parts and not exempt(pathlib.PurePosixPath(p.relative_to(root).as_posix())))
    for f in files:
        e = entries.get(f)
        if not isinstance(e, dict):
            errors.append(f"tanpa provenance: {f}")
            continue
        for k in REQUIRED:
            if not e.get(k):
                errors.append(f"{f}: field '{k}' kosong")
        if e.get("license") not in ALLOWED_LICENSES:
            errors.append(f"{f}: lisensi '{e.get('license')}' tidak diizinkan")
        if not str(e.get("source", "")).startswith("https://"):
            errors.append(f"{f}: source harus URL https")
        if not re.fullmatch(r"[0-9a-f]{7,40}", str(e.get("commit", ""))):
            errors.append(f"{f}: commit bukan hash git heksadesimal")
        if e.get("sha256") and e["sha256"] != hashlib.sha256((root / f).read_bytes()).hexdigest():
            errors.append(f"{f}: sha256 tidak cocok dengan isi berkas (diubah setelah impor?)")
    for f in entries:
        if f not in files:
            errors.append(f"provenance tanpa berkas: {f}")
    return errors

if __name__ == "__main__":
    root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else pathlib.Path(__file__).resolve().parent.parent / "ir-db")
    errs = check(root)
    print("\n".join(errs) if errs else f"OK: provenance lengkap untuk {root}")
    sys.exit(1 if errs else 0)
