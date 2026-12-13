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
games=['Crazy Taxi (Europe).chd','Soulcalibur (Europe) (EnFrDeEs).chd','Virtua Striker 2 Ver. 2000.1 (Japan) (EnJaFrDeEs).chd','vtenis2c.zip']
adb('shell','mkdir','-p',files+'/ui-smoke')
paths=[files+'/ui-smoke/'+name for name in games]
for path in paths:adb('shell',"touch '"+path+"'")
adb('shell',"cat > '"+files+"/flycast-library.json'",input=json.dumps(paths).encode())
# Root on the disposable userdebug emulator can start our non-exported Activity.
adb('shell','am','start','-W','-n',pkg+'/com.infomak.moailite.ArcadeHubActivity')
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
for attempt in range(15):
    time.sleep(1)
    tree=hierarchy()
    if any('Flycast' in n.attrib.get('content-desc','') for n in tree.iter()):break
else:raise AssertionError('Arcade UI did not appear')
screenshot('01-arcade-ui.png')
# A phone emulator initially uses touch mode; D-pad enters the TV focus mode.
for attempt in range(5):
    tree=hierarchy()
    if any(n.attrib.get('focused')=='true' and n.attrib.get('content-desc','').startswith('Flycast ·') for n in tree.iter()):break
    adb('shell','input','keyevent','22')
else:raise AssertionError('Remote could not focus Flycast')
adb('shell','input','keyevent','23')
for attempt in range(15):
    time.sleep(1)
    tree=hierarchy()
    if any('Crazy Taxi' in n.attrib.get('content-desc','') for n in tree.iter()):break
else:raise AssertionError('Flycast library did not appear')
for title in ['Crazy Taxi','Soulcalibur','Virtua Striker 2','Virtua Tennis 2']:
    assert any(n.attrib.get('content-desc','').startswith(title+' ·') for n in tree.iter()),title
screenshot('02-flycast-library-ui.png')
adb('shell','input','keyevent','22')
tree=hierarchy()
focused=[n.attrib.get('content-desc','') for n in tree.iter() if n.attrib.get('focused')=='true']
assert any(t.startswith('Soulcalibur ·') for t in focused),focused
adb('shell','input','keyevent','4')
time.sleep(1)
tree=hierarchy()
assert any('FinalBurn Neo' in n.attrib.get('content-desc','') for n in tree.iter()),'Back did not return to ARCADE'
# FinalBurn fixtures live only in the disposable QA install, never in the APK.
arcade=files+'/arcade'
adb('shell','mkdir','-p',arcade+'/roms',arcade+'/engine/x86_64')
fb=[('wboy.zip','Wonder Boy','Arcade'),('kof98.zip',"The King of Fighters 98",'Neo Geo'),('outrun.zip','Out Run','Arcade'),('spbactn.zip','Super Pinball Action','Arcade')]
manifest={'games':[{'filename':f,'name':n,'system':system,'sizeBytes':1} for f,n,system in fb]}
adb('shell',"cat > '"+arcade+"/catalog.json'",input=json.dumps(manifest).encode())
for filename,_,_ in fb:adb('shell','touch',arcade+'/roms/'+filename)
adb('shell','truncate','-s','70857784',arcade+'/engine/x86_64/libfbneo.so')
adb('shell','am','start','-W','-n',pkg+'/com.infomak.moailite.ArcadeActivity')
for attempt in range(15):
    time.sleep(1);tree=hierarchy()
    if any('Wonder Boy' in n.attrib.get('content-desc','') for n in tree.iter()):break
else:raise AssertionError('FinalBurn library did not appear')
for title in ['Wonder Boy','The King of Fighters','Out Run','Super Pinball Action']:
    assert any(title in n.attrib.get('content-desc','') for n in tree.iter()),title
screenshot('03-finalburn-library-ui.png')
def selected_game(tree):
    return [n.attrib.get('content-desc','') for n in tree.iter() if ' · Instalado' in n.attrib.get('content-desc','') and n.attrib.get('selected')=='true']
before=selected_game(tree)
adb('shell','input','keyevent','22');tree=hierarchy()
after=selected_game(tree)
assert len(before)==1 and len(after)==1 and before!=after,('FinalBurn Right focus failed',before,after)
adb('shell','input','keyevent','21');tree=hierarchy()
assert selected_game(tree)==before,'FinalBurn Left did not restore selection'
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
print('Android UI smoke passed: Arcade, Flycast, FinalBurn, colored main navigation and remote focus')


# Open settings from the real main menu, then navigate only with the D-pad.
import re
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
else:raise AssertionError('Settings Back did not restore menu focus')
adb('shell','input','keyevent','23');tree=hierarchy()
adb('shell','input','keyevent','23')
time.sleep(1)
state=subprocess.check_output(['adb','shell','dumpsys','activity','activities']).decode()
assert 'AppearanceActivity' in state,'Appearance option did not open its original Activity'
print('Premium settings passed: all nine options, two-column D-pad navigation, Back focus and appearance route')
