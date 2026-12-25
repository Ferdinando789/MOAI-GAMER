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
    @Test public void forecastPagesKeepTheirControls()throws Exception{
        android.content.Context app=RuntimeEnvironment.getApplication();
        long now=System.currentTimeMillis();
        JSONArray hours=new JSONArray(),days=new JSONArray();
        for(int i=0;i<8;i++)hours.put(new JSONArray().put(now+(i+1)*3600000L).put(20+i).put(2).put(1).put(15));
        days.put(new JSONArray().put(now+86400000L).put(12).put(29).put(2));
        String cache=new JSONObject().put("t",24).put("code",2).put("day",true)
            .put("observed",now).put("fetched",now).put("city","-34.6037,-58.3816").toString();
        WeatherStore.prefs(app).edit().putString("cache",cache).putString("forecast",hours.toString())
            .putString("daily",days.toString()).commit();
        try(org.robolectric.android.controller.ActivityController<WeatherForecastActivity> controller=
            Robolectric.buildActivity(WeatherForecastActivity.class).setup()){
            View root=controller.get().findViewById(android.R.id.content);
            View previous=findDescription(root,"Horas anteriores"),next=findDescription(root,"Horas siguientes");
            assertNotNull(previous);assertNotNull(next);
            assertFalse(previous.isEnabled());assertTrue(next.isEnabled());
            assertTrue("El botón de avance tiene su acción",next.performClick());
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertTrue("La página siguiente habilita Volver",previous.isEnabled());
            assertFalse("La última página deshabilita Avanzar",next.isEnabled());
            assertTrue(previous.performClick());
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertFalse(previous.isEnabled());assertTrue(next.isEnabled());
        }
    }
    private static View findDescription(View root,String description){
        if(description.contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){
                View match=findDescription(group.getChildAt(i),description);
                if(match!=null)return match;
            }
        }
        return null;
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
