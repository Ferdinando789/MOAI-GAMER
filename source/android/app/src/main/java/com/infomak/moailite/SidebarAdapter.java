package com.infomak.moailite;

import android.content.Context;
import android.view.*;
import android.widget.*;
import java.util.*;
import com.infomak.moai.contract.PluginChannel;

public final class SidebarAdapter extends BaseAdapter {
    static final String FAVORITES="@favorites", RECENT="@recent";
    static boolean collection(String value){return FAVORITES.equals(value)||RECENT.equals(value);}
    static String heading(String value){return FAVORITES.equals(value)?"♥ Favoritos":"Últimos vistos";}
    static final class Entry {
        final String country,category,label;
        Entry(String country,String category,String label){this.country=country;this.category=category;this.label=label;}
    }
    private final Context context;
    private final List<Entry> items=new ArrayList<>();
    private String country,category;
    public SidebarAdapter(Context context){this.context=context;}
    public void setPrepared(List<Entry> entries,String selected,String group){
        country=selected;category=group;items.clear();items.addAll(entries);notifyDataSetChanged();
    }
    public void setItems(List<PluginChannel> channels,boolean adult,String selected,String group){
        country=selected;category=group;items.clear();
        items.add(new Entry(FAVORITES,null,"♥ Favoritos"));
        items.add(new Entry(RECENT,null,"Últimos vistos"));
        Map<String,Integer> countries=CountryCatalog.countries(channels,adult);
        if(!countries.isEmpty())addCountry(CountryCatalog.ALL,"Todos los países",channels,adult);
        for(Map.Entry<String,Integer> entry:countries.entrySet())addCountry(entry.getKey(),entry.getKey()+" · "+entry.getValue(),channels,adult);
        notifyDataSetChanged();
    }
    private void addCountry(String key,String label,List<PluginChannel> channels,boolean adult){
        items.add(new Entry(key,null,label));
        if(key.equals(country)){
            items.add(new Entry(key,"Todos","Todos los canales"));
            for(String group:CountryCatalog.categories(channels,adult,key))if(!"Todos".equals(group))items.add(new Entry(key,group,group));
        }
    }
    public int position(String selected,String group){
        for(int i=0;i<items.size();i++)if(Objects.equals(selected,items.get(i).country)&&Objects.equals(group,items.get(i).category))return i;
        return 0;
    }
    @Override public int getCount(){return items.size();}
    @Override public Entry getItem(int p){return items.get(p);}
    @Override public long getItemId(int p){return p;}
    @Override public View getView(int p,View old,ViewGroup parent){
        TextView view=old instanceof TextView?(TextView)old:new TextView(context);
        Entry entry=getItem(p);boolean active=Objects.equals(country,entry.country)&&
            (entry.category==null||Objects.equals(category,entry.category));
        int pad=(int)(12*context.getResources().getDisplayMetrics().density);
        view.setPadding(entry.category==null?pad:pad*2,pad,pad,pad);
        view.setMinHeight(pad*4);view.setGravity(Gravity.CENTER_VERTICAL);view.setTextSize(entry.category==null?17:15);
        view.setText((entry.category==null?"▸ ":"   ")+entry.label);
        view.setTextColor(active?Appearance.onAccent(context):Appearance.text(context));
        android.graphics.drawable.StateListDrawable background=new android.graphics.drawable.StateListDrawable();
        for(int state:new int[]{android.R.attr.state_selected,android.R.attr.state_pressed})background.addState(new int[]{state},Appearance.shape(context,Appearance.accent(context),Appearance.text(context)));
        background.addState(new int[]{},Appearance.shape(context,active?Appearance.accent(context):Appearance.surface(context),active?Appearance.accent(context):Appearance.surface(context)));
        view.setBackground(background);
        if(!active)view.setTextColor(Appearance.colors(context));
        Typography.apply(view);return view;
    }
}
