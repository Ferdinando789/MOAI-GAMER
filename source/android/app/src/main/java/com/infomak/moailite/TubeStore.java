package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import com.infomak.moai.tube.contract.IYouTubePlugin;
import dalvik.system.DexClassLoader;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import javax.net.ssl.HttpsURLConnection;

/** All disk, network and loader operations run on TubeActivity's single worker. */
final class TubeStore {
    static final String CHANNEL="https://raw.githubusercontent.com/Ferdinando789/MOAI-GAMER/main/updates/moai-tube-v2.json";
    static final String RELEASE="https://github.com/dariomadeira/moai_tube/releases/download/v";
    static final String ENTRY="com.infomak.moai.tube.MoaiTubePlugin";
    static final String ABI=Process.is64Bit()?"arm64-v8a":"armeabi-v7a";
    static final String BASE="1.0.14";
    static final String PIN="a1b2a992df92abd752a2792af530a7dbec0f469b57ce03b291b77231fe019570";
    interface Progress { void show(String text); }
    interface Download { void get(String url,File file,long limit,Progress progress) throws Exception; }
    interface Load { IYouTubePlugin open(File dir,String version) throws Exception; }
    private final File root;
    private final SharedPreferences prefs;
    private final Download download;
    private final Load load;
    private static IYouTubePlugin live;
    private static String livePath;

