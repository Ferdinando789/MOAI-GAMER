package com.flycast.emulator;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import java.io.File;

/** Loads only Android-installed, signed native libraries, including a new split. */
public final class MoaiFlycastRuntime {
    private static boolean loaded;
    private MoaiFlycastRuntime() {}
    public static synchronized void load(Context context) {
        if (loaded) return;
        try {
            // Query PackageManager again: ApplicationInfo on a surviving Activity
            // can still contain the old nativeLibraryDir after a split install.
            ApplicationInfo info = context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(), 0);
            File directory = new File(info.nativeLibraryDir);
            File swappy = new File(directory, "libswappy.so");
            File engine = new File(directory, "libflycast.so");
            if (!engine.isFile()) throw new UnsatisfiedLinkError("Android todavía está preparando el núcleo. Volvé a intentar en unos segundos.");
            if (swappy.isFile()) System.load(swappy.getAbsolutePath());
            System.load(engine.getAbsolutePath());
            loaded = true;
        } catch (android.content.pm.PackageManager.NameNotFoundException error) {
            throw new IllegalStateException(error);
        }
    }
}
