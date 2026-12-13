package com.infomak.moailite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.TextView;

/** Compact TV header: real MOAI Gamer emblem and accessible title. */
public final class BrandTitleView extends TextView {
    private static Bitmap logo;
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();

    public BrandTitleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        synchronized (BrandTitleView.class) {
            if (logo == null) logo = BitmapFactory.decodeResource(getResources(), R.drawable.moai_gamer_logo);
        }
        setContentDescription("MOAI GAMER");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        title.setColor(0xff28ecff);
        glyph.setColor(0xfff0f7ff);
        glyph.setStyle(Paint.Style.STROKE);
        glyph.setStrokeJoin(Paint.Join.ROUND);
        glyph.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onDraw(Canvas canvas) {
        float h = getHeight();
        float icon = Math.min(h - 8, 58 * getResources().getDisplayMetrics().density);
        if (logo != null && icon > 0) {
            bounds.set(3, (h-icon)/2, 3+icon, (h+icon)/2);
            canvas.drawBitmap(logo, null, bounds, image);
        }
        // A small vector wordmark echoes the rounded MOAI lettering selected by Fer.
        // Draw the four letters ourselves so the look is independent of TV fonts.
        float x = icon + 10;
        float scale = Math.min(h * .40f / 24f, (getWidth()-x-8) / 173f);
        if (scale <= 0) return;
        float baseline = (h - 24 * scale) / 2;
        canvas.save();
        canvas.translate(x, baseline);
        canvas.scale(scale, scale);
        glyph.setStrokeWidth(4.4f);
        Path m = new Path();
        m.moveTo(2,22);m.lineTo(2,2);m.quadTo(2,0,4,2);m.lineTo(13,15);
        m.lineTo(22,2);m.quadTo(24,0,24,3);m.lineTo(24,22);
        canvas.drawPath(m,glyph);
        canvas.drawRoundRect(new RectF(32,2,55,22),7,7,glyph);
        Path a = new Path();a.moveTo(62,22);a.lineTo(62,8);a.quadTo(62,2,69,2);
        a.lineTo(79,2);a.quadTo(85,2,85,8);a.lineTo(85,22);
        canvas.drawPath(a,glyph);canvas.drawLine(63,14,84,14,glyph);
        canvas.drawLine(95,9,95,22,glyph);
        glyph.setStyle(Paint.Style.FILL);canvas.drawCircle(95,3,2.8f,glyph);
        title.setTextSize(19);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        canvas.drawText("GAMER",105,21,title);
        glyph.setStyle(Paint.Style.STROKE);
        canvas.restore();
    }
}
