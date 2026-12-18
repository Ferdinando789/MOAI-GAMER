package com.infomak.moailite;

import android.app.Activity;
import android.view.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w960dp-h540dp-land-mdpi")
public class HomeTest {
    @Test public void weather()throws Exception{
        WeatherStore.City c=WeatherStore.detected("{success:true,city:'Rosario',latitude:-32.943,longitude:-60.65}");
        assertEquals("Rosario",c.label);assertEquals(-32.94,c.lat,.001);
        assertTrue(WeatherStore.forecastUrl(c).contains("hourly="));
        JSONArray h=WeatherStore.forecast(new JSONObject("{hourly:{time:[1,2,3],temperature_2m:[11,12,120],weather_code:[0,2,3],is_day:[1,1,0]}}"),1000L);
        assertEquals(1,h.length());assertEquals(12,h.getJSONArray(0).getInt(1));
        assertEquals("Tormentas",HomeView.condition(95));
    }
    @Test public void deals()throws Exception{
        HomeDeals.Item item=HomeDeals.listings("<div class=\"callModalCDNI BEN_filterDiv vari dest\" id=\"especialypf-1095\" data-open=\"1\"> <div class=\"tituloBeneficio\">YPF Full</div>").get(0);
        JSONObject j=new JSONObject("{id:1095,url:'especialypf',legal:'Solo gastronomía',fecha_desde:'/Date(1700000000000)/',fecha_hasta:'/Date(1700000000000)/'}");
        assertTrue(HomeDeals.valid(item,j,1700000000100L));
        assertFalse(HomeDeals.valid(item,j,1700086400000L));
        assertFalse(HomeDeals.valid(item,j.put("id",1),1700000000000L));
    }
    @Test public void navigation(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        java.util.List<String> calls=new java.util.ArrayList<>();
        HomeView v=new HomeView(a,calls::add);
        a.setContentView(v);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
        v.focusHome();assertTrue(v.countries.hasFocus());assertNotNull(v.art);
        v.countries.performClick();v.climate.performClick();
        assertEquals(v.shortcuts[0].getId(),v.countries.getNextFocusDownId());
        for(View shortcut:v.shortcuts)shortcut.performClick();
        assertEquals(java.util.Arrays.asList("countries","weather","YouTube","MOAI Kids","Arcade","Dreamcast"),calls);
        v.close();
    }
}
