#!/usr/bin/env python3
"""Enable MOAI-GAMER-owned signed update metadata in the reconstructed Android app.
No new package identity, no changes to TV or emulators.
"""
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1])
own=Path(sys.argv[2])
java=root/"app/src/main/java/com/infomak/moailite"
release=java/"AppRelease.java"
updates=java/"AppUpdates.java"
activity=java/"AppUpdateActivity.java"
assert release.exists(), "This build does not contain the legacy update client; inspect before migrating"
assert updates.exists(), "AppUpdates missing: cannot claim automatic update works"
assert activity.exists(), "Updater user interface missing"
source=(own/"tools/AppRelease.java")
assert source.is_file()
shutil.copy2(source,release)
s=updates.read_text(encoding="utf-8")
assert "AppRelease.CHANNEL" in s and "verifyPackage" in s
assert "Signature" in s or "signers(" in s
s=s.replace("MOAI-Lite-Deluxe-Updater","MOAI-GAMER-Updater")
updates.write_text(s,encoding="utf-8")
a=activity.read_text(encoding="utf-8").replace("Actualizaciones de MOAI","Actualizaciones de MOAI GAMER")
activity.write_text(a,encoding="utf-8")
main=(java/"MainActivity.java").read_text(encoding="utf-8")
assert "AppUpdates.get(" in main or "AppUpdates.get(" in (java/"MoaiSettingsActivity.java").read_text(encoding="utf-8"), "No link from MOAI to updater; inspect navigation"
assert "checkStartup()" in main or "checkStartup()" in (java/"MoaiSettingsActivity.java").read_text(encoding="utf-8"), "Missing automatic startup check"
print("MOAI-GAMER update client linked: "+release.as_posix())
test=root/'app/src/test/java/com/infomak/moailite/AppUpdatesTest.java'
t=test.read_text().replace('"com.infomak.moailite"', 'AppRelease.PACKAGE')
for v in ('0.1.39','0.1.40'):
    t=t.replace(f'AppRelease.ROOT+"MOAI-Lite-Deluxe-v{v}.apk"', f'AppRelease.RELEASE_ROOT+"v{v}-arm32-test/MOAI-GAMER-v{v}-FULL.apk"')
test.write_text(t)
