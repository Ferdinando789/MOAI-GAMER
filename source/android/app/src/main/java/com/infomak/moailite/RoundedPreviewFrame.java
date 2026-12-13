package com.infomak.moailite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.FrameLayout;

/** A tiny corner mask keeps SurfaceView playback efficient on Google TV. */
public final class RoundedPreviewFrame extends FrameLayout {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path corners=new Path();
    private final RectF border=new RectF();
    private final float density;
    public RoundedPreviewFrame(Context c,AttributeSet a){super(c,a);density=c.getResources().getDisplayMetrics().density;}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        super.onSizeChanged(w,h,oldw,oldh);
        float inset=density;
        border.set(inset,inset,w-inset,h-inset);
        corners.reset();corners.setFillType(Path.FillType.EVEN_ODD);
        corners.addRect(0,0,w,h,Path.Direction.CW);
        corners.addRoundRect(border,18*density,18*density,Path.Direction.CW);
    }
    @Override protected void dispatchDraw(Canvas canvas){
        super.dispatchDraw(canvas);
        paint.setStyle(Paint.Style.FILL);paint.setColor(Appearance.background(getContext()));
        canvas.drawPath(corners,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.25f*density);
        paint.setColor(Appearance.dark(getContext())?0xff82c9ee:0xffb8c8de);
        canvas.drawRoundRect(border,18*density,18*density,paint);
    }
}
