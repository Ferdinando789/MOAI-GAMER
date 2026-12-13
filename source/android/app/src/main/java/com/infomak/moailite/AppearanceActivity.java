package com.infomak.moailite;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;

public final class AppearanceActivity extends Activity {
    @Override public void onCreate(Bundle b){Appearance.theme(this);super.onCreate(b);ScreenCalibration.fullscreen(this);render(null);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void render(String focus){
        Appearance.theme(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackground(Appearance.backgroundDrawable(this));
        ScreenCalibration.apply(this,scroll);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(12),dp(20),dp(12));scroll.addView(panel);
        TextView title=new TextView(this);title.setText("Pantalla y apariencia");title.setTextSize(24);title.setTextColor(Appearance.text(this));panel.addView(title);
        Button calibration=button(panel,"Calibración de pantalla");calibration.setOnClickListener(v->startActivityForResult(new Intent(this,CalibrationActivity.class),1));
        Switch dark=toggle(panel,"Tema oscuro",Appearance.dark(this));
        dark.setOnCheckedChangeListener((v,on)->{Appearance.prefs(this).edit().putBoolean("dark",on).apply();render("Tema oscuro");});
        Switch premium=toggle(panel,"Interfaz Premium TV 4K",Appearance.premium(this));
        premium.setOnCheckedChangeListener((v,on)->{Appearance.prefs(this).edit().putBoolean("premium_tv",on).apply();render("Interfaz Premium TV 4K");});
        TextView label=new TextView(this);label.setText("Color de acento · elegí con ← → y OK");label.setTextSize(16);label.setTextColor(Appearance.text(this));label.setPadding(0,dp(12),0,dp(8));panel.addView(label);
        HorizontalScrollView colors=new HorizontalScrollView(this);LinearLayout row=new LinearLayout(this);colors.addView(row);panel.addView(colors);
        View selected=null;
        for(int i=0;i<Appearance.COLORS.length;i++){
            final int color=Appearance.COLORS[i];final String name=Appearance.NAMES[i];
            Button b=new Button(this);boolean active=Appearance.accent(this)==color;b.setText((active?"✓ ":"")+name);b.setAllCaps(false);b.setContentDescription(name+(active?", seleccionado":""));
            b.setTextColor(ThemeContrast.foreground(color));b.setBackground(Appearance.shape(this,color,active?Appearance.text(this):color));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(120),dp(54));lp.setMargins(dp(4),0,dp(4),0);row.addView(b,lp);
            b.setOnFocusChangeListener((v,has)->{b.setBackground(Appearance.shape(this,color,has?Appearance.text(this):active?Appearance.text(this):color));b.setScaleX(has?1.04f:1);b.setScaleY(has?1.04f:1);});
            b.setOnClickListener(v->{Appearance.prefs(this).edit().putInt("accent",color).putBoolean("auto",false).apply();render(name);});
            if(name.equals(focus))selected=b;
        }
        Switch auto=toggle(panel,"Auto color de acento",Appearance.auto(this));
        TextView hint=new TextView(this);hint.setText("Elige otro color al abrir la aplicación. Elegir un color manual desactiva esta opción.");hint.setTextColor(Appearance.text(this));panel.addView(hint);
        auto.setOnCheckedChangeListener((v,on)->Appearance.prefs(this).edit().putBoolean("auto",on).apply());
        Button weather=button(panel,"Hora y clima");weather.setOnClickListener(v->startActivity(new Intent(this,WeatherSettingsActivity.class)));
        Button close=button(panel,"Guardar y volver");close.setOnClickListener(v->finish());
        setContentView(scroll);
        if("Tema oscuro".equals(focus))dark.requestFocus();else if("Interfaz Premium TV 4K".equals(focus))premium.requestFocus();else if(selected!=null){View target=selected;target.requestFocus();colors.post(()->colors.smoothScrollTo(target.getLeft(),0));}else calibration.requestFocus();
    }
    private Button button(LinearLayout panel,String text){Button b=new Button(this);b.setText(text);b.setAllCaps(false);Appearance.control(b);add(panel,b);return b;}
    private Switch toggle(LinearLayout panel,String text,boolean on){Switch s=new Switch(this);s.setText(text);s.setChecked(on);s.setPadding(dp(14),0,dp(14),0);Appearance.control(s);s.setThumbTintList(ColorStateList.valueOf(Appearance.accent(this)));add(panel,s);return s;}
    private void add(LinearLayout panel,View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(56));lp.topMargin=dp(10);panel.addView(v,lp);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==1)render(null);}
}
