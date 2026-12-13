package com.infomak.moailite;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

/** Packaged orientation/input adapter; the original runner and downloaded core are retained. */
final class ArcadeDrivingBridge {
    static boolean supports(String filename){if(filename==null)return false;String n=filename.toLowerCase(Locale.ROOT);return n.equals("f1gpstr2.zip")||(n.startsWith("outrun")&&n.endsWith(".zip"));}
    static String prepare(Context context,String core,boolean driving,boolean firstBoot) throws IOException {
        System.loadLibrary("moai_driving");
        if(!nativePrepare(core,driving,firstBoot))throw new IOException("No se pudo preparar el adaptador de video y controles Arcade");
        return new File(context.getApplicationInfo().nativeLibraryDir,"libmoai_driving.so").getAbsolutePath();
    }
    static void state(int player,int mask,float wheel,float gas,float stop){nativeState(player,mask,Math.round(wheel*32767),Math.round(gas*32767),Math.round(stop*32767));}
    private static native boolean nativePrepare(String path,boolean driving,boolean firstBoot);
    static boolean needsFirstBoot(String filename,File romDirectory){
        if(!"25pacmano.zip".equalsIgnoreCase(filename))return false;
        File nv=new File(new File(romDirectory,"fbneo"),"25pacmano.nv");
        return !nv.isFile()||nv.length()!=128;
    }
    static float aspect(){return nativeAspect()/1000000f;}
    private static native int nativeAspect();
    private static native void nativeState(int player,int mask,int wheel,int gas,int stop);
}
