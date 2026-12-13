package com.infomak.moailite;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Lightweight native TV controls. All actual actions remain in the Activities. */
public final class MoaiArcadeUi {
    public static final int WHITE=0xfff3f7ff,MUTED=0xffa3b6d0,BLUE=0xff53c8ff,SURFACE=0xff102338;
    private static Bitmap atlas,fbAtlas;
    private static final Map<Integer,Bitmap> artwork=new HashMap<>();
    private MoaiArcadeUi() {}
    public static int u(Context c,float value) {
        android.util.DisplayMetrics m=c.getResources().getDisplayMetrics();
        float scale=Math.min(m.widthPixels/(960f*m.density),m.heightPixels/(540f*m.density));
        return Math.round(value*m.density*scale);
    }
    public static GradientDrawable panel(Context c,int color,int stroke) {
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(u(c,12));
        if(stroke!=0)d.setStroke(u(c,2),stroke);return d;
    }
    public static LinearLayout screen(Activity a) {
        LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(u(a,38),u(a,18),u(a,38),u(a,14));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff06111d,0xff0c2039,0xff06121f}));
        return root;
    }
    public static TextView text(Context c,String value,int size,int color) {
        TextView t=new TextView(c);t.setText(value);t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,u(c,size));t.setFontFeatureSettings("kern");
        t.setTypeface(Typeface.create(size>=24?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setIncludeFontPadding(false);return t;
    }
    public static LinearLayout brand(Activity a,String location,String state) {
        LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView emblem=arcadeLogo(a,u(a,52));
        LinearLayout.LayoutParams logoParams=new LinearLayout.LayoutParams(u(a,52),u(a,52));
        logoParams.rightMargin=u(a,12);row.addView(emblem,logoParams);
        TextView mark=text(a,"MOAI",27,WHITE);mark.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));
        row.addView(mark);TextView edition=text(a,"  GAMER",17,0xff10e5f5);
        edition.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));row.addView(edition);
        TextView trail=text(a,state==null?location:state,13,state==null?MUTED:0xff63dfab);
        trail.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        row.addView(trail,new LinearLayout.LayoutParams(0,u(a,34),1));return row;
    }
    /** The Arcade-only logo; launcher icon and main TV screen remain unchanged. */
    public static ImageView arcadeLogo(Context c,int size) {
        ImageView logo=new ImageView(c);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try(InputStream stream=c.getAssets().open("moai/arcade_brand.webp")) {
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;
            logo.setImageBitmap(BitmapFactory.decodeStream(stream,null,opts));
        }catch(Exception ignored) { logo.setImageResource(R.drawable.moai_gamer_logo); }
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return logo;
    }
    public static void focus(View view,boolean focus) {
        Context c=view.getContext();view.setBackground(panel(c,focus?0xff15344f:SURFACE,focus?BLUE:0xff26425e));
        view.setElevation(u(c,focus?8:1));
        view.animate().scaleX(focus?1.025f:1f).scaleY(focus?1.025f:1f).setDuration(120).start();
    }
    public static void focusable(View v) {
        v.setFocusable(true);v.setClickable(true);v.setId(View.generateViewId());
        v.setBackground(panel(v.getContext(),SURFACE,0xff26425e));
        v.setOnFocusChangeListener((view,focused)->focus(view,focused));
    }
    public static Button button(Activity a,String label) {
        Button b=new Button(a);b.setText(label);b.setAllCaps(false);b.setTextColor(WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_PX,u(a,16));
        b.setPadding(u(a,14),u(a,6),u(a,14),u(a,6));b.setMinHeight(0);b.setMinimumHeight(0);
        b.setStateListAnimator(null);focusable(b);return b;
    }
    public static Button tab(Activity a,String label,boolean active) {
        Button b=button(a,label);b.setTextColor(active?BLUE:MUTED);
        b.setBackground(panel(a,active?0xff123049:0x00102338,active?0xff2475a4:0));
        b.setOnFocusChangeListener((v,f)->{
            v.setBackground(panel(a,f?0xff20435e:(active?0xff123049:0x00102338),f?BLUE:0));
            b.setTextColor(f||active?WHITE:MUTED);
        });return b;
    }
    public static synchronized Bitmap image(Context c,int id) {
        if(artwork.containsKey(id))return artwork.get(id);
        if(id==10) {
            Bitmap bitmap=marvelCover();
            artwork.put(id,bitmap);
            return bitmap;
        }
        try {
            if(atlas==null)try(InputStream in=c.getAssets().open("moai/arcade_atlas.png")) {
                BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.RGB_565;
                atlas=BitmapFactory.decodeStream(in,null,options);
            }
            // Illustration regions of the approved proposals, excluding their UI text.
            Bitmap source=atlas;int[] r;
            if(id>=6) {
                if(fbAtlas==null)try(InputStream in=c.getAssets().open("moai/fbneo_atlas.png")) {
                    BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.RGB_565;
                    fbAtlas=BitmapFactory.decodeStream(in,null,options);
                }
                source=fbAtlas;
                int[][] crops={{57,278,382,445},{464,278,362,445},{851,278,365,445},{1241,278,372,445}};
                r=crops[id-6];
            } else {
                int[][] crops={{59,870,255,301},{337,870,249,301},{609,870,250,301},{883,870,248,301},
                               {268,284,295,217},{795,297,308,233}};
                r=crops[id];
            }
            Bitmap bitmap=Bitmap.createBitmap(source,r[0],r[1],r[2],r[3]);artwork.put(id,bitmap);return bitmap;
        }catch(Exception error){return null;}
    }
    /** Original comic-inspired title card; no external image download required. */
    private static Bitmap marvelCover() {
        int w=512,h=620;
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0,0,w,h,0xff121a48,0xff9b152b,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,w,h,p);p.setShader(null);
        // Lightning and radial speed lines in the blue/red versus palette.
        p.setColor(0x99ffffff);p.setStrokeWidth(3);
        for(int i=0;i<24;i++){
            float angle=(float)(i*Math.PI/12);
            float x=256+(float)Math.cos(angle)*450;
            float y=250+(float)Math.sin(angle)*510;
            canvas.drawLine(256,250,x,y,p);
        }
        p.setColor(0xff15b9ee);
        Path left=new Path();left.moveTo(0,0);left.lineTo(288,0);left.lineTo(172,620);left.lineTo(0,620);left.close();
        canvas.drawPath(left,p);
        p.setColor(0xfff24340);
        Path right=new Path();right.moveTo(350,0);right.lineTo(512,0);right.lineTo(512,620);right.lineTo(195,620);right.close();
        canvas.drawPath(right,p);
        p.setColor(0xff081326);p.setAlpha(185);
        canvas.drawCircle(118,208,90,p);canvas.drawRoundRect(new RectF(32,283,225,540),72,72,p);
        canvas.drawCircle(402,204,92,p);canvas.drawRoundRect(new RectF(301,280,500,540),72,72,p);
        p.setAlpha(255);
        p.setColor(0xfff7f5e9);p.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);
        p.setShadowLayer(8,3,4,0xff101125);
        p.setTextSize(76);canvas.drawText("MARVEL",256,110,p);
        p.setTextSize(74);canvas.drawText("VS",256,294,p);
        p.setTextSize(71);canvas.drawText("CAPCOM",256,413,p);
        p.clearShadowLayer();p.setColor(0xffffe477);p.setTextSize(27);
        canvas.drawText("CLASH OF SUPER HEROES",256,472,p);
        p.setColor(0xffd8e6ff);p.setTextSize(25);canvas.drawText("DREAMCAST",256,584,p);
        return bitmap;
    }
    public static ImageView cover(Activity a,int id) {
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(id>=0)image.setImageBitmap(image(a,id));
        image.setBackgroundColor(0xff1c3956);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return image;
    }
    public static View gameCard(Activity a,String title,String platform,int imageId,boolean available,int width,int coverHeight,Runnable click) {
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(u(a,3),u(a,3),u(a,3),u(a,3));
        focusable(card);card.setContentDescription(title+" · "+platform+(available?" · Instalado":" · Descargar"));
        FrameLayout art=new FrameLayout(a);art.setBackground(panel(a,0xff15344f,0));art.setClipToOutline(true);
        art.addView(cover(a,imageId),new FrameLayout.LayoutParams(-1,-1));
        if(imageId<0){TextView initial=text(a,"✦",65,BLUE);initial.setGravity(Gravity.CENTER);art.addView(initial,new FrameLayout.LayoutParams(-1,-1));}
        card.addView(art,new LinearLayout.LayoutParams(-1,coverHeight));
        LinearLayout info=new LinearLayout(a);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(u(a,9),u(a,8),u(a,9),u(a,6));
        TextView name=text(a,title,16,WHITE);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(name,new LinearLayout.LayoutParams(-1,u(a,36)));
        TextView system=text(a,(available?"●  ":"↓  ")+platform,12,available?MUTED:BLUE);info.addView(system);
        card.addView(info);card.setOnClickListener(v->click.run());return card;
    }
    public static View engineCard(Activity a,String title,String subtitle,int imageId,Runnable click) {
        FrameLayout card=new FrameLayout(a);focusable(card);card.setClipToOutline(true);card.setContentDescription(title+" · "+subtitle);
        FrameLayout.LayoutParams art=new FrameLayout.LayoutParams(u(a,230),u(a,200),Gravity.RIGHT|Gravity.BOTTOM);
        card.addView(cover(a,imageId),art);
        View shade=new View(a);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff102338,0xe0102338,0x10102338}));
        card.addView(shade,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout words=new LinearLayout(a);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(u(a,23),u(a,22),u(a,18),u(a,20));
        LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.TOP|Gravity.CENTER_VERTICAL);
        LinearLayout titles=new LinearLayout(a);titles.setOrientation(LinearLayout.VERTICAL);
        TextView name=text(a,title,29,WHITE);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(name);
        TextView gamer=text(a,"MOAI GAMER",19,0xffffe52d);
        gamer.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));titles.addView(gamer);
        TextView system=text(a,subtitle,12,MUTED);system.setSingleLine(true);
        system.setEllipsize(android.text.TextUtils.TruncateAt.END);titles.addView(system);
        header.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        ImageView emblem=arcadeLogo(a,u(a,70));LinearLayout.LayoutParams badge=new LinearLayout.LayoutParams(u(a,70),u(a,70));
        badge.leftMargin=u(a,8);header.addView(emblem,badge);
        words.addView(header);
        Space space=new Space(a);words.addView(space,new LinearLayout.LayoutParams(1,0,1));
        words.addView(text(a,"Abrir biblioteca   ›",16,WHITE));card.addView(words,new FrameLayout.LayoutParams(-1,-1));
        // Draw focus on a separate foreground so artwork never covers the outline.
        card.setOnFocusChangeListener((v,f)->{
            GradientDrawable border=panel(a,0x00000000,f?BLUE:0xff26425e);card.setForeground(border);
            v.animate().scaleX(f?1.02f:1f).scaleY(f?1.02f:1f).setDuration(120).start();
        });card.setForeground(panel(a,0x00000000,0xff26425e));card.setOnClickListener(v->click.run());return card;
    }
}
