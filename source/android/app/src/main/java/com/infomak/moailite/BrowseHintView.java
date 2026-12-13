package com.infomak.moailite;
import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.widget.TextView;

/** Static remote-control hints with legible OK keycaps. */
public final class BrowseHintView extends TextView {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 public BrowseHintView(Context c,AttributeSet attrs){super(c,attrs);}
 @Override protected void onDraw(Canvas c){
  Typography.crisp(p);float d=getResources().getDisplayMetrics().density;p.setTypeface(Typography.face(getContext(),false,false));p.setTextSize(13*d);
  String left="Pantalla completa",right="Mantener OK · Favoritos";
  float width=p.measureText(left)+p.measureText(right)+92*d;float scale=Math.min(1,(getWidth()-16*d)/width);
  c.save();c.translate((getWidth()-width*scale)/2,getHeight()/2f);c.scale(scale,scale);
  int ink=Appearance.text(getContext());float x=0;
  p.setColor(ink);c.drawCircle(x+11*d,0,10*d,p);p.setColor(Appearance.background(getContext()));p.setTextSize(8*d);c.drawText("OK",x+4.3f*d,3*d,p);
  p.setColor(ink);p.setTextSize(13*d);x+=28*d;c.drawText(left,x,4*d,p);x+=p.measureText(left)+18*d;c.drawLine(x,-8*d,x,8*d,p);x+=18*d;
  p.setColor(ink);c.drawCircle(x+11*d,0,10*d,p);p.setColor(Appearance.background(getContext()));p.setTextSize(8*d);c.drawText("OK",x+4.3f*d,3*d,p);x+=28*d;p.setColor(ink);p.setTextSize(13*d);c.drawText(right,x,4*d,p);c.restore();
 }
}
