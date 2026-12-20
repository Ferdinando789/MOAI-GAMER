package com.infomak.moailite;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;

/** Optional downloads, bounded streaming and atomic installs; never loads the core in the TV process. */
final class ArcadeStore {
    static final String DEFAULT_CATALOG="https://raw.githubusercontent.com/dariomadeira/moai_roms/main/manifest.json";
    private static final String CORE_BASE="https://raw.githubusercontent.com/dariomadeira/moai_roms/main/cores/";
    private static final String[] ABIS={"arm64-v8a","armeabi-v7a","x86_64"};
    private static final long[] CORE_SIZES={72094760L,51288648L,70857784L};
    private static final String[] CORE_BLOBS={"8b1ca14182955c649c35bbf679869d925edcf51d","57a1ba9bcec9cbf4c229cb68c5bf9b7cfe8a36eb","ed657804bee4fe3c842bcf868c5483b88dd3c69a"};
    interface Listener {void changed();}
    interface Job {void run() throws Exception;}
    static final class Game {
        final String filename,name,system,description,url,sha256;
        final long size;
        Game(String f,String n,String s,String d,String u,long bytes,String hash){filename=f;name=n;system=s;description=d;url=u;size=bytes;sha256=hash;}
    }
    private static ArcadeStore instance;
    static synchronized ArcadeStore get(Context c){if(instance==null)instance=new ArcadeStore(c.getApplicationContext());return instance;}
    final Context context;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final File root,roms,cache;
    private Listener listener;
    private volatile boolean busy,canceled,engine;
    private volatile int percent=-1;
    private volatile String status="Todavía no instalado";
    private volatile List<Game> games=Collections.emptyList(),installed=Collections.emptyList();
    private long lastProgress;
    ArcadeStore(Context c){context=c;root=new File(c.getFilesDir(),"arcade");roms=new File(root,"roms");cache=new File(root,"catalog.json");}
    void attach(Listener l){listener=l;notifyChanged();}
    void detach(Listener l){if(listener==l)listener=null;}
    boolean busy(){return busy;}
    boolean engine(){return engine;}
    int percent(){return percent;}
    String status(){return status;}
    List<Game> games(){return games;}
    List<Game> installed(){return installed;}
    String catalogUrl(){return context.getSharedPreferences("arcade",0).getString("catalog_url",DEFAULT_CATALOG);}
    static String abi(){for(String a:Build.SUPPORTED_ABIS)for(String supported:ABIS)if(a.equals(supported))return a;return null;}
    static boolean supported(){return Build.VERSION.SDK_INT>=26&&abi()!=null;}
    File core(){return new File(root,"engine/"+abi()+"/libfbneo.so");}
    File rom(String name) throws IOException {validateFilename(name);File f=new File(roms,name);if(!f.getCanonicalFile().getParentFile().equals(roms.getCanonicalFile()))throw new IOException("Nombre no válido");return f;}
    static void validateFilename(String value) throws IOException {if(value==null||!value.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,120}\\.zip"))throw new IOException("La ROM debe tener un nombre .zip válido");}
    static URL safeUrl(String value) throws IOException {URL u=new URL(value);if(!"https".equals(u.getProtocol())||u.getHost().isEmpty()||u.getUserInfo()!=null)throw new IOException("Usá una URL https válida");return u;}
    static List<Game> parseCatalog(String json,String address) throws Exception {
        URL base=safeUrl(address);JSONArray list=new JSONObject(json).optJSONArray("games");if(list==null)throw new IOException("El catálogo no contiene games");if(list.length()>5000)throw new IOException("Catálogo demasiado grande");
        List<Game> result=new ArrayList<>();Set<String> names=new HashSet<>();
        for(int i=0;i<list.length();i++){
            JSONObject g=list.getJSONObject(i);String f=g.getString("filename");validateFilename(f);if(!names.add(f))throw new IOException("ROM repetida: "+f);
            long size=g.optLong("sizeBytes",0);if(size<0||size>256L*1024*1024)throw new IOException("ROM demasiado grande");
            String u=new URL(base,g.optString("url",f)).toString();safeUrl(u);String hash=g.optString("sha256","");if(!hash.isEmpty()&&!hash.matches("[a-fA-F0-9]{64}"))throw new IOException("Hash no válido");
            result.add(new Game(f,g.optString("name",f),g.optString("system","FBNeo"),g.optString("description",""),u,size,hash));
        }return Collections.unmodifiableList(result);
    }
    void load(boolean refresh){job("Cargando catálogo…",()->{
        ensureDirs();engine=supported()&&core().isFile()&&core().length()==coreSize();
        if(cache.isFile())try{games=parseCatalog(readSmall(cache),catalogUrl());}catch(Exception ignored){}
        scanInstalled();publish(engine?"Motor instalado":"Todavía no instalado");
        if(refresh||!cache.isFile())fetchCatalog(catalogUrl());
    });}
    void refresh(String url){job("Actualizando catálogo…",()->{safeUrl(url);fetchCatalog(url);});}
    private void fetchCatalog(String address) throws Exception {
        ensureDirs();HttpURLConnection connection=connect(safeUrl(address));String json;
        try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){checkCanceled();if(out.size()+n>2*1024*1024)throw new IOException("Catálogo demasiado grande");out.write(buf,0,n);}json=out.toString("UTF-8");
        }finally{connection.disconnect();}
        List<Game> parsed=parseCatalog(json,address);File temp=new File(root,"catalog.json.part");try(FileOutputStream out=new FileOutputStream(temp)){out.write(json.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}commit(temp,cache);
        context.getSharedPreferences("arcade",0).edit().putString("catalog_url",address).apply();games=parsed;scanInstalled();publish("Catálogo actualizado · "+games.size()+" juegos");
    }
    void installEngine(){if(!supported()){publish("Arcade necesita Android 8 o posterior y una arquitectura compatible");return;}job("Descargando motor Arcade…",()->{
        ensureDirs();File target=core();target.getParentFile().mkdirs();int index=Arrays.asList(ABIS).indexOf(abi());
        download(CORE_BASE+abi()+"/libfbneo.so",target,CORE_SIZES[index],CORE_BLOBS[index],true);
        engine=true;publish("Motor instalado · Elegí qué juegos instalar");
    });}
    void install(Game game){if(!engine){publish("Primero descargá el motor Arcade");return;}job("Descargando "+game.name+"…",()->{ensureDirs();download(game.url,rom(game.filename),game.size,game.sha256,false);scanInstalled();publish("Instalado: "+game.name);});}
    void importRom(android.net.Uri uri){job("Importando ROM…",()->{
        String filename="";try(android.database.Cursor c=context.getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())filename=c.getString(0);}
        importFile(filename,uri);
    });}
    private void importFile(String filename,android.net.Uri uri) throws Exception {ensureDirs();File target=rom(filename),temp=new File(roms,filename+".part");
        try(InputStream in=context.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(temp)){
            if(in==null)throw new IOException("No se pudo abrir la ROM");byte[] b=new byte[32768];int n;long total=0;while((n=in.read(b))!=-1){checkCanceled();total+=n;if(total>256L*1024*1024)throw new IOException("ROM demasiado grande");out.write(b,0,n);}out.getFD().sync();validateZip(temp);commit(temp,target);
        }finally{temp.delete();}scanInstalled();publish("ROM importada: "+filename);
    }
    void remove(Game g){job("Eliminando juego…",()->{File f=rom(g.filename);if(f.exists()&&!f.delete())throw new IOException("No se pudo eliminar");scanInstalled();publish("Juego eliminado");});}
    void uninstallEngine(){job("Eliminando motor…",()->{if(core().exists()&&!core().delete())throw new IOException("No se pudo eliminar el motor");engine=false;publish("Motor eliminado. Tus juegos se conservan.");});}
    void cancel(){canceled=true;publish("Cancelando descarga…");}
    private synchronized void job(String label,Job task){if(busy)return;busy=true;canceled=false;percent=-1;publish(label);worker.execute(()->{try{task.run();}catch(Exception e){publish(canceled?"Descarga cancelada":message(e));}finally{busy=false;percent=-1;notifyChanged();}});}
    private void checkCanceled() throws IOException {if(canceled||Thread.currentThread().isInterrupted())throw new IOException("Cancelado");}
    private void ensureDirs() throws IOException {if(!roms.isDirectory()&&!roms.mkdirs())throw new IOException("No se pudo crear el directorio Arcade");}
    static Game importedGame(String filename,long size){
        if("md_ppersia.zip".equals(filename))
            return new Game(filename,"Prince of Persia","Sega Mega Drive",
                "Edición europea de 1993. ROM importada.","",size,"");
        return new Game(filename,filename.replace(".zip",""),"FBNeo",
            "ROM importada","",size,"");
    }
    private void scanInstalled(){
        Map<String,Game> byName=new HashMap<>();
        try{for(Game g:SharedArcadeCatalog.cached(context))byName.put(g.filename,g);}catch(Exception ignored){}
        for(Game g:games)byName.put(g.filename,g);
        List<Game> out=new ArrayList<>();
        File[] files=roms.listFiles();
        if(files!=null)for(File f:files){
            if(!f.isFile()||!f.getName().endsWith(".zip"))continue;
            Game g=byName.get(f.getName());
            out.add(g!=null?g:importedGame(f.getName(),f.length()));
        }
        out.sort(Comparator.comparing(g->g.name,String.CASE_INSENSITIVE_ORDER));
        installed=Collections.unmodifiableList(out);
    }
    private void download(String address,File target,long expected,String hash,boolean nativeCode) throws Exception {
        long limit=nativeCode?100L*1024*1024:256L*1024*1024;if(target.getParentFile().getUsableSpace()<Math.max(expected,1024*1024)+8*1024*1024)throw new IOException("No hay espacio suficiente");
        File temp=new File(target.getParentFile(),target.getName()+".part");temp.delete();HttpURLConnection connection=connect(safeUrl(address));
        try(InputStream in=connection.getInputStream();FileOutputStream out=new FileOutputStream(temp)){
            // Keep downloaded native code read-only while bytes are streamed through the already-open descriptor.
            if(nativeCode&&!temp.setReadOnly())throw new IOException("No se pudo proteger el motor");
            long length=connection.getContentLengthLong();if(length>limit||expected>0&&length>0&&length!=expected)throw new IOException("La descarga no coincide con el archivo esperado");
            MessageDigest digest=MessageDigest.getInstance(nativeCode?"SHA-1":"SHA-256");if(nativeCode)digest.update(("blob "+expected+"\0").getBytes(StandardCharsets.UTF_8));
            byte[] bytes=new byte[32768];long received=0;int n;while((n=in.read(bytes))!=-1){checkCanceled();received+=n;if(received>limit||expected>0&&received>expected)throw new IOException("Descarga demasiado grande");out.write(bytes,0,n);digest.update(bytes,0,n);long now=android.os.SystemClock.uptimeMillis();if(now-lastProgress>250){lastProgress=now;percent=(expected>0||length>0)?(int)(received*100/(expected>0?expected:length)):-1;notifyChanged();}}
            out.getFD().sync();if(received==0||expected>0&&received!=expected)throw new IOException("Descarga incompleta");if(!hash.isEmpty()&&!hex(digest.digest()).equalsIgnoreCase(hash))throw new IOException("La descarga no coincide con la versión verificada");
            if(nativeCode)validateElf(temp,abi());else validateZip(temp);checkCanceled();commit(temp,target);
        }finally{connection.disconnect();temp.delete();}
    }
    static HttpURLConnection connect(URL url) throws IOException {
        for(int redirects=0;redirects<=5;redirects++){
            HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","MOAI-Lite-Deluxe/Arcade");c.setRequestProperty("Accept-Encoding","identity");int code=c.getResponseCode();
            if(code>=300&&code<400){String location=c.getHeaderField("Location");c.disconnect();if(location==null)throw new IOException("Redirección inválida");url=safeUrl(new URL(url,location).toString());continue;}
            if(code!=200){c.disconnect();throw new IOException("HTTP "+code+" al descargar");}return c;
        }throw new IOException("Demasiadas redirecciones");
    }
    static void validateElf(File f,String abi) throws IOException {byte[] h=new byte[20];try(FileInputStream in=new FileInputStream(f)){if(in.read(h)!=20||h[0]!=127||h[1]!='E'||h[2]!='L'||h[3]!='F'||h[5]!=1)throw new IOException("El motor no es una biblioteca válida");}int machine=(h[18]&255)|((h[19]&255)<<8);int expected=abi.equals("arm64-v8a")?183:abi.equals("armeabi-v7a")?40:62;int cls=abi.equals("armeabi-v7a")?1:2;if(machine!=expected||h[4]!=cls)throw new IOException("Motor incompatible con este dispositivo");}
    static void validateZip(File f) throws IOException {try(ZipFile z=new ZipFile(f)){if(z.size()==0||z.size()>4096)throw new IOException("ROM ZIP inválida");}}
    static void commit(File temp,File target) throws IOException {if(!temp.renameTo(target))throw new IOException("No se pudo completar la instalación");}
    private long coreSize(){String a=abi();int i=Arrays.asList(ABIS).indexOf(a);return i<0?-1:CORE_SIZES[i];}
    private static String readSmall(File file) throws IOException {if(file.length()>2*1024*1024)throw new IOException("Catálogo demasiado grande");try(InputStream in=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
    static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    static String message(Throwable e){String s=e.getMessage();return s==null?e.getClass().getSimpleName():s;}
    private void publish(String label){status=label;notifyChanged();}
    private void notifyChanged(){main.post(()->{Listener l=listener;if(l!=null)l.changed();});}
}
