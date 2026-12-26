package com.infomak.moailite;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.*;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** One background job per process, independent of channel loading and activity recreation. */
final class AppUpdates {
    interface Transport {InputStream open(String address)throws Exception;boolean online();}
    interface Verifier {void verify(File file,AppRelease release)throws Exception;}
    private static AppUpdates instance;
    static synchronized AppUpdates get(Context c){if(instance==null)instance=new AppUpdates(c,null,null);return instance;}
    private final Context context;
    private final SharedPreferences prefs;
    private final Transport transport;
    private final Verifier verifier;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"moai-updates");t.setDaemon(true);return t;});
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Set<Runnable> listeners=new CopyOnWriteArraySet<>();
    private volatile boolean busy;
    // -1 means the active step has no measurable byte progress.
    private volatile int downloadPercent = -1;
    int downloadPercent() { return downloadPercent; }
    volatile String message="Las actualizaciones se descargan desde GitHub. Android pide confirmar la instalación.";
    volatile AppRelease ready;
    volatile AppRelease available;
    private boolean startupChecked;
    private volatile int promptedCode;
    AppUpdates(Context c,Transport t,Verifier v){context=c.getApplicationContext();prefs=context.getSharedPreferences("app_updates",0);transport=t==null?new GitHubTransport(context):t;verifier=v==null?this::verifyPackage:v;}
    boolean automatic(){return prefs.getBoolean("automatic",true);}
    void automatic(boolean enabled){prefs.edit().putBoolean("automatic",enabled).apply();publish();}
    boolean busy(){return busy;}
    void listen(Runnable r){listeners.add(r);}
    void unlisten(Runnable r){listeners.remove(r);}
    private void publish(){main.post(()->{for(Runnable r:listeners)r.run();});}
    long installed(){try{return version(context.getPackageManager().getPackageInfo(context.getPackageName(),0));}catch(Exception e){return Long.MAX_VALUE;}}
    static long version(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    File directory(){return new File(context.getCacheDir(),"app_updates");}
    File apk(){return new File(directory(),"update.apk");}
    synchronized void checkStartup(){
        if(!automatic())return;
        boolean first=!startupChecked;startupChecked=true;
        check(false,first);
    }
    void check(boolean manual){check(manual,false);}
    private synchronized void check(boolean manual,boolean startup){
        if(busy||!manual&&!automatic())return;
        long now=System.currentTimeMillis(),last=prefs.getLong("last_attempt",0);
        if(!manual&&!startup&&last>0&&now>=last&&now-last<6*60*60*1000L&&ready==null&&!apk().isFile()&&!new File(directory(),"download.part.apk").isFile())return;
        downloadPercent=-1;busy=true;message="Buscando actualizaciones…";publish();
        worker.execute(()->{
            try{
                long installed=installed();
                String saved=prefs.getString("ready","");
                boolean validCache=false;
                if(!saved.isEmpty()&&apk().isFile()){
                    try{AppRelease cached=new AppRelease(new JSONObject(saved));
                        if(cached.newerThan(installed)&&cached.compatible()){
                            verifyBytes(apk(),cached);verifier.verify(apk(),cached);
                            ready=cached;validCache=true;
                            if(!startup&&!manual){available=cached;message="Versión "+cached.version+" lista para instalar";return;}
                        }
                    }catch(Exception ignored){/* A corrupt cache must not prevent a clean retry. */}
                    if(!validCache){apk().delete();prefs.edit().remove("ready").apply();ready=null;}
                }
                if(!transport.online()){if(validCache){available=ready;message="Versión "+ready.version+" lista para instalar";return;}message="Sin conexión. Podés seguir usando MOAI y buscar la actualización después.";return;}
                prefs.edit().putLong("last_attempt",now).apply();
                AppRelease release;
                try(InputStream in=transport.open(AppRelease.CHANNEL)){
                    release=new AppRelease(new JSONObject(new String(readLimited(in,65536),java.nio.charset.StandardCharsets.UTF_8)));
                }
                if(!release.newerThan(installed)){available=null;message="MOAI ya está actualizado";return;}
                if(!release.compatible()){message="La versión nueva requiere Android más reciente";return;}
                available=release;
                message="Nueva versión "+release.version+" disponible";publish();
                if(validCache&&ready.code==release.code&&ready.sha256.equals(release.sha256)){
                    message="Versión "+release.version+" lista para instalar";return;
                }
                download(release);
            }catch(Exception e){prefs.edit().putLong("last_attempt",now-6*60*60*1000L+15*60*1000L).apply();message="No se pudo completar la actualización. Revisá internet o el espacio disponible y volvé a intentar.";}
            finally{busy=false;publish();}
        });
    }
    private void download(AppRelease r)throws Exception{
        File dir=directory();if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Sin espacio para actualizar");
        if(dir.getUsableSpace()<r.size*2+8*1024*1024L)throw new IOException("Sin espacio para actualizar");
        File partial=new File(dir,"download.part.apk");boolean success=false;
        try{
            long count=0,lastProgress=0;MessageDigest hash=MessageDigest.getInstance("SHA-256");
            downloadPercent=0;message="Descargando MOAI "+r.version+" · 0 %";publish();
            try(InputStream in=transport.open(r.url);FileOutputStream out=new FileOutputStream(partial)){
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1){count+=n;if(count>r.size)throw new IOException("APK demasiado grande");out.write(buf,0,n);hash.update(buf,0,n);
                    long now=SystemClock.uptimeMillis();if(now-lastProgress>500){downloadPercent=(int)(count*100/r.size);message="Descargando MOAI "+r.version+" · "+downloadPercent+" %";publish();lastProgress=now;}}
                out.getFD().sync();
            }
            downloadPercent=-1;message="Verificando la descarga y la firma de MOAI…";publish();
            if(count!=r.size||!hex(hash.digest()).equals(r.sha256))throw new IOException("Descarga incompleta o modificada");
            verifier.verify(partial,r);
            if(apk().exists()&&!apk().delete())throw new IOException("No se pudo preparar la APK");
            if(!partial.renameTo(apk()))throw new IOException("No se pudo guardar la APK");
            prefs.edit().putString("ready",r.json.toString()).apply();ready=r;success=true;message="Versión "+r.version+" lista para instalar";
        }finally{if(!success)partial.delete();}
    }
    static byte[] readLimited(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Respuesta demasiado grande");out.write(b,0,n);}return out.toByteArray();
    }
    static void verifyBytes(File file,AppRelease r)throws Exception{
        if(file.length()!=r.size)throw new IOException("Tamaño incorrecto");
        MessageDigest h=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(file)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)h.update(b,0,n);}
        if(!hex(h.digest()).equals(r.sha256))throw new IOException("Archivo modificado");
    }
    static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    private void verifyPackage(File file,AppRelease r)throws Exception{
        PackageManager pm=context.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo installed=pm.getPackageInfo(context.getPackageName(),flags),archive=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        validatePackage(installed,archive,r,context.getPackageName());
    }
    static void validatePackage(PackageInfo installed,PackageInfo archive,AppRelease r,String packageName)throws Exception{
        if(archive==null||!packageName.equals(archive.packageName)||version(archive)!=r.code||!r.version.equals(archive.versionName)||version(archive)<=version(installed))throw new IOException("La APK no corresponde a esta actualización");
        Set<String> old=signers(installed),next=signers(archive);
        if(old.isEmpty()||!old.equals(next))throw new IOException("Firma distinta de la versión instalada");
    }
    private static Set<String> signers(PackageInfo p)throws Exception{
        Signature[] signatures=Build.VERSION.SDK_INT>=28&&p.signingInfo!=null?p.signingInfo.getApkContentsSigners():p.signatures;
        Set<String> result=new HashSet<>();if(signatures!=null)for(Signature s:signatures)result.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));return result;
    }
    AppRelease pendingRelease(){return available!=null?available:ready;}
    boolean readyToInstall(){AppRelease r=ready,a=available;return r!=null&&apk().isFile()&&(a==null||a.code==r.code&&a.sha256.equals(r.sha256));}
    boolean claimPrompt(){AppRelease r=pendingRelease();if(r==null||r.code==promptedCode||!automatic()||System.currentTimeMillis()<prefs.getLong("later_until",0))return false;promptedCode=r.code;return true;}
    void later(){prefs.edit().putLong("later_until",System.currentTimeMillis()+6*60*60*1000L).apply();}
    void closeForTests(){worker.shutdownNow();listeners.clear();}
    private static final class GitHubTransport implements Transport{
        private final Context context;
        GitHubTransport(Context c){context=c;}
        public boolean online(){ConnectivityManager m=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);if(m==null)return false;NetworkCapabilities caps=m.getNetworkCapabilities(m.getActiveNetwork());return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);}
        public InputStream open(String address)throws Exception{
            URL url=new URL(address);
            for(int redirects=0;redirects<6;redirects++){
                String host=url.getHost().toLowerCase(Locale.ROOT);
                if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null||url.getPort()!=-1&&url.getPort()!=443||!Arrays.asList("raw.githubusercontent.com","github.com","objects.githubusercontent.com","release-assets.githubusercontent.com").contains(host))throw new IOException("Origen de descarga no permitido");
                HttpsURLConnection c=(HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","MOAI-Lite-Deluxe-Updater");c.setRequestProperty("Cache-Control","no-cache");
                int status=c.getResponseCode();
                if(status>=300&&status<400){String location=c.getHeaderField("Location");c.disconnect();if(location==null)throw new IOException("Redirección inválida");url=new URL(url,location);continue;}
                if(status!=200){c.disconnect();throw new IOException("Descarga no disponible");}
                return new FilterInputStream(c.getInputStream()){@Override public void close()throws IOException{try{super.close();}finally{c.disconnect();}}};
            }throw new IOException("Demasiadas redirecciones");
        }
    }
}
