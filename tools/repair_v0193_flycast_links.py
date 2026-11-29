#!/usr/bin/env python3
"""Fix only the v0.1.93 Flycast remote manifest references in classes9.dex."""
import hashlib, os, struct, sys, zipfile, zlib

src,dst=sys.argv[1:3]
old_root=b"/Ferdinando789/MOAI-GAMER/releases/download/v0.1.92-arm32-test/"
new_root=b"/Ferdinando789/MOAI-GAMER/releases/download/v0.1.93-arm32-test/"
old_json=b"flycast-vulkan-arm32-v92.json"
new_json=b"flycast-vulkan-arm32-v93.json"
assert len(old_root)==len(new_root)
assert len(old_json)==len(new_json)
with zipfile.ZipFile(src) as z:
    dex=bytearray(z.read("classes9.dex"))
    manifest=z.read("AndroidManifest.xml")
    layout=z.read("res/layout/activity_main.xml")
    counts=(dex.count(old_root),dex.count(old_json))
    if counts!=(2,1):
        raise SystemExit(f"Unexpected Flycast reference counts {counts}; no changes published")
    dex=dex.replace(old_root,new_root).replace(old_json,new_json)
    # DEX header hashes cover bytes starting at offsets 12 and 32 respectively.
    dex[12:32]=hashlib.sha1(dex[32:]).digest()
    struct.pack_into("<I",dex,8,zlib.adler32(dex[12:])&0xffffffff)
    with zipfile.ZipFile(dst,"w") as out:
        for info in z.infolist():
            if info.filename.startswith("META-INF/") and (info.filename.endswith((".RSA",".SF",".DSA",".EC")) or info.filename=="META-INF/MANIFEST.MF"):
                continue
            out.writestr(info, bytes(dex) if info.filename=="classes9.dex" else z.read(info.filename))
with zipfile.ZipFile(dst) as z:
    assert z.read("AndroidManifest.xml")==manifest
    assert z.read("res/layout/activity_main.xml")==layout
    assert new_root in z.read("classes9.dex") and old_root not in z.read("classes9.dex")
    assert new_json in z.read("classes9.dex") and old_json not in z.read("classes9.dex")
    assert z.testzip() is None
print("Patched only classes9.dex: Flycast links point to v0.1.93.")
