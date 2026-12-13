package com.infomak.moailite;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Genuine screenshots from user-hosted ROM-specific images in the shared manifest.
 * Same disk and bitmap cache is used by Catálogo GitHub and Mis juegos.
 * No unrelated synthetic art is ever substituted.
 */
final class MoaiRealArcadeCovers {
    private static final String ROOT="https://raw.githubusercontent.com/Ferdinando789/MOAI-Arcade-Catalogo/main/";
    private static final ExecutorService worker=Executors.newFixedThreadPool(2);
    private static final Map<String,Bitmap> memory=new HashMap<>();
    private static final Set<String> loading=new HashSet<>();
    private MoaiRealArcadeCovers() {}

    static View cover(Activity activity,String romFile) {
        FrameLayout frame=new FrameLayout(activity);
        frame.setBackgroundColor(0xff142d47);
        ImageView image=new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setTag(romFile);
        frame.addView(image,new FrameLayout.LayoutParams(-1,-1));
        TextView fallback=new TextView(activity);
        fallback.setText("Sin captura");
        fallback.setTextColor(0xffa5bed7);
        fallback.setTextSize(11);
        fallback.setGravity(Gravity.CENTER);
        frame.addView(fallback,new FrameLayout.LayoutParams(-1,-1));
        Bitmap present;
        synchronized(memory){present=memory.get(romFile);}
        if(present!=null && !present.isRecycled()){
            image.setImageBitmap(present);fallback.setVisibility(View.GONE);
        }else{
            fetch(activity,romFile,image,fallback);
        }
        return frame;
    }

    private static String validImagePath(Activity activity,String filename) {
        try {
            File catalog=new File(activity.getFilesDir(),"arcade/shared-catalog.json");
            if(!catalog.isFile())return null;
            byte[] data=new byte[(int)Math.min(catalog.length(),2_100_000)];
            int count;
            try(FileInputStream in=new FileInputStream(catalog)){
                count=in.read(data);
            }
            if(count<=0)return null;
            JSONObject manifest=new JSONObject(new String(data,0,count,"UTF-8"));
            JSONArray games=manifest.optJSONArray("games");
            if(games==null)return null;
            for(int i=0;i<games.length();i++){
                JSONObject game=games.optJSONObject(i);
                if(game!=null && filename.equals(game.optString("filename"))){
                    String path=game.optString("image","");
                    String expected="covers/"+filename.replaceFirst("(?i)\\.zip$",".png");
                    // Explicit manifest opt-in prevents the UI from showing guessed images.
                    return path.equals(expected)?path:null;
                }
            }
        }catch(Exception ignored){}
        return null;
    }

    private static File local(Activity activity,String rom) {
        return new File(new File(activity.getFilesDir(),"arcade/covers"),
            rom.replaceFirst("(?i)\\.zip$",".png"));
    }

    private static void fetch(Activity activity,String rom,ImageView image,TextView fallback) {
        final String path=validImagePath(activity,rom);
        if(path==null)return;
        synchronized(loading){
            if(loading.contains(rom)){
                // Rebind a pending download when this view becomes visible again.
                image.postDelayed(()->fetch(activity,rom,image,fallback),700);
                return;
            }
            loading.add(rom);
        }
        worker.execute(()->{
            Bitmap bitmap=null;
            try{
                File file=local(activity,rom);
                if(file.isFile() && file.length()>0 && file.length()<2_000_000)
                    bitmap=BitmapFactory.decodeFile(file.getAbsolutePath());
                if(bitmap==null){
                    HttpURLConnection connection=(HttpURLConnection)new URL(ROOT+path).openConnection();
                    connection.setConnectTimeout(10000);
                    connection.setReadTimeout(18000);
                    connection.setInstanceFollowRedirects(true);
                    try{
                        if(connection.getResponseCode()!=200)throw new IllegalStateException("Captura HTTP "+connection.getResponseCode());
                        ByteArrayOutputStream out=new ByteArrayOutputStream();
                        try(InputStream in=connection.getInputStream()){
                            byte[] buf=new byte[8192];int n;
                            while((n=in.read(buf))!=-1){
                                if(out.size()+n>1_600_000)throw new IllegalStateException("Imagen demasiado grande");
                                out.write(buf,0,n);
                            }
                        }
                        byte[] bytes=out.toByteArray();
                        if(bytes.length<24 || bytes[0]!=(byte)0x89 || bytes[1]!=(byte)0x50)
                            throw new IllegalStateException("Imagen incorrecta");
                        bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                        if(bitmap==null)throw new IllegalStateException("No se pudo decodificar");
                        File parent=file.getParentFile();
                        if(!parent.isDirectory()&&!parent.mkdirs())throw new IllegalStateException("Caché no disponible");
                        File tmp=new File(parent,file.getName()+".tmp");
                        try(FileOutputStream outFile=new FileOutputStream(tmp)){outFile.write(bytes);}
                        if(!tmp.renameTo(file)){
                            try(FileOutputStream outFile=new FileOutputStream(file)){outFile.write(bytes);}
                            tmp.delete();
                        }
                    }finally{connection.disconnect();}
                }
                if(bitmap!=null){
                    synchronized(memory){memory.put(rom,bitmap);}
                    final Bitmap ready=bitmap;
                    activity.runOnUiThread(()->{
                        if(activity.isFinishing()||activity.isDestroyed())return;
                        if(rom.equals(image.getTag())){
                            image.setImageBitmap(ready);
                            fallback.setVisibility(View.GONE);
                        }
                    });
                }
            }catch(Exception ignored){
                // Do not replace actual ROM art with unrelated game artwork.
            }finally{
                synchronized(loading){loading.remove(rom);}
            }
        });
    }
}
