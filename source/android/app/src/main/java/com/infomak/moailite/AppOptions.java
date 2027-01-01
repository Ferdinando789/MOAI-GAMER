package com.infomak.moailite;
import android.content.*;
import com.infomak.moai.contract.PluginChannel;
import java.util.*;
public final class AppOptions {
    private AppOptions(){}
    public static SharedPreferences prefs(Context c){return c.getSharedPreferences("options",Context.MODE_PRIVATE);}
    public static boolean enabled(Context c,String source){return prefs(c).getBoolean(SourceChannels.optionKey(source),true);}
    public static boolean adult(Context c){return c.getSharedPreferences("moai_lite_preferences",0).getBoolean("adult_content_enabled",false);}
    public static void adult(Context c,boolean on){c.getSharedPreferences("moai_lite_preferences",0).edit().putBoolean("adult_content_enabled",on).apply();}
    public static boolean allowed(Context c,PluginChannel channel){return CountryCatalog.allowed(channel,adult(c))&&enabled(c,SourceChannels.source(channel.getId()))&&!prefs(c).getStringSet("hidden_channels",Collections.emptySet()).contains(channel.getId())&&!prefs(c).getStringSet("hidden_countries",Collections.emptySet()).contains(CountryCatalog.country(channel));}
    public static List<PluginChannel> visible(Context c,List<PluginChannel> all){
        SharedPreferences options=prefs(c);boolean showAdult=adult(c);
        Set<String> hidden=options.getStringSet("hidden_channels",Collections.emptySet());
        Set<String> countries=options.getStringSet("hidden_countries",Collections.emptySet());
        Map<String,Boolean> enabled=new HashMap<>();List<PluginChannel> out=new ArrayList<>();
        for(PluginChannel channel:all){
            String source=SourceChannels.optionKey(SourceChannels.source(channel.getId()));
            if(!enabled.containsKey(source))enabled.put(source,options.getBoolean(source,true));
            if(enabled.get(source)&&!hidden.contains(channel.getId())&&CountryCatalog.allowed(channel,showAdult)&&
                (countries.isEmpty()||!countries.contains(CountryCatalog.country(channel))))out.add(channel);
        }
        return out;
    }
    public static void hide(Context c,String key,String value){Set<String> values=new HashSet<>(prefs(c).getStringSet(key,Collections.emptySet()));values.add(value);prefs(c).edit().putStringSet(key,values).apply();}
}
