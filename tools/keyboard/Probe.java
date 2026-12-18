package com.infomak.moailite;
import android.app.*;
import android.os.*;
import android.util.*;
import android.widget.*;
public class Probe extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        TextView view=new TextView(this);
        setContentView(view);
        view.post(()->{
            Dialog d=MoaiKeyboard.search(this,"Buscar canales","",()->{},s->{
                Log.i("KeyboardTest","typed="+s);
                view.post(()->MoaiKeyboard.pin(this,"PIN de adultos",value->Log.i("KeyboardTest","pinOK="+"1258".equals(value))));
            });
            d.getWindow().getDecorView().postDelayed(()->Log.i("KeyboardTest","initial="+((TextView)d.getCurrentFocus()).getText()),800);
        });
    }
}
