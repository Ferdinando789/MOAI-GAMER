package com.flycast.emulator;

import android.content.Context;
import java.io.*;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Private, persistent native code. The engine revision is independent of versionCode. */
public final class MoaiFlycastRuntime {
    private static final String REVISION = "flycast-vulkan-arm32-r1";
    private static final String[] NAMES = {"libswappy.so", "libflycast.so"};
    private static final long[] LENGTHS = {416632,120305756};
    private static final String[] HASHES = {
        "fb56220098683101c5e63d179acea2d0a49312317c1323f5d1a6a0410b50cfb1",
        "a7a538970c48c2e3005635f2ba968d30a2192782186c1505b548af022418aa14"
    };
    private static final String ARCHIVE = "9080fb182d2e23a895bdf0e8d1d565b5f98d7f01eb4620490c6ebc421239c522";
    public static final long SIZE = 39477743;
    public interface Fetch { void download(File destination) throws IOException; }
    private static boolean loaded;
    private MoaiFlycastRuntime() {}

    private static File dir(File root) { return new File(root, REVISION); }
    public static boolean present(File root) {
        for (int i=0;i<NAMES.length;i++)
            if (new File(dir(root),NAMES[i]).length()!=LENGTHS[i]) return false;
        return true;
    }
    private static boolean matches(File file,String expected) throws IOException {
        MessageDigest md;
        try { md=MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
        try(InputStream in=new FileInputStream(file)) {
            byte[] buf=new byte[131072];
            for(int n;(n=in.read(buf))!=-1;) md.update(buf,0,n);
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:md.digest()) hex.append(Integer.toHexString(256+(b&255)).substring(1));
        return expected.equals(hex.toString());
    }
    public static boolean valid(File root) throws IOException {
        if (!present(root)) return false;
        for(int i=0;i<NAMES.length;i++)
            if (!matches(new File(dir(root),NAMES[i]),HASHES[i])) return false;
        return true;
    }
    private static void clear(File folder) throws IOException {
        if (!folder.exists()) return;
        for(String name:NAMES) {
            File file=new File(folder,name);
            if(file.exists()&&!file.delete()) throw new IOException("No se pudo quitar el núcleo");
        }
        if(!folder.delete()) throw new IOException("No se pudo quitar la carpeta del núcleo");
    }
    public static synchronized void remove(File root) throws IOException { clear(dir(root)); }

    public static synchronized void ensure(File root, Fetch fetch) throws IOException {
        if(valid(root)) return;
        File stage=new File(root,REVISION+".stage"), zip=new File(root,REVISION+".part");
        clear(stage);
        if(zip.exists()&&!zip.delete()) throw new IOException("No se pudo limpiar la descarga");
        if(root.getUsableSpace()<175000000L) throw new IOException("Liberá 175 MB para preparar Flycast");
        if(!stage.mkdir()) throw new IOException("No se pudo crear la carpeta temporal");
        try {
            fetch.download(zip);
            if(zip.length()!=SIZE || !matches(zip,ARCHIVE)) throw new IOException("Descarga incompleta o modificada");
            try(ZipFile z=new ZipFile(zip)) {
                for(int i=0;i<NAMES.length;i++) {
                    ZipEntry entry=z.getEntry("lib/armeabi-v7a/"+NAMES[i]);
                    if(entry==null||entry.getSize()!=LENGTHS[i]) throw new IOException("Núcleo incompatible");
                    File dest=new File(stage,NAMES[i]);
                    try(InputStream in=z.getInputStream(entry);FileOutputStream out=new FileOutputStream(dest)) {
                        if(!dest.setReadOnly()) throw new IOException("No se pudo proteger el núcleo");
                        byte[] buf=new byte[131072];
                        for(int n;(n=in.read(buf))!=-1;) out.write(buf,0,n);
                        out.getFD().sync();
                    }
                    if(!matches(dest,HASHES[i])) throw new IOException("Biblioteca alterada");
                }
            }
            clear(dir(root));
            if(!stage.renameTo(dir(root))) throw new IOException("No se pudo guardar el núcleo");
        } finally { zip.delete(); clear(stage); }
    }
    public static synchronized void load(Context context) {
        if(loaded) return;
        File root=context.getNoBackupFilesDir();
        try {
            if(!valid(root)) throw new IOException("Repará Flycast desde Núcleo");
        } catch(IOException e) { throw new IllegalStateException(e.getMessage(),e); }
        for(String name:NAMES) System.load(new File(dir(root),name).getAbsolutePath());
        loaded=true;
    }
}
