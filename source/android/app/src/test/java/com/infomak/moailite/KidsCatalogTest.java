package com.infomak.moailite;

import android.content.Context;
import java.util.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class KidsCatalogTest {
    private final Context app=RuntimeEnvironment.getApplication();
    private JSONObject item(String id)throws JSONException{
        return new JSONObject().put("videoId",id).put("title","Programa");
    }
    private JSONObject response(JSONObject... entries)throws JSONException{
        JSONObject row=new JSONObject().put("title","Música").put("items",new JSONArray(Arrays.asList(entries)));
        return new JSONObject().put("rows",new JSONArray().put(row));
    }
    @Test public void supportsReviewedPluginVersions(){
        assertTrue(KidsCatalog.supports("1.0.14"));
        assertTrue(KidsCatalog.supports("1.0.15"));
        assertTrue(KidsCatalog.supports("1.0.16"));
        assertFalse(KidsCatalog.supports("1.0.17"));
    }
    @Test public void currentCatalogOnly()throws Exception{
        JSONObject video=item("aaaaaaaaaaa"),old=item("bbbbbbbbbbb"),live=item("ccccccccccc").put("live",true);
        KidsCatalog catalog=new KidsCatalog(response(video,live,item("bad"),item("ddddddddddd").put("title","")));
        assertEquals(1,catalog.allowed.size());
        assertEquals(1,catalog.sections.get("Música").size());
        JSONObject copy=item("aaaaaaaaaaa").put("title","stale");
        assertFalse(catalog.permits(copy));
        assertFalse(catalog.permits(live));
        assertFalse(catalog.permits(old));
        List<JSONObject> filtered=catalog.filter(Arrays.asList(old,copy,live));
        assertEquals(1,filtered.size());
        assertSame(video,filtered.get(0));
        assertTrue(catalog.permits(video));
    }
    @Test public void emptyAndSearchResultsAreRejected()throws Exception{
        for(JSONObject data:Arrays.asList(response(),new JSONObject().put("items",new JSONArray().put(item("aaaaaaaaaaa"))))){
            try{new KidsCatalog(data);fail();}catch(JSONException expected){}
        }
    }
    @Test public void separateHistory()throws Exception{
        TubeLibrary adult=new TubeLibrary(app),kids=new TubeLibrary(app,true);
        adult.record(item("aaaaaaaaaaa"),23000,90000,false,false);
        assertTrue(kids.videos(false).isEmpty());
        kids.record(item("bbbbbbbbbbb"),12000,90000,false,false);
        assertEquals(0,new TubeLibrary(app,true).position(item("aaaaaaaaaaa")));
        assertEquals(0,new TubeLibrary(app).position(item("bbbbbbbbbbb")));
        assertEquals(12000,new TubeLibrary(app,true).position(item("bbbbbbbbbbb")));
    }
    @Test public void expirationDoesNotUnlock()throws Exception{
        KidsSession s=new KidsSession(app);
        assertFalse(s.locked());assertFalse(s.begin(0));assertTrue(s.begin(90));
        assertTrue(s.remaining()>0);assertFalse(s.begin(60));
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(5401));
        KidsSession restored=new KidsSession(app);
        assertEquals(0,restored.remaining());assertTrue(restored.locked());
        assertFalse(restored.begin(30));assertTrue(restored.end());assertFalse(s.locked());
    }
    private void press(android.app.Dialog dialog,int code){
        dialog.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,code));
        dialog.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,code));
    }
    @Test @Config(qualifiers="w960dp-h540dp-land-mdpi")
    public void timerAfterPinUsesOnlyFocusableRows(){
        android.app.Activity a=org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup().get();
        ImageLoader loader=new ImageLoader();
        try{
            TubeUi ui=new TubeUi(a,loader);
            int[] keys={android.view.KeyEvent.KEYCODE_DPAD_CENTER,android.view.KeyEvent.KEYCODE_ENTER,
                android.view.KeyEvent.KEYCODE_BUTTON_A,android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                android.view.KeyEvent.KEYCODE_DPAD_CENTER};
            int[] times={15,30,60,90,0};
            for(int row=0;row<times.length;row++){
                KidsSession session=new KidsSession(a);
                List<Integer> selected=new ArrayList<>();
                TubeUi.Menu menu=ui.kidsTimer(n->{selected.add(n);assertTrue(session.begin(n));});
                menu.show();
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
                assertSame(menu.actions.getChildAt(2),menu.actions.findFocus());
                assertEquals("15 minutos",((android.widget.TextView)menu.actions.findFocus()).getText().toString());
                press(menu.dialog,android.view.KeyEvent.KEYCODE_DPAD_DOWN);
                press(menu.dialog,android.view.KeyEvent.KEYCODE_DPAD_UP);
                for(int i=0;i<row;i++)press(menu.dialog,android.view.KeyEvent.KEYCODE_DPAD_DOWN);
                assertSame(menu.actions.getChildAt(2+row),menu.actions.findFocus());
                press(menu.dialog,keys[row]);
                assertFalse(menu.dialog.isShowing());
                assertEquals(times[row]>0,session.locked());
                if(times[row]==0)assertTrue(selected.isEmpty());
                else assertEquals(Collections.singletonList(times[row]),selected);
                session.end();
            }
            TubeUi.Menu search=ui.new Menu("Buscar",null);
            android.widget.EditText input=new android.widget.EditText(a);
            search.actions.addView(input);
            search.show();
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
            assertTrue(input.hasFocus());
            search.dialog.dismiss();
        }finally{loader.close();a.finish();}
    }
}
