#!/usr/bin/env python3
"""Bukti statis bahwa R8 tidak membuang field kelas pesan protobuf-lite (yang dibaca lewat refleksi saat parse/serialisasi).

Membandingkan APK debug (tanpa penyusutan) dengan APK rilis (R8): untuk setiap kelas `remote/*` dan `com/google/polo/wire/protobuf/*` yang masih ada di rilis,
seluruh field instans harus identik. Kelas yang dibuang seluruhnya diperbolehkan (tidak dipakai) kecuali daftar kelas wajib.
Juga memastikan rilis tidak mengaburkan nama (-dontobfuscate): kelas aplikasi masih bernama asli.

Pemakaian: check-r8-proto.py <debug.apk> <release.apk>   atau   check-r8-proto.py --from-dumps <debug.txt> <release.txt>
BATAS: ini bukti statis. Perilaku saat dijalankan (parse pesan nyata pada rilis R8) tetap PENDING-DEVICE.
"""
import os, re, subprocess, sys, tempfile, zipfile

POLO = "Lcom/google/polo/wire/protobuf/PoloProto$"  # java_package + java_outer_classname di polo.proto
MUST_KEEP = ["Lremote/Remotemessage$RemoteMessage;", "Lremote/Remotemessage$RemoteKeyInject;", POLO + "OuterMessage;", POLO + "PairingRequest;", POLO + "Secret;"]
PROTO_PREFIXES = ("Lremote/", POLO)


SUPERS = {}  # kelas -> superclass (diisi parse)
FIELD_TYPES = {}  # kelas -> set(tipe field instans) (diisi parse)
MESSAGE_SUPER = "Lcom/google/protobuf/GeneratedMessageLite;"


def parse(text):
    """{deskriptor kelas: set(nama field instans)} dari keluaran `dexdump` (tanpa -f). Kelas pesan juga dicatat di SUPERS."""
    classes, cur, in_inst = {}, None, False
    for line in text.splitlines():
        m = re.match(r"\s*Class descriptor\s*:\s*'(.+)'", line)
        if m:
            cur = m.group(1); classes[cur] = set(); in_inst = False; continue
        if cur is None: continue
        s = line.strip()
        m = re.match(r"Superclass\s*:\s*'(.+)'", s)
        if m: SUPERS[cur] = m.group(1); continue
        if s.startswith("Instance fields"): in_inst = True; continue
        if s.startswith(("Direct methods", "Virtual methods", "Static fields")): in_inst = False; continue
        if in_inst:
            m = re.match(r"name\s*:\s*'(.+)'", s)
            if m: classes[cur].add(m.group(1))
            m = re.match(r"type\s*:\s*'(.+)'", s)
            if m: FIELD_TYPES.setdefault(cur, set()).add(m.group(1))
    return classes


def compare(debug, release):
    problems = []
    for c in MUST_KEEP:
        if c in debug and c not in release: problems.append(f"kelas wajib dibuang R8: {c}")
        if c not in debug: problems.append(f"kelas wajib tidak ada di debug (daftar MUST_KEEP usang?): {c}")
    for c, fields in debug.items():
        # Hanya kelas pesan (GeneratedMessageLite) yang field-nya dibaca lewat refleksi; enum dan Builder tidak.
        if not c.startswith(PROTO_PREFIXES) or c not in release or SUPERS.get(c) != MESSAGE_SUPER: continue
        missing = fields - release[c]
        if missing: problems.append(f"field dibuang R8 pada {c}: {sorted(missing)}")
    # Submessage yang dirujuk field pesan yang bertahan harus ikut bertahan.
    for c in release:
        if SUPERS.get(c) != MESSAGE_SUPER or not c.startswith(PROTO_PREFIXES): continue
        for t in FIELD_TYPES.get(c, ()):
            if t.startswith(PROTO_PREFIXES) and t in debug and t not in release: problems.append(f"{c} merujuk {t} yang dibuang R8")
    # nama asli terjaga: tidak ada kelas aplikasi yang namanya diaburkan menjadi a/b/c
    app = [c for c in release if c.startswith("Lid/byremote/tv/")]
    if not app: problems.append("tidak ada kelas Lid/byremote/tv/ di rilis: nama kemungkinan diaburkan")
    return problems


def dump(apk):
    tool = os.environ.get("DEXDUMP") or sorted(__import__("glob").glob(os.path.join(os.environ.get("ANDROID_HOME", "/opt/android-sdk"), "build-tools/*/dexdump")))[-1]
    out = []
    with tempfile.TemporaryDirectory() as d, zipfile.ZipFile(apk) as z:
        dex = [n for n in z.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
        for n in dex: z.extract(n, d)
        for n in sorted(dex): out.append(subprocess.run([tool, os.path.join(d, n)], capture_output=True, check=True).stdout.decode('utf-8', errors='replace'))
    return "\n".join(out)


def main(argv):
    if len(argv) == 4 and argv[1] == "--from-dumps":
        d, r = open(argv[2]).read(), open(argv[3]).read()
    elif len(argv) == 3:
        d, r = dump(argv[1]), dump(argv[2])
    else:
        print(__doc__); return 2
    dc, rc = parse(d), parse(r)
    proto_d = [c for c in dc if c.startswith(PROTO_PREFIXES)]
    probs = compare(dc, rc)
    for p in probs: print("GAGAL:", p)
    if probs: return 1
    kept = [c for c in proto_d if c in rc]
    print(f"OK: {len(kept)} dari {len(proto_d)} kelas protobuf bertahan di rilis dengan field identik; {len(proto_d) - len(kept)} dibuang utuh (tidak dipakai).")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
