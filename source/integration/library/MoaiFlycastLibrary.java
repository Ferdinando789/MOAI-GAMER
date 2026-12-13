package com.infomak.moailite;

import android.content.Context;
import android.os.Environment;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Local library and verified public GitHub downloads; no emulation frontend. */
public final class MoaiFlycastLibrary {
    public static final String CATALOG = "https://raw.githubusercontent.com/Ferdinando789/MOAI-Flycast-Catalogo/main/manifest.json";
    private static final long MAX_GAME = 12L * 1024 * 1024 * 1024;
    private static final AtomicBoolean downloading = new AtomicBoolean();
    private static volatile boolean cancelDownload;
    public interface Progress { void status(String text); }
    public static final class Game {
        public final String title, system;
        public final File file;
        Game(String title, String system, File file) { this.title=title; this.system=system; this.file=file; }
    }
    public static File root(Context context) {
        File parent=context.getExternalFilesDir(null);
        if (parent==null) parent=context.getFilesDir();
        return new File(parent,"flycast-games");
    }
    private static File index(Context c) { return new File(c.getFilesDir(),"flycast-library.json"); }
    private static File cache(Context c) { return new File(c.getFilesDir(),"flycast-catalog.json"); }
    public static boolean isDownloading() { return downloading.get(); }
    public static void cancel() { cancelDownload=true; }

