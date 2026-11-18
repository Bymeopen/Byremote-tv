#!/usr/bin/env python3
"""Memeriksa manifest APK: (1) backup dikecualikan sepenuhnya, (2) tidak debuggable, (3) komponen yang diekspor hanya yang diizinkan.

(0) tema aplikasi diatur (tanpa ActionBar bawaan), (1) allowBackup=false, dan dataExtractionRules (cloud-backup + device-transfer) serta fullBackupContent harus mengecualikan domain
    root, file, database, sharedpref, external (kredensial dan pin sertifikat tidak boleh ikut backup/transfer, PRD §11).
(3) Hanya: MainActivity (peluncur), RemoteTileService (dilindungi BIND_QUICK_SETTINGS_TILE), dan ProfileInstallReceiver milik androidx
    (dilindungi DUMP). Komponen lain yang exported=true membuat skrip gagal.

Pemakaian: check-manifest.py <apk>   atau   check-manifest.py --from-dir <dir> (berisi manifest.txt, resources.txt, dan res_<nama>.txt hasil aapt2).
"""
import glob, os, re, subprocess, sys

DOMAINS = {"root", "file", "database", "sharedpref", "external"}
ALLOWED_EXPORTED = {
    "id.byremote.tv.MainActivity": None,
    "id.byremote.tv.service.RemoteTileService": "android.permission.BIND_QUICK_SETTINGS_TILE",
    "androidx.profileinstaller.ProfileInstallReceiver": "android.permission.DUMP",
}


def parse_tree(text):
    """Pohon dari keluaran `aapt2 dump xmltree`: node = {name, attrs, children}."""
    root = {"name": "#root", "attrs": {}, "children": []}
    stack = [(-1, root)]
    for line in text.splitlines():
        m = re.match(r"^(\s*)E: (\S+)", line)
        if m:
            indent = len(m.group(1))
            while stack[-1][0] >= indent: stack.pop()
            node = {"name": m.group(2), "attrs": {}, "children": []}
            stack[-1][1]["children"].append(node); stack.append((indent, node))
            continue
        m = re.match(r"^\s*A: (?:\S*/)?([\w.:\-]+?)(?:\(0x[0-9a-f]+\))?=(.*)$", line)
        if m and len(stack) > 1:
            key = m.group(1).split(":")[-1]
            val = m.group(2)
            q = re.match(r'^"(.*?)"(?: \(Raw:.*\))?$', val)
            stack[-1][1]["attrs"][key] = q.group(1) if q else val.strip()
    return root


def find(node, name):
    for c in node["children"]:
        if c["name"] == name: yield c
        yield from find(c, name)


def excluded_domains(node):
    return {e["attrs"].get("domain") for e in node["children"] if e["name"] == "exclude"}


def check(manifest_text, rules_by_id, resources_text=""):
    problems = []
    tree = parse_tree(manifest_text)
    apps = list(find(tree, "application"))
    if not apps: return ["tidak ada elemen <application>"]
    app = apps[0]["attrs"]
    if app.get("allowBackup") != "false": problems.append(f"allowBackup harus false (nilai: {app.get('allowBackup')})")
    if app.get("debuggable") == "true": problems.append("aplikasi debuggable")
    if not app.get("theme"): problems.append("android:theme tidak diatur pada <application>: tema bawaan sistem menampilkan ActionBar ganda di atas layar Compose")
    if app.get("usesCleartextTraffic") == "true": problems.append("usesCleartextTraffic=true")
    for attr in ("fullBackupContent", "dataExtractionRules"):
        rid = app.get(attr)
        if not rid or not rid.startswith("@"):
            problems.append(f"{attr} tidak diatur"); continue
        rule_tree = rules_by_id.get(rid[1:])
        if rule_tree is None: problems.append(f"{attr}: berkas aturan {rid} tidak ditemukan"); continue
        sections = [(s["name"], s) for s in find(rule_tree, "cloud-backup")] + [(s["name"], s) for s in find(rule_tree, "device-transfer")]
        if attr == "fullBackupContent": sections = [("full-backup-content", c) for c in find(rule_tree, "full-backup-content")]
        need = {"cloud-backup", "device-transfer"} if attr == "dataExtractionRules" else {"full-backup-content"}
        if need - {n for n, _ in sections}: problems.append(f"{attr}: bagian {sorted(need - {n for n, _ in sections})} tidak ada")
        for n, s in sections:
            if any(c["name"] == "include" for c in s["children"]): problems.append(f"{attr}/{n}: memakai <include>; hanya exclude yang diizinkan")
            miss = DOMAINS - excluded_domains(s)
            if miss: problems.append(f"{attr}/{n}: domain tidak dikecualikan: {sorted(miss)}")
    for kind in ("activity", "service", "receiver", "provider", "activity-alias"):
        for comp in find(apps[0], kind):
            a = comp["attrs"]
            if a.get("exported") != "true": continue
            name = a.get("name", "?")
            if name not in ALLOWED_EXPORTED: problems.append(f"komponen exported tidak diizinkan: {kind} {name}"); continue
            want = ALLOWED_EXPORTED[name]
            if want and a.get("permission") != want: problems.append(f"{name} exported tetapi tanpa izin {want}")
    return problems


def aapt2():
    return os.environ.get("AAPT2") or sorted(glob.glob(os.path.join(os.environ.get("ANDROID_HOME", "/opt/android-sdk"), "build-tools/*/aapt2")))[-1]


def run(*args):
    return subprocess.run([aapt2(), *args], capture_output=True, text=True, check=True).stdout


def main(argv):
    if len(argv) == 3 and argv[1] == "--from-dir":
        d = argv[2]
        manifest = open(os.path.join(d, "manifest.txt")).read()
        resources = open(os.path.join(d, "resources.txt")).read()
        read = lambda path: open(os.path.join(d, path.replace("/", "_") + ".txt")).read() if os.path.exists(os.path.join(d, path.replace("/", "_") + ".txt")) else None
    elif len(argv) == 2:
        apk = argv[1]
        manifest = run("dump", "xmltree", "--file", "AndroidManifest.xml", apk)
        resources = run("dump", "resources", apk)
        def read(path):
            try: return run("dump", "xmltree", "--file", path, apk)
            except subprocess.CalledProcessError: return None
    else:
        print(__doc__); return 2
    # id sumber daya xml -> pohon berkasnya (jalur berkas bisa dipendekkan oleh shrinkResources, jadi dipetakan lewat `dump resources`)
    rules = {}
    for m in re.finditer(r"resource (0x[0-9a-f]+) xml/\S+\s*\n\s*\(\) \(file\) (\S+)", resources):
        text = read(m.group(2))
        if text: rules[m.group(1)] = parse_tree(text)
    probs = check(manifest, rules)
    for p in probs: print("GAGAL:", p)
    if probs: return 1
    n = sum(1 for k in ("activity", "service", "receiver", "provider") for c in find(parse_tree(manifest), k) if c["attrs"].get("exported") == "true")
    print(f"OK: backup dikecualikan penuh (allowBackup=false + aturan ekstraksi/backup), tidak debuggable, {n} komponen exported sesuai daftar izin.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
