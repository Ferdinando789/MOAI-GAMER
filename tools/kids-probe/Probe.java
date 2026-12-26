package com.infomak.moailite;
import android.util.Log;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import dalvik.system.DexClassLoader;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public final class Probe extends android.app.Activity {
    void copy(InputStream in,File dest)throws Exception{
        dest.getParentFile().mkdirs();
        try(OutputStream out=new FileOutputStream(dest)){
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1)out.write(b,0,n);
        }
    }
    @Override public void onCreate(android.os.Bundle state){
        super.onCreate(state);
        new Thread(()->{
            try{
                File dir=getFilesDir().getCanonicalFile();
                for(String name:new String[]{"plugin.dex","libj2v8.so"}){
                    File f=new File(dir,name);
                    try(InputStream in=getAssets().open(name)){copy(in,f);}
                    f.setReadOnly();
                }
                try(ZipInputStream z=new ZipInputStream(getAssets().open("assets.zip"))){
                    for(ZipEntry e;(e=z.getNextEntry())!=null;){
                        File f=new File(dir,"assets/"+e.getName());
                        if(!e.isDirectory()&&f.getCanonicalPath().startsWith(dir+"/assets/"))copy(z,f);
                    }
                }
                if(!new File(dir,"assets/potokennp2/po_token2.html").isFile())throw new IOException("Missing test asset");
                ClassLoader loader=new DexClassLoader(new File(dir,"plugin.dex").getPath(),getCodeCacheDir().getPath(),dir.getPath(),getClassLoader());
                IYouTubePlugin plugin=(IYouTubePlugin)loader.loadClass("com.infomak.moai.tube.MoaiTubePlugin").getDeclaredConstructor().newInstance();
                plugin.init(getApplicationContext(),dir);
                Log.i("KidsProbe","initialized "+plugin.pluginVersion());
                // Spoken clip without a music track. No account or user history.
                String id = "jNQXAC9IVRw";
                try {
                    JSONObject stream = new JSONObject(plugin.resolve(id));
                    String address = stream.optString("url");
                    boolean resolved = id.equals(stream.optString("videoId")) &&
                        (address.startsWith("https://") || address.startsWith("file://"));
                    Log.i("KidsProbe", "sample resolved=" + resolved + " kind=" + stream.optString("type"));
                    if (!resolved) Log.i("KidsProbe", "sample error=" +
                        stream.optString("error", "sin URL").replaceAll("https?://[^ ]+", "URL"));
                    if (resolved && address.startsWith("https://") && !address.contains(".m3u8")) {
                        android.media.MediaPlayer player = new android.media.MediaPlayer();
                        try {
                            Map<String, String> headers = new HashMap<>();
                            JSONObject spec = stream.optJSONObject("headers");
                            if (spec != null && spec.has("User-Agent")) headers.put("User-Agent", spec.getString("User-Agent"));
                            player.setDataSource(getApplicationContext(), android.net.Uri.parse(address), headers);
                            player.setVolume(0, 0);
                            player.prepare();
                            player.start();
                            Thread.sleep(2000);
                            Log.i("KidsProbe", "sample playback=" + (player.getCurrentPosition() > 0));
                        } finally {
                            player.release();
                        }
                    }
                } catch (Exception error) {
                    Log.i("KidsProbe", "sample exception=" + error.getClass().getSimpleName());
                }
                try {
                    JSONArray rows = KidsCatalog.fetch(plugin).getJSONArray("rows");
                    int items = 0;
                    for (int i = 0; i < rows.length(); i++) items += rows.getJSONObject(i).getJSONArray("items").length();
                    Log.i("KidsProbe", "Kids rows=" + rows.length() + " items=" + items);
                } catch (Exception error) {
                    Throwable cause = error;
                    while (cause.getCause() != null) cause = cause.getCause();
                    Log.i("KidsProbe", "Kids exception=" + cause.getClass().getSimpleName());
                }
                Log.i("KidsProbe", "RESULT complete");
            }catch(Throwable t){
                for(int i=0;i<8&&t!=null;i++,t=t.getCause()){
                    Log.e("KidsProbe",t.getClass().getName()+" "+(t.getStackTrace().length>0?t.getStackTrace()[0]:""));
                }
                Log.e("KidsProbe","RESULT error");
            }
        }).start();
    }
}
