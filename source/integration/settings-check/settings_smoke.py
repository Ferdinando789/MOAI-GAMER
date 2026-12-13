"""Render actual Android UI with placeholder game filenames, never launch a ROM."""
from pathlib import Path
import json,subprocess,time,zipfile,os,xml.etree.ElementTree as ET
out=Path(os.environ['GITHUB_WORKSPACE'])/'output'
sdk=Path(os.environ['ANDROID_HOME'])/'build-tools/35.0.0'
base=out/'MOAI-Lite-Deluxe-ARM32-BASE.apk'
qa=Path('/tmp/moai-ui-smoke.apk')
# This QA-only copy omits ARM binaries so the Java UI runs on the x86 emulator.
# The original signed ARM32 deliverable is never modified.
with zipfile.ZipFile(base) as src,zipfile.ZipFile(qa,'w') as dst:
    for item in src.infolist():
        if item.filename.startswith('lib/'):continue
        if item.filename.startswith('META-INF/') and item.filename.endswith(('.RSA','.DSA','.SF')):continue
        dst.writestr(item,src.read(item.filename))
subprocess.run([str(sdk/'apksigner'),'sign','--ks','/tmp/moai-fast/MoaiLiteDeluxe/debug-signing.jks','--ks-pass','pass:android','--key-pass','pass:android',str(qa)],check=True)
def adb(*args,**kwargs):return subprocess.run(['adb',*args],check=True,**kwargs)
adb('root');adb('wait-for-device');adb('install','--no-incremental','-r',str(qa))
adb('shell','input','keyevent','224');adb('shell','wm','dismiss-keyguard')
adb('shell','settings','put','secure','immersive_mode_confirmations','confirmed')
pkg='com.infomak.moailite.flycastnative'
files='/data/user/0/'+pkg+'/files'
adb('shell','mkdir','-p',files)
def hierarchy():
    for retry in range(6):
        adb('shell','rm','-f','/sdcard/moai-ui.xml')
        adb('shell','uiautomator','dump','/sdcard/moai-ui.xml',stdout=subprocess.DEVNULL)
        result=subprocess.run(['adb','shell','cat','/sdcard/moai-ui.xml'],capture_output=True)
        if result.returncode==0:
            try:return ET.fromstring(result.stdout)
            except ET.ParseError:pass
        time.sleep(2)
    screenshot('failure-screen.png')
    adb('logcat','-d','-t','250')
    adb('shell','dumpsys','activity','activities')
    raise AssertionError('Android accessibility hierarchy unavailable after retries')
def screenshot(name):
    with (out/name).open('wb') as stream:adb('exec-out','screencap','-p',stdout=stream)
# Main screen: mark this QA installation activated/calibrated, not the deliverable.
adb('shell','am','force-stop',pkg)
base='/data/user/0/'+pkg
adb('shell','mkdir','-p',base+'/no_backup',base+'/shared_prefs')
adb('shell','touch',base+'/no_backup/apogeo-activated-v1')
prefs='<?xml version="1.0" encoding="utf-8"?><map><boolean name="screen_calibrated" value="true"/><int name="screen_margin_x" value="20"/><int name="screen_margin_y" value="20"/></map>'
adb('shell',"cat > '"+base+"/shared_prefs/moai_lite_preferences.xml'",input=prefs.encode())
uid=subprocess.check_output(['adb','shell','stat','-c','%u',base]).decode().strip()
adb('shell','chown','-R',uid+':'+uid,base+'/files',base+'/no_backup',base+'/shared_prefs')
adb('shell','am','start','-W','-n',pkg+'/com.infomak.moailite.MainActivity')
for attempt in range(12):
    time.sleep(1);tree=hierarchy()
    if any(n.attrib.get('content-desc')=='Configuración' for n in tree.iter()):break
else:raise AssertionError('Main navigation did not appear')
screenshot('04-main-color-icons-ui.png')
# Open settings from the real main menu, then navigate only with the D-pad.
import re
time.sleep(2);tree=hierarchy()
node=next(n for n in tree.iter() if n.attrib.get('content-desc')=='Configuración')
x1,y1,x2,y2=map(int,re.findall(r'\d+',node.attrib['bounds']))
adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2))
for attempt in range(10):
    tree=hierarchy()
    if any(n.attrib.get('content-desc','').startswith('Pantalla y apariencia ·') for n in tree.iter()):break
    time.sleep(1)
else:raise AssertionError('Settings dialog did not open')
labels=['Pantalla y apariencia','Hora y clima','Guía de programación','Canales para adultos','Favoritos','Últimos vistos','Canales, extensiones y copias','Actualizaciones de MOAI','Informe del último cierre']
for label in labels:
    assert any(n.attrib.get('content-desc','').startswith(label+' ·') for n in tree.iter()),label
screenshot('05-settings-premium-ui.png')
def focused_settings(tree):
    return [n.attrib.get('content-desc','') for n in tree.iter() if n.attrib.get('focused')=='true']
if not any(v.startswith('Pantalla y apariencia ·') for v in focused_settings(tree)):
    adb('shell','input','keyevent','20');tree=hierarchy()
assert any(v.startswith('Pantalla y apariencia ·') for v in focused_settings(tree)),focused_settings(tree)
for key,label in [('22','Favoritos'),('20','Últimos vistos'),('21','Hora y clima')]:
    adb('shell','input','keyevent',key);tree=hierarchy()
    assert any(v.startswith(label+' ·') for v in focused_settings(tree)),(label,focused_settings(tree))
adb('shell','input','keyevent','4')
for attempt in range(10):
    tree=hierarchy()
    if any(n.attrib.get('focused')=='true' and n.attrib.get('content-desc')=='Configuración' for n in tree.iter()):break
    time.sleep(.2)
else:raise AssertionError(('Settings Back did not restore menu focus',focused_settings(tree)))
adb('shell','input','keyevent','23');tree=hierarchy()
adb('shell','input','keyevent','23')
time.sleep(1)
state=subprocess.check_output(['adb','shell','dumpsys','activity','activities']).decode()
assert 'AppearanceActivity' in state,'Appearance option did not open its original Activity'
print('Premium settings passed: all nine options, two-column D-pad navigation, Back focus and appearance route')
