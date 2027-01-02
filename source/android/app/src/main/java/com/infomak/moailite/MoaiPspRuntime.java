package com.infomak.moailite;

import android.content.Context;
import android.os.Build;
import android.os.Process;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.net.ssl.HttpsURLConnection;

/** On-demand PPSSPP assets and JNI library. The revision is independent of MOAI updates. */
final class MoaiPspRuntime {
    private static final String REVISION = "ppsspp-1.19.3-r1";
    private static final String ARCHIVE = "PPSSPP-v1.19.3.apk";
    private static final String LIBRARY = "libppsspp_jni.so";
    private static final String URL = "https://github.com/Ferdinando789/MOAI-GAMER/releases/download/"
            + REVISION + "/" + ARCHIVE;
    private static final long ARCHIVE_SIZE = 40_621_046;
    private static final String ARCHIVE_HASH = "d5b67a078587b96404f346b4b233c69f1f44016fd78943c6b59eb6ac4cf31f95";

    private MoaiPspRuntime() {}

    private static File directory(Context context) {
        return new File(context.getNoBackupFilesDir(), REVISION);
    }

    private static String abi() throws IOException {
        String[] abis = Process.is64Bit() ? Build.SUPPORTED_64_BIT_ABIS : Build.SUPPORTED_32_BIT_ABIS;
        for (String abi : abis) {
            if ("arm64-v8a".equals(abi) || "armeabi-v7a".equals(abi) || "x86_64".equals(abi)) return abi;
        }
        throw new IOException("Arquitectura de PPSSPP no compatible");
    }

    private static long librarySize() throws IOException {
        switch (abi()) {
            case "armeabi-v7a": return 19_099_600;
            case "arm64-v8a": return 23_679_080;
            case "x86_64": return 26_261_912;
            default: throw new IOException("Arquitectura de PPSSPP no compatible");
        }
    }

    private static String libraryHash() throws IOException {
        switch (abi()) {
            case "armeabi-v7a": return "f9a18da4f336e95248faab5d96599051c60290ced1aecec33791d56216b1b277";
            case "arm64-v8a": return "1ac654678e38ecad8a959ce95543c764178a81766bffe6f0bf1aef1e14901596";
            case "x86_64": return "1ffd57212ad10879d60a76a79beea5e64b2357af3efd030235341ebb1bd3a38a";
            default: throw new IOException("Arquitectura de PPSSPP no compatible");
        }
    }

