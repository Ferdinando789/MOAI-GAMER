package com.infomak.moailite;
import android.app.*;
import android.os.*;
import android.util.*;
public class Probe extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        WeatherStore.get(this).city(new WeatherStore.City("Buenos Aires",-34.60,-58.38));
        HomeView home=new HomeView(this,s->Log.i("HomeTest","selected="+s));
        setContentView(home);
        home.post(()->{home.start();home.focusHome();});
        home.postDelayed(()->Log.i("HomeTest","climate="+home.weather.status()+" offers="+home.deals.items.size()+" details="+home.deals.details.size()),21000);
    }
}
