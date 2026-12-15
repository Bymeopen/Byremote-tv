#!/usr/bin/env python3
"""Regresi crash 15 Des: properti yang dipakai coroutine di blok init harus dideklarasikan SEBELUM init pertama
(Dispatchers.Main.immediate menjalankan coroutine seketika, jadi properti lazy/val di bawahnya masih null).
Robolectric tidak bisa membuat AppContainer (AndroidKeyStore tidak ada), jadi urutan diperiksa dari sumber."""
import re, sys, os
path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app/src/main/kotlin/id/byremote/tv/ui/AppViewModel.kt")
src = open(path).read()
first_init = re.search(r"^    init \{", src, re.M)
bad = []
for name in ("statePrefs",):
    d = re.search(rf"^    private val {name}\b", src, re.M)
    if not d: bad.append(f"{name}: deklarasi tidak ditemukan")
    elif d.start() > first_init.start(): bad.append(f"{name}: dideklarasikan SETELAH init pertama")
if bad:
    print("GAGAL:", "; ".join(bad)); sys.exit(1)
print("OK: urutan inisialisasi AppViewModel benar")