    private static boolean matches(File file, long size, String expected) throws IOException {
        if (!file.isFile() || file.length() != size) return false;
        MessageDigest hash;
        try {
            hash = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) != -1;) hash.update(buffer, 0, n);
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte b : hash.digest()) {
            hex.append(Character.forDigit((b & 0xff) >>> 4, 16));
            hex.append(Character.forDigit(b & 0xf, 16));
        }
        return expected.contentEquals(hex);
    }

    static boolean enabled(Context context) {
        return context.getSharedPreferences("ppsspp", Context.MODE_PRIVATE).getBoolean("core_enabled", true);
    }

    static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences("ppsspp", Context.MODE_PRIVATE).edit().putBoolean("core_enabled", enabled).apply();
    }

    private static File stagingDirectory(Context context) {
        return new File(context.getNoBackupFilesDir(), REVISION + ".stage");
    }

    static boolean hasFiles(Context context) {
        return directory(context).exists() || stagingDirectory(context).exists();
    }

    static synchronized void uninstall(Context context) throws IOException {
        remove(stagingDirectory(context));
        remove(directory(context));
    }

    static synchronized boolean ready(Context context) throws IOException {
        File installed = directory(context);
        return matches(new File(installed, ARCHIVE), ARCHIVE_SIZE, ARCHIVE_HASH)
                && matches(new File(installed, LIBRARY), librarySize(), libraryHash());
    }

    static synchronized void prepare(Context context, IntConsumer progress) throws IOException {
        if (ready(context)) return;
        String abi = abi();
        long librarySize = librarySize();
        File root = context.getNoBackupFilesDir();
        if (root.getUsableSpace() < ARCHIVE_SIZE + librarySize + 4_000_000) {
            throw new IOException("Liberá al menos 75 MB para preparar PPSSPP");
        }
        File staging = stagingDirectory(context);
        remove(staging);
        if (!staging.mkdir()) throw new IOException("No se pudo preparar la carpeta de PPSSPP");
        try {
            File archive = new File(staging, ARCHIVE);
            download(archive, progress);
            if (!matches(archive, ARCHIVE_SIZE, ARCHIVE_HASH)) throw new IOException("Descarga de PPSSPP alterada o incompleta");
            File library = new File(staging, LIBRARY);
            try (ZipFile zip = new ZipFile(archive)) {
                ZipEntry entry = zip.getEntry("lib/" + abi + "/" + LIBRARY);
                if (entry == null || entry.getSize() != librarySize) throw new IOException("El motor no corresponde a esta edición de MOAI");
                try (InputStream in = zip.getInputStream(entry)) {
                    write(in, library, librarySize, ignored -> {});
                }
            }
            if (!matches(library, librarySize, libraryHash())) throw new IOException("No se pudo verificar la biblioteca de PPSSPP");
            File installed = directory(context);
            remove(installed);
            if (!staging.renameTo(installed)) throw new IOException("No se pudo guardar el motor de PPSSPP");
        } finally {
            remove(staging);
        }
    }

    private static void remove(File directory) throws IOException {
        if (!directory.exists()) return;
        for (String name : new String[]{ARCHIVE, LIBRARY}) {
            File entry = new File(directory, name);
            if (entry.exists() && !entry.delete()) throw new IOException("No se pudo quitar un archivo del núcleo de PPSSPP");
        }
        if (!directory.delete()) throw new IOException("No se pudo limpiar la carpeta de PPSSPP");
    }

    private static void download(File destination, IntConsumer progress) throws IOException {
        URL source = new URL(URL);
        for (int attempt = 0; attempt < 6; attempt++) {
            if (!"https".equals(source.getProtocol()) || source.getUserInfo() != null
                    || (source.getPort() != -1 && source.getPort() != 443)
                    || !Arrays.asList("github.com", "release-assets.githubusercontent.com",
                            "objects.githubusercontent.com").contains(source.getHost())) {
                throw new IOException("Origen de PPSSPP no permitido");
            }
            HttpsURLConnection connection = (HttpsURLConnection) source.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(35_000);
            try {
                int status = connection.getResponseCode();
                String redirect = connection.getHeaderField("Location");
                if (status >= 300 && status < 400 && redirect != null) {
                    source = new URL(source, redirect);
                    continue;
                }
                if (status != 200) throw new IOException("GitHub respondió HTTP " + status);
                try (InputStream in = connection.getInputStream()) {
                    write(in, destination, ARCHIVE_SIZE, progress);
                }
                return;
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("Demasiadas redirecciones al descargar PPSSPP");
    }

    private static void write(InputStream in, File destination, long size, IntConsumer progress) throws IOException {
        try (FileOutputStream out = new FileOutputStream(destination)) {
            if (!destination.setReadOnly()) throw new IOException("No se pudo proteger el archivo de PPSSPP");
            byte[] buffer = new byte[64 * 1024];
            long total = 0;
            int previous = -1;
            for (int n; (n = in.read(buffer)) != -1;) {
                if (Thread.currentThread().isInterrupted()) throw new IOException("Descarga cancelada");
                total += n;
                if (total > size) throw new IOException("Archivo de PPSSPP más grande de lo esperado");
                out.write(buffer, 0, n);
                int percent = (int) (total * 100 / size);
                if (percent != previous) progress.accept(percent);
                previous = percent;
            }
            if (total != size) throw new IOException("El archivo de PPSSPP llegó incompleto");
            out.getFD().sync();
        }
    }
}
