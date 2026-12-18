from pathlib import Path
import re,shutil,sys
root=Path(sys.argv[1]);patch=Path(sys.argv[2]);app=root/'app';java=app/'src/main/java/com/infomak/moailite'
fjava=root/'flycast-src/shell/android-studio/flycast/src/main/java'
for name in ['MoaiFlycastNativeActivity.java','MoaiFlycastLibrary.java','MoaiFlycastBios.java','MoaiFlycastCoreInstaller.java']:
 shutil.copy2(patch/name,java/name)
for name in ['MoaiFlycastRuntime.java','MoaiFlycastPreferences.java']:
 shutil.copy2(patch/name,fjava/'com/flycast/emulator'/name)
for p in fjava.rglob('*.java'):
 s=p.read_text()
 s=s.replace('System.loadLibrary("flycast")','com.flycast.emulator.MoaiFlycastRuntime.load(com.flycast.emulator.Emulator.getAppContext())')
 p.write_text(s)
# Keep the native renderer, but give back/menu navigation to MOAI.
p=fjava/'com/flycast/emulator/BaseGLActivity.java';s=p.read_text()
old='''    private void onBackKey() {
        if (JNIdc.guiIsContentBrowser()) {
            finish();
        }
        else {
            showMenu();
        }
    }'''
assert old in s
s=s.replace(old,'''    private void onBackKey() {
        showMoaiExit();
    }
    private AlertDialog moaiExitDialog;
    private boolean moaiExitApproved;

    @Override
    public void onBackPressed() {
        showMoaiExit();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU) {
            // Consume the whole press before native gamepad/keyboard handling.
            // Ask on release so this same press cannot dismiss the new dialog.
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) showMoaiExit();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void showMoaiExit() {
        if (isFinishing() || isDestroyed() || moaiExitDialog != null) return;
        handleStateChange(true);
        moaiExitDialog = new AlertDialog.Builder(this)
            .setTitle("¿Salir del juego?")
            .setMessage("¿Querés salir del juego y volver a Mis juegos?")
            .setNegativeButton("Seguir jugando", (dialog, which) -> {})
            .setPositiveButton("Salir del juego", (dialog, which) -> {
                moaiExitApproved = true;
                finish();
            })
            .create();
        moaiExitDialog.setOnDismissListener(dialog -> {
            moaiExitDialog = null;
            if (!moaiExitApproved && !isFinishing()) handleStateChange(false);
        });
        moaiExitDialog.setOnShowListener(dialog ->
            moaiExitDialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus());
        moaiExitDialog.show();
    }''')
s=s.replace('''    private boolean showMenu() {
        JNIdc.guiOpenSettings();
        return true;
    }''','''    private boolean showMenu() {
        showMoaiExit();
        return true;
    }''')
# Android TV 14 can deliver Back through predictive-back instead of key events.
s=s.replace('OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {',
            'OnBackInvokedDispatcher.PRIORITY_OVERLAY, () -> {')
# A native stopped/paused notification is not user consent to finish the Activity.
assert 'else if (moaiGameStarted' not in s
needle = '        String result = JNIdc.initEnvironment('
assert needle in s
s=s.replace(needle,'''        try {
            MoaiFlycastPreferences.prepare(this, new File(homeDir));
        } catch (java.io.IOException e) {
            showAlertDialog("No se pudo establecer el idioma preferido: " + e.getMessage());
            return;
        }

'''+needle,1)
needle='        storage = new AndroidStorage(this);'
assert needle in s
s=s.replace(needle,needle+\
    '\n        storage.reloadConfig(); // Apply preferred language on each launch, including a warm engine.',1)
p.write_text(s)
# Leave native progress and error dialogs visible. The former opaque Android
# loading view hid the actual BIOS/ROM error and closed the game after 60s.
p=app/'build.gradle';s=p.read_text();s,n=re.subn(r'versionCode\s+\d+','versionCode 79',s);assert n==1
s,n=re.subn(r'versionName\s+"[^"]+"','versionName "0.1.79"',s);assert n==1
p.write_text(s)
test=app/'src/test/java/com/infomak/moailite'
test.mkdir(parents=True,exist_ok=True)
shutil.copy2(patch/'MoaiFlycastLibraryTest.java',test/'MoaiFlycastLibraryTest.java')
shutil.copy2(patch/'FlycastPersistenceTest.java',test/'FlycastPersistenceTest.java')
# Rename the launcher so this test is easy to distinguish on the TV.
p=app/'src/main/AndroidManifest.xml';s=p.read_text();s=s.replace('android:label="MOAI Lite Deluxe"','android:label="MOAI GAMER"');p.write_text(s)
print('Prepared MOAI Flycast library v0.1.79, direct launch and persistent ARM32 runtime')

