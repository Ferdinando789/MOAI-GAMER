package com.infomak.moai.games;
import android.view.Surface;

/** JNI-compatible adapter for the native bridge in the user's original MOAI APK. */
public final class ArcadeEmulatorManager {
    public void initialize(String core,String romDirectory){System.loadLibrary("arcade_runner");System.load(core);nativeSetCustomCorePath(core);nativeInitDirectories(romDirectory,romDirectory);}
    public void surface(Surface surface,int width,int height){nativeSetSurface(surface);if(surface!=null)nativeSetSurfaceSize(width,height);}
    public void load(String path){nativeLoadRom(path);}
    public void input(int player,int mask){nativeSendPlayerInputMask(player,mask);}
    public void pause(){nativePause();}
    public void resume(){nativeResume();}
    public void reset(){nativeReset();}
    public void stop(){nativeStop();}
    private native void nativeInitDirectories(String system,String save);
    private native void nativeSetCustomCorePath(String path);
    private native void nativeSetSurface(Surface surface);
    private native void nativeSetSurfaceSize(int width,int height);
    private native void nativeLoadRom(String path);
    private native void nativeSendPlayerInputMask(int player,int mask);
    private native void nativePause();
    private native void nativeResume();
    private native void nativeReset();
    private native void nativeStop();
}
