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
        int[] ids={R.id.homeButton,R.id.countriesButton,R.id.favoritesButton,R.id.searchButton,R.id.menuButton,R.id.arcadeButton,R.id.tubeButton};
        int[] widths={88,94,108,98,144,108,104};String[] labels={"Inicio","Países","Favoritos","Buscar","Configuración","ARCADE","YouTube"};
        float brand=Math.max(96,Math.min(216,available*.19f)),ratio=Math.min(1.1f,Math.max(.45f,(available-brand-pill-44)/(a instanceof MainActivity?744f:640f)));
        View header=a.findViewById(R.id.mainHeader);
        if(header!=null){ViewGroup.LayoutParams hp=header.getLayoutParams();hp.height=Math.round((compact?54:76)*density);header.setLayoutParams(hp);}
        for(int i=0;i<ids.length;i++) {
            TextView v=a.findViewById(ids[i]);if(v==null)continue;
            if(ids[i]==R.id.tubeButton){
                if(!(a instanceof MainActivity))continue;
                v.setVisibility(View.VISIBLE);
            }
            ViewGroup.LayoutParams p=v.getLayoutParams();p.width=Math.round((compact?42:widths[i]*ratio)*density);p.height=Math.round((compact?48:68)*density);v.setLayoutParams(p);
            v.setText(compact?"":labels[i]);v.setTextSize(Math.max(11,Math.min(13,14*ratio)));
            v.setGravity(Gravity.CENTER);v.setPadding(Math.round(3*density),Math.round(2*density),Math.round(3*density),Math.round(2*density));
            v.setCompoundDrawablePadding(Math.round(2*density));v.setCompoundDrawableTintList(null);
            android.graphics.drawable.Drawable icon=ids[i]==R.id.tubeButton?a.getDrawable(R.drawable.ic_tube):new MoaiColorNavIcon(a,i);int size=Math.round((compact?30:34)*density);icon.setBounds(0,0,size,size);
            v.setCompoundDrawablesRelative(null,icon,null,null);
        }
        clock.setNextFocusDownId(a instanceof ArcadeActivity?R.id.downloadEngine:R.id.navigationList);
    }
}
