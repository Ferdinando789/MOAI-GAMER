package com.flycast.emulator;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.content.pm.PackageManager;

/** Set preferred language and renderer while preserving other configuration. */
public final class MoaiFlycastPreferences {
    private MoaiFlycastPreferences() {}
    public static final String PREF_RENDERER="moai_flycast_renderer";
    public static final String AUTO="auto", VULKAN="vulkan", OPENGL="opengl";
    public static String selectedMode(Context context) {
        String mode=PreferenceManager.getDefaultSharedPreferences(context).getString(PREF_RENDERER,AUTO);
        return VULKAN.equals(mode)||OPENGL.equals(mode)?mode:AUTO;
    }
    public static String activeMode(Context context) {
        String mode=selectedMode(context);
        if(!AUTO.equals(mode))return mode;
        PackageManager pm=context.getPackageManager();
        return pm.hasSystemFeature("android.hardware.vulkan.level")?VULKAN:OPENGL;
    }
    public static void setMode(Context context,String mode) {
        if(!AUTO.equals(mode)&&!VULKAN.equals(mode)&&!OPENGL.equals(mode))
            throw new IllegalArgumentException("Renderer desconocido");
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString(PREF_RENDERER,mode).apply();
    }
    /** Explicit modes are respected. Auto prefers Vulkan on Vulkan-capable devices. */
    public static String applyRenderer(String input,String mode) {
        String[] lines=input.replace("\r\n","\n").split("\n",-1);
        List<String> out=new ArrayList<>();
        boolean inConfig=false,foundConfig=false,wrote=false;
        for(String line:lines) {
            String t=line.trim();
            if(t.startsWith("[")&&t.endsWith("]")) {
                if(inConfig&&!wrote){out.add("pvr.rend = "+(VULKAN.equals(mode)?4:0));wrote=true;}
                inConfig=t.equals("[config]");
                if(inConfig)foundConfig=true;
            }
            if(inConfig&&t.matches("pvr\\.rend\\s*=.*")) {
                if(!wrote){out.add("pvr.rend = "+(VULKAN.equals(mode)?4:0));wrote=true;}
            } else out.add(line);
        }
        if(inConfig&&!wrote)out.add("pvr.rend = "+(VULKAN.equals(mode)?4:0));
        if(!foundConfig){out.add("[config]");out.add("pvr.rend = "+(VULKAN.equals(mode)?4:0));}
        return String.join("\n",out);
    }

    public static String preferSpanish(String input) {
        String[] lines=input.replace("\r\n","\n").split("\n",-1);
        List<String> out=new ArrayList<>();
        boolean inConfig=false,foundConfig=false,wrote=false;
        for(String line:lines) {
            String t=line.trim();
            if(t.startsWith("[")&&t.endsWith("]")) {
                if(inConfig&&!wrote){out.add("Dreamcast.Language = 4");wrote=true;}
                inConfig=t.equals("[config]");
                if(inConfig)foundConfig=true;
            }
            if(inConfig&&t.matches("Dreamcast\\.Language\\s*=.*")) {
                if(!wrote){out.add("Dreamcast.Language = 4");wrote=true;}
            }else out.add(line);
        }
        if(inConfig&&!wrote)out.add("Dreamcast.Language = 4");
        if(!foundConfig){out.add("[config]");out.add("Dreamcast.Language = 4");}
        return String.join("\n",out);
    }
    /** Compatibility overload for historical JVM tests and language-only callers. */
    public static void prepare(File home) throws IOException {
        if(!home.isDirectory()&&!home.mkdirs())throw new IOException("No se pudo preparar la configuración de Flycast");
        File file=new File(home,"emu.cfg");
        String old=file.isFile()?new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8):"";
        String updated=preferSpanish(old);
        if(updated.equals(old))return;
        File temp=File.createTempFile("moai-language-",".tmp",home);
        try {
            Files.write(temp.toPath(),updated.getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } finally {temp.delete();}
    }
    public static void prepare(Context context, File home) throws IOException {
        if(!home.isDirectory()&&!home.mkdirs())throw new IOException("No se pudo preparar la configuración de Flycast");
        File file=new File(home,"emu.cfg");
        String old=file.isFile()?new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8):"";
        String updated=applyRenderer(preferSpanish(old),activeMode(context));
        if(updated.equals(old))return;
        File temp=File.createTempFile("moai-language-",".tmp",home);
        try {
            Files.write(temp.toPath(),updated.getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } finally {temp.delete();}
    }
}
