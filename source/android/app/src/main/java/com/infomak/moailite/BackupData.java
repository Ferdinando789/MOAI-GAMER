package com.infomak.moailite;
import android.content.*;
import org.json.*;
import java.util.*;

/** Portable preferences only: no PIN, plugin binaries, licenses or playback URLs. */
public final class BackupData {
    private static final Map<String,String[]> KEYS=new LinkedHashMap<>();
    static{
        KEYS.put("channel_memory",new String[]{"favorites","recent","favorite_groups"});
        KEYS.put("appearance",new String[]{"dark","auto","accent"});
        KEYS.put("options",new String[]{"start_last","moai_ar","moai_daddylive","hidden_channels","hidden_countries","epg_url","epg_mapping"});
        KEYS.put("moai_lite_preferences",new String[]{"screen_calibrated","screen_margin_x","screen_margin_y"});
    }
    private BackupData(){}
    public static String export(Context c)throws Exception{
        JSONObject root=new JSONObject();root.put("format","moai-lite-backup");root.put("version",1);JSONObject groups=new JSONObject();root.put("settings",groups);
        for(String group:KEYS.keySet()){JSONObject fields=new JSONObject();Map<String,?> all=c.getSharedPreferences(group,0).getAll();for(String key:KEYS.get(group)){Object v=all.get(key);if(v!=null)fields.put(key,v instanceof Set?new JSONArray((Set<?>)v):v);}groups.put(group,fields);}return root.toString(2);
    }
    public static void restore(Context c,String data)throws Exception{
        JSONObject root=new JSONObject(data);if(!"moai-lite-backup".equals(root.optString("format"))||root.optInt("version")!=1)throw new IllegalArgumentException("Copia no compatible");
        JSONObject groups=root.getJSONObject("settings");Map<String,Map<String,Object>> parsed=new LinkedHashMap<>();
        for(String group:KEYS.keySet()){
            JSONObject obj=groups.optJSONObject(group);Map<String,Object> values=new LinkedHashMap<>();parsed.put(group,values);if(obj==null)continue;
            for(String key:KEYS.get(group)){if(!obj.has(key))continue;Object v=obj.get(key);
                if(key.startsWith("hidden_")){if(!(v instanceof JSONArray))throw new IllegalArgumentException("Lista inválida");Set<String> set=new HashSet<>();JSONArray array=(JSONArray)v;if(array.length()>10000)throw new IllegalArgumentException("Lista demasiado grande");for(int i=0;i<array.length();i++){Object item=array.get(i);if(!(item instanceof String))throw new IllegalArgumentException("Identificador inválido");set.add((String)item);}values.put(key,set);}
                else if(key.equals("favorites")||key.equals("recent")){if(!(v instanceof String))throw new IllegalArgumentException("Lista inválida");JSONArray arr=new JSONArray((String)v);if(arr.length()>10000)throw new IllegalArgumentException("Lista demasiado grande");for(int i=0;i<arr.length();i++){JSONObject ch=arr.getJSONObject(i);if(ch.getString("id").isEmpty())throw new IllegalArgumentException("Canal inválido");for(String field:new String[]{"name","logo","category","country"})if(ch.has(field)&&!(ch.get(field) instanceof String))throw new IllegalArgumentException("Canal inválido");}values.put(key,v);}
                else if(key.equals("favorite_groups")){if(!(v instanceof String))throw new IllegalArgumentException("Grupos inválidos");FavoriteGroups.validate((String)v);values.put(key,v);}
                else if(key.equals("epg_url")||key.equals("epg_mapping")){if(!(v instanceof String))throw new IllegalArgumentException("EPG inválida");if(key.equals("epg_mapping")){JSONObject m=new JSONObject((String)v);Iterator<String> it=m.keys();while(it.hasNext())if(!(m.get(it.next()) instanceof String))throw new IllegalArgumentException("EPG inválida");}else if(!((String)v).isEmpty())EpgStore.checkUrl((String)v);values.put(key,v);}
                else if(key.equals("accent")||key.startsWith("screen_margin_")){if(!(v instanceof Number))throw new IllegalArgumentException("Número inválido");int n=((Number)v).intValue();if(key.startsWith("screen_margin_"))n=ScreenCalibration.clamp(n);else{boolean valid=false;for(int color:Appearance.COLORS)if(color==n)valid=true;if(!valid)throw new IllegalArgumentException("Color inválido");}values.put(key,n);}
                else {if(!(v instanceof Boolean))throw new IllegalArgumentException("Ajuste inválido");values.put(key,v);}
            }
        }
        // Validate the complete document before changing any preference.
        for(String group:parsed.keySet()){SharedPreferences.Editor edit=c.getSharedPreferences(group,0).edit();for(String key:KEYS.get(group))edit.remove(key);for(Map.Entry<String,Object> e:parsed.get(group).entrySet()){Object v=e.getValue();if(v instanceof Boolean)edit.putBoolean(e.getKey(),(Boolean)v);else if(v instanceof Integer)edit.putInt(e.getKey(),(Integer)v);else if(v instanceof Set)edit.putStringSet(e.getKey(),(Set<String>)v);else edit.putString(e.getKey(),(String)v);}if(!edit.commit())throw new IllegalStateException("No se pudo guardar la copia");}
        AppOptions.adult(c,false);
    }
}
