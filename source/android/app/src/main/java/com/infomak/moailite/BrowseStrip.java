package com.infomak.moailite;

import android.content.Context;
import android.util.AttributeSet;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Paged navigation: only a few native country/category cards exist at once. */
public final class BrowseStrip extends LinearLayout {
    interface Listener {void choose(String value);void hide(String value);void down();}
    private final List<String> items=new ArrayList<>();
    private String selected;
    private int page;
    private boolean countries;
    private Listener listener;
    public BrowseStrip(Context c,AttributeSet attrs){super(c,attrs);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);}
    void configure(boolean countries,Listener listener){this.countries=countries;this.listener=listener;}
    int pageSize(){int width=getWidth()>0?Math.round(getWidth()/getResources().getDisplayMetrics().density):getResources().getConfiguration().screenWidthDp/2;return countries?Math.max(2,Math.min(4,width/110)):Math.max(2,Math.min(4,width/110));}
    void setItems(List<String> values,String selected){
        if(items.equals(values)&&Objects.equals(this.selected,selected))return;
        boolean changed=!Objects.equals(this.selected,selected);this.selected=selected;items.clear();items.addAll(values);
        if(changed){int index=items.indexOf(selected);if(index>=0)page=index/pageSize();}
        page=Math.min(page,Math.max(0,(items.size()-1)/pageSize()));render();
    }
    boolean select(String value){if(!items.contains(value))return false;listener.choose(value);return true;}
    List<String> values(){return new ArrayList<>(items);}
    void focusSelected(){int index=items.indexOf(selected);if(index>=0&&index/pageSize()!=page){page=index/pageSize();render();}for(int i=0;i<getChildCount();i++)if(Objects.equals(selected,getChildAt(i).getTag())){getChildAt(i).requestFocus();return;}focusFirst();}
    private void focusFirst(){if(getChildCount()>0)getChildAt(0).requestFocus();}
    private void render(){
        View focused=findFocus();Object tag=focused==null?null:focused.getTag();removeAllViews();
        int start=page*pageSize(),end=Math.min(items.size(),start+pageSize());
        if(page>0)arrow("‹",-1);
        for(int i=start;i<end;i++){
            String value=items.get(i);boolean active=Objects.equals(selected,value);
            LinearLayout card=new LinearLayout(getContext());card.setId(View.generateViewId());card.setTag(value);card.setGravity(Gravity.CENTER);card.setPadding(dp(8),0,dp(8),0);card.setFocusable(true);card.setClickable(true);
            if(countries){CountryBadge badge=new CountryBadge(getContext(),value);LayoutParams bp=new LayoutParams(dp(26),dp(18));bp.setMargins(0,0,dp(8),0);card.addView(badge,bp);}
            TextView text=new TextView(getContext());text.setText(CountryCatalog.ALL.equals(value)?"Todos":value);text.setTextSize(countries?13:13);text.setGravity(Gravity.CENTER);text.setMaxLines(1);text.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(text,new LayoutParams(0,-2,1));
            Appearance.card(card);
            card.setBackground(Appearance.strip(getContext(),active));
            text.setTextColor(active&&!Appearance.dark(getContext())?android.content.res.ColorStateList.valueOf(Appearance.onAccent(getContext())):Appearance.colors(getContext()));
            LayoutParams cp=new LayoutParams(0,-1,1);cp.setMargins(0,dp(3),dp(6),dp(3));addView(card,cp);
            card.setContentDescription(value+(active?", seleccionado":""));
            card.setOnClickListener(v->listener.choose(value));
            card.setOnLongClickListener(v->{listener.hide(value);return countries&&!CountryCatalog.ALL.equals(value);});
            card.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_DOWN){listener.down();return true;}return false;});
            if(tag!=null&&tag.equals(value))card.requestFocus();
        }
        if(end<items.size())arrow("›",1);
    }
    private void arrow(String label,int direction){Button b=new Button(getContext());b.setText(label);b.setTextSize(24);b.setPadding(0,0,0,0);b.setMinWidth(0);b.setMinHeight(0);Appearance.control(b);addView(b,new LayoutParams(dp(40),-1));b.setContentDescription(direction<0?"Anteriores":"Siguientes");b.setOnClickListener(v->{page+=direction;render();focusFirst();});b.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_DOWN){listener.down();return true;}return false;});}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
}
