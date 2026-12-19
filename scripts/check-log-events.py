#!/usr/bin/env python3
"""FR-SEC-001: setiap pemanggilan `log.log(...)` di kode produksi memakai nama peristiwa literal yang valid (`^[a-z][a-z0-9_]{0,63}$`).

Nama dinamis (variabel/interpolasi/penggabungan) bisa memasukkan data pengguna ke log dan membuat `DiagLog` menggantinya dengan
`invalid_event` secara diam-diam. Juga gagal bila pemanggilan log memuat `.message`/`toString()`/stack trace mentah (gunakan `CrashFormat`).
Gagal bila nama field memuat kata sensitif (key, token, code, pin, secret, password, text, audio, samples, cert, fingerprint, pcm, payload): DiagLog akan menyamarkannya dan log kehilangan informasi yang diberi nilai mentah (mis. "key" to teks), karena
redaksi `DiagLog` baru melindungi lewat nama field: field sensitif boleh ada (akan menjadi [REDACTED]) tetapi dilaporkan sebagai peringatan,
bukan kegagalan. Pemakaian: check-log-events.py [akar-repo]
"""
import pathlib, re, sys

root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else pathlib.Path(__file__).resolve().parent.parent)
EVENT = re.compile(r"^[a-z][a-z0-9_]{0,63}$")
# Termasuk pemanggilan aman-null (`log?.log(`) dan nama pembantu `diag`: tanpa ini pemanggilan opsional di driver lolos dari pemeriksaan.
CALL = re.compile(r"\b(?:log|diag)\??\.log\(\s*(?P<arg>[^,)\n]*)")
SENSITIVE = ("key", "token", "code", "pin", "secret", "password", "text", "audio", "samples", "cert", "fingerprint", "pcm", "payload")
bad, events, warn = [], {}, []
files = [p for p in root.rglob("*.kt") if "/src/main/" in p.as_posix() and "/build/" not in p.as_posix() and p.relative_to(root).parts[:1] != (".claude",)]
for p in files:
    for n, line in enumerate(p.read_text().splitlines(), 1):
        if line.lstrip().startswith(("//", "*", "/*")): continue
        for m in CALL.finditer(line):
            arg = m.group("arg").strip()
            lit = re.fullmatch(r'"([^"$\\]*)"', arg)
            rel = f"{p.relative_to(root)}:{n}"
            if not lit: bad.append(f"{rel}: nama peristiwa bukan literal murni: {arg!r}"); continue
            if not EVENT.match(lit.group(1)): bad.append(f"{rel}: nama peristiwa tidak valid: {lit.group(1)!r}"); continue
            events.setdefault(lit.group(1), []).append(rel)
            if re.search(r"\.message\b|\.localizedMessage|\.toString\(\)|stackTraceToString|printStackTrace|\.stackTrace\b", line):
                bad.append(f"{rel}: pemanggilan log memuat pesan/teks pengecualian atau toString() (bisa memuat data pengguna); pakai CrashFormat atau nama kelas")
            for f in re.findall(r'"(\w+)"\s+to\b', line):
                if any(s in f.lower() for s in SENSITIVE): bad.append(f"{rel}: field {f!r} bernama sensitif: nilainya akan SELALU menjadi [REDACTED] dan informasinya hilang; ganti nama (mis. button, trust, hash_ok)")
for w in warn: print("PERINGATAN:", w)
for b in bad: print("GAGAL:", b)
if not files: print("GAGAL: tidak ada berkas produksi"); sys.exit(2)
if bad: sys.exit(1)
print(f"OK: {sum(len(v) for v in events.values())} pemanggilan log, {len(events)} nama peristiwa literal dan valid, {len(warn)} peringatan.")
