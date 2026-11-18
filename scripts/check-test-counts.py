#!/usr/bin/env python3
"""Gagal bila jumlah tes yang dijalankan di hasil XML kurang dari jumlah @Test di sumber.
Menangkap tes yang diam-diam tidak dijalankan (mis. JUnit 5 mengabaikan metode yang tidak mengembalikan void)."""
import glob, pathlib, re, sys

root = pathlib.Path(__file__).resolve().parent.parent
bad = 0
for src in sorted(root.glob("*/src/test/kotlin/**/*Test.kt")):
    n_src = len(re.findall(r"^\s*@Test\b", src.read_text(), re.M))
    module = src.relative_to(root).parts[0]
    cls = src.stem
    xmls = glob.glob(str(root / module / "build/test-results/test" / f"TEST-*.{cls}.xml"))
    if not xmls:
        print(f"TIDAK ADA HASIL: {module}/{cls} ({n_src} @Test)"); bad = 1; continue
    n_run = int(re.search(r'tests="(\d+)"', open(xmls[0]).read()).group(1))
    if n_run != n_src:
        print(f"TIDAK SAMA: {module}/{cls}: {n_src} @Test di sumber, {n_run} dijalankan"); bad = 1
print("OK: semua @Test dijalankan." if not bad else "GAGAL")
sys.exit(bad)
