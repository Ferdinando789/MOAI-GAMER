package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local queue of video metadata. Streams are resolved when playback starts. */
final class TubeQueue {
    private static final int LIMIT = 100;
    private final SharedPreferences prefs;
    private final List<JSONObject> videos = new ArrayList<>();

    TubeQueue(Context context) {
        prefs = context.getSharedPreferences("tube-queue", Context.MODE_PRIVATE);
        try {
            JSONArray stored = new JSONArray(prefs.getString("videos", "[]"));
            for (int i = 0; i < stored.length() && videos.size() < LIMIT; i++) {
                JSONObject item = stored.optJSONObject(i);
                if (item != null && item.optString("videoId").matches("[A-Za-z0-9_-]{11}")
                        && index(item) < 0) videos.add(item);
            }
        } catch (JSONException ignored) {}
    }

    List<JSONObject> items() { return new ArrayList<>(videos); }
    boolean autoplay() { return prefs.getBoolean("autoplay", false); }

    void setAutoplay(boolean enabled) {
        prefs.edit().putBoolean("autoplay", enabled).apply();
    }

    int index(JSONObject item) {
        String id = item.optString("videoId");
        for (int i = 0; i < videos.size(); i++) {
            if (id.equals(videos.get(i).optString("videoId"))) return i;
        }
        return -1;
    }

    boolean add(JSONObject source) {
        if (videos.size() >= LIMIT || index(source) >= 0) return false;
        JSONObject item = new JSONObject();
        try {
            for (String key : new String[]{"videoId", "title", "thumb", "author", "channelId"})
                item.put(key, source.optString(key));
            item.put("live", source.optBoolean("live"));
            item.put("durationMs", source.optLong("durationMs"));
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
        videos.add(item);
        save();
        return true;
    }

    void move(JSONObject item, int offset) {
        int i = index(item);
        int target = i + offset;
        if (i < 0 || target < 0 || target >= videos.size()) return;
        Collections.swap(videos, i, target);
        save();
    }

    JSONObject remove(JSONObject item) {
        int i = index(item);
        if (i < 0) return null;
        videos.remove(i);
        save();
        return i < videos.size() ? videos.get(i) : null;
    }

    private void save() {
        prefs.edit().putString("videos", new JSONArray(videos).toString()).apply();
    }
}
