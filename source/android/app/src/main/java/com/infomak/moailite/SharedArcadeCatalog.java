package com.infomak.moailite;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Public, bounded catalogue; independent cache leaves the existing catalogue untouched. */
final class SharedArcadeCatalog {
    static final String ROOT="https://raw.githubusercontent.com/Ferdinando789/MOAI-Arcade-Catalogo/main/";
    static final String URL=ROOT+"manifest.json";
    private static final int MAX=2*1024*1024;
    static AtomicFile cache(Context c){return new AtomicFile(new File(c.getFilesDir(),"arcade/shared-catalog.json"));}
    static List<ArcadeStore.Game> parse(String json) throws Exception {
        List<ArcadeStore.Game> games=ArcadeStore.parseCatalog(json,URL);
        for(ArcadeStore.Game g:games){
            if(g.size<=0||g.sha256.isEmpty())throw new IOException("El juego necesita tamaño y SHA-256");
            if(!g.url.equals(ROOT+"roms/"+g.filename))throw new IOException("El juego debe estar en el repositorio del catálogo compartido");
        }
        return games;
    }
    static synchronized List<ArcadeStore.Game> cached(Context context) throws Exception {
        try(InputStream in=cache(context).openRead()){return parse(read(in));}
    }
    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){checkCanceled();if(out.size()+n>MAX)throw new IOException("Catálogo demasiado grande");out.write(b,0,n);}return out.toString("UTF-8");
    }
    static List<ArcadeStore.Game> refresh(Context context) throws Exception {
        HttpURLConnection connection=ArcadeStore.connect(ArcadeStore.safeUrl(URL));String json;
        try(InputStream in=connection.getInputStream()){json=read(in);}finally{connection.disconnect();}
        List<ArcadeStore.Game> result=parse(json);checkCanceled();
        synchronized(SharedArcadeCatalog.class){
        AtomicFile file=cache(context);FileOutputStream out=null;
        try{out=file.startWrite();out.write(json.getBytes(StandardCharsets.UTF_8));checkCanceled();file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);throw e;}
        }
        return result;
    }
    private static void checkCanceled() throws IOException {if(Thread.currentThread().isInterrupted())throw new IOException("Cancelado");}
}
