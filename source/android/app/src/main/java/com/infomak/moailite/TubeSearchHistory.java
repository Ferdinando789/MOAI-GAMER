package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class TubeSearchHistory {
    private static final int LIMIT = 4;
    private final SharedPreferences prefs;

    TubeSearchHistory(Context context) {
        prefs = context.getSharedPreferences("tube-search", Context.MODE_PRIVATE);
    }

    List<String> queries() {
        List<String> values = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(prefs.getString("queries", "[]"));
            for (int i = 0; i < saved.length() && values.size() < LIMIT; i++) {
                String query = saved.optString(i).trim();
                if (!query.isEmpty()) values.add(query);
            }
        } catch (JSONException ignored) {}
        return values;
    }

    void record(String raw) {
        String value = raw.trim();
        if (value.isEmpty()) return;
        List<String> values = queries();
        values.removeIf(value::equalsIgnoreCase);
        values.add(0, value);
        prefs.edit().putString("queries", new JSONArray(values.subList(0, Math.min(LIMIT, values.size()))).toString()).apply();
    }

    void clear() {
        prefs.edit().remove("queries").apply();
    }

    // The plugin search contract supplies videos and their authors.
    static List<JSONObject> channels(List<JSONObject> videos) throws JSONException {
        List<JSONObject> channels = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JSONObject video : videos) {
            String id = video.optString("channelId").trim();
            String name = video.optString("author").trim();
            if (!id.matches("UC[A-Za-z0-9_-]{22}") || name.isEmpty() || !seen.add(id)) continue;
            channels.add(new JSONObject().put("channelId", id).put("title", name).put("author", "Canal de YouTube"));
        }
        return channels;
    }
}
