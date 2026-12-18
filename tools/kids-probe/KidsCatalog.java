package com.infomak.moailite;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import java.lang.reflect.Method;
import java.util.*;
import org.json.*;

final class KidsCatalog {
    static JSONObject fetch(IYouTubePlugin plugin) throws Exception {
        if(!"1.0.14".equals(plugin.pluginVersion()))throw new IllegalStateException("Plugin incompatible");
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
}
