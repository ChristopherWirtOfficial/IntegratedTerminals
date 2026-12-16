import sys, zipfile, os, io
mods = sys.argv[1]
needle = b"TerminalStorageTabIngredientComponentClient"
hits = []; jars = 0; nested = 0
def scan(zf, label):
    global nested
    for info in zf.infolist():
        n = info.filename
        if n.endswith(".jar") and info.file_size < 80_000_000:
            try:
                nested += 1
                scan(zipfile.ZipFile(io.BytesIO(zf.read(info))), label + "!" + n)
            except Exception as e:
                pass
            continue
        if not (n.endswith(".class") or n.endswith(".json") or n.endswith(".cfg") or n.endswith(".toml")):
            continue
        data = zf.read(info)
        if needle in data:
            hits.append((label, n, b"updateActiveInstance" in data, b"mixin" in data.lower() or "mixin" in n.lower()))
for f in sorted(os.listdir(mods)):
    if f.endswith(".jar"):
        jars += 1
        try:
            scan(zipfile.ZipFile(os.path.join(mods, f)), f)
        except Exception as e:
            print("unreadable:", f, e)
print("jars scanned:", jars, "nested jars:", nested)
by = {}
for label, n, upd, mix in hits:
    by.setdefault(label, []).append((n, upd, mix))
for label, items in by.items():
    print(f"{label}: {len(items)} files mention the class; mention updateActiveInstance: {sum(1 for i in items if i[1])}; mixin-related: {[i[0] for i in items if i[2]]}")
