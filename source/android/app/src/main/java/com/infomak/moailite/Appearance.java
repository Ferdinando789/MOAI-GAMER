package com.infomak.moailite;

import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Random;

/** Native theme resources: no image assets or extra UI dependencies. */
public final class Appearance {
    public static final int OCEAN=0xff071e58,TURQUOISE=0xff21cfc3,ICE=0xffa3ffff;
    public static final int[] COLORS={0xff2864d8,0xff00a5c8,TURQUOISE,0xff16833c,0xff6a4cce,0xffb06b00,0xffd94f62,0xffb52c78,0xff526777};
    public static final String[] NAMES={"Azul","Celeste","Turquesa","Verde","Violeta","Ámbar","Coral","Rosa","Gris"};
    private Appearance(){}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("appearance",Context.MODE_PRIVATE);}
    public static boolean dark(Context c){return prefs(c).getBoolean("dark",true);}
    /** Visual-only mode; never modifies stored favorites or playback settings. */
    public static boolean premium(Context c){return prefs(c).getBoolean("premium_tv",true);}
    public static boolean auto(Context c){return prefs(c).getBoolean("auto",false);}
    public static int accent(Context c){return prefs(c).getInt("accent",TURQUOISE);}
    public static void launch(Context c){initialize(c);if(auto(c)){int old=accent(c),next;Random r=new Random();do{next=COLORS[r.nextInt(COLORS.length)];}while(next==old);prefs(c).edit().putInt("accent",next).apply();}}
    static synchronized void initialize(Context c){
        SharedPreferences p=prefs(c);
        if(!p.getBoolean("ocean_blue_v50",false))p.edit().putBoolean("dark",true).putInt("accent",TURQUOISE).putBoolean("auto",false).putBoolean("steel_blue_v45",true).putBoolean("ocean_blue_v50",true).apply();
    }
    public static void theme(Context c){initialize(c);c.setTheme(dark(c)?R.style.Theme_MoaiLite:R.style.Theme_MoaiLite_Light);}
    public static int background(Context c){return dark(c)?(premium(c)?0xff041331:OCEAN):0xffa7b1bf;}
    public static Drawable backgroundDrawable(Context c){
        if(!dark(c)||!premium(c))return new ColorDrawable(background(c));
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff061a43,0xff04102b,0xff0b2861});
    }
    public static int surface(Context c){return dark(c)?(premium(c)?0xff0c2856:0xff103579):0xfff5f6f8;}
    public static int text(Context c){return dark(c)?Color.WHITE:0xff1b2c43;}
    public static int selection(Context c){return dark(c)&&premium(c)?0xff55d8f4:(dark(c)&&accent(c)==COLORS[0]?0xff55d8ef:accent(c));}
    public static int onAccent(Context c){return selection(c)==TURQUOISE?0xff062e47:ThemeContrast.foreground(selection(c));}
    public static int focusBorder(Context c){return dark(c)?(premium(c)?0xff85edff:ICE):selection(c);}
    public static int secondary(Context c){return dark(c)?0xffcfdcf5:0xff30445a;}
    public static GradientDrawable shape(Context c,int fill,int border){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(22*c.getResources().getDisplayMetrics().density);g.setStroke((int)(2*c.getResources().getDisplayMetrics().density),border);return g;}
    public static StateListDrawable selector(Context c){
        StateListDrawable s=new StateListDrawable();
        for(int state:new int[]{android.R.attr.state_focused,android.R.attr.state_selected,android.R.attr.state_pressed})s.addState(new int[]{state},shape(c,selection(c),focusBorder(c)));
        s.addState(new int[]{},shape(c,surface(c),surface(c)));return s;
    }
    public static ColorStateList colors(Context c){return new ColorStateList(new int[][]{{android.R.attr.state_focused},{android.R.attr.state_selected},{android.R.attr.state_pressed},{}},new int[]{onAccent(c),onAccent(c),onAccent(c),text(c)});}
    public static void control(TextView v){Typography.apply(v);v.setTextColor(colors(v.getContext()));v.setBackground(selector(v.getContext()));v.setBackgroundTintList(null);v.setCompoundDrawableTintList(colors(v.getContext()));}
    public static void tab(TextView v){
        Context c=v.getContext();StateListDrawable states=new StateListDrawable();
        for(int state:new int[]{android.R.attr.state_focused,android.R.attr.state_pressed})
            states.addState(new int[]{state},shape(c,selection(c),focusBorder(c)));
        states.addState(new int[]{android.R.attr.state_selected},dark(c)?activeStrip(c):shape(c,accent(c),accent(c)));
        states.addState(new int[]{},new ColorDrawable(Color.TRANSPARENT));
        v.setBackground(states);v.setBackgroundTintList(null);v.setStateListAnimator(null);v.setElevation(0);v.setTextSize(15);
        ColorStateList ink=new ColorStateList(new int[][]{{android.R.attr.state_focused},{android.R.attr.state_pressed},{android.R.attr.state_selected},{}},new int[]{onAccent(c),onAccent(c),dark(c)?text(c):ThemeContrast.foreground(accent(c)),text(c)});
        v.setCompoundDrawableTintList(ink);v.setTextColor(ink);
    }
    private static android.graphics.drawable.Drawable activeStrip(Context c){
        LayerDrawable layers=new LayerDrawable(new android.graphics.drawable.Drawable[]{shape(c,surface(c),selection(c)),new ColorDrawable(selection(c))});
        int inset=Math.round(8*c.getResources().getDisplayMetrics().density);layers.setLayerGravity(1,Gravity.BOTTOM);layers.setLayerHeight(1,Math.max(2,Math.round(2*c.getResources().getDisplayMetrics().density)));layers.setLayerInset(1,inset,0,inset,0);return layers;
    }
    public static StateListDrawable strip(Context c,boolean active){
        StateListDrawable states=new StateListDrawable();for(int s:new int[]{android.R.attr.state_focused,android.R.attr.state_pressed})states.addState(new int[]{s},shape(c,selection(c),focusBorder(c)));
        states.addState(new int[]{},active?(dark(c)?activeStrip(c):shape(c,selection(c),selection(c))):shape(c,surface(c),surface(c)));return states;
    }
    public static void heart(TextView v){
        Context c=v.getContext();StateListDrawable states=new StateListDrawable();
        for(int state:new int[]{android.R.attr.state_focused,android.R.attr.state_pressed}){
            GradientDrawable ring=shape(c,Color.TRANSPARENT,selection(c));ring.setCornerRadius(100*c.getResources().getDisplayMetrics().density);
            int inset=Math.round(3*c.getResources().getDisplayMetrics().density);
            states.addState(new int[]{state},new InsetDrawable(ring,inset,inset,inset,inset));
        }
        states.addState(new int[]{},new ColorDrawable(Color.TRANSPARENT));
        v.setBackground(states);v.setBackgroundTintList(null);v.setStateListAnimator(null);v.setElevation(0);v.setTextColor(Color.TRANSPARENT);
    }
    public static void arcadeControl(TextView v){arcadeStyle(v,false);}
    public static void arcadeRow(TextView v,boolean active){arcadeStyle(v,true);v.setActivated(active);}
    private static void arcadeStyle(TextView v,boolean row){
        Context c=v.getContext();v.setDuplicateParentStateEnabled(false);Typography.apply(v);
        int focus=row?android.R.attr.state_activated:android.R.attr.state_focused;
        StateListDrawable states=new StateListDrawable();
        for(int state:new int[]{focus,android.R.attr.state_pressed}){GradientDrawable shape=shape(c,selection(c),focusBorder(c));shape.setStroke(Math.round(3*c.getResources().getDisplayMetrics().density),focusBorder(c));states.addState(new int[]{state},shape);}
        int normal=row?background(c):(dark(c)?surface(c):0xffdfe9f5);states.addState(new int[]{},shape(c,normal,normal));v.setBackground(states);v.setBackgroundTintList(null);v.setStateListAnimator(null);v.setElevation(0);
        v.setTextColor(new ColorStateList(new int[][]{{focus},{android.R.attr.state_pressed},{}},new int[]{onAccent(c),onAccent(c),text(c)}));
    }
    public static void texts(View v,int color){if(v instanceof TextView)((TextView)v).setTextColor(color);if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)texts(((ViewGroup)v).getChildAt(i),color);}
    public static void card(View v){
        Typography.apply(v);Context c=v.getContext();StateListDrawable states=new StateListDrawable();
        for(int state:new int[]{android.R.attr.state_focused,android.R.attr.state_selected,android.R.attr.state_pressed}){
            GradientDrawable focused=shape(c,dark(c)?selection(c):0xffe9f1ff,focusBorder(c));focused.setCornerRadius(16*c.getResources().getDisplayMetrics().density);
            states.addState(new int[]{state},focused);
        }
        GradientDrawable normal=shape(c,surface(c),dark(c)?(premium(c)?0xff1b4b83:0xff24599e):0xffd8e1ee);
        normal.setCornerRadius(16*c.getResources().getDisplayMetrics().density);
        normal.setStroke(Math.max(1,Math.round(c.getResources().getDisplayMetrics().density)),dark(c)?0xff24599e:0xffd8e1ee);
        states.addState(new int[]{},normal);v.setBackground(states);v.setClipToOutline(true);cardTexts(v,false);
    }
    private static void cardTexts(View v,boolean inherit){v.setDuplicateParentStateEnabled(inherit);if(v instanceof TextView){((TextView)v).setTextColor(dark(v.getContext())?colors(v.getContext()):ColorStateList.valueOf(text(v.getContext())));}if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)cardTexts(((ViewGroup)v).getChildAt(i),true);}
}
