package com.infomak.moailite;

import android.content.Context;
import com.flycast.emulator.MoaiFlycastRuntime;
import java.io.*;
import java.net.URL;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;

final class MoaiFlycastCoreInstaller {
    private static final String URL_CORE="https://github.com/Ferdinando789/MOAI-Flycast-Catalogo/releases/download/flycast-vulkan-arm32-r1/flycast_core_arm32.apk";
    interface Callback { void status(String text); }
    static boolean isInstalled(Context c) { return MoaiFlycastRuntime.present(c.getNoBackupFilesDir()); }
    static String install(Context c,Callback progress) throws IOException {
        MoaiFlycastRuntime.ensure(c.getNoBackupFilesDir(),file->download(file,progress));
        return "Flycast está listo. Se conserva al actualizar MOAI GAMER.";
    }
    static String uninstall(Context c) throws IOException {
        MoaiFlycastRuntime.remove(c.getNoBackupFilesDir());
        return "Núcleo eliminado. Se conservaron los juegos y las partidas.";
    }
    private static void download(File file,Callback progress) throws IOException {
        URL url=new URL(URL_CORE);
        for(int redirects=0;redirects<6;redirects++) {
            if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null||url.getPort()!=-1&&url.getPort()!=443||
                !Arrays.asList("github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(url.getHost()))
                throw new IOException("Origen de Flycast no permitido");
            HttpsURLConnection conn=(HttpsURLConnection)url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);conn.setReadTimeout(45000);
            try {
                int code=conn.getResponseCode();
                if(code>=300&&code<400&&conn.getHeaderField("Location")!=null) {
                    url=new URL(url,conn.getHeaderField("Location"));continue;
                }
                if(code!=200) throw new IOException("GitHub no respondió correctamente ("+code+")");
                try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(file)) {
                    byte[] buf=new byte[65536];long total=0,last=-1;
                    for(int n;(n=in.read(buf))!=-1;) {
                        total+=n;
                        if(total>MoaiFlycastRuntime.SIZE) throw new IOException("Tamaño de descarga inválido");
                        out.write(buf,0,n);
                        long percent=100*total/MoaiFlycastRuntime.SIZE;
                        if(percent!=last) {progress.status("Descargando Flycast · "+percent+" %");last=percent;}
                    }
                }
                progress.status("Verificando y preparando Flycast…");return;
            } finally { conn.disconnect(); }
        }
        throw new IOException("Demasiadas redirecciones de GitHub");
    }
}
