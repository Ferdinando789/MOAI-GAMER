package com.infomak.moailite;
import android.app.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public final class WeatherSettingsActivity extends Activity implements WeatherStore.Listener {
    private Button detectButton;
    private TextView alertDialogText;
    private final Handler refreshHandler=new Handler(Looper.getMainLooper());
    private final Runnable refreshTask=new Runnable(){
        @Override public void run(){
            store.refresh(false);
            changed();
            refreshHandler.postDelayed(this,60_000L);
        }
    };
    private WeatherStore store;private TextView current,status,alerts;private EditText query;private Button search;private LinearLayout results;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle b){Appearance.theme(this);super.onCreate(b);ScreenCalibration.fullscreen(this);store=WeatherStore.get(this);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Appearance.background(this));ScreenCalibration.apply(this,scroll);LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(24),dp(12),dp(24),dp(12));scroll.addView(panel);setContentView(scroll);
        text(panel,"Hora y clima",24);Switch show=new Switch(this);show.setText("Mostrar hora y clima en la barra superior");show.setChecked(store.enabled());Appearance.control(show);show.setThumbTintList(ColorStateList.valueOf(Appearance.accent(this)));add(panel,show);show.setOnCheckedChangeListener((v,on)->store.enabled(on));
        current=text(panel,"",17);status=text(panel,"",14);
        alerts=text(panel,"",15);
        text(panel,"Alertas meteorológicas: Servicio Meteorológico Nacional (Argentina) · CC BY 4.0.",13);
        button(panel,"Ver alertas oficiales del SMN").setOnClickListener(v->showSmnAlerts());
        text(panel,"La hora usa el reloj del dispositivo. La detección por IP es aproximada. Si elegís una ciudad se desactiva.",14);
        Button detect=button(panel,store.automatic()?"Desactivar ubicación por IP":"Detectar mi ciudad por IP");
        detect.setOnClickListener(v->{
            if(store.automatic()){store.automatic(false);detect.setText("Detectar mi ciudad por IP");return;}
            new AlertDialog.Builder(this).setTitle("Clima según tu ubicación")
                .setMessage("ipwho.is verá tu IP pública para estimar la ciudad al abrir la app y cada hora. Open-Meteo recibirá coordenadas aproximadas. Una VPN puede cambiar el resultado.")
                .setPositiveButton("Activar",(dialog,which)->{store.enabled(true);show.setChecked(true);store.automatic(true);detect.setText("Desactivar ubicación por IP");})
                .setNegativeButton("Cancelar",null).show();
        });
        detectButton=detect;
        query=new EditText(this);MoaiKeyboard.bind(this,query,"Buscar ciudad");query.setSingleLine();query.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});query.setHint("Buscar ciudad, por ejemplo San Justo");query.setTextColor(Appearance.text(this));query.setHintTextColor(Appearance.text(this));add(panel,query);
        search=button(panel,"Buscar ciudad");search.setOnClickListener(v->search());query.setOnEditorActionListener((v,action,event)->{search();return true;});
        results=new LinearLayout(this);results.setOrientation(1);panel.addView(results);
        Button refresh=button(panel,"Actualizar clima");refresh.setOnClickListener(v->store.refresh(true));
        text(panel,"Datos meteorológicos: Open-Meteo · CC BY 4.0. Ubicaciones: GeoNames. Se actualizan cada 30 minutos mientras se usa la aplicación. No se solicita ubicación GPS.",13);
        button(panel,"Volver").setOnClickListener(v->finish());Typography.apply(panel);changed();
    }
    private void search(){String q=query.getText().toString().trim();if(q.length()<2){status.setText("Ingresá al menos dos letras");return;}search.setEnabled(false);status.setText("Buscando ciudades…");results.removeAllViews();
        worker.execute(()->{List<WeatherStore.City> cities=null;try{cities=WeatherStore.search(q);}catch(Exception ignored){}final List<WeatherStore.City> found=cities;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;search.setEnabled(true);status.setText(found==null?"No se pudo buscar. Revisá la conexión.":found.isEmpty()?"No se encontraron ciudades":"Elegí tu ciudad:");if(found!=null)for(WeatherStore.City city:found){Button b=button(results,city.label);b.setOnClickListener(v->{store.city(city);results.removeAllViews();changed();});}Typography.apply(results);});});
    }
    private void showSmnAlerts(){
        store.refresh(false);
        TextView body=new TextView(this);
        alertDialogText=body;
        body.setText(alertDetails());
        AlertDialog dialog=ReportScroll.attach(new AlertDialog.Builder(this).setTitle("Alertas oficiales del SMN"),body)
            .setPositiveButton("Cerrar",null).create();
        dialog.setOnDismissListener(d->{if(alertDialogText==body)alertDialogText=null;});
        dialog.show();
    }

    private String alertDetails(){
        long now=System.currentTimeMillis();
        StringBuilder details=new StringBuilder(store.city().label).append("\n").append(store.alertStatus());
        java.text.SimpleDateFormat when=new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.getDefault());
        when.setTimeZone(store.zone());
        for(SmnAlerts.Alert a:store.alerts(now)){
            details.append("\n\n").append(a.event).append(" · ").append(a.level())
                .append("\n").append(when.format(new Date(a.from))).append(" a ").append(when.format(new Date(a.until)))
                .append("\n").append(a.description);
            if(!a.instructions.isEmpty()) details.append("\n").append(a.instructions);
        }
        return details.append("\n\nServicio Meteorológico Nacional · CC BY 4.0").toString();
    }

    @Override public void changed(){
        if(detectButton!=null)detectButton.setText(store.automatic()?"Desactivar ubicación por IP":"Detectar mi ciudad por IP");
        if(current!=null){
            current.setText("Ciudad: "+store.city().label);
            status.setText(store.status());
        }
        if(alerts!=null)alerts.setText(store.alertStatus());
        if(alertDialogText!=null){
            String details=alertDetails();
            if(!details.contentEquals(alertDialogText.getText())) alertDialogText.setText(details);
        }
    }
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(LinearLayout p,String value,int size){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(Appearance.text(this));t.setPadding(0,dp(6),0,dp(6));p.addView(t);return t;}
    private void add(LinearLayout p,View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));lp.topMargin=dp(8);p.addView(v,lp);}
    private Button button(LinearLayout p,String label){Button b=new Button(this);b.setText(label);b.setAllCaps(false);Appearance.control(b);add(p,b);return b;}
    @Override protected void onResume(){super.onResume();store.attach(this);refreshTask.run();}
    @Override protected void onPause(){refreshHandler.removeCallbacks(refreshTask);store.detach(this);super.onPause();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
