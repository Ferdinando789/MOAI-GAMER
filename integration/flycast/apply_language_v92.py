#!/usr/bin/env python3
"""Prefer Spanish for supported Dreamcast titles, with explicit console-default fallback."""
from pathlib import Path
import re,sys
root=Path(sys.argv[1])
java=root/'app/src/main/java/com/infomak/moailite/MoaiFlycastNativeActivity.java'
s=java.read_text(encoding='utf-8')
anchor='        if(!vulkan) text(body,"Android no anuncia soporte Vulkan; OpenGL ES es el modo disponible.",15);'
assert s.count(anchor)==1
new='''        final String language=settings.getString("moai_flycast_language","spanish");
        text(body,"Idioma de consola · "+("default".equals(language)?"Predeterminado":"Español preferido"),17);
        text(body,"Si el juego incluye español y sigue el idioma de la consola, lo utilizará. En otros juegos se mantiene el idioma que el título elija.",13);
        button("Idioma: Español preferido / Predeterminado",()->
            new AlertDialog.Builder(this)
                .setTitle("Idioma de los juegos Flycast")
                .setSingleChoiceItems(new String[]{"Español preferido","Predeterminado de la consola"},
                    "default".equals(language)?1:0,(dialog,index)->{
                        settings.edit().putString("moai_flycast_language",index==1?"default":"spanish").apply();
                        dialog.dismiss();
                        render();
                    })
                .setNegativeButton("Cancelar",null).show());
'''
s=s.replace(anchor,anchor+'\n'+new,1)
java.write_text(s,encoding='utf-8')

prefs=root/'flycast-src/shell/android-studio/flycast/src/main/java/com/flycast/emulator/MoaiFlycastPreferences.java'
s=prefs.read_text(encoding='utf-8')
old='String updated=configureRenderer(preferSpanish(old),renderer);'
assert s.count(old)==1
s=s.replace(old,'''String lang=settings.getString("moai_flycast_language","spanish");
        String preferred=preferSpanish(old);
        // 4=Spanish; 6=Dreamcast/BIOS default. The game must itself support the language.
        if("default".equals(lang))
            preferred=preferred.replace("Dreamcast.Language = 4","Dreamcast.Language = 6");
        String updated=configureRenderer(preferred,renderer);''',1)
prefs.write_text(s,encoding='utf-8')
installer=root/'app/src/main/java/com/infomak/moailite/MoaiFlycastCoreInstaller.java'
s=installer.read_text(encoding='utf-8')
assert 'v0.1.91-arm32-test' in s
s=s.replace('v0.1.91-arm32-test','v0.1.92-arm32-test').replace('flycast-vulkan-arm32-v91.json','flycast-vulkan-arm32-v92.json').replace('MOAI v0.1.91','MOAI v0.1.92')
installer.write_text(s,encoding='utf-8')
gradle=root/'app/build.gradle'
s=gradle.read_text(encoding='utf-8')
s,n=re.subn(r'versionCode\s+\d+','versionCode 92',s);assert n==1
s,n=re.subn(r'versionName\s+"[^"]+"','versionName "0.1.92"',s);assert n==1
gradle.write_text(s,encoding='utf-8')
print('Flycast v92: Spanish-preferred by default with original language fallback option, renderer preserved')
