#!/usr/bin/env python3
"""Expose Flycast OpenGL ES / Vulkan / automatic renderer settings in MOAI TV."""
from pathlib import Path
import re
import sys

root=Path(sys.argv[1])
j=root/'app/src/main/java/com/infomak/moailite/MoaiFlycastNativeActivity.java'
s=j.read_text(encoding="utf-8")
start=s.index('    private void showCore() {')
end=s.index('    private void launch(File game) {',start)
section='''    private void showCore() {
        final boolean vulkan = getPackageManager().hasSystemFeature("android.hardware.vulkan.level");
        final android.content.SharedPreferences settings =
            android.preference.PreferenceManager.getDefaultSharedPreferences(this);
        String mode=settings.getString("moai_flycast_renderer","auto");
        if(!mode.equals("auto")&&!mode.equals("vulkan")&&!mode.equals("opengl"))mode="auto";
        final String current=mode;
        String selected=current.equals("vulkan")?"Vulkan":current.equals("opengl")?"OpenGL ES":"Automático";
        String actual=current.equals("opengl")?"OpenGL ES":
            current.equals("vulkan")?(vulkan?"Vulkan":"OpenGL ES (sin Vulkan disponible)"):
            (vulkan?"Vulkan":"OpenGL ES");
        text(body,"Motor gráfico · "+selected+"  →  "+actual,20);
        text(body,"Automático prioriza Vulkan si Android lo anuncia; en otros dispositivos selecciona OpenGL ES.",15);
        button("Elegir motor gráfico (Automático / Vulkan / OpenGL ES)",()->
            new AlertDialog.Builder(this)
                .setTitle("Motor gráfico Flycast")
                .setSingleChoiceItems(new String[]{"Automático (recomendado)","Vulkan","OpenGL ES"},
                    current.equals("vulkan")?1:current.equals("opengl")?2:0,(dialog,choice)->{
                        if(choice==1&&!vulkan){
                            message("Este dispositivo no anuncia compatibilidad Vulkan; elegí OpenGL ES o Automático.");
                            return;
                        }
                        String target=choice==1?"vulkan":choice==2?"opengl":"auto";
                        settings.edit().putString("moai_flycast_renderer",target).apply();
                        dialog.dismiss();
                        render();
                    })
                .setNegativeButton("Cancelar",null).show());
        if(!vulkan) text(body,"Android no anuncia soporte Vulkan; OpenGL ES es el modo disponible.",15);
        if(!installed()) {
            text(body,"El núcleo se descarga y se instala dentro de MOAI. Android te pedirá confirmar la instalación.",18);
            button("Descargar e instalar núcleo Flycast",()->MoaiFlycastCoreInstaller.install(this,this::progress));
        } else {
            text(body,"Núcleo instalado. Elegí un juego desde Mis juegos.",18);
            button("Desinstalar núcleo",()->new AlertDialog.Builder(this).setTitle("Desinstalar núcleo Flycast")
                    .setMessage("Se quitará el motor. Los juegos y las partidas se conservan.")
                    .setPositiveButton("Desinstalar",(d,w)->MoaiFlycastCoreInstaller.uninstall(this,this::progress)).setNegativeButton("Cancelar",null).show());
        }
    }
'''
s=s[:start]+section+s[end:];j.write_text(s,encoding="utf-8")

p=root/'flycast-src/shell/android-studio/flycast/src/main/java/com/flycast/emulator/MoaiFlycastPreferences.java'
s=p.read_text(encoding="utf-8")
assert '    public static void prepare(File home) throws IOException {' in s
needle='    public static void prepare(File home) throws IOException {'
s=s.replace(needle,r'''    /** Renderer settings are written before Flycast initializes the native engine.
     *  Valid values are 0=OpenGL and 4=Vulkan for this pinned Flycast revision.
     */
    public static String configureRenderer(String input, int renderer) {
        String[] lines=input.replace("\\r\\n","\\n").split("\\n",-1);
        List<String> out=new ArrayList<>();
        boolean inConfig=false,foundConfig=false,wrote=false;
        for(String line:lines) {
            String t=line.trim();
            if(t.startsWith("[")&&t.endsWith("]")) {
                if(inConfig&&!wrote){out.add("pvr.rend = "+renderer);wrote=true;}
                inConfig=t.equals("[config]");
                if(inConfig)foundConfig=true;
            }
            if(inConfig&&t.matches("pvr\\\\.rend\\\\s*=.*")) {
                if(!wrote){out.add("pvr.rend = "+renderer);wrote=true;}
            } else out.add(line);
        }
        if(inConfig&&!wrote)out.add("pvr.rend = "+renderer);
        if(!foundConfig) {
            out.add("[config]");
            out.add("pvr.rend = "+renderer);
        }
        return String.join("\\n",out);
    }
    public static void prepare(File home, android.content.Context context) throws IOException {
        android.content.SharedPreferences settings =
            android.preference.PreferenceManager.getDefaultSharedPreferences(context);
        String requested=settings.getString("moai_flycast_renderer","auto");
        boolean vulkan=context.getPackageManager().hasSystemFeature("android.hardware.vulkan.level");
        int renderer=("opengl".equals(requested) || !vulkan)?0:4;
        if(!home.isDirectory()&&!home.mkdirs())throw new IOException("No se pudo preparar la configuración de Flycast");
        File file=new File(home,"emu.cfg");
        String old=file.isFile()?new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8):"";
        String updated=configureRenderer(preferSpanish(old),renderer);
        if(updated.equals(old))return;
        File temp=File.createTempFile("moai-renderer-",".tmp",home);
        try {
            Files.write(temp.toPath(),updated.getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } finally {temp.delete();}
    }
    public static void prepare(File home) throws IOException {''',1)
p.write_text(s,encoding="utf-8")
base=root/'flycast-src/shell/android-studio/flycast/src/main/java/com/flycast/emulator/BaseGLActivity.java'
s=base.read_text(encoding="utf-8")
old='MoaiFlycastPreferences.prepare(new File(homeDir));'
assert s.count(old)==1
s=s.replace(old,'MoaiFlycastPreferences.prepare(new File(homeDir), getApplicationContext());',1)
base.write_text(s,encoding="utf-8")

installer=root/'app/src/main/java/com/infomak/moailite/MoaiFlycastCoreInstaller.java'
s=installer.read_text(encoding="utf-8")
old='v0.1.90-arm32-test'
assert s.count(old)>=2
installer.write_text(s.replace(old,'v0.1.91-arm32-test').replace('flycast-vulkan-arm32-v90.json','flycast-vulkan-arm32-v91.json').replace('MOAI v0.1.90','MOAI v0.1.91'),encoding="utf-8")
build=root/'app/build.gradle'
s=build.read_text(encoding="utf-8")
s,n=re.subn(r'versionCode\s+\d+','versionCode 91',s);assert n==1
s,n=re.subn(r'versionName\s+"[^"]+"','versionName "0.1.91"',s);assert n==1
build.write_text(s,encoding="utf-8")
print("Configured Flycast dual renderer selector and native emu.cfg initialization for v0.1.91")
