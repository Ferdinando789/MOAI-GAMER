package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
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
    private static final int INK=0xff081322, TILE=0xff12263c, BORDER=0xff2c4960;
    private static final int WHITE=0xfff4f8fd, MUTED=0xffb2c7da, MINT=0xff56e9cb;
    private static final int HOURS_PER_PAGE=6;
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
        content.setPadding(u(17),u(10),u(17),u(14));
        scroll.addView(content);

        LinearLayout hero=row();
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(u(20),u(12),u(18),u(12));
        GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xff173c53,0xff10243a,0xff0e1d30});
        surface.setCornerRadius(u(18));
        surface.setStroke(u(1),BORDER);
        hero.setBackground(surface);
        content.addView(hero,new LinearLayout.LayoutParams(-1,u(128)));

        LinearLayout reading=column();
        hero.addView(reading,new LinearLayout.LayoutParams(0,-2,1));
        city=label("",25,WHITE);
        reading.addView(city,-1,-2);
        LinearLayout current=row();
        current.setGravity(Gravity.CENTER_VERTICAL);
        reading.addView(current,-1,u(47));
        currentIcon=new WeatherIcon();
        current.addView(currentIcon,u(42),u(42));
        temperature=label("",35,WHITE);
        temperature.setPadding(u(9),0,u(14),0);
        current.addView(temperature,-2,-2);
        condition=label("",17,MINT);
        current.addView(condition,new LinearLayout.LayoutParams(0,-2,1));
        status=label("",13,MUTED);
        reading.addView(status,-1,-2);

        LinearLayout actions=column();
        hero.addView(actions,u(165),-2);
        settings=button(actions,"Configurar clima",()->startActivity(new Intent(this,WeatherSettingsActivity.class)));
        button(actions,"Actualizar",()->store.refresh(true));
        button(actions,"Volver",this::finish);

        LinearLayout hourlyHead=row();
        hourlyHead.setGravity(Gravity.CENTER_VERTICAL);
        section(content,hourlyHead);
        hourlyHead.addView(label("Por hora",21,WHITE),new LinearLayout.LayoutParams(0,-2,1));
        hourRange=label("",13,MUTED);
        hourRange.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        hourRange.setPadding(0,0,u(10),0);
        hourlyHead.addView(hourRange,new LinearLayout.LayoutParams(0,-2,2));
        previous=button(hourlyHead,"‹",()->movePage(-1));
        previous.setContentDescription("Horas anteriores");
        next=button(hourlyHead,"›",()->movePage(1));
        next.setContentDescription("Horas siguientes");

        hoursRow=row();
        content.addView(hoursRow,-1,u(106));
        LinearLayout dailyHead=row();
        dailyHead.setGravity(Gravity.CENTER_VERTICAL);
        section(content,dailyHead);
        dailyHead.addView(label("Próximos 5 días",21,WHITE));
        daysRow=row();
        content.addView(daysRow,-1,u(106));
        TextView attribution=label("Open-Meteo · MET Norway (respaldo) · CC BY 4.0",12,MUTED);
        attribution.setPadding(0,u(12),0,0);
        content.addView(attribution);

        setContentView(scroll);
        changed();
        settings.requestFocus();
    }

    private void section(LinearLayout content,LinearLayout section){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,u(42));
        params.topMargin=u(7);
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
        button.setMinHeight(0);button.setMinimumHeight(0);
        button.setMinWidth(0);button.setMinimumWidth(0);
        button.setPadding(u(8),0,u(8),0);
        button.setTextColor(WHITE);
        button.setBackground(MoaiArcadeUi.panel(this,TILE,BORDER));
        button.setOnFocusChangeListener((v,hasFocus)->highlight(v,hasFocus));
        button.setOnClickListener(v->action.run());
        boolean stacked=parent.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(stacked?-1:u(42),u(31));
        if(stacked)params.topMargin=u(3);else params.leftMargin=u(6);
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
                    data.optInt(1)+"°",details);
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
                "Mín "+data.optInt(1)+"° · Máx "+data.optInt(2)+"°",HomeView.condition(code));
        }
        pad(daysRow,5-days.length());
        if(focused>=0)daysRow.getChildAt(Math.min(focused,days.length()-1)).requestFocus();
    }

    private void card(LinearLayout parent,String title,int code,boolean daylight,String degrees,String detail){
        LinearLayout tile=column();
        tile.setGravity(Gravity.CENTER);
        tile.setFocusable(true);
        tile.setBackground(MoaiArcadeUi.panel(this,TILE,BORDER));
        tile.setOnFocusChangeListener((v,focused)->highlight(v,focused));
        tile.setContentDescription(title+" · "+degrees+" · "+HomeView.condition(code)
            +(detail.startsWith("Lluvia ")?" · "+detail:""));
        tile.addView(label(title,14,MUTED));
        WeatherIcon icon=new WeatherIcon();
        icon.update(code,daylight);
        tile.addView(icon,u(31),u(31));
        TextView value=label(degrees,degrees.startsWith("Mín")?16:22,WHITE);
        value.setTypeface(value.getTypeface(),Typeface.BOLD);
        tile.addView(value);
        tile.addView(label(detail,12,MUTED));
        addTile(parent,tile);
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
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1);
        if(parent.getChildCount()>0)params.leftMargin=u(7);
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
