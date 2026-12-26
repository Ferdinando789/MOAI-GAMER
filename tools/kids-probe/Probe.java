package com.infomak.moailite;
import android.util.Log;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import dalvik.system.DexClassLoader;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

@androidx.media3.common.util.UnstableApi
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
                    Log.i("KidsProbe", "sample resolved=" + resolved + " kind=" + stream.optString("kind"));
                    if (!resolved) Log.i("KidsProbe", "sample error=" +
                        stream.optString("error", "sin URL").replaceAll("https?://[^ ]+", "URL"));
                    if (resolved) playSample(stream, address);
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
    private void playSample(JSONObject stream, String address) throws InterruptedException {
        CountDownLatch finished = new CountDownLatch(1);
        runOnUiThread(() -> {
            try {
                JSONObject headers = stream.optJSONObject("headers");
                DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory();
                if (headers != null && headers.has("User-Agent")) http.setUserAgent(headers.optString("User-Agent"));
                ExoPlayer player = new ExoPlayer.Builder(this).setMediaSourceFactory(
                    new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this, http))).build();
                MediaItem.Builder item = new MediaItem.Builder().setUri(address);
                if ("dash".equals(stream.optString("kind"))) item.setMimeType(MimeTypes.APPLICATION_MPD);
                if ("hls".equals(stream.optString("kind"))) item.setMimeType(MimeTypes.APPLICATION_M3U8);
                player.setVolume(0);
                player.setMediaItem(item.build());
                player.prepare();
                player.play();
                android.os.Handler ui = new android.os.Handler(getMainLooper());
                long start = android.os.SystemClock.uptimeMillis();
                ui.postDelayed(new Runnable() {
                    @Override public void run() {
                        boolean moved = player.getCurrentPosition() >= 1000;
                        boolean failed = player.getPlayerError() != null;
                        if (moved || failed || android.os.SystemClock.uptimeMillis() - start > 20000) {
                            Log.i("KidsProbe", "sample playback=" + moved +
                                (failed ? " error=" + player.getPlayerError().getErrorCodeName() : ""));
                            player.release();
                            finished.countDown();
                        } else {
                            ui.postDelayed(this, 500);
                        }
                    }
                }, 500);
            } catch (RuntimeException e) {
                Log.i("KidsProbe", "sample player exception=" + e.getClass().getSimpleName());
                finished.countDown();
            }
        });
        if (!finished.await(25, TimeUnit.SECONDS)) Log.i("KidsProbe", "sample playback timeout");
    }

}
