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
        Files.write(new File(repo,"moai-tube.json").toPath(),entry("manifest.json").put("version",version).toString().getBytes());
    }
    private TubeStore client(){
        return new TubeStore(RuntimeEnvironment.getApplication(),(url,dest,limit,p)->{
            requests++;
            Files.copy(new File(repo,url.substring(url.lastIndexOf('/')+1)).toPath(),dest.toPath());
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
}
