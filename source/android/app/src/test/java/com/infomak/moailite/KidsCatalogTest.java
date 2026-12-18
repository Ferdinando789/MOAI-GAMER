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
        assertFalse(s.locked());assertFalse(s.begin(0));assertTrue(s.begin(15));
        assertTrue(s.remaining()>0);assertFalse(s.begin(60));
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(901));
        KidsSession restored=new KidsSession(app);
        assertEquals(0,restored.remaining());assertTrue(restored.locked());
        assertFalse(restored.begin(30));assertTrue(restored.end());assertFalse(s.locked());
    }
}
