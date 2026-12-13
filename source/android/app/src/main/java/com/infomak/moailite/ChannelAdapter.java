package com.infomak.moailite;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.infomak.moai.contract.PluginChannel;

import java.util.ArrayList;
import java.util.List;

public final class ChannelAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private final ImageLoader imageLoader;
    private final java.util.Set<String> favoriteIds=new java.util.HashSet<>();
    public void setFavorites(List<PluginChannel> favorites){favoriteIds.clear();for(PluginChannel c:favorites)favoriteIds.add(c.getId());}
    private final List<PluginChannel> items = new ArrayList<>();
    public ChannelAdapter(Context c, ImageLoader imageLoader) { this.inflater=LayoutInflater.from(c); this.imageLoader=imageLoader; }
    public void setItems(List<PluginChannel> list){items.clear();items.addAll(list);notifyDataSetChanged();}
    @Override public int getCount(){return items.size();}
    @Override public PluginChannel getItem(int p){return items.get(p);}
    @Override public long getItemId(int p){return p;}
    @Override public View getView(int p, View v, ViewGroup parent){
        Holder h;
        if(v==null||!(v.getTag() instanceof Holder)){v=inflater.inflate(R.layout.item_channel,parent,false); h=new Holder(); h.logo=v.findViewById(R.id.logoView); h.name=v.findViewById(R.id.nameView); h.source=v.findViewById(R.id.channelSourceView); h.heart=v.findViewById(R.id.cardHeart); v.setTag(h);} else h=(Holder)v.getTag();
        float density=parent.getResources().getDisplayMetrics().density;
        boolean compact=parent.getResources().getConfiguration().screenHeightDp<480;
        int height=compact?112:parent.getHeight()>0?Math.max(96,Math.min(148,Math.round((parent.getHeight()/density-8)/2))):120;
        v.getLayoutParams().height=Math.round(height*density);h.name.setTextSize(compact?13:14);
        Appearance.card(v);
        PluginChannel c=getItem(p); h.heart.setText(favoriteIds.contains(c.getId())?"♥":"♡");h.heart.setTextColor(android.graphics.Color.TRANSPARENT); h.name.setText(c.getNombre());h.source.setText(SourceChannels.label(c.getId()));h.source.setTextColor(0xFFFFFF00);v.setContentDescription(c.getNombre()+", "+h.source.getText()); imageLoader.load(c.getLogo(),h.logo); return v;
    }
    static final class Holder{ImageView logo;TextView name,source;FavoriteButton heart;}
}