    TubeStore(Context c) {
        this(c,TubeStore::fetch,(dir,v)->{
            DexClassLoader loader=new DexClassLoader(new File(dir,"plugin.dex").getPath(),
                c.getCodeCacheDir().getPath(),new File(dir,"libs").getPath(),c.getClassLoader());
            IYouTubePlugin plugin=(IYouTubePlugin)loader.loadClass(ENTRY).getDeclaredConstructor().newInstance();
            check(plugin.contractVersion()==1 && v.equals(plugin.pluginVersion()));
            plugin.init(c.getApplicationContext(),dir);
            return plugin;
        });
    }
    TubeStore(Context c, Download d, Load l) {
        root=new File(c.getNoBackupFilesDir(),"moai-tube/"+ABI);
        prefs=c.getSharedPreferences("tube-"+ABI,0);
        download=d; load=l;
    }
    static void check(boolean condition) throws IOException {
        if(!condition) throw new IOException("Moai Tube incompatible o incompleto. Verificá la conexión y volvé a intentar.");
    }
    static int code(String v) throws IOException {
        check(v.matches("[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}"));
        int n=0;
        for(String part:v.split("\\.")) n=n*1000+Integer.parseInt(part);
        return n;
    }
    String version(){return prefs.getString("version","");}
    static String hash(File f) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){
            byte[] buf=new byte[65536];
            for(int n;(n=in.read(buf))!=-1;) md.update(buf,0,n);
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:md.digest()) hex.append(Integer.toHexString(256+(b&255)).substring(1));
        return hex.toString();
    }
    private static JSONObject json(File f) throws Exception {
        check(f.length()>0&&f.length()<=16384);
        return new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()),"UTF-8"));
    }
    static void fetch(String address, File file,long limit, Progress progress) throws Exception {
        URL url=new URL(address);
        for(int i=0;i<6;i++){
            check("https".equals(url.getProtocol()) && url.getUserInfo()==null &&
                (url.getPort()==-1||url.getPort()==443) &&
                Arrays.asList("github.com","release-assets.githubusercontent.com","objects.githubusercontent.com","raw.githubusercontent.com").contains(url.getHost()));
            HttpsURLConnection con=(HttpsURLConnection)url.openConnection();
            try {
                con.setConnectTimeout(10000);con.setReadTimeout(30000);
                con.setInstanceFollowRedirects(false);con.setUseCaches(false);
                int status=con.getResponseCode();
                if(status>=300&&status<400){
                    String next=con.getHeaderField("Location");check(next!=null);
                    url=new URL(url,next);continue;
                }
                if(status!=200) throw new IOException("GitHub respondió "+status+". Intentá de nuevo.");
                try(InputStream in=con.getInputStream(); FileOutputStream out=new FileOutputStream(file)){
                    byte[] buf=new byte[65536];long count=0,last=0;
                    for(int n;(n=in.read(buf))!=-1;){
                        count+=n;check(count<=limit);out.write(buf,0,n);
                        if(count-last>=1000000){last=count;progress.show("Descargando "+file.getName()+" · "+count/1000000+" MB");}
                    }
                }
                return;
            } finally { con.disconnect(); }
        }
        throw new IOException("Demasiadas redirecciones de GitHub");
    }
    private static void clear(File f) throws IOException {
        File[] files=f.listFiles();
        if(files!=null) for(File child:files) clear(child);
        if(f.exists()) check(f.delete());
    }
    static void unpack(File zip,File folder) throws Exception {
        check(folder.mkdirs());
        int entries=0;long bytes=0;
        try(ZipInputStream in=new ZipInputStream(new FileInputStream(zip))){
            byte[] buf=new byte[16384];
            for(ZipEntry e;(e=in.getNextEntry())!=null;){
                check(++entries<=256);
                File f=new File(folder,e.getName());
                check(f.getCanonicalPath().startsWith(folder.getCanonicalPath()+File.separator));
                if(e.isDirectory()) continue;
                check(f.getParentFile().isDirectory()||f.getParentFile().mkdirs());
                check(f.createNewFile());
                try(FileOutputStream out=new FileOutputStream(f)){
                    for(int n;(n=in.read(buf))!=-1;){bytes+=n;check(bytes<=8000000);out.write(buf,0,n);}
                }
                check(f.setReadOnly());
            }
        }
        check(bytes>0);
    }
    private void files(File dir,String v,String pin,boolean fresh,Progress p) throws Exception {
        String url=RELEASE+v+"/";
        File manifest=new File(dir,"manifest.json");
        if(fresh) download.get(url+"manifest.json",manifest,16384,p);
        check(hash(manifest).equals(pin));
        JSONObject m=json(manifest);
        check("moai_tube".equals(m.getString("id"))&&m.getInt("contractVersion")==1&&
              ENTRY.equals(m.getString("entryClass"))&&v.equals(m.getString("version")));
        JSONObject[] entries={m.getJSONObject("dex"),m.getJSONObject("assets"),m.getJSONObject("nativeLibs").getJSONObject(ABI)};
        String[] names={"plugin.dex","assets.zip","libj2v8-"+ABI+".so"};
        long[] limits={12000000,4000000,50000000};
        for(int i=0;i<3;i++){
            check(names[i].equals(entries[i].getString("path")));
            File dest=new File(dir,i==2?"libs/libj2v8.so":names[i]);
            if(fresh){
                if(i==2)check(dest.getParentFile().mkdirs());
                download.get(url+names[i],dest,limits[i],p);
            }
            check(hash(dest).equals(entries[i].getString("sha256"))&&dest.setReadOnly());
        }
        if(fresh)unpack(new File(dir,"assets.zip"),new File(dir,"assets"));
        check(new File(dir,"assets/nsigsolver").isDirectory()&&new File(dir,"assets/potokennp2").isDirectory());
    }
    IYouTubePlugin open(Progress p) throws Exception {
        String v=version(); check(code(v)>=code(BASE));
        File dir=new File(root,v);
        if(live!=null && dir.getPath().equals(livePath)) return live;
        files(dir,v,prefs.getString("pin",""),false,p);
        live=load.open(dir,v);livePath=dir.getPath();return live;
    }
    IYouTubePlugin update(boolean repair,Progress p) throws Exception {
        check(root.isDirectory()||root.mkdirs());
        String old=version(),v=BASE,pin=PIN;
        File pointer=new File(root,"channel.json");
        try {
            download.get(CHANNEL,pointer,16384,p);
            JSONObject channel=json(pointer);
            v=channel.getString("version");pin=channel.getString("sha256");
        } catch(Exception e){ if(!old.isEmpty()&&!repair)throw e; v=BASE;pin=PIN; }
        finally {pointer.delete();}
        check(code(v)>=code(BASE)&&pin.matches("[0-9a-f]{64}"));
        if(v.equals(BASE))check(pin.equals(PIN));
        if(!old.isEmpty()&&code(v)<=code(old)){
            if(!repair)return open(p);
            v=old;pin=prefs.getString("pin","");
        }
        File stage=new File(root,"staging"),target=new File(root,v);
        clear(stage);check(stage.mkdir());
        try {
            files(stage,v,pin,true,p);
            p.show("Iniciando Moai Tube…");
            clear(target);check(stage.renameTo(target));
            IYouTubePlugin candidate=load.open(target,v);
            check(prefs.edit().putString("version",v).putString("pin",pin).commit());
            IYouTubePlugin previous=live;
            live=candidate;livePath=target.getPath();
            if(previous!=null&&previous!=candidate)try{previous.shutdown();}catch(RuntimeException ignored){}
            return candidate;
        } finally { clear(stage); }
    }
}
