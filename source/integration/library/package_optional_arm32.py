#!/usr/bin/env python3
"""Create a small ARM32 MOAI base APK and optional native Flycast split APK.

Requires: source MOAI APK with working ARM32 Flycast binaries, Android SDK build
tools, and one persistent signing keystore. Both APKs are signed by the same key.
The APK splits can then be installed together with PackageInstaller's
MODE_INHERIT_EXISTING, without installing a separate Flycast app.
"""
from pathlib import Path
import argparse
import hashlib
import json
import re
import shutil
import subprocess
import tempfile
import zipfile

SPLIT = "flycast_core"
ARM = "armeabi-v7a"
ENGINE = {"libflycast.so", "libswappy.so"}
MIN_SDK = 24
TARGET_SDK = 35
MAX_BYTES = 220 * 1024 * 1024
EXPECTED_PACKAGE = "com.infomak.moailite.flycastnative"


def run(*args):
    print("+", " ".join(str(x) for x in args[:3]), "...")
    return subprocess.check_output([str(x) for x in args], text=True)


def sha256(path):
    digest = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--source-apk", type=Path, required=True)
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--sdk", type=Path, required=True)
    p.add_argument("--keystore", type=Path, required=True)
    p.add_argument("--store-pass", default="android")
    p.add_argument("--alias", default="androiddebugkey")
    p.add_argument("--key-pass", default="android")
    args = p.parse_args()

    out = args.out.absolute()
    out.mkdir(parents=True, exist_ok=True)
    tools = args.sdk / "build-tools/35.0.0"
    androidjar = args.sdk / "platforms/android-35/android.jar"
    aapt = tools / "aapt"
    aapt2 = tools / "aapt2"
    zipalign = tools / "zipalign"
    apksigner = tools / "apksigner"
    for file in [aapt, aapt2, zipalign, apksigner, androidjar, args.keystore, args.source_apk]:
        assert file.is_file(), f"Missing build dependency: {file}"

    badging = run(aapt, "dump", "badging", args.source_apk)
    match = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging)
    assert match, "Cannot parse base APK package version"
    package, version, version_name = match.groups()
    assert package == EXPECTED_PACKAGE, f"Unsafe package identity: {package}"
    assert int(version) > 0
    print(f"Packing {package} versionCode={version} as {ARM} optional split")

    with tempfile.TemporaryDirectory(prefix="moai-arm32-") as d:
        tmp = Path(d)
        base_unsigned = tmp / "base-unsigned.apk"
        with zipfile.ZipFile(args.source_apk) as source, zipfile.ZipFile(base_unsigned, "w", allowZip64=True) as base:
            names = set(source.namelist())
            required = {f"lib/{ARM}/{lib}" for lib in ENGINE}
            assert required <= names, f"Source missing ARM32 engine: {required - names}"
            for item in source.infolist():
                name = item.filename
                if name in required:
                    continue  # Native core exists ONLY in optional split.
                # Restrict the test APK to the Google TV Streamer 32-bit ABI.
                if name.startswith("lib/") and not name.startswith(f"lib/{ARM}/"):
                    continue
                # Remove prior JAR signatures before re-signing.
                if name.startswith("META-INF/") and name.endswith((".RSA",".DSA",".SF")):
                    continue
                base.writestr(item, source.read(item.filename))

        # A split APK must declare the IDENTICAL package and version, plus a
        # different split name. Android validates signing certs on installation.
        manifest = tmp / "AndroidManifest.xml"
        manifest.write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
            f'package="{package}" split="{SPLIT}" android:versionCode="{version}" '
            f'android:versionName="{version_name}">\n'
            f'  <uses-sdk android:minSdkVersion="{MIN_SDK}" android:targetSdkVersion="{TARGET_SDK}"/>\n'
            '  <application android:hasCode="false" android:extractNativeLibs="true" />\n'
            '</manifest>\n',
            encoding="utf-8")
        split_unsigned = tmp / "flycast-core-unsigned.apk"
        run(aapt2, "link", "-o", split_unsigned, "-I", androidjar,
            "--manifest", manifest, "--min-sdk-version", MIN_SDK,
            "--target-sdk-version", TARGET_SDK,
            "--version-code", version, "--version-name", version_name)

        with zipfile.ZipFile(args.source_apk) as source, zipfile.ZipFile(split_unsigned, "a") as apk:
            for lib in sorted(ENGINE):
                path = f"lib/{ARM}/{lib}"
                data = source.read(path)
                # Allow Android to extract the compressed ARM32 shared libraries.
                apk.writestr(path, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=7)

        paths = [
            (base_unsigned, out / "MOAI-Lite-Deluxe-ARM32-BASE.apk"),
            (split_unsigned, out / "flycast_core_arm32.apk"),
        ]
        certs = []
        for unsigned, final in paths:
            aligned = tmp / ("aligned-" + unsigned.name)
            run(zipalign, "-f", "-p", "4", unsigned, aligned)
            run(apksigner, "sign", "--ks", args.keystore,
                "--ks-key-alias", args.alias,
                "--ks-pass", "pass:" + args.store_pass,
                "--key-pass", "pass:" + args.key_pass,
                "--out", final, aligned)
            run(apksigner, "verify", "--verbose", final)
            cert_out = run(apksigner, "verify", "--print-certs", final)
            cert_match = re.search(r"Signer #1 certificate SHA-256 digest: (\w+)", cert_out)
            assert cert_match, "Unable to read APK signature"
            certs.append(cert_match.group(1).lower())
        assert certs[0] == certs[1], "Base/split signatures differ"
        with zipfile.ZipFile(paths[0][1]) as base:
            assert not any(i.filename.startswith("lib/") and
                           i.filename.endswith("/libflycast.so") for i in base.infolist())
        with zipfile.ZipFile(paths[1][1]) as split:
            assert f"lib/{ARM}/libflycast.so" in split.namelist()
            assert not any(i.startswith("lib/arm64-v8a") for i in split.namelist())
        # Inspect the compiled manifest rather than trusting source XML.
        split_badging = run(aapt, "dump", "badging", paths[1][1])
        print("Split manifest metadata:", split_badging[:600])
        assert package in split_badging
        if "split='flycast_core'" not in split_badging:
            # Some aapt versions only show split in xmltree.
            tree = run(aapt, "dump", "xmltree", paths[1][1], "AndroidManifest.xml")
            assert 'flycast_core' in tree, "Final split APK has no split name"

        module = paths[1][1]
        meta = {
            "schema": 1,
            "abi": ARM,
            "package": package,
            "split": SPLIT,
            "versionCode": int(version),
            "size": module.stat().st_size,
            "sha256": sha256(module),
            "download_url": (
                "https://github.com/Ferdinando789/MOAI-Flycast-Catalogo/"
                "releases/download/flycast-vulkan-arm32-r2/flycast_core_arm32_v82.apk"),
        }
        (out / "flycast-vulkan-arm32-v82.json").write_text(
            json.dumps(meta, indent=2) + "\n", encoding="utf-8")
        for path in [paths[0][1], paths[1][1]]:
            print(f"BUILT: {path.name}, bytes={path.stat().st_size}, sha256={sha256(path)}")
        print("SPLIT_CERT_SHA256", certs[0])
        print("NOTICE: Manifest URL becomes live only after split APK is uploaded")
        print("to the public MOAI-Flycast-Catalogo GitHub release and the JSON to main.")


if __name__ == "__main__":
    main()

