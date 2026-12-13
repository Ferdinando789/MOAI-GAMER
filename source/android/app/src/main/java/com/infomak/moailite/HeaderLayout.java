package com.infomak.moailite;
import android.app.Activity;
import android.view.*;
import android.widget.*;

final class HeaderLayout {
    static void apply(Activity a){
        ClockWeatherView clock=a.findViewById(R.id.clockWeather);if(clock==null)return;clock.refreshSettings();
        float density=a.getResources().getDisplayMetrics().density;
        float available=a.getResources().getConfiguration().screenWidthDp-ScreenCalibration.horizontal(a)*2/density;
        boolean compact=available<680;float pill=clock.getVisibility()==View.VISIBLE?(compact?104:118):0;
        ViewGroup.LayoutParams cp=clock.getLayoutParams();cp.width=Math.round(pill*density);clock.setLayoutParams(cp);
        int[] ids={R.id.homeButton,R.id.countriesButton,R.id.favoritesButton,R.id.searchButton,R.id.menuButton,R.id.arcadeButton};
        int[] widths={88,94,108,98,144,108};String[] labels={"Inicio","Países","Favoritos","Buscar","Configuración","ARCADE"};
        float brand=Math.max(96,Math.min(216,available*.19f)),ratio=Math.min(1.1f,Math.max(.45f,(available-brand-pill-40)/640f));
        for(int i=0;i<ids.length;i++){TextView v=a.findViewById(ids[i]);if(v==null)continue;ViewGroup.LayoutParams p=v.getLayoutParams();p.width=Math.round((compact?40:widths[i]*ratio)*density);v.setLayoutParams(p);v.setText(compact?"":labels[i]);v.setTextSize(Math.max(10,Math.min(15,15*ratio)));v.setPadding(Math.round(4*density),0,Math.round(4*density),0);v.setCompoundDrawablePadding(Math.round(4*density));android.graphics.drawable.Drawable icon=v.getCompoundDrawablesRelative()[0];if(icon!=null){int size=Math.round((compact?20:18)*density);icon.setBounds(0,0,size,size);v.setCompoundDrawablesRelative(icon,null,null,null);}}
        clock.setNextFocusDownId(a instanceof ArcadeActivity?R.id.downloadEngine:R.id.navigationList);
    }
}
