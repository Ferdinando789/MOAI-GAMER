package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Persist the exit gate across activity recreation and app restarts. */
final class KidsSession {
    static final List<Integer> DURATIONS = Collections.unmodifiableList(Arrays.asList(15, 30, 60, 90));
    private final SharedPreferences prefs;
    KidsSession(Context c){prefs=c.getSharedPreferences("tube-kids-session",0);}
    boolean locked(){return prefs.contains("deadline");}
    boolean begin(int minutes){
        if(locked()||!DURATIONS.contains(minutes))return false;
        long length=minutes*60000L;
        return prefs.edit().putLong("deadline",System.currentTimeMillis()+length)
            .putLong("elapsed",SystemClock.elapsedRealtime()).putLong("length",length).commit();
    }
    long remaining(){
        long delta=SystemClock.elapsedRealtime()-prefs.getLong("elapsed",0);
        if(delta<0)return 0;
        return Math.max(0,Math.min(prefs.getLong("deadline",0)-System.currentTimeMillis(),
                prefs.getLong("length",0)-delta));
    }
    boolean end(){return prefs.edit().clear().commit();}
}
