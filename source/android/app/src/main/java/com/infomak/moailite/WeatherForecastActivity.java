package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;

public final class WeatherForecastActivity extends Activity implements WeatherStore.Listener {
    private static final int INK=0xff0a1321, TILE=0xff132337, BORDER=0xff293f55;
    private static final int WHITE=0xfff4f8fd, MUTED=0xffb2c7da, MINT=0xff56e9cb;
    private static final int HOURS_PER_PAGE=6;
    private static final int AMBER=0xffffcf87, ICE=0xff9acaff;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            store.refresh(false);
            changed();
            handler.postDelayed(this,60_000L);
        }
    };
    private WeatherStore store;
    private TextView city,temperature,status,condition,hourRange;
    private WeatherIcon currentIcon;
    private HourTrend trend;
    private LinearLayout hoursRow,daysRow;
    private Button previous,next,settings;
    private JSONArray hours=new JSONArray(),days=new JSONArray();
    private String shownZone="";
    private int page;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        store=WeatherStore.get(this);
        if(state!=null)page=state.getInt("hourPage");

        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(INK);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(true);
        ScreenCalibration.apply(this,scroll);
        LinearLayout content=column();
        content.setPadding(u(17),u(8),u(17),u(10));
        scroll.addView(content);

        LinearLayout toolbar=row();
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setMinimumHeight(u(36));
        content.addView(toolbar,-1,-2);
        toolbar.addView(label("Pronóstico",22,WHITE),new LinearLayout.LayoutParams(0,-2,1));
        settings=button(toolbar,"Configurar clima",()->startActivity(new Intent(this,WeatherSettingsActivity.class)));
        button(toolbar,"Actualizar",()->store.refresh(true));
        button(toolbar,"Volver",this::finish);

        LinearLayout hero=row();
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(u(19),u(10),u(19),u(10));
        GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xff173e53,0xff152c43,0xff122133});
        surface.setCornerRadius(u(16));
        hero.setBackground(surface);
        content.addView(hero,new LinearLayout.LayoutParams(-1,u(90)));

        LinearLayout reading=column();
        reading.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(reading,new LinearLayout.LayoutParams(0,-1,1));
        city=label("",27,WHITE);
        reading.addView(city,-1,-2);
        status=label("",12,MUTED);
        status.setPadding(0,u(7),0,0);
        reading.addView(status,-1,-2);

        currentIcon=new WeatherIcon();
        hero.addView(currentIcon,u(62),u(62));
        LinearLayout current=column();
        current.setPadding(u(10),0,0,0);
        hero.addView(current,u(150),-2);
        temperature=label("",36,WHITE);
        current.addView(temperature,-1,-2);
        condition=label("",15,MINT);
        current.addView(condition,-1,-2);

        LinearLayout hourlyHead=row();
        hourlyHead.setGravity(Gravity.CENTER_VERTICAL);
        section(content,hourlyHead);
        hourlyHead.addView(label("Por hora",21,WHITE),new LinearLayout.LayoutParams(0,-2,1));
        hourRange=label("",13,MUTED);
        hourRange.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        hourRange.setPadding(0,0,u(10),0);
        hourlyHead.addView(hourRange,new LinearLayout.LayoutParams(0,-2,2));
        previous=button(hourlyHead,"‹  Antes",()->movePage(-1));
        previous.setContentDescription("Horas anteriores");
        next=button(hourlyHead,"Después  ›",()->movePage(1));
        next.setContentDescription("Horas siguientes");

        LinearLayout hourlyPanel=column();
        hourlyPanel.setBackground(MoaiArcadeUi.panel(this,0xff102033,BORDER));
        hourlyPanel.setPadding(u(8),u(6),u(8),u(6));
        content.addView(hourlyPanel,-1,-2);
        trend=new HourTrend();
        hourlyPanel.addView(trend,-1,u(36));
        hoursRow=row();
        hourlyPanel.addView(hoursRow,-1,-2);
        LinearLayout dailyHead=row();
        dailyHead.setGravity(Gravity.CENTER_VERTICAL);
        section(content,dailyHead);
        dailyHead.addView(label("Próximos 5 días",21,WHITE));
        daysRow=row();
        content.addView(daysRow,-1,-2);
        TextView attribution=label("Open-Meteo · MET Norway (respaldo) · CC BY 4.0",12,MUTED);
        attribution.setPadding(0,u(9),0,0);
        content.addView(attribution);

        setContentView(scroll);
        changed();
        settings.requestFocus();
    }

    private void section(LinearLayout content,LinearLayout section){
        section.setMinimumHeight(u(34));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=u(6);
        content.addView(section,params);
    }

    private int u(int size){return MoaiArcadeUi.u(this,size);}

    private LinearLayout column(){
        LinearLayout view=new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row(){return new LinearLayout(this);}

    private TextView label(String value,int size,int color){
        TextView label=MoaiArcadeUi.text(this,value,size,color);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        return label;
    }

    private Button button(LinearLayout parent,String value,Runnable action){
        Button button=new Button(this);
        button.setText(value);
        button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,u(14));
        button.setAllCaps(false);
        button.setSingleLine(true);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setIncludeFontPadding(false);
        button.setMinHeight(0);button.setMinimumHeight(u(34));
        button.setMinWidth(0);button.setMinimumWidth(u(80));
        button.setPadding(u(12),u(6),u(12),u(6));
        button.setTextColor(WHITE);
        button.setBackground(MoaiArcadeUi.panel(this,TILE,BORDER));
        button.setOnFocusChangeListener((v,hasFocus)->highlight(v,hasFocus));
        button.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,-2);
        params.leftMargin=u(6);
        parent.addView(button,params);
        return button;
    }

    private void highlight(View view,boolean focused){
        view.setBackground(MoaiArcadeUi.panel(this,focused?0xff21485b:TILE,focused?MINT:BORDER));
    }

    private void movePage(int direction){
        page=Math.max(0,Math.min(lastPage(),page+direction));
        renderHours();
    }

    private int lastPage(){return Math.max(0,(hours.length()-1)/HOURS_PER_PAGE);}

    private SimpleDateFormat format(String pattern){
        SimpleDateFormat format=new SimpleDateFormat(pattern,new Locale("es","AR"));
        format.setTimeZone(store.zone());
        return format;
    }

    private void renderHours(){
        int focused=hoursRow.indexOfChild(hoursRow.getFocusedChild());
        hoursRow.removeAllViews();
        page=Math.min(page,lastPage());
        int first=page*HOURS_PER_PAGE;
        int end=Math.min(first+HOURS_PER_PAGE,hours.length());
        SimpleDateFormat time=format("HH:mm"),date=format("EEE d/MM");
        trend.setVisibility(end-first>1?View.VISIBLE:View.GONE);
        trend.invalidate();
        if(hours.length()==0){
            hourRange.setText("");
            empty(hoursRow,"Sin datos por hora");
        }else{
            JSONArray start=hours.optJSONArray(first),finish=hours.optJSONArray(end-1);
            String from=date.format(new Date(start.optLong(0)));
            String to=date.format(new Date(finish.optLong(0)));
            hourRange.setText(from+(from.equals(to)?"":" – "+to)+"  ·  "+(page+1)+"/"+(lastPage()+1));
            for(int i=first;i<end;i++){
                JSONArray data=hours.optJSONArray(i);
                int rain=data.optInt(4,-1);
                String details=rain>=0&&rain<=100?"Lluvia "+rain+"%":HomeView.condition(data.optInt(2));
                card(hoursRow,time.format(new Date(data.optLong(0))),data.optInt(2),data.optInt(3)==1,
                    data.optInt(1)+"°",null,details);
            }
            pad(hoursRow,HOURS_PER_PAGE-(end-first));
        }
        boolean previousFocused=previous.hasFocus(),nextFocused=next.hasFocus();
        previous.setEnabled(page>0);
        next.setEnabled(page<lastPage());
        if(previousFocused&&!previous.isEnabled()&&next.isEnabled())next.requestFocus();
        if(nextFocused&&!next.isEnabled()&&previous.isEnabled())previous.requestFocus();
        previous.setAlpha(previous.isEnabled()?1f:.45f);
        next.setAlpha(next.isEnabled()?1f:.45f);
        if(focused>=0&&hours.length()>0)hoursRow.getChildAt(Math.min(focused,end-first-1)).requestFocus();
        else if(focused>=0)settings.requestFocus();
    }

    private void renderDays(){
        int focused=daysRow.indexOfChild(daysRow.getFocusedChild());
        daysRow.removeAllViews();
        if(days.length()==0){
            empty(daysRow,"Sin datos por día");
            if(focused>=0)settings.requestFocus();
            return;
        }
        SimpleDateFormat date=format("EEE d/MM");
        for(int i=0;i<days.length();i++){
            JSONArray data=days.optJSONArray(i);
            int code=data.optInt(3);
            card(daysRow,date.format(new Date(data.optLong(0))),code,true,
                data.optInt(2)+"°",data.optInt(1)+"°",HomeView.condition(code));
        }
        pad(daysRow,5-days.length());
        if(focused>=0)daysRow.getChildAt(Math.min(focused,days.length()-1)).requestFocus();
    }

    private void card(LinearLayout parent,String title,int code,boolean daylight,String degrees,String low,String detail){
        boolean daily=low!=null;
        LinearLayout tile=column();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(u(6),u(4),u(6),u(4));
        tile.setFocusable(true);
        tile.setBackground(daily?MoaiArcadeUi.panel(this,TILE,BORDER):null);
        tile.setOnFocusChangeListener((v,focused)->{
            if(focused||daily)highlight(v,focused);
            else v.setBackground(null);
        });
        String temperatures=daily?"Máxima "+degrees+" · mínima "+low:degrees;
        tile.setContentDescription(title+" · "+temperatures+" · "+HomeView.condition(code)
            +(detail.startsWith("Lluvia ")?" · "+detail:""));
        centerLabel(tile,title,daily?15:14,MUTED);
        WeatherIcon icon=new WeatherIcon();
        icon.update(code,daylight);
        tile.addView(icon,u(daily?31:26),u(daily?31:26));
        if(daily){
            LinearLayout temperaturesRow=row();
            temperaturesRow.setGravity(Gravity.CENTER);
            tile.addView(temperaturesRow,-1,-2);
            TextView minimum=label("Mín "+low,15,ICE),maximum=label("Máx "+degrees,15,AMBER);
            maximum.setPadding(u(8),0,0,0);
            temperaturesRow.addView(minimum,-2,-2);
            temperaturesRow.addView(maximum,-2,-2);
        }else{
            TextView value=centerLabel(tile,degrees,22,WHITE);
            value.setTypeface(value.getTypeface(),Typeface.BOLD);
        }
        centerLabel(tile,detail,12,MUTED);
        addTile(parent,tile);
    }

    private TextView centerLabel(LinearLayout parent,String text,int size,int color){
        TextView value=label(text,size,color);
        value.setGravity(Gravity.CENTER);
        parent.addView(value,-1,-2);
        return value;
    }

    private void empty(LinearLayout parent,String message){
        TextView empty=label(message,16,MUTED);
        empty.setGravity(Gravity.CENTER);
        empty.setBackground(MoaiArcadeUi.panel(this,TILE,BORDER));
        addTile(parent,empty);
    }

    private void pad(LinearLayout parent,int count){
        for(int i=0;i<count;i++)addTile(parent,new View(this));
    }

    private void addTile(LinearLayout parent,View child){
        child.setMinimumHeight(u(parent==hoursRow?92:103));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1);
        if(parent!=hoursRow&&parent.getChildCount()>0)params.leftMargin=u(8);
        parent.addView(child,params);
    }

    @Override public void changed(){
        long now=System.currentTimeMillis();
        city.setText(store.city().label);
        WeatherStore.Sample sample=store.sample();
        boolean available=store.enabled()&&sample!=null&&sample.usable(now);
        temperature.setText(available?sample.temperature(now):"—");
        condition.setText(available?HomeView.condition(sample.code):"");
        currentIcon.update(available?sample.code:-1,available&&sample.day);
        status.setText(store.enabled()?store.status():"Clima desactivado");
        JSONArray newHours=store.upcomingHours(now),newDays=store.upcomingDays(now);
        String zone=store.zone().getID();
        if(!zone.equals(shownZone)||!newHours.toString().equals(hours.toString())
            ||hoursRow.getChildCount()==0){
            hours=newHours;renderHours();
        }
        if(!zone.equals(shownZone)||!newDays.toString().equals(days.toString())
            ||daysRow.getChildCount()==0){
            days=newDays;renderDays();
        }
        shownZone=zone;
    }

    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putInt("hourPage",page);
    }

    @Override protected void onResume(){super.onResume();store.attach(this);tick.run();}
    @Override protected void onPause(){handler.removeCallbacks(tick);store.detach(this);super.onPause();}

    private final class HourTrend extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path line=new Path(),area=new Path();

        HourTrend(){
            super(WeatherForecastActivity.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas){
            int first=page*HOURS_PER_PAGE;
            int end=Math.min(first+HOURS_PER_PAGE,hours.length());
            if(end-first<2)return;
            double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
            for(int i=first;i<end;i++){
                int temp=hours.optJSONArray(i).optInt(1);
                low=Math.min(low,temp);
                high=Math.max(high,temp);
            }
            double middle=(low+high)/2;
            double range=Math.max(4,high-low);
            float step=getWidth()/(float)HOURS_PER_PAGE;
            float base=getHeight()-u(2),left=step/2f;
            float band=getHeight()-u(17);
            float[] points=new float[end-first];
            line.reset();
            for(int i=0;i<points.length;i++){
                int temp=hours.optJSONArray(first+i).optInt(1);
                float y=getHeight()/2f-(float)((temp-middle)/range)*band;
                points[i]=y;
                if(i==0)line.moveTo(left,y);else line.lineTo(left+i*step,y);
            }
            area.set(line);
            area.lineTo(left+(points.length-1)*step,base);
            area.lineTo(left,base);
            area.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0,0,0,base,0x6656e9cb,0x0056e9cb,Shader.TileMode.CLAMP));
            canvas.drawPath(area,paint);
            paint.setShader(null);
            paint.setColor(MINT);
            paint.setStrokeWidth(u(2));
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawPath(line,paint);
            paint.setStyle(Paint.Style.FILL);
            for(int i=0;i<points.length;i++)canvas.drawCircle(left+i*step,points[i],u(3),paint);
        }
    }

    private final class WeatherIcon extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private int code=-1;
        private boolean daylight;
        WeatherIcon(){
            super(WeatherForecastActivity.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void update(int value,boolean day){
            if(code==value&&daylight==day)return;
            code=value;daylight=day;invalidate();
        }
        @Override protected void onDraw(Canvas canvas){
            if(code<0)return;
            float scale=Math.min(getWidth(),getHeight())/66f;
            canvas.save();
            canvas.translate(getWidth()/2f,getHeight()/2f);
            canvas.scale(scale,scale);
            HomeView.drawSky(canvas,paint,code,daylight,0,-5,1);
            canvas.restore();
        }
    }
}
