package com.infomak.moailite;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.util.*;
import android.widget.*;
import java.util.*;

class Appearance { static boolean dark(Context c){return true;} static int text(Context c){return -1;} }
class CountryCatalog {
    static final String ALL="__all_countries__";
    static String iso(String name){return name.equals("Alemania")?"de":name.equals("Argentina")?"ar":"au";}
}
class R {static class id {static int navigationList=100,categoryStrip=101,favoritesHost=102,statusText=103;}}
public class Probe extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        LivePanel panel=new LivePanel(this,null);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(LivePanel.NAVY);
        root.addView(panel,new FrameLayout.LayoutParams(-1,-1));root.setPadding(18,16,18,16);
        setContentView(root);
        panel.bind(true,42,"TV EN VIVO");
        panel.favoriteTitle.setOnClickListener(v->Log.i("LiveTest","groups"));
        panel.countries.configure(true,new BrowseStrip.Listener(){
            public void choose(String val){Log.i("LiveTest","country="+val);}
            public void hide(String val){}
            public void down(){panel.focusFilters();}
        });
        panel.categories.configure(false,new BrowseStrip.Listener(){
            public void choose(String val){Log.i("LiveTest","category="+val);}
            public void hide(String val){}
            public void down(){panel.favoriteTitle.requestFocus();}
        });
        panel.countries.setItems(Arrays.asList(CountryCatalog.ALL,"Alemania","Argentina","Australia"),"Argentina");
        panel.categories.setItems(Arrays.asList("Todos","Aire","Noticias","Deportes","Música"),"Deportes");
        panel.post(()->panel.countries.focusSelected());
    }
}
