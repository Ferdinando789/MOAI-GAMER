#!/usr/bin/env python3
"""Build-time composition of MOAI + official Flycast into ONE Android package.

Both trees are assembled in the GitHub Actions runner. We do not modify the stable
MOAI release or ship an external Flycast APK. See integration/native/README.md.
"""
from pathlib import Path
import shutil
import sys

moai = Path(sys.argv[1]).resolve()
flycast = Path(sys.argv[2]).resolve()
patch = Path(sys.argv[3]).resolve()
app = moai / "app"
fmodule = flycast / "shell/android-studio/flycast"
assert (moai / "settings.gradle").exists()
assert (fmodule / "src/main/java/com/flycast/emulator/NativeGLActivity.java").exists()

# A true Android library, with the actual native Flycast renderer and native JNI.
root = moai / "build.gradle"
s = root.read_text()
assert "id 'com.android.application' version '8.7.3' apply false" in s
s = s.replace(
    "id 'com.android.application' version '8.7.3' apply false",
    "id 'com.android.application' version '8.7.3' apply false\n    id 'com.android.library' version '8.7.3' apply false")
root.write_text(s)
settings = moai / "settings.gradle"
s = settings.read_text()
assert "include ':app'" in s
s += """
include ':flycast-native'
project(':flycast-native').projectDir = file('flycast-src/shell/android-studio/flycast')
"""
settings.write_text(s)

native_gradle = r'''plugins {
    id 'com.android.library'
}

android {
    namespace 'com.flycast.emulator'
    compileSdk 35
    ndkVersion '29.0.14206865'
    defaultConfig {
        minSdk 24
        ndk { abiFilters 'armeabi-v7a' }
        externalNativeBuild {
            cmake {
                arguments '-DANDROID_ARM_MODE=arm',
                          '-DUSE_OPENMP=OFF',
                          '-DUSE_VULKAN=ON',
                          '-DANDROID_WEAK_API_DEFS=ON'
            }
        }
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
    externalNativeBuild {
        cmake {
            path file('../../../CMakeLists.txt')
            version '3.22.1'
        }
    }
    packaging {
        jniLibs {
            excludes += ['lib/*/libz.so']
            useLegacyPackaging true
        }
        resources { excludes += 'META-INF/DEPENDENCIES' }
    }
}

dependencies {
    implementation 'androidx.appcompat:appcompat:1.6.1'
    implementation 'org.apache.commons:commons-lang3:3.12.0'
    implementation 'org.apache.httpcomponents.client5:httpclient5:5.0.3'
    implementation 'org.slf4j:slf4j-android:1.7.35'
    implementation 'androidx.documentfile:documentfile:1.0.1'
    implementation fileTree(dir: 'libs', include: ['*.aar', '*.jar'])
}
'''
(fmodule / "build.gradle.kts").unlink()
(fmodule / "build.gradle").write_text(native_gradle)

# Library manifest: do not install another launcher or substitute the MOAI app.
fmanifest = fmodule / "src/main/AndroidManifest.xml"
fmanifest.write_text('''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.MANAGE_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.RECORD_AUDIO"/>
    <uses-permission android:name="android.permission.VIBRATE"/>
    <uses-permission android:name="android.permission.INTERNET"/>
    <uses-permission android:name="android.permission.ACCESS_WIFI_STATE"/>
    <uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE"/>
    <application>
        <activity
            android:name="com.flycast.emulator.NativeGLActivity"
            android:exported="false"
            android:screenOrientation="sensorLandscape"
            android:configChanges="orientation|navigation|screenSize|screenLayout|uiMode|keyboard|keyboardHidden"
            android:theme="@style/Theme.AppCompat.NoActionBar"/>
        <provider
            android:name="com.flycast.emulator.MoaiTvDocumentsProvider"
            android:authorities="${applicationId}.moaitvfiles"
            android:exported="true"
            android:grantUriPermissions="true"
            android:permission="android.permission.MANAGE_DOCUMENTS">
            <intent-filter>
                <action android:name="android.content.action.DOCUMENTS_PROVIDER"/>
            </intent-filter>
        </provider>
        <provider
            android:name="com.flycast.emulator.MoaiFlycastFileProvider"
            android:authorities="${applicationId}.flycastfiles"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/provider_paths"/>
        </provider>
    </application>
</manifest>
''')

# Avoid manifest collision with MOAI's existing update FileProvider.
(pjava_placeholder := fmodule / "src/main/java/com/flycast/emulator/MoaiFlycastFileProvider.java").write_text(
    "package com.flycast.emulator;\n"
    "public final class MoaiFlycastFileProvider extends androidx.core.content.FileProvider {}\n"
)

# Reuse tested internal file explorer and remote-control handling.
pjava = fmodule / "src/main/java/com/flycast/emulator"
for java in ["MoaiTvPicker.java", "MoaiTvDocumentsProvider.java"]:
    shutil.copy2(patch / java, pjava / java)
storage = pjava / "AndroidStorage.java"
s = storage.read_text()
entry = ("    public boolean addStorage(boolean isDirectory, boolean writeAccess, String description, String mimeType)\n"
         "    {\n")