# Enable the Android 13/14 back callback for the game Activity only.
p=root/'flycast-src/shell/android-studio/flycast/src/main/AndroidManifest.xml'
s=p.read_text().replace('android:name="com.flycast.emulator.NativeGLActivity"',
    'android:name="com.flycast.emulator.NativeGLActivity" android:enableOnBackInvokedCallback="true"')
p.write_text(s)

# Native TV redesign using artwork from the approved mockup.
for name in ['MoaiArcadeUi.java','MoaiGamePresentation.java']:
 shutil.copy2(patch/name,java/name)
hub=java/'ArcadeHubActivity.java';old=hub.read_text()
targets=set(re.findall(r'new Intent\(this,\s*(\w+)\.class',old))
targets-={'MoaiFlycastNativeActivity','FlycastActivity','MainActivity'}
assert len(targets)==1, 'Ambiguous FinalBurn route: '+str(targets)
target=next(iter(targets))
assert (java/(target+'.java')).is_file(), 'Missing original FinalBurn Activity'
hub.write_text((patch/'ArcadeHubActivity.java').read_text().replace('__FB_TARGET__',target))
# Native Android gamepad diagnostics, independent of both emulators.
shutil.copy2(patch/'GamepadTestActivity.java',java/'GamepadTestActivity.java')
manifest=app/'src/main/AndroidManifest.xml'
xml=manifest.read_text()
assert '<application' in xml and '</application>' in xml
if 'android:name=".GamepadTestActivity"' not in xml:
 xml=xml.replace('</application>','    <activity android:name=".GamepadTestActivity" android:exported="false" />\n    </application>',1)
if 'android.permission.VIBRATE' not in xml:
 xml=xml.replace('<application','<uses-permission android:name="android.permission.VIBRATE" />\n    <application',1)
manifest.write_text(xml)

assets=app/'src/main/assets/moai';assets.mkdir(parents=True,exist_ok=True)
shutil.copy2(patch/'assets/arcade_atlas.png',assets/'arcade_atlas.png')
shutil.copy2(patch/'assets/arcade_brand.webp',assets/'arcade_brand.webp')
print('Native TV cards ready; preserved FinalBurn route:',target)

# Unified FinalBurn library and colorful main-menu icons.
for name in ['ArcadeActivity.java','HeaderLayout.java','MoaiColorNavIcon.java']:
 shutil.copy2(patch/name,java/name)
for name in ['fbneo_atlas.png','nav_icons.png']:
 shutil.copy2(patch/'assets'/name,assets/name)


# Premium settings dialog; retain the original actions and parental PIN flow.
# Single user-owned GitHub FBNeo catalogue and image-rich native TV layout.
import subprocess
subprocess.run([sys.executable,str(patch/'apply_github_catalog.py'),str(root)],check=True)
shutil.copy2(patch/'MoaiSettingsDialog.java',java/'MoaiSettingsDialog.java')
p=java/'MainActivity.java';s=p.read_text()
start=s.index('    private void showMenu(){')
end=s.index('    private void applyAppearance(){',start)
s=s[:start]+(patch/'settings_menu.javafrag').read_text()+'\n'+s[end:]
p.write_text(s)

# Apply the shared settings design after reconstructing the original sources.
import subprocess
subprocess.run([sys.executable,str(patch/"apply_settings.py"),str(root),str(patch)],check=True)

# Preserve the vault's PIN verification, retry limits and hashing.
pin=java/'PinGate.java'
s=pin.read_text()
marker='private static void ask(Activity a,String title,Answer answer){'
assert s.count(marker)==1, 'Check PIN entry signature'
pin.write_text(s.replace(marker,marker+'if(MoaiKeyboard.enabled(a)){MoaiKeyboard.pin(a,title,answer::accept);return;}'))
