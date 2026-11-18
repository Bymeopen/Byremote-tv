#!/usr/bin/env python3
"""Harness sanity-mutation yang bisa diulang: menerapkan mutan dari scripts/mutations.json satu per satu, menjalankan tes, memulihkan berkas.

Setiap mutan: {"id", "file", "from", "to", "task" (tugas gradle) atau "cmd" (perintah shell), "note"}.
Mutan "tertangkap" bila perintah tes GAGAL (exit != 0). Mutan yang LOLOS (tes tetap hijau) membuat skrip keluar 1: berarti ada celah tes.
Berkas selalu dipulihkan dari salinan di memori, juga saat Ctrl+C atau galat. Pemakaian: mutate.py [--only id1,id2] [--file mutations.json] [--list] [--root dir]
"""
import argparse, json, os, shlex, subprocess, sys


def run(mutation, root):
    path = os.path.join(root, mutation["file"])
    original = open(path).read()
    if original.count(mutation["from"]) != 1:
        return "RUSAK", f'pola "from" harus muncul tepat sekali (muncul {original.count(mutation["from"])}x)'
    try:
        open(path, "w").write(original.replace(mutation["from"], mutation["to"], 1))
        cmd = mutation.get("cmd") or f"./gradlew {mutation['task']} --no-daemon -q"
        rc = subprocess.run(cmd, shell=True, cwd=root, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode
    finally:
        open(path, "w").write(original)
    return ("TERTANGKAP" if rc != 0 else "LOLOS"), f"exit={rc}"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only"); ap.add_argument("--file"); ap.add_argument("--list", action="store_true"); ap.add_argument("--root")
    a = ap.parse_args()
    here = os.path.dirname(os.path.abspath(__file__))
    root = a.root or os.path.join(here, "..")
    items = json.load(open(a.file or os.path.join(here, "mutations.json")))
    if a.only:
        want = set(a.only.split(",")); items = [m for m in items if m["id"] in want]
    if a.list:
        for m in items: print(f'{m["id"]}: {m["file"]} -- {m.get("note", "")}')
        return 0
    bad = 0
    for m in items:
        status, detail = run(m, root)
        print(f'{status:10} {m["id"]}  ({detail})  {m.get("note", "")}')
        if status != "TERTANGKAP": bad += 1
    print(f"{len(items) - bad}/{len(items)} mutan tertangkap")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
