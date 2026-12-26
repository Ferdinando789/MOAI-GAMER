package com.infomak.moailite;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import java.lang.reflect.Method;
import java.util.*;
import org.json.*;

final class KidsCatalog {
    static boolean supports(String version) {
        return "1.0.14".equals(version) || "1.0.15".equals(version) || "1.0.16".equals(version);
    }

    static JSONObject fetch(IYouTubePlugin plugin) throws Exception {
        if(!supports(plugin.pluginVersion()))throw new IllegalStateException("Plugin incompatible");
        ClassLoader loader=plugin.getClass().getClassLoader();
        Class<?> manager=loader.loadClass("com.liskovsoft.youtubeapi.service.YouTubeServiceManager");
        Object instance=manager.getMethod("instance").invoke(null);
        Object content=manager.getMethod("getContentService").invoke(instance);
        Object stream=loader.loadClass("com.liskovsoft.mediaserviceinterfaces.ContentService")
            .getMethod("getKidsHomeObserve").invoke(content);
        List<?> groups=(List<?>)loader.loadClass("io.reactivex.Observable")
            .getMethod("blockingFirst",Object.class).invoke(stream,Collections.emptyList());
        Method encode=plugin.getClass().getDeclaredMethod("groupsToJson",List.class);
        encode.setAccessible(true);
        JSONArray rows=(JSONArray)encode.invoke(plugin,groups);
        return new JSONObject().put("rows",rows);
    }

    final LinkedHashMap<String,List<JSONObject>> sections=new LinkedHashMap<>();
    final LinkedHashMap<String,JSONObject> allowed=new LinkedHashMap<>();
    KidsCatalog(JSONObject data)throws JSONException{
        JSONArray rows=data.getJSONArray("rows");
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            String title=row.optString("title").trim();
            if(title.isEmpty())title="Más videos";
            List<JSONObject> section=new ArrayList<>();
            for(JSONObject video:TubeActivity.results(row)){
                if(video.optBoolean("live")||video.optString("title").trim().isEmpty())continue;
                section.add(video);
                allowed.put(video.optString("videoId"),video);
            }
            if(!section.isEmpty())sections.computeIfAbsent(title,k->new ArrayList<>()).addAll(section);
        }
        if(allowed.isEmpty())throw new JSONException("Sin videos Kids");
    }
    // Only current Kids metadata may reach the UI, including for previously saved IDs.
    List<JSONObject> filter(List<JSONObject> entries){
        List<JSONObject> safe=new ArrayList<>();
        for(JSONObject v:entries){
            JSONObject fresh=allowed.get(v.optString("videoId"));
            if(fresh!=null)safe.add(fresh);
        }
        return safe;
    }
    boolean permits(JSONObject item){
        return item!=null&&item==allowed.get(item.optString("videoId"));
    }
}
