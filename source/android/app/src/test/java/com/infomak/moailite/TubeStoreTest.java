package com.infomak.moailite;

import java.io.*;
import java.nio.file.Files;
import java.util.zip.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class TubeStoreTest {
    private final File repo=RuntimeEnvironment.getApplication().getCacheDir();
    private int requests;
    private void zip(String... paths)throws Exception{
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(new File(repo,"assets.zip")))){
            for(String path:paths){z.putNextEntry(new ZipEntry(path));z.write(1);z.closeEntry();}
        }
    }
    private JSONObject entry(String path)throws Exception{
        return new JSONObject().put("path",path).put("sha256",TubeStore.hash(new File(repo,path)));
    }
    private void publish(String version)throws Exception{
        String lib="libj2v8-"+TubeStore.ABI+".so";
        for(String path:new String[]{lib,"plugin.dex"})Files.write(new File(repo,path).toPath(),version.getBytes());
        zip("nsigsolver/a","potokennp2/b");
        JSONObject m=new JSONObject().put("version",version).put("id","moai_tube")
            .put("entryClass",TubeStore.ENTRY).put("contractVersion",1)
            .put("dex",entry("plugin.dex")).put("assets",entry("assets.zip"))
            .put("nativeLibs",new JSONObject().put(TubeStore.ABI,entry(lib)));
        Files.write(new File(repo,"manifest.json").toPath(),m.toString().getBytes());
        Files.write(new File(repo,filename(TubeStore.CHANNEL)).toPath(),entry("manifest.json").put("version",version).toString().getBytes());
    }
    private static String filename(String url) { return url.substring(url.lastIndexOf('/') + 1); }
    private TubeStore client(){
        return new TubeStore(RuntimeEnvironment.getApplication(),(url,dest,limit,p)->{
            requests++;
            Files.copy(new File(repo,filename(url)).toPath(),dest.toPath());
        },(dir,v)->null);
    }
    @Test public void reuseAndUpdate()throws Exception{
        publish("1.0.15");
        client().update(false,s->{});
        assertEquals(5,requests);
        client().open(s->{});
        assertEquals(5,requests);
        client().update(false,s->{});
        assertEquals(6,requests);
        publish("1.0.16");
        Files.write(new File(repo,"plugin.dex").toPath(),new byte[]{0});
        try{client().update(false,s->{});fail();}catch(IOException expected){}
        assertEquals("1.0.15",client().version());
        client().open(s->{});
        publish("1.0.16");
        client().update(false,s->{});
        assertEquals("1.0.16",client().version());
    }
    @Test public void rejectTraversal()throws Exception{
        zip("../escape");
        try{TubeStore.unpack(new File(repo,"assets.zip"),new File(repo,"out"));fail();}catch(IOException expected){}
        assertFalse(new File(repo,"escape").exists());
    }
    @Test public void cleanResults()throws Exception{
        JSONObject item=new JSONObject().put("videoId","abcdef012_-");
        JSONObject row=new JSONObject().put("items",new JSONArray().put(item).put(new JSONObject()));
        assertEquals(1,TubeActivity.results(row).size());
        assertEquals(1,TubeActivity.results(new JSONObject().put("rows",new JSONArray().put(row).put(row))).size());
    }
    @Test public void durationBadges()throws Exception{
        JSONObject item=new JSONObject();
        assertEquals("",TubeUi.duration(item));
        assertEquals("3:05",TubeUi.duration(item.put("durationMs",185000)));
        assertEquals("1:01:02",TubeUi.duration(item.put("durationMs",3662000)));
        assertEquals("EN VIVO",TubeUi.duration(item.put("live",true)));
    }
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test @Config(qualifiers="w960dp-h540dp-land-mdpi")
    public void tvCardsAndMenu()throws Exception{
        android.app.Activity a=org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup().get();
        ImageLoader loader=new ImageLoader(640);
        try{
            TubeUi ui=new TubeUi(a,loader);
            TubeUi.Card c=ui.new Card(false);
            c.name.setText("Un título largo para comprobar cómo se lee desde el sillón en el televisor");
            c.author.setText("MOAI GAMER");
            c.measure(android.view.View.MeasureSpec.makeMeasureSpec(ui.p(233),android.view.View.MeasureSpec.EXACTLY),0);
            assertTrue("Dos filas de "+c.getMeasuredHeight(),2*c.getMeasuredHeight()+ui.p(TubeUi.ROW_GAP)<=ui.p(417));
            c.setSelected(true);
            assertEquals(TubeUi.INK,c.name.getCurrentTextColor());
            c.setSelected(false);
            assertEquals(MoaiArcadeUi.WHITE,c.name.getCurrentTextColor());
            TubeUi.Menu menu=ui.new Menu("Opciones",null);
            menu.add("Reproducir",TubeUi.PLAY,()->{});
            menu.show();
            assertTrue(menu.dialog.isShowing());
            assertTrue(menu.actions.getChildAt(1).isFocusable());
            menu.actions.getChildAt(2).performClick();
            assertFalse(menu.dialog.isShowing());
        }finally{loader.close();a.finish();}
    }
}
