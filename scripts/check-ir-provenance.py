#!/usr/bin/env python3
"""Gagal bila ada berkas di ir-db/ tanpa entri provenance atau dengan lisensi di luar daftar (FR-IR-004)."""
import json, pathlib, sys

ALLOWED_LICENSES = {"CC0-1.0", "MIT"}
REQUIRED = ("source", "commit", "license")

def check(root: pathlib.Path) -> list[str]:
    errors = []
    prov_path = root / "PROVENANCE.json"
    if not prov_path.exists():
        return [f"{prov_path} tidak ada"]
    entries = json.loads(prov_path.read_text())
    if not isinstance(entries, dict):
        return ["PROVENANCE.json harus berupa objek {path: {source, commit, license}}"]
    files = sorted(str(p.relative_to(root)) for p in root.rglob("*")
                   if p.is_file() and p.name not in ("PROVENANCE.json", "README.md") and "LICENSES" not in p.relative_to(root).parts)
    for f in files:
        e = entries.get(f)
        if e is None:
            errors.append(f"tanpa provenance: {f}")
            continue
        for k in REQUIRED:
            if not e.get(k):
                errors.append(f"{f}: field '{k}' kosong")
        if e.get("license") not in ALLOWED_LICENSES:
            errors.append(f"{f}: lisensi '{e.get('license')}' tidak diizinkan")
    for f in entries:
        if f not in files:
            errors.append(f"provenance tanpa berkas: {f}")
    return errors

if __name__ == "__main__":
    root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else pathlib.Path(__file__).resolve().parent.parent / "ir-db")
    errs = check(root)
    print("\n".join(errs) if errs else f"OK: provenance lengkap untuk {root}")
    sys.exit(1 if errs else 0)
