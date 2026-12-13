package com.infomak.moailite;
import android.content.Context;
import org.json.*;
import java.util.*;

final class FavoriteGroups {
    private final Context context;
    FavoriteGroups(Context c){context=c;}
    private JSONObject data(){try{return validate(context.getSharedPreferences("channel_memory",0).getString("favorite_groups","{}"));}catch(Exception e){return new JSONObject();}}
    static JSONObject validate(String text)throws JSONException{
        JSONObject root=new JSONObject(text);if(root.length()>40)throw new JSONException("Máximo 40 grupos");
        Iterator<String> keys=root.keys();while(keys.hasNext()){
            String name=keys.next();if(name.trim().isEmpty()||name.length()>40)throw new JSONException("Nombre de grupo inválido");
            JSONArray ids=root.getJSONArray(name);if(ids.length()>10000)throw new JSONException("Grupo demasiado grande");
            for(int i=0;i<ids.length();i++)if(!(ids.get(i) instanceof String)||ids.getString(i).isEmpty())throw new JSONException("Canal inválido");
        }return root;
    }
    List<String> names(){List<String> names=new ArrayList<>();data().keys().forEachRemaining(names::add);Collections.sort(names);return names;}
    Set<String> ids(String name){Set<String> ids=new LinkedHashSet<>();JSONArray a=data().optJSONArray(name);for(int i=0;a!=null&&i<a.length();i++)ids.add(a.optString(i));return ids;}
    void save(String name,Collection<String> ids){try{JSONObject d=data();d.put(name,new JSONArray(ids));write(validate(d.toString()));}catch(JSONException e){throw new IllegalArgumentException(e.getMessage());}}
    void delete(String name){JSONObject d=data();d.remove(name);write(d);}
    private void write(JSONObject d){context.getSharedPreferences("channel_memory",0).edit().putString("favorite_groups",d.toString()).apply();}
}
