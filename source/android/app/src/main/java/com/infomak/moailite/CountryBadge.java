package com.infomak.moailite;
import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import android.view.View;
import java.io.InputStream;

/** Bundled ISO flags: no remote request and a bounded 512 KiB bitmap cache. */
final class CountryBadge extends View {
 private static final LruCache<String,Bitmap> CACHE=new LruCache<String,Bitmap>(512*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 private final RectF target=new RectF();private final Bitmap flag;
 CountryBadge(Context c,String label){super(c);flag=load(c,CountryCatalog.iso(label));setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 static Bitmap load(Context c,String iso){if(iso.isEmpty())return null;synchronized(CACHE){Bitmap b=CACHE.get(iso);if(b!=null)return b;
  try(InputStream in=c.getAssets().open("flags/"+iso+".png")){b=BitmapFactory.decodeStream(in);if(b!=null)CACHE.put(iso,b);return b;}catch(Exception ignored){return null;}}}
 @Override protected void onDraw(Canvas canvas){
  float w=getWidth(),h=getHeight();if(flag!=null){float scale=Math.min(w/flag.getWidth(),h/flag.getHeight());float fw=flag.getWidth()*scale,fh=flag.getHeight()*scale;target.set((w-fw)/2,(h-fh)/2,(w+fw)/2,(h+fh)/2);canvas.drawBitmap(flag,null,target,paint);return;}
  canvas.save();float unit=Math.min(w,h)/24f;canvas.translate((w-24*unit)/2,(h-24*unit)/2);canvas.scale(unit,unit);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f);paint.setColor(Appearance.text(getContext()));canvas.drawCircle(12,12,10,paint);canvas.drawOval(7,2,17,22,paint);canvas.drawLine(2,12,22,12,paint);canvas.restore();
 }
}
