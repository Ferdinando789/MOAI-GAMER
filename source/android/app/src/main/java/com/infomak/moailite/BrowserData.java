package com.infomak.moailite;

import android.content.Context;
import android.os.Looper;
import com.infomak.moai.contract.PluginChannel;
import java.util.*;

/** All full-catalog work runs off the input/UI thread. Published once per request. */
final class BrowserData {
    final List<PluginChannel> visible,channels,favorites;
    final List<SidebarAdapter.Entry> entries;
    final String country,category;
    final int countryCount;
    final List<String> countries=new ArrayList<>(),categories=new ArrayList<>();
    private BrowserData(List<PluginChannel> v,List<PluginChannel> c,List<PluginChannel> favorites,List<SidebarAdapter.Entry> e,String country,String category,int count){
        visible=v;channels=c;this.favorites=favorites;entries=e;this.country=country;this.category=category;countryCount=count;
        for(SidebarAdapter.Entry entry:e){if(entry.category==null&&!SidebarAdapter.collection(entry.country))countries.add(entry.country);else if(entry.category!=null)categories.add(entry.category);}
    }
    static BrowserData build(Context context,List<PluginChannel> all,boolean adult,boolean loaded,String country,String category,String query){
        if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("Catalog processing must run off the UI thread");
        List<PluginChannel> visible=AppOptions.visible(context,all);
        Map<String,Integer> available=CountryCatalog.countries(visible,adult);
        if(loaded&&country!=null&&!SidebarAdapter.collection(country)&&(available.isEmpty()||(!CountryCatalog.ALL.equals(country)&&!available.containsKey(country)))){country=null;category="Todos";}
        if(loaded&&country==null&&!available.isEmpty())country=available.containsKey("Argentina")?"Argentina":available.keySet().iterator().next();
        List<String> groups=country==null||SidebarAdapter.collection(country)?Collections.emptyList():CountryCatalog.categories(visible,adult,country);
        if(!"Todos".equals(category)&&!groups.contains(category))category="Todos";
        List<SidebarAdapter.Entry> entries=new ArrayList<>();
        entries.add(new SidebarAdapter.Entry(SidebarAdapter.FAVORITES,null,"♥ Favoritos"));
        entries.add(new SidebarAdapter.Entry(SidebarAdapter.RECENT,null,"Últimos vistos"));
        LinkedHashMap<String,Integer> menu=new LinkedHashMap<>();
        if(!available.isEmpty())menu.put(CountryCatalog.ALL,visible.size());menu.putAll(available);
        for(Map.Entry<String,Integer> e:menu.entrySet()){
            String key=e.getKey();entries.add(new SidebarAdapter.Entry(key,null,CountryCatalog.ALL.equals(key)?"Todos los países":key+" · "+e.getValue()));
            if(key.equals(country)){
                entries.add(new SidebarAdapter.Entry(key,"Todos","Todos los canales"));
                for(String group:groups)if(!"Todos".equals(group))entries.add(new SidebarAdapter.Entry(key,group,group));
            }
        }
        List<PluginChannel> channels;
        if(country==null)channels=Collections.emptyList();
        else if(SidebarAdapter.collection(country)){
            channels=ChannelLists.visible(new ChannelMemory(context).read(SidebarAdapter.FAVORITES.equals(country)?"favorites":"recent"),visible,adult);
            String q=CountryCatalog.fold(query);
            if(!q.isEmpty())channels.removeIf(c->!CountryCatalog.fold(c.getNombre()).contains(q));
        }else channels=CountryCatalog.channels(visible,adult,country,category,query);
        return new BrowserData(visible,channels,ChannelLists.visible(new ChannelMemory(context).read("favorites"),visible,adult),entries,country,category,available.size());
    }
}
