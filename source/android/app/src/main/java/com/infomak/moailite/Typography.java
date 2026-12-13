package com.infomak.moailite;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Button;

/** Native Inter outlines at the window's pixel density; cached real weights, no synthetic bold. */
final class Typography {
    private static Typeface medium,title;
    static synchronized Typeface face(Context c,boolean heading,boolean bold){
        if(medium==null){
            medium=Typeface.createFromAsset(c.getAssets(),"fonts/Inter-Medium.ttf");
            title=Typeface.createFromAsset(c.getAssets(),"fonts/Inter-SemiBold.ttf");
        }
        return heading||bold?title:medium;
    }
    static void crisp(Paint paint){
        paint.setAntiAlias(true);
        paint.setSubpixelText(true);
        paint.setHinting(Paint.HINTING_ON);
        paint.setLinearText(false);
        paint.setFakeBoldText(false);
    }
    static void apply(View v){
        if(v instanceof TextView && !(v instanceof BrandTitleView) && !(v instanceof FavoriteButton) && v.getId()!=R.id.previewFavorite && v.getId()!=R.id.favoriteButton){
            TextView t=(TextView)v;boolean heading=v.getId()==R.id.pageTitle||v.getId()==R.id.previewTitle;
            t.setTypeface(face(v.getContext(),heading,v instanceof Button||t.getTypeface()!=null&&(t.getTypeface().isBold()||t.getTypeface()==title)));
            crisp(t.getPaint());
        }
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)apply(((ViewGroup)v).getChildAt(i));
    }
}
