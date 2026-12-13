package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import com.infomak.moai.contract.PluginChannel;
import org.json.*;
import java.util.*;

/** Stores metadata and source-qualified IDs, never expiring playback URLs. */
public final class ChannelMemory {
    private final SharedPreferences prefs;
    public ChannelMemory(Context context) { prefs=context.getSharedPreferences("channel_memory",Context.MODE_PRIVATE); }
    public List<PluginChannel> read(String key) {
        List<PluginChannel> out=new ArrayList<>();
        try {
            JSONArray array=new JSONArray(prefs.getString(key,"[]"));
            for(int i=0;i<array.length();i++) {
                JSONObject c=array.getJSONObject(i);
                out.add(new PluginChannel(c.getString("id"),c.optString("name"),c.optString("logo"),c.optString("category"),c.optString("country")));
            }
        } catch(JSONException ignored) { }
        return out;
    }
    public void save(String key,List<PluginChannel> channels) {
        JSONArray array=new JSONArray();
        for(PluginChannel c:channels)try {
            JSONObject o=new JSONObject();o.put("id",c.getId());o.put("name",c.getNombre());
            o.put("logo",c.getLogo());o.put("category",c.getCategoria());o.put("country",c.getPais());array.put(o);
        }catch(JSONException ignored) { }
        prefs.edit().putString(key,array.toString()).apply();
    }
    public boolean favorite(String id) { for(PluginChannel c:read("favorites"))if(c.getId().equals(id))return true;return false; }
    public boolean toggle(PluginChannel channel) {
        List<PluginChannel> items=read("favorites");boolean was=items.removeIf(c->c.getId().equals(channel.getId()));
        if(!was)items.add(channel);save("favorites",items);return !was;
    }
    public void watched(PluginChannel channel) { save("recent",ChannelLists.visit(read("recent"),channel)); }
    public PluginChannel previous(String current,boolean adult) {
        return ChannelLists.previous(read("recent"),current,adult);
    }
}
