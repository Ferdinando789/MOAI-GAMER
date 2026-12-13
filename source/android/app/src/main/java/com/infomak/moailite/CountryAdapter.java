package com.infomak.moailite;

import android.content.Context;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class CountryAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private final List<String> keys=new ArrayList<>();
    private final List<Integer> counts=new ArrayList<>();
    public CountryAdapter(Context context){inflater=LayoutInflater.from(context);}
    public void setItems(Map<String,Integer> countries,String query){
        keys.clear();counts.clear();
        String q=CountryCatalog.fold(query);
        if(!countries.isEmpty()&&q.isEmpty()){
            keys.add(CountryCatalog.ALL);
            int count=0;for(int value:countries.values())count+=value;
            counts.add(count);
        }
        for(Map.Entry<String,Integer> entry:countries.entrySet()){
            if(CountryCatalog.fold(entry.getKey()).contains(q)){
                keys.add(entry.getKey());counts.add(entry.getValue());
            }
        }
        notifyDataSetChanged();
    }
    @Override public int getCount(){return keys.size();}
    @Override public String getItem(int position){return keys.get(position);}
    @Override public long getItemId(int position){return position;}
    @Override public View getView(int position,View view,ViewGroup parent){
        if(view==null)view=inflater.inflate(R.layout.item_country,parent,false);
        String key=getItem(position);
        Appearance.card(view);
        ((TextView)view.findViewById(R.id.countryFlag)).setText(CountryCatalog.ALL.equals(key)?"🌐":CountryCatalog.flag(key));
        ((TextView)view.findViewById(R.id.countryName)).setText(CountryCatalog.ALL.equals(key)?"Todos los países":key);
        ((TextView)view.findViewById(R.id.countryCount)).setText(counts.get(position)+" canales");
        return view;
    }
}
