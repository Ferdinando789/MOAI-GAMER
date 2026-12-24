package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

/** Device library. Keep catalog metadata only, never resolved stream URLs. */
final class TubeLibrary {
    private final SharedPreferences history,channels;
    static final int LIMIT=150;
    private final LinkedHashMap<String,JSONObject> recent=new LinkedHashMap<>();

    TubeLibrary(Context c){this(c,false);}
    TubeLibrary(Context c,boolean kids){
        String prefix=kids?"tube-kids-":"tube-";
        history=c.getSharedPreferences(prefix+"history",0);
        channels=c.getSharedPreferences(prefix+"channels",0);
        JSONArray rows;
        try{rows=new JSONArray(history.getString("videos","[]"));}
        catch(JSONException e){rows=new JSONArray();}
        for(int i=0;i<rows.length();i++){
            JSONObject item=rows.optJSONObject(i);
            if(item!=null&&!item.optString("videoId").isEmpty())recent.put(item.optString("videoId"),item);
        }
    }
    private void persist(){
        history.edit().putString("videos",new JSONArray(recent.values()).toString()).apply();
    }
    void record(JSONObject source,long position,long duration,boolean live,boolean finished){
        String id=source.optString("videoId");
        if(id.isEmpty())return;
        long length=duration>0?duration:source.optLong("durationMs");
        long resume=live||finished||position<1000||length>0&&position>=length-1000?0:position;
        JSONObject item=new JSONObject();
        try{
            for(String name:new String[]{"videoId","title","thumb","author","channelId"})
                item.put(name,source.optString(name));
            item.put("live",live).put("durationMs",Math.max(0,length)).put("resumeMs",resume);
        }catch(JSONException impossible){throw new IllegalStateException(impossible);}
        recent.remove(id);recent.put(id,item);
        if(recent.size()>LIMIT)recent.remove(recent.keySet().iterator().next());
        persist();
    }
    long position(JSONObject item){
        JSONObject entry=recent.get(item.optString("videoId"));
        return entry==null||item.optBoolean("live")?0:entry.optLong("resumeMs");
    }
    List<JSONObject> videos(boolean unfinished){
        List<JSONObject> list=new ArrayList<>();
        for(JSONObject item:recent.values())if(!unfinished||position(item)>0)list.add(item);
        Collections.reverse(list);return list;
    }
    void dismissPending(String id){
        JSONObject item=recent.get(id);
        if(item==null||item.optLong("resumeMs")<=0)return;
        try{item.put("resumeMs",0L);}
        catch(JSONException impossible){throw new IllegalStateException(impossible);}
        persist();
    }
    void clear(){recent.clear();persist();}
    boolean follows(String id){return channels.contains(id);}
    String name(String id){return channels.getString(id,id);}
    void follow(String id,String name){
        if(!id.isEmpty())channels.edit().putString(id,name.trim().isEmpty()?id:name).apply();
    }
    void unfollow(String id){channels.edit().remove(id).apply();}
    ArrayList<String> ids(){
        ArrayList<String> ids=new ArrayList<>(channels.getAll().keySet());
        ids.sort((x,y)->name(x).compareToIgnoreCase(name(y)));
        return ids;
    }
}
