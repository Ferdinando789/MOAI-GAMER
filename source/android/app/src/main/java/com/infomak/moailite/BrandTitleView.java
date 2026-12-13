package com.infomak.moailite;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.widget.TextView;

/** Static bronze branding, decoded once and scaled without a rendering loop. */
public final class BrandTitleView extends TextView {
    private static Bitmap artwork;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF target=new RectF();
    public BrandTitleView(Context context,AttributeSet attrs){
        super(context,attrs);
        synchronized(BrandTitleView.class){
            if(artwork==null)artwork=BitmapFactory.decodeResource(getResources(),R.drawable.moai_bronze_header);
        }
        setContentDescription("MOAI Lite Deluxe");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    @Override protected void onDraw(Canvas canvas){
        float width=getWidth()-getPaddingLeft()-getPaddingRight();
        float height=getHeight()-getPaddingTop()-getPaddingBottom();
        if(artwork==null||width<=0||height<=0)return;
        float scale=Math.min(width/artwork.getWidth(),height/artwork.getHeight());
        float w=artwork.getWidth()*scale,h=artwork.getHeight()*scale;
        float top=getPaddingTop()+(height-h)/2;
        target.set(getPaddingLeft(),top,getPaddingLeft()+w,top+h);
        canvas.drawBitmap(artwork,null,target,paint);
    }
}
