package com.infomak.moailite;

import android.app.Application;

public class MoaiLiteApp extends Application {
    private SourceManager pluginManager;
    @Override public void onCreate() {
        super.onCreate();
        CrashReport.install(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks(){
            public void onActivityResumed(android.app.Activity a){Typography.apply(a.getWindow().getDecorView());}
            public void onActivityCreated(android.app.Activity a,android.os.Bundle b){}
            public void onActivityStarted(android.app.Activity a){}public void onActivityPaused(android.app.Activity a){}
            public void onActivityStopped(android.app.Activity a){}public void onActivitySaveInstanceState(android.app.Activity a,android.os.Bundle b){}
            public void onActivityDestroyed(android.app.Activity a){}
        });
    }
    public synchronized SourceManager getPluginManager() {
        if(pluginManager==null)pluginManager=new SourceManager(this);
        return pluginManager;
    }
}
