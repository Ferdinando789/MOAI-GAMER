package com.infomak.moailite;

import android.app.Activity;
import android.view.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w960dp-h540dp-land-mdpi")
public class LivePanelTest {
    @Test public void countsFiltersAndGroups(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        LivePanel panel=new LivePanel(a,null);
        List<String> chosen=new ArrayList<>();
        BrowseStrip.Listener listener=new BrowseStrip.Listener(){
            public void choose(String value){chosen.add(value);}
            public void hide(String value){}
            public void down(){}
        };
        panel.countries.configure(true,listener);
        panel.categories.configure(false,listener);
        panel.countries.setItems(Arrays.asList(CountryCatalog.ALL,"Alemania","Argentina","Australia"),"Argentina");
        panel.categories.setItems(Arrays.asList("Todos","Aire","Noticias","Deportes"),"Deportes");
        panel.bind(true,42,"TV EN VIVO");
        a.setContentView(panel,new ViewGroup.LayoutParams(484,292));
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
        assertEquals("TV EN VIVO 42 canales",panel.live.getContentDescription());
        assertEquals("Tus Favoritos 0, elegir grupo",panel.favoriteTitle.getContentDescription());
        assertEquals(View.GONE,panel.favorites.getVisibility());
        // The Android emulator exercises real D-pad focus. Here verify the callbacks and layout.
        assertTrue(panel.categories.select("Deportes"));
        assertFalse(panel.categories.select("Inexistente"));
        panel.categories.setVisibility(View.GONE);
        assertTrue(panel.countries.select("Argentina"));
        assertEquals(Arrays.asList("Deportes","Argentina"),chosen);
        panel.favorites("Familia",3);
        assertEquals("Familia 3, elegir grupo",panel.favoriteTitle.getContentDescription());
        assertEquals(View.VISIBLE,panel.favorites.getVisibility());
        panel.bind(true,1,"TV EN VIVO");
        assertEquals("TV EN VIVO 1 canal",panel.live.getContentDescription());
        panel.measure(View.MeasureSpec.makeMeasureSpec(350,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(190,View.MeasureSpec.EXACTLY));
        assertTrue(panel.favorites.getMeasuredHeight()>0);
    }
}
