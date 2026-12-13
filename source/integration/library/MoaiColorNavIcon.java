package com.infomak.moailite;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.io.InputStream;

/** Full-color transparent artwork stays crisp and independent of monochrome tints. */
public final class MoaiColorNavIcon extends Drawable {
    private static final Bitmap[] tiles=new Bitmap[6];
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Bitmap bitmap;
    private final int size;
    public MoaiColorNavIcon(Context c,int index) {
        bitmap=tile(c,index);size=Math.round(32*c.getResources().getDisplayMetrics().density);
    }
    private static synchronized Bitmap tile(Context c,int index) {
        if(tiles[index]!=null)return tiles[index];
        try(InputStream in=c.getAssets().open("moai/nav_icons.png")) {
            BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=2;
            Bitmap sheet=BitmapFactory.decodeStream(in,null,options);
            if(sheet==null)return null;
            int width=sheet.getWidth()/3,height=sheet.getHeight()/2;
            for(int i=0;i<6;i++)tiles[i]=Bitmap.createBitmap(sheet,(i%3)*width,(i/3)*height,width,height);
        }catch(java.io.IOException error){android.util.Log.e("MOAI","Navigation artwork unavailable",error);}
        return tiles[index];
    }
    @Override public void draw(Canvas canvas){if(bitmap!=null)canvas.drawBitmap(bitmap,null,getBounds(),paint);}
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){/* Preserve the approved full-color artwork. */}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
}
