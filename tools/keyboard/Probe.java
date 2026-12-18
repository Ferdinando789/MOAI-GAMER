package com.infomak.moailite;
import android.app.*;
import android.os.*;
import android.util.*;
import android.widget.*;
public class Probe extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        TextView view=new TextView(this);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        view.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff284570,0xff172a4b,0xff00777a}));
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
