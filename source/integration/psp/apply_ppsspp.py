"""Adds the pinned Android frontend of PPSSPP. Engine and assets remain a separate download."""

from pathlib import Path
import shutil
import sys


def replace_once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Unexpected PPSSPP frontend: {old!r}")
    return text.replace(old, new, 1)


def integrate(project, upstream):
    app = project / "app"
    package = app / "src/main/java/org/ppsspp/ppsspp"
    package.mkdir(parents=True, exist_ok=True)
    android = upstream / "android/src/org/ppsspp/ppsspp"
    for source in android.glob("*.java"):
        if source.name != "ShortcutActivity.java":
            shutil.copyfile(source, package / source.name)

    shutil.copytree(upstream / "android/libs/MogaStubs/com",
                    app / "src/main/java/com", dirs_exist_ok=True)

    activity = package / "PpssppActivity.java"
    code = activity.read_text()
    code = replace_once(code, "public static void CheckABIAndLoadLibrary() {",
                        "private static void loadEngine(Context context) {\n"
                        "\t\tif (libraryLoaded) return;")
    code = replace_once(code, 'System.loadLibrary("ppsspp_jni");',
                        'System.load(new File(moduleDirectory(context), "libppsspp_jni.so").getAbsolutePath());')
    code = replace_once(code, "\tstatic {\n\t\tCheckABIAndLoadLibrary();\n\t}",
                        '''    static File moduleDirectory(Context context) {
        return new File(context.getNoBackupFilesDir(), "ppsspp-1.19.3-r1");
    }

    @Override protected void attachBaseContext(Context context) {
        super.attachBaseContext(context);
        loadEngine(context);
    }''')
    code = replace_once(code,
                        '"The native part of PPSSPP for ABI " + Build.CPU_ABI + " is missing. Try downloading an official build?"',
                        '"No se pudo cargar el motor. Volvé a Arcade → PPSSPP para verificarlo."')
    activity.write_text(code)

    native = package / "NativeActivity.java"
    code = native.read_text()
    code = replace_once(code, "String nativeLibDir = getApplicationLibraryDir(appInfo);",
                        "File moduleDir = PpssppActivity.moduleDirectory(this);\n"
                        "\t\tString nativeLibDir = moduleDir.getAbsolutePath();")
    code = replace_once(code, "String apkFilePath = appInfo.sourceDir;",
                        'String apkFilePath = new File(moduleDir, "PPSSPP-v1.19.3.apk").getAbsolutePath();')
    code = replace_once(code, 'return BuildConfig.FLAVOR.startsWith("vr");', "return false;")
    code = replace_once(code, "protected void onDestroy() {\n\t\tsuper.onDestroy();",
                        "protected void onDestroy() {\n\t\tif (isFinishing()) shuttingDown = true;\n\t\tsuper.onDestroy();")
    native.write_text(code)

    manifest = app / "src/main/AndroidManifest.xml"
    manifest.write_text(replace_once(manifest.read_text(), "</application>", '''    <activity android:name=".MoaiPspActivity" android:exported="false"
            android:screenOrientation="sensorLandscape" />
        <activity android:name="org.ppsspp.ppsspp.PpssppActivity" android:exported="false"
            android:label="PPSSPP" android:process=":psp" android:screenOrientation="sensorLandscape"
            android:configChanges="locale|keyboard|keyboardHidden|navigation|uiMode|orientation|screenSize|smallestScreenSize|screenLayout|density"
            android:theme="@android:style/Theme.Material.NoActionBar.Fullscreen"
            android:enableOnBackInvokedCallback="false" />
    </application>'''))
    gradle = app / "build.gradle"
    gradle.write_text(replace_once(gradle.read_text(), "dependencies {",
                                   "dependencies {\n    implementation 'androidx.documentfile:documentfile:1.0.1'"))
    with (app / "proguard-rules.pro").open("a") as rules:
        rules.write("\n# PPSSPP JNI uses these Java names.\n-keep class org.ppsspp.ppsspp.** { *; }\n")

    notices = app / "src/main/assets/ppsspp-notices"
    notices.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(upstream / "LICENSE.TXT", notices / "LICENSE.TXT")
    (notices / "source.txt").write_text(
        "PPSSPP 1.19.3 by the PPSSPP contributors. GNU GPL version 2 or later.\n"
        "Corresponding upstream source: https://github.com/hrydgard/ppsspp/releases/tag/v1.19.3\n"
        "MOAI Android adaptation: https://github.com/Ferdinando789/MOAI-GAMER/tree/main/source/integration/psp\n"
    )


if __name__ == "__main__":
    integrate(Path(sys.argv[1]), Path(sys.argv[2]))
