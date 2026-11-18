#!/usr/bin/env python3
"""Pindai lisensi dependensi runtime APK rilis (M7) dan jaga docs/third-party-licenses.md serta NOTICE tetap sinkron.

Sumber daftar: `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` (versi hasil resolusi, tanpa baris constraint `(c)`).
Lisensi dibaca dari POM di cache Gradle (dan POM induknya bila perlu). Gagal bila:
  - ada dependensi tanpa lisensi yang bisa dibaca, atau berlisensi di luar daftar diizinkan (Apache-2.0, MIT, BSD-2/3-Clause),
    kecuali tercantum di scripts/license-overrides.txt (`group:artifact<TAB>SPDX<TAB>alasan`);
  - docs/third-party-licenses.md berbeda dari hasil pindai (jalankan dengan --write untuk memperbarui);
  - NOTICE tidak merujuk docs/third-party-licenses.md, atau komponen non-Apache tidak disebut di NOTICE.
Pemakaian: check-licenses.py [--write] [--deps berkas.txt] [--gradle-home dir] [--repo akar]
"""
import argparse, glob, os, re, subprocess, sys
import xml.etree.ElementTree as ET

ALLOWED = {"Apache-2.0", "MIT", "BSD-3-Clause", "BSD-2-Clause"}


def categorize(name):
    n = name.lower()
    if "apache" in n: return "Apache-2.0"
    if re.search(r"\bmit\b", n): return "MIT"
    if re.search(r"bsd[ -]?3|3[- ]clause|new bsd|revised bsd", n): return "BSD-3-Clause"
    if re.search(r"bsd[ -]?2|2[- ]clause|simplified bsd", n): return "BSD-2-Clause"
    return name.strip()


def parse_deps(text):
    out = set()
    for line in text.splitlines():
        if "project '" in line or line.rstrip().endswith("(c)"): continue
        m = re.search(r"([\w.\-]+):([\w.\-]+):([\w.\-+]+)(?: -> ([\w.\-+]+))?", line)
        if m and re.match(r"^[|+\\\- ]*[\w.]", line):
            out.add((m.group(1), m.group(2), m.group(4) or m.group(3)))
    return sorted(out)


def pom_for(home, g, a, v):
    hits = glob.glob(os.path.join(home, "caches/modules-2/files-2.1", g, a, v, "*", f"{a}-{v}.pom"))
    return hits[0] if hits else None


def licenses_of(home, g, a, v, depth=0):
    path = pom_for(home, g, a, v)
    if not path or depth > 4: return None
    root = ET.parse(path).getroot()
    ns = {"m": root.tag.split("}")[0].strip("{")} if root.tag.startswith("{") else {}
    q = (lambda t: f"m:{t}") if ns else (lambda t: t)
    names = [e.text for e in root.findall(f"{q('licenses')}/{q('license')}/{q('name')}", ns) if e.text]
    if names: return sorted({categorize(n) for n in names})
    parent = root.find(q("parent"), ns)
    if parent is not None:
        pg, pa, pv = (parent.findtext(q(t), namespaces=ns) for t in ("groupId", "artifactId", "version"))
        if pg and pa and pv: return licenses_of(home, pg, pa, pv, depth + 1)
    return None


def render(rows):
    lines = ["# Lisensi dependensi runtime (dihasilkan otomatis)", "",
             "Dibuat oleh `scripts/check-licenses.py --write` dari `releaseRuntimeClasspath`. Jangan disunting tangan; CI gagal bila berbeda dari hasil pindai.", "",
             "| Dependensi | Versi | Lisensi |", "|---|---|---|"]
    lines += [f"| {g}:{a} | {v} | {lic} |" for g, a, v, lic in rows]
    lines += ["", f"Total: {len(rows)} dependensi runtime.", ""]
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--write", action="store_true"); ap.add_argument("--deps"); ap.add_argument("--gradle-home"); ap.add_argument("--repo")
    a = ap.parse_args()
    repo = a.repo or os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
    home = a.gradle_home or os.environ.get("GRADLE_USER_HOME") or os.path.expanduser("~/.gradle")
    if a.deps: text = open(a.deps).read()
    else: text = subprocess.run([os.path.join(repo, "gradlew"), ":app:dependencies", "--configuration", "releaseRuntimeClasspath", "--no-daemon", "-q"], capture_output=True, text=True, cwd=repo, check=True).stdout
    deps = parse_deps(text)
    if not deps: print("GAGAL: tidak ada dependensi terbaca"); return 2
    overrides = {}
    op = os.path.join(repo, "scripts", "license-overrides.txt")
    if os.path.exists(op):
        for ln in open(op):
            if ln.strip() and not ln.startswith("#"):
                p = ln.rstrip("\n").split("\t")
                if len(p) >= 3: overrides[p[0]] = p[1]
    rows, problems = [], []
    for g, art, v in deps:
        lic = overrides.get(f"{g}:{art}") or (lambda l: " / ".join(l) if l else None)(licenses_of(home, g, art, v))
        if lic is None: problems.append(f"lisensi tidak terbaca: {g}:{art}:{v}"); lic = "TIDAK DIKETAHUI"
        elif not set(lic.split(" / ")) <= ALLOWED: problems.append(f"lisensi di luar daftar diizinkan: {g}:{art}:{v} -> {lic}")
        rows.append((g, art, v, lic))
    doc_path = os.path.join(repo, "docs", "third-party-licenses.md")
    doc = render(rows)
    if a.write: open(doc_path, "w").write(doc); print(f"Ditulis {doc_path} ({len(rows)} dependensi).")
    elif not os.path.exists(doc_path) or open(doc_path).read() != doc: problems.append("docs/third-party-licenses.md tidak sinkron dengan hasil pindai (jalankan --write)")
    notice = open(os.path.join(repo, "NOTICE")).read()
    if "third-party-licenses.md" not in notice: problems.append("NOTICE tidak merujuk docs/third-party-licenses.md")
    for g, art, v, lic in rows:
        if lic != "Apache-2.0" and lic != "TIDAK DIKETAHUI" and art not in notice and g not in notice:
            problems.append(f"NOTICE tidak menyebut komponen non-Apache {g}:{art} ({lic})")
    for p in problems: print("GAGAL:", p)
    if problems: return 1
    cats = {}
    for *_, lic in rows: cats[lic] = cats.get(lic, 0) + 1
    print(f"OK: {len(rows)} dependensi runtime, semua berlisensi diizinkan {dict(sorted(cats.items()))}; dokumen dan NOTICE sinkron.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