    public static List<Game> installed(Context c) throws Exception {
        Map<String,Game> games=new LinkedHashMap<>();
        File[] folders=root(c).listFiles(File::isDirectory);
        if (folders!=null) for(File folder:folders) {
            File meta=new File(folder,"moai-game.json");
            if(!meta.isFile()) continue;
            try {
                JSONObject o=new JSONObject(readFile(meta,1024*1024));
                File entry=safeChild(folder,o.getString("entry"));
                if(entry.isFile()&&playable(entry)) games.put(entry.getCanonicalPath(),new Game(o.getString("title"),o.optString("system","Dreamcast"),entry));
            } catch(Exception ignored) { /* Ignore incomplete/externally removed games. */ }
        }
        if(index(c).isFile()) {
            JSONArray a=new JSONArray(readFile(index(c),4*1024*1024));
            for(int i=0;i<a.length();i++) {
                File f=new File(a.getString(i));
                if(f.isFile()&&playable(f)) games.put(f.getCanonicalPath(),new Game(displayName(f),"Local",f));
            }
        }
        List<Game> list=new ArrayList<>(games.values());
        list.sort(Comparator.comparing(g->g.title,String.CASE_INSENSITIVE_ORDER));
        return list;
    }
    public static List<File> storageRoots(Context c) {
        LinkedHashSet<File> roots=new LinkedHashSet<>();
        roots.add(Environment.getExternalStorageDirectory());
        for(File f:c.getExternalFilesDirs(null)) if(f!=null) {
            String path=f.getAbsolutePath();int cut=path.indexOf("/Android/");
            if(cut>0) roots.add(new File(path.substring(0,cut)));
        }
        return new ArrayList<>(roots);
    }
    public static int scan(Context c,List<File> roots,Progress status) throws Exception {
        LinkedHashSet<String> found=new LinkedHashSet<>();
        if(index(c).isFile()) {
            JSONArray a=new JSONArray(readFile(index(c),4*1024*1024));
            for(int i=0;i<a.length();i++) if(new File(a.getString(i)).isFile()&&playable(new File(a.getString(i)))) found.add(a.getString(i));
        }
        HashSet<String> seen=new HashSet<>();int[] directories={0};
        for(File root:roots) scanDir(root,0,found,seen,directories,status);
        JSONArray result=new JSONArray();for(String p:found) result.put(p);
        writeAtomic(index(c),result.toString());
        return found.size();
    }
    private static void scanDir(File dir,int depth,Set<String> found,Set<String> seen,int[] count,Progress status) throws Exception {
        if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Búsqueda cancelada");
        if(depth>12||count[0]>=12000||found.size()>=2000||!dir.isDirectory()||!dir.canRead()) return;
        String path=dir.getCanonicalPath();
        if(!seen.add(path)) return;
        count[0]++;
        if(count[0]%60==1) status.status("Buscando: "+dir.getName()+" · "+found.size()+" juegos");
        File[] files=dir.listFiles();if(files==null) return;
        boolean descriptor=false;
        for(File f:files) if(f.isFile()&&(ends(f,".gdi")||ends(f,".cue"))) descriptor=true;
        for(File f:files) {
            if(f.getName().startsWith(".")) continue;
            if(f.isDirectory()) {
                if(!f.getName().equals("Android")&&!f.getName().equals("LOST.DIR")) scanDir(f,depth+1,found,seen,count,status);
            } else if(playable(f)&&!(descriptor&&ends(f,".bin"))) found.add(f.getCanonicalPath());
        }
    }
    private static boolean ends(File f,String suffix) { return f.getName().toLowerCase(Locale.ROOT).endsWith(suffix); }
    public static boolean playable(File f) {
        if(MoaiFlycastBios.isBios(f))return false;
        String n=f.getName().toLowerCase(Locale.ROOT);
        return n.endsWith(".chd")||n.endsWith(".gdi")||n.endsWith(".cdi")||n.endsWith(".cue")||n.endsWith(".zip")||n.endsWith(".7z")||n.endsWith(".lst");
    }
    private static String displayName(File f) { return f.getName().replaceFirst("\\.[^.]+$",""); }
    public static JSONObject catalog(Context c,boolean refresh) throws Exception {
        File local=cache(c);
        if(!refresh&&local.isFile()) return new JSONObject(readFile(local,2*1024*1024));
        HttpURLConnection conn=connect(CATALOG);
        try(InputStream in=conn.getInputStream()) {
            JSONObject o=new JSONObject(readLimited(in,2*1024*1024));
            if(o.optInt("schemaVersion")!=1||o.optJSONArray("games")==null) throw new IOException("Formato del catálogo no compatible");
            writeAtomic(local,o.toString());return o;
        } finally { conn.disconnect(); }
    }
    public static File downloaded(Context c,JSONObject game) throws Exception {
        File dir=safeChild(root(c),game.getString("id"));
        File meta=new File(dir,"moai-game.json");
        if(!meta.isFile()) return null;
        File entry=safeChild(dir,new JSONObject(readFile(meta,1024*1024)).getString("entry"));
        return entry.isFile()?entry:null;
    }
    public static File download(Context c,JSONObject game,Progress progress) throws Exception {
        if(!downloading.compareAndSet(false,true)) throw new IOException("Ya hay una descarga en curso");
        cancelDownload=false;File staging=null;
        try {
            String id=game.getString("id");
            if(!id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,79}")) throw new IOException("Identificador de juego inválido");
            File root=root(c);if(!root.isDirectory()&&!root.mkdirs()) throw new IOException("No se pudo crear la carpeta de juegos");
            JSONArray files=game.optJSONArray("files");
            if(files==null) {
                files=new JSONArray();JSONObject f=new JSONObject();
                f.put("path",game.getString("file"));f.put("url",game.getString("url"));
                f.put("size",game.getLong("size"));f.put("sha256",game.getString("sha256"));files.put(f);
            }
            if(files.length()==0||files.length()>100) throw new IOException("Cantidad de archivos inválida");
            long total=0;Set<String> paths=new HashSet<>();
            for(int i=0;i<files.length();i++) {
                JSONObject f=files.getJSONObject(i);long size=f.getLong("size");
                if(size<=0||size>MAX_GAME-total) throw new IOException("Tamaño de juego inválido");
                total+=size;
                if(!f.getString("sha256").matches("(?i)[a-f0-9]{64}")) throw new IOException("Falta SHA-256 del juego");
                trusted(f.getString("url"));
                String path=f.getString("path");safeChild(root,path);
                if(!paths.add(path)||path.equals("moai-game.json")) throw new IOException("Nombre de archivo repetido o reservado");
            }
            String entry=game.optString("entry",files.getJSONObject(0).getString("path"));
            if(!paths.contains(entry)||!playable(new File(entry))) throw new IOException("Falta el archivo de inicio del juego");
            if(root.getUsableSpace()<total+64*1024*1024) throw new IOException("No hay espacio suficiente para descargar este juego");
            File destination=safeChild(root,id);
            if(destination.exists()) throw new IOException("El juego ya existe; actualizá la biblioteca");
            staging=new File(root,"."+id+".download");removeTree(staging);if(!staging.mkdirs()) throw new IOException("No se pudo iniciar la descarga");
            long complete=0;
            for(int i=0;i<files.length();i++) {
                JSONObject f=files.getJSONObject(i);File target=safeChild(staging,f.getString("path"));
                if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs()) throw new IOException("No se pudo crear la carpeta del juego");
                HttpURLConnection conn=connect(f.getString("url"));
                long size=f.getLong("size"),count=0,last=0;MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream in=new BufferedInputStream(conn.getInputStream());OutputStream out=new BufferedOutputStream(new FileOutputStream(target))) {
                    byte[] block=new byte[128*1024];int n;
                    while((n=in.read(block))!=-1) {
                        if(cancelDownload) throw new InterruptedIOException("Descarga cancelada");
                        count+=n;if(count>size) throw new IOException("El archivo supera el tamaño publicado");
                        out.write(block,0,n);digest.update(block,0,n);
                        if(count-last>=1024*1024) { last=count;progress.status("Descargando "+game.getString("title")+": "+((complete+count)*100/total)+"%"); }
                    }
                } finally { conn.disconnect(); }
                if(count!=size||!hex(digest.digest()).equalsIgnoreCase(f.getString("sha256"))) throw new IOException("La descarga no pasó la verificación de integridad");
                complete+=size;
            }
            JSONObject meta=new JSONObject();meta.put("entry",entry);meta.put("title",game.getString("title"));meta.put("system",game.optString("system","Dreamcast"));
            writeAtomic(new File(staging,"moai-game.json"),meta.toString());
            if(!staging.renameTo(destination)) throw new IOException("No se pudo guardar el juego descargado");
            staging=null;return safeChild(destination,entry);
        } finally { if(staging!=null) removeTree(staging);downloading.set(false); }
    }
    static File safeChild(File parent,String path) throws IOException {
        if(path.isEmpty()||path.startsWith("/")||path.contains("\\")||path.contains("\u0000")) throw new IOException("Ruta inválida");
        for(String part:path.split("/",-1)) if(part.isEmpty()||part.equals(".")||part.equals("..")) throw new IOException("Ruta inválida");
        File child=new File(parent,path);String root=parent.getCanonicalPath()+File.separator;
        if(!child.getCanonicalPath().startsWith(root)) throw new IOException("Ruta fuera de la carpeta de juegos");
        return child;
    }
    private static void trusted(String address) throws Exception {
        URL u=new URL(address);String path=u.getPath();
        if(!u.getProtocol().equals("https")||u.getUserInfo()!=null||u.getPort()!=-1) throw new IOException("Enlace no permitido");
        boolean raw=u.getHost().equals("raw.githubusercontent.com")&&path.startsWith("/Ferdinando789/MOAI-Flycast-Catalogo/");
        boolean release=u.getHost().equals("github.com")&&path.startsWith("/Ferdinando789/MOAI-Flycast-Catalogo/releases/download/");
        if(!raw&&!release) throw new IOException("El archivo no pertenece al catálogo de MOAI");
    }
    private static HttpURLConnection connect(String address) throws Exception {
        trusted(address);
        HttpURLConnection conn=(HttpURLConnection)new URL(address).openConnection();
        conn.setConnectTimeout(20000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(true);
        if(conn.getResponseCode()!=200) { int code=conn.getResponseCode();conn.disconnect();throw new IOException("GitHub respondió HTTP "+code); }
        return conn;
    }
    private static String readLimited(InputStream in,int max) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] block=new byte[8192];int n;
        while((n=in.read(block))!=-1) { if(out.size()+n>max) throw new IOException("Archivo de catálogo demasiado grande");out.write(block,0,n); }
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
    private static String readFile(File f,int max) throws IOException { try(InputStream in=new FileInputStream(f)) { return readLimited(in,max); } }
    private static void writeAtomic(File file,String text) throws IOException {
        File temp=new File(file.getParentFile(),file.getName()+".tmp");
        try(OutputStream out=new FileOutputStream(temp)) { out.write(text.getBytes(StandardCharsets.UTF_8)); }
        if(!temp.renameTo(file)) throw new IOException("No se pudo guardar la biblioteca");
    }
    private static String hex(byte[] bytes) { StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString(); }
    private static void removeTree(File file) { File[] children=file.listFiles();if(children!=null)for(File child:children)removeTree(child);file.delete(); }
}
