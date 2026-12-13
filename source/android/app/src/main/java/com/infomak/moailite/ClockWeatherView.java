package com.infomak.moailite;

import android.content.*;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;

/** Static vector weather glyph and minute clock: no animation, bitmaps or per-second timer. */
public final class ClockWeatherView extends View implements WeatherStore.Listener {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final WeatherStore store;
    private boolean active;
    private final Runnable tick=new Runnable(){public void run(){if(active){changed();store.refresh(false);postDelayed(this,60_000-System.currentTimeMillis()%60_000);}}};
    public ClockWeatherView(Context c,AttributeSet a){super(c,a);store=WeatherStore.get(c);setFocusable(true);setFocusableInTouchMode(true);setClickable(true);setOnClickListener(v->c.startActivity(new Intent(c,WeatherSettingsActivity.class)));setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    void refreshSettings(){setVisibility(store.enabled()?VISIBLE:GONE);changed();if(active)store.refresh(false);}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();start();}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visible){super.onWindowVisibilityChanged(visible);if(store==null)return;if(visible==VISIBLE&&isAttachedToWindow())start();else stop();}
    private void start(){if(active)return;active=true;store.attach(this);refreshSettings();tick.run();}
    private void stop(){active=false;removeCallbacks(tick);store.detach(this);}
    @Override public void changed(){WeatherStore.Sample s=store.sample();long now=System.currentTimeMillis();String temp=s==null?"Clima no disponible":s.temperature(now);setContentDescription("Hora "+clock()+". "+store.city().label+". "+temp+". "+store.status()+". OK para configurar clima.");invalidate();}
    static String clock(){return new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date());}
    @Override protected void onFocusChanged(boolean gain,int direction,android.graphics.Rect r){super.onFocusChanged(gain,direction,r);invalidate();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight(),top=Math.max(1,(h-34*d)/2),bottom=h-top;
        paint.setStyle(Paint.Style.FILL);paint.setColor(Appearance.dark(getContext())?0xff103579:0xffe8edf3);c.drawRoundRect(1,top,w-1,bottom,18*d,18*d,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth((hasFocus()?2:1)*d);paint.setColor(hasFocus()?Appearance.focusBorder(getContext()):Appearance.dark(getContext())?0xff24599e:0xff8b9db3);c.drawRoundRect(1,top,w-1,bottom,18*d,18*d,paint);paint.setStyle(Paint.Style.FILL);
        Typography.crisp(paint);float size=12*d;paint.setTypeface(Typography.face(getContext(),false,true));paint.setTextSize(size);String time=clock();WeatherStore.Sample s=store.sample();long now=System.currentTimeMillis();String temp=s==null?"-- °C":s.temperature(now);
        float icon=19*d,gap=5*d;float need=paint.measureText(time)+paint.measureText(temp)+icon+gap*2+12*d;if(need>w)paint.setTextSize(size*(w-12*d)/(need-12*d));
        float tw=paint.measureText(time),vw=paint.measureText(temp),total=tw+vw+icon+gap*2,x=(w-total)/2,y=h/2-(paint.ascent()+paint.descent())/2;
        paint.setColor(Appearance.text(getContext()));c.drawText(time,x,y,paint);drawWeather(c,x+tw+gap,h/2,icon,s!=null&&s.usable(now)?s:null);paint.setColor(Appearance.text(getContext()));c.drawText(temp,x+tw+gap+icon+gap,y,paint);
    }
    private void drawWeather(Canvas c,float x,float y,float size,WeatherStore.Sample sample){
        c.save();c.translate(x,y-size/2);c.scale(size/24,size/24);int code=sample==null?-1:sample.code;
        if(code<0){paint.setColor(0xff8b9db3);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);c.drawCircle(12,12,7,paint);c.drawLine(8,16,16,8,paint);paint.setStyle(Paint.Style.FILL);c.restore();return;}
        if(code<=2){paint.setColor(sample.day?0xffffbd2e:0xff6686bf);if(sample.day){paint.setStrokeWidth(1.4f);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine(9+(float)Math.cos(a)*7,9+(float)Math.sin(a)*7,9+(float)Math.cos(a)*9,9+(float)Math.sin(a)*9,paint);}c.drawCircle(9,9,5,paint);}else{c.drawCircle(9,9,6,paint);paint.setColor(Appearance.dark(getContext())?0xff103579:0xffe8edf3);c.drawCircle(12,6,5,paint);}if(code==0){c.restore();return;}}
        paint.setColor(0xff8ea6bb);c.drawRoundRect(3,11,23,19,4,4,paint);c.drawCircle(9,12,5,paint);c.drawCircle(16,11,6,paint);paint.setColor(0xfff4f8fb);c.drawRoundRect(4,10,22,17,3,3,paint);c.drawCircle(9,11,4,paint);c.drawCircle(16,10,5,paint);
        if(code>=51){paint.setColor(code>=71&&code<=77?0xffedf6ff:0xff3f8cdb);paint.setStrokeWidth(1.8f);for(int i=0;i<3;i++)c.drawLine(7+i*6,20,6+i*6,23,paint);}
        if(code>=95){paint.setColor(0xffffbc32);Path p=new Path();p.moveTo(14,15);p.lineTo(10,21);p.lineTo(14,21);p.lineTo(11,25);p.lineTo(18,18);p.lineTo(14,18);p.close();c.drawPath(p,paint);}c.restore();
    }
}
