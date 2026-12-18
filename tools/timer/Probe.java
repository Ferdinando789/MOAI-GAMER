package com.infomak.moailite;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.util.Log;
public class Probe extends Activity {
    @Override public void onCreate(android.os.Bundle b){
        super.onCreate(b);
        View root=new View(this);setContentView(root);
        EditText pin=new EditText(this);
        pin.setInputType(18);
        AlertDialog alert=new AlertDialog.Builder(this).setView(pin)
            .setPositiveButton("Aceptar",(d,w)->root.post(()->{
                TubeUi ui=new TubeUi(this,new ImageLoader());
                TubeUi.Menu m=ui.kidsTimer(n->{
                    KidsSession s=new KidsSession(this);
                    if(s.begin(n)&&s.locked())Log.i("TimerTest","started "+n);
                });
                m.show();
                m.actions.getViewTreeObserver().addOnGlobalFocusChangeListener((old,v)->{
                    if(v instanceof TextView)Log.i("TimerTest","focus "+((TextView)v).getText());
                });
                m.actions.postDelayed(()->{
                    View v=m.actions.findFocus();
                    Log.i("TimerTest","initial "+(v instanceof TextView?((TextView)v).getText():"none"));
                },500);
            })).show();
        root.postDelayed(()->alert.getButton(-1).performClick(),1100);
    }
}
class R {static class drawable {static int ic_tube,moai_gamer_logo,ic_channel;}}