assert s.count(entry) == 1
s = s.replace(entry, entry + """        MoaiTvPicker.open(activity, this, isDirectory);
        return true;
    }

    private boolean addStorageSystemOriginal(boolean isDirectory, boolean writeAccess, String description, String mimeType)
    {
""")
storage.write_text(s)

remote = pjava / "BaseGLActivity.java"
s = remote.read_text()
entry = "    @Override\n    public boolean onKeyUp(int keyCode, KeyEvent event) {"
assert s.count(entry) == 1
handler = """    private boolean handleMoaiRemote(int keyCode, KeyEvent event, boolean pressed) {
        InputDevice device = event.getDevice();
        if (device != null &&
            (device.getSources() & InputDevice.SOURCE_CLASS_JOYSTICK) == InputDevice.SOURCE_CLASS_JOYSTICK)
            return false;
        switch (keyCode) {
        case KeyEvent.KEYCODE_DPAD_UP:
        case KeyEvent.KEYCODE_DPAD_DOWN:
        case KeyEvent.KEYCODE_DPAD_LEFT:
        case KeyEvent.KEYCODE_DPAD_RIGHT:
            return InputDeviceManager.getInstance().keyboardEvent(keyCode, pressed);
        case KeyEvent.KEYCODE_DPAD_CENTER:
        case KeyEvent.KEYCODE_NUMPAD_ENTER:
            return InputDeviceManager.getInstance().keyboardEvent(KeyEvent.KEYCODE_ENTER, pressed);
        default: return false;
        }
    }

"""
s = s.replace(entry, handler + entry)
key_up = "    public boolean onKeyUp(int keyCode, KeyEvent event) {\n"
key_down = "    public boolean onKeyDown(int keyCode, KeyEvent event) {\n"
assert s.count(key_up) == 1 and s.count(key_down) == 1
s = s.replace(key_up, key_up + "        if (handleMoaiRemote(keyCode, event, false)) return true;\n")
s = s.replace(key_down, key_down + "        if (handleMoaiRemote(keyCode, event, true)) return true;\n")
remote.write_text(s)

# Preserve upstream Vulkan/OpenGL ES selection and fallback on Android.
# The renderer is chosen by Flycast at runtime based on device capabilities.
# MOAI remains the sole Application. Derive from Flycast's Emulator to satisfy
# its JNI/application startup checks without launching another APK.
moai_app = app / "src/main/java/com/infomak/moailite/MoaiLiteApp.java"
s = moai_app.read_text()
assert "extends Application {" in s
s = s.replace("extends Application {", "extends com.flycast.emulator.Emulator {", 1)
moai_app.write_text(s)

# Show the native engine manager instead of the older Libretro integration.
hub = app / "src/main/java/com/infomak/moailite/ArcadeHubActivity.java"
s = hub.read_text()
old = "flycast.setOnClickListener(v->startActivity(new Intent(this,FlycastActivity.class)));"
assert s.count(old) == 1
s = s.replace(old, "flycast.setOnClickListener(v->startActivity(new Intent(this,MoaiFlycastNativeActivity.class)));")
hub.write_text(s)
shutil.copy2(patch.parent / "library" / "MoaiFlycastNativeActivity.java",
             app / "src/main/java/com/infomak/moailite/MoaiFlycastNativeActivity.java")

# Downloadable ARM32 split manager belongs to the base MOAI Java package.
optional = patch.parent / "library"
for java in ["MoaiFlycastCoreInstaller.java", "MoaiFlycastInstallReceiver.java"]:
    assert (optional / java).exists(), "Missing ARM32 on-demand installer: " + java
    shutil.copy2(optional / java,
                 app / "src/main/java/com/infomak/moailite" / java)

manifest = app / "src/main/AndroidManifest.xml"
s = manifest.read_text()
assert "</application>" in s
if "android.permission.REQUEST_INSTALL_PACKAGES" not in s:
    assert "<application" in s
    s = s.replace("<application",
                  '<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>\\n    <application',1)
s = s.replace("</application>",
              '        <activity android:name=".MoaiFlycastNativeActivity" '
              'android:exported="false" android:screenOrientation="sensorLandscape"/>\n'
              '        <receiver android:name=".MoaiFlycastInstallReceiver" '
              'android:exported="false"/>\n    </application>', 1)
manifest.write_text(s)

gradle = app / "build.gradle"
s = gradle.read_text()
assert "dependencies {" in s
s = s.replace("dependencies {", "dependencies {\n    implementation project(':flycast-native')", 1)
# Separate test package so installed MOAI stable is not overwritten or signed differently.
s = s.replace('applicationId "com.infomak.moailite"',
              'applicationId "com.infomak.moailite.flycastnative"')
assert 'defaultConfig {' in s
s = s.replace('defaultConfig {', "defaultConfig {\n        ndk { abiFilters 'armeabi-v7a' }", 1)
# Remove duplicate Java dependency metadata, not Flycast runtime classes.
packaging_old = "packaging { jniLibs { useLegacyPackaging = true } }"
assert packaging_old in s
s = s.replace(packaging_old, """packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += ['META-INF/DEPENDENCIES', 'META-INF/LICENSE*', 'META-INF/NOTICE*'] }
    }""", 1)
gradle.write_text(s)

print("MOAI + internal native Flycast Vulkan module prepared:", moai)
