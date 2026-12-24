#!/usr/bin/env python3
"""Gagal bila jumlah tes yang dijalankan di hasil XML kurang dari jumlah @Test di sumber.
Menangkap tes yang diam-diam tidak dijalankan (mis. JUnit 5 mengabaikan metode yang tidak mengembalikan void)."""
import glob, pathlib, re, sys

root = pathlib.Path(__file__).resolve().parent.parent
bad = 0
for src in sorted(root.glob("*/src/test/kotlin/**/*Test.kt")):
    if src.relative_to(root).parts[0].startswith("."): continue  # .claude/ (worktree agen) bukan modul
    text = src.read_text()
    n_src = len(re.findall(r"^\s*@Test\b", text, re.M))
    module = src.relative_to(root).parts[0]
    classes = re.findall(r"^(?:internal |private )?class (\w+Test)\b", text, re.M) or [src.stem]
    # Kelas dasar abstrak: setiap turunannya menjalankan ulang @Test di kelas dasar (satu berkas, satu kelas dasar).
    base = re.search(r"^(?:internal |private )?abstract class (\w+)", text, re.M)
    if base:
        subs = re.findall(r"\bclass (\w+Test)\b[^\n]*:\s*" + base.group(1) + r"\(", text)
        # Hanya @Test di badan kelas dasar (sampai "}" di kolom 0) yang diwarisi.
        body = text[base.start():]; end = re.search(r"^}", body, re.M)
        inherited = len(re.findall(r"^\s*@Test\b", body[:end.start()] if end else body, re.M))
        if subs: classes, n_src = subs, n_src + inherited * (len(subs) - 1)
    n_run, missing = 0, []
    for cls in classes:
        xmls = glob.glob(str(root / module / "build/test-results/*/" f"TEST-*.{cls}.xml"))
        if not xmls: missing.append(cls); continue
        n_run += int(re.search(r'tests="(\d+)"', open(xmls[0]).read()).group(1))
    if missing:
        print(f"TIDAK ADA HASIL: {module}/{missing} ({n_src} @Test)"); bad = 1; continue
    if n_run != n_src:
        print(f"TIDAK SAMA: {module}/{src.stem}: {n_src} @Test di sumber, {n_run} dijalankan"); bad = 1
print("OK: semua @Test dijalankan." if not bad else "GAGAL")
sys.exit(bad)
