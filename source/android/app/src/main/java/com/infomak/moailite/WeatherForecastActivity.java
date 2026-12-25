package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONArray;

public final class WeatherForecastActivity extends Activity implements WeatherStore.Listener {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private WeatherStore store;
    private TextView title,status;
    private ListView list;
    private ArrayAdapter<String> rows;
    private List<String> displayed=Collections.emptyList();
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            store.refresh(false);
            changed();
            handler.postDelayed(this,60_000L);
        }
    };

    @Override protected void onCreate(Bundle state){
        Appearance.theme(this);
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        store=WeatherStore.get(this);
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Appearance.background(this));
        ScreenCalibration.apply(this,panel);
        title=new TextView(this);
        title.setTextSize(24);
        title.setTextColor(Appearance.text(this));
        panel.addView(title,-1,-2);
        status=new TextView(this);
        status.setTextColor(Appearance.text(this));
        panel.addView(status,-1,-2);
        LinearLayout controls=new LinearLayout(this);
        panel.addView(controls,-1,-2);
        Button settings=button(controls,"Configurar clima",()->startActivity(new Intent(this,WeatherSettingsActivity.class)));
        Button refresh=button(controls,"Actualizar",()->store.refresh(true));
        button(controls,"Volver",this::finish);
        list=new ListView(this);
        list.setId(View.generateViewId());
        list.setItemsCanFocus(false);
        list.setNextFocusUpId(settings.getId());
        settings.setNextFocusDownId(list.getId());
        refresh.setNextFocusDownId(list.getId());
        rows=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1){
            @Override public View getView(int position,View convert,android.view.ViewGroup parent){
                TextView row=(TextView)super.getView(position,convert,parent);
                row.setTextColor(Appearance.text(WeatherForecastActivity.this));
                return row;
            }
        };
        list.setAdapter(rows);
        panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        TextView attribution=new TextView(this);
        attribution.setText("Open-Meteo · MET Norway (respaldo) · CC BY 4.0");
        attribution.setTextColor(Appearance.text(this));
        panel.addView(attribution,-1,-2);
        setContentView(panel);
        changed();
        if(store.upcomingHours(System.currentTimeMillis()).length()>0)list.requestFocus();
        else settings.requestFocus();
    }

    private Button button(LinearLayout parent,String label,Runnable action){
        Button button=new Button(this);
        button.setId(View.generateViewId());
        button.setText(label);
        button.setAllCaps(false);
        Appearance.control(button);
        button.setOnClickListener(view->action.run());
        parent.addView(button,new LinearLayout.LayoutParams(0,-2,1));
        return button;
    }

    @Override public void changed(){
        long now=System.currentTimeMillis();
        title.setText("Pronóstico · "+store.city().label);
        WeatherStore.Sample current=store.sample();
        String summary=store.enabled()&&current!=null&&current.usable(now)
            ?current.temperature(now)+" · "+HomeView.condition(current.code)+" · ":"";
        status.setText(store.enabled()?summary+store.status():"Clima desactivado. Podés activarlo desde Configurar clima.");
        SimpleDateFormat hour=new SimpleDateFormat("EEE HH:mm",new Locale("es","AR"));
        SimpleDateFormat date=new SimpleDateFormat("EEEE d/MM",new Locale("es","AR"));
        hour.setTimeZone(store.zone());date.setTimeZone(store.zone());
        List<String> next=new ArrayList<>();
        JSONArray hours=store.upcomingHours(now),days=store.upcomingDays(now);
        next.add("POR HORA");
        if(hours.length()==0)next.add("Sin datos por hora");
        for(int i=0;i<hours.length();i++){
            JSONArray row=hours.optJSONArray(i);
            int rain=row.optInt(4,-1);
            next.add(hour.format(new Date(row.optLong(0)))+"   ·   "+row.optInt(1)+" °C   ·   "
                +HomeView.condition(row.optInt(2))+(rain>=0&&rain<=100?"   ·   Lluvia "+rain+" %":""));
        }
        next.add("POR DÍA");
        if(days.length()==0)next.add("Sin datos por día");
        for(int i=0;i<days.length();i++){
            JSONArray row=days.optJSONArray(i);
            next.add(date.format(new Date(row.optLong(0)))+"   ·   Mín "+row.optInt(1)+" °C   ·   Máx "
                +row.optInt(2)+" °C   ·   "+HomeView.condition(row.optInt(3)));
        }
        if(next.equals(displayed))return;
        displayed=next;
        rows.setNotifyOnChange(false);
        rows.clear();
        rows.addAll(next);
        rows.notifyDataSetChanged();
    }

    @Override protected void onResume(){super.onResume();store.attach(this);tick.run();}
    @Override protected void onPause(){handler.removeCallbacks(tick);store.detach(this);super.onPause();}
}
