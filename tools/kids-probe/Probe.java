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
                JSONArray rows=KidsCatalog.fetch(plugin).getJSONArray("rows");
                Set<String> ids=new LinkedHashSet<>();
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i);
                    JSONArray items=row.getJSONArray("items");
                    Log.i("KidsProbe","section "+row.optString("title")+" count="+items.length());
                    for(int j=0;j<items.length();j++){
                        JSONObject v=items.getJSONObject(j);
                        String id=v.optString("videoId");
                        if(id.matches("[a-zA-Z0-9_-]{11}")&&!v.optString("title").isEmpty()&&!v.optBoolean("live")){
                            if(ids.size()<3)Log.i("KidsProbe","sample "+id+" "+v.optString("title"));
                            ids.add(id);
                        }
                    }
                }
                Log.i("KidsProbe","catalog videos="+ids.size());
                int n=0;
                for(String id:ids){
                    if(n++>=5)break;
                    JSONObject stream=new JSONObject(plugin.resolve(id));
                    String url=stream.optString("url");
                    boolean valid=id.equals(stream.optString("videoId"))&&!stream.optString("quality").equals("live")
                        &&(url.startsWith("https://")||url.startsWith("file://"));
                    Log.i("KidsProbe","sample "+id+" resolved="+valid);
                    if(!valid){
                        String reason=stream.optString("error","").replaceAll("https?://[^ ]+", "URL");
                        Log.i("KidsProbe","diagnostic idMatch="+id.equals(stream.optString("videoId"))+" urlPresent="+!url.isEmpty()+" reason="+reason.substring(0,Math.min(140,reason.length())));
                    }
                    if(valid){Log.i("KidsProbe","RESULT videos="+ids.size());return;}
                }
                Log.i("KidsProbe","RESULT error");
            }catch(Throwable t){
                for(int i=0;i<8&&t!=null;i++,t=t.getCause()){
                    Log.e("KidsProbe",t.getClass().getName()+" "+(t.getStackTrace().length>0?t.getStackTrace()[0]:""));
                }
                Log.e("KidsProbe","RESULT error");
            }
        }).start();
    }
}
