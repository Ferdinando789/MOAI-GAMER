package com.infomak.moailite;

import android.content.Context;
import android.content.Intent;
import android.speech.RecognizerIntent;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class TubeLibraryTest {
    private final Context app=RuntimeEnvironment.getApplication();
    private JSONObject item(String id)throws Exception{
        return new JSONObject().put("videoId",id).put("title","Prueba").put("url","temporal");
    }
    @Test public void resumeAfterReopenAndFinish()throws Exception{
        TubeLibrary first=new TubeLibrary(app);
        JSONObject a=item("aaaaaaaaaaa"),b=item("bbbbbbbbbbb");
        first.record(a,25000,60000,false,false);
        first.record(b,45000,0,true,false);
        TubeLibrary next=new TubeLibrary(app);
        assertEquals(25000,next.position(a));
        assertEquals(0,next.position(b));
        assertEquals(1,next.videos(true).size());
        assertFalse(next.videos(true).get(0).has("url"));
        next.record(a,35000,60000,false,false);
        assertEquals(2,next.videos(false).size());
        assertEquals("aaaaaaaaaaa",next.videos(false).get(0).getString("videoId"));
        next.record(a,60000,60000,false,true);
        assertTrue(new TubeLibrary(app).videos(true).isEmpty());
        assertEquals(2,next.videos(false).size());
    }
    @Test public void dismissPendingPreservesWatchHistory()throws Exception{
        TubeLibrary library=new TubeLibrary(app);
        JSONObject older=item("aaaaaaaaaaa"),newer=item("bbbbbbbbbbb");
        library.record(older,12000,60000,false,false);
        library.record(newer,25000,60000,false,false);
        library.dismissPending("bbbbbbbbbbb");
        TubeLibrary restored=new TubeLibrary(app);
        assertEquals(0,restored.position(newer));
        assertEquals(12000,restored.position(older));
        assertEquals(1,restored.videos(true).size());
        assertEquals(2,restored.videos(false).size());
        assertEquals("bbbbbbbbbbb",restored.videos(false).get(0).getString("videoId"));
    }
    @Test public void subscriptionsSurviveClear()throws Exception{
        TubeLibrary lib=new TubeLibrary(app);
        lib.record(item("ccccccccccc"),15000,120000,false,false);
        lib.follow("id1","Música");lib.follow("id1","Música");lib.follow("id2","Arte");
        lib.clear();
        TubeLibrary next=new TubeLibrary(app);
        assertTrue(next.videos(false).isEmpty());
        assertEquals(Arrays.asList("id2","id1"),next.ids());
        next.unfollow("id2");
        assertFalse(new TubeLibrary(app).follows("id2"));
        assertTrue(next.follows("id1"));
    }
    @Test public void queueRestoresOrderWithoutPlaybackUrls()throws Exception{
        TubeQueue queue=new TubeQueue(app);
        JSONObject first=item("aaaaaaaaaaa"),second=item("bbbbbbbbbbb");
        assertFalse(queue.autoplay());
        assertTrue(queue.add(first));
        assertTrue(queue.add(second));
        assertFalse(queue.add(first));
        queue.move(second,-1);
        queue.setAutoplay(true);
        TubeQueue restored=new TubeQueue(app);
        assertTrue(restored.autoplay());
        assertEquals(0,restored.index(second));
        assertFalse(restored.items().get(0).has("url"));
        assertEquals("aaaaaaaaaaa",restored.remove(second).getString("videoId"));
        assertEquals(1,new TubeQueue(app).items().size());
        assertNull(restored.remove(first));
    }
    @Test public void recentSearchesPersistAndCanBeCleared(){
        TubeSearchHistory history=new TubeSearchHistory(app);
        for(String query:Arrays.asList("cine","fútbol","música","arte","juegos","  CINE  "))
            history.record(query);
        assertEquals(Arrays.asList("CINE","juegos","arte","música"),new TubeSearchHistory(app).queries());
        history.clear();
        assertTrue(new TubeSearchHistory(app).queries().isEmpty());
    }
    @Test public void searchesGroupDistinctKnownVideoAuthors()throws Exception{
        String id="UCabcdefghijklmnopqrstuv";
        JSONObject one=item("aaaaaaaaaaa").put("channelId",id).put("author","Canal A");
        JSONObject two=item("bbbbbbbbbbb").put("channelId",id).put("author","Canal A");
        JSONObject unknown=item("ccccccccccc").put("author","Sin ID");
        List<JSONObject> channels=TubeSearchHistory.channels(Arrays.asList(one,two,unknown));
        assertEquals(1,channels.size());
        assertEquals(id,channels.get(0).getString("channelId"));
        assertEquals("Canal A",channels.get(0).getString("title"));
        assertFalse(channels.get(0).has("videoId"));
    }
    @Test public void speechAndFallback(){
        Intent intent=TubeActivity.voiceIntent();
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH,intent.getAction());
        assertEquals("es-AR",intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE));
        assertEquals("",TubeActivity.spoken(null));
        assertEquals("",TubeActivity.spoken(new Intent()));
        intent.putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS,new ArrayList<>(Arrays.asList(" "," rock argentino ")));
        assertEquals("rock argentino",TubeActivity.spoken(intent));
    }
    @Test @Config(qualifiers="w960dp-h540dp-land-mdpi")
    public void featureChangesWithSelection()throws Exception{
        android.app.Activity a=org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup().get();
        ImageLoader loader=new ImageLoader(640);
        try{
            TubeUi ui=new TubeUi(a,loader);
            TubeUi.Feature banner=ui.new Feature();
            JSONObject video=item("aaaaaaaaaaa");
            banner.art.setTag(TubeUi.thumbnail(video));
            banner.bind(video,63000);
            assertTrue(banner.tag.getText().toString().contains("1:03"));
            banner.bind(video.put("live",true).put("title","Festival"),0);
            assertEquals("EN VIVO",banner.tag.getText().toString());
            assertEquals("Festival",banner.title.getText().toString());
        }finally{loader.close();a.finish();}
    }
}
