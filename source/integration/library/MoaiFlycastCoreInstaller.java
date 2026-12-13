package com.infomak.moailite;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Optional ARM32 Flycast engine installed as an Android split of MOAI itself.
 * This deliberately NEVER loads executables from writable app storage.
 * Android installs verified APK binaries into its managed native library path.
 *
 * The split must match installed MOAI's package, versionCode and signature.
 * PackageInstaller verifies package identity and signature at commit time.
 */
public final class MoaiFlycastCoreInstaller {
    public static final String SPLIT_NAME = "flycast_core";
    public static final String ABI = "armeabi-v7a";
    public static final String MANIFEST_URL =
        "https://raw.githubusercontent.com/Ferdinando789/MOAI-Flycast-Catalogo/main/modules/flycast-vulkan-arm32-v82.json";
    private static final long MAX_BYTES = 220L * 1024 * 1024;
    private static final AtomicBoolean busy = new AtomicBoolean(false);
    

    public interface Callback {
        void status(String message);
    }

    private MoaiFlycastCoreInstaller() {}

    public static boolean isSupported32BitRuntime() {
        // Do NOT accept a 64-bit-only system: this core contains ARM32 code.
        for (String abi : Build.SUPPORTED_ABIS)
            if (ABI.equals(abi)) return true;
        return false;
    }

    public static boolean bundled(Context context) {
        try (java.util.zip.ZipFile apk = new java.util.zip.ZipFile(context.getApplicationInfo().sourceDir)) {
            return apk.getEntry("lib/" + ABI + "/libflycast.so") != null;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    public static boolean isInstalled(Context context) {
        if (bundled(context)) return true;
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (info.splitNames != null)
                for (String split : info.splitNames)
                    if (SPLIT_NAME.equals(split)) return true;
        } catch (PackageManager.NameNotFoundException ignored) {}
        return false;
    }

    public static void install(Activity activity, Callback feedback) {
        if (!isSupported32BitRuntime()) {
            feedback.status("Android no anuncia soporte armeabi-v7a (32 bits).");
            return;
        }
        if (isInstalled(activity)) {
            feedback.status("El núcleo Flycast ARM32 ya está instalado.");
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !activity.getPackageManager().canRequestPackageInstalls()) {
            feedback.status("Autorizá «Instalar aplicaciones desconocidas» para MOAI y volvé a instalar el núcleo.");
            Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + activity.getPackageName()));
            try { activity.startActivity(settings); }
            catch (RuntimeException error) { feedback.status("Habilitá instalación de apps en Ajustes > Aplicaciones."); }
            return;
        }
        if (!busy.compareAndSet(false, true)) {
            feedback.status("Ya hay una descarga o instalación en curso.");
            return;
        }
        feedback.status("Consultando versión ARM32 publicada...");
        new Thread(() -> {
            try {
                JSONObject info = readMetadata();
                String download = info.getString("download_url");
                String expected = info.getString("sha256").toLowerCase(Locale.ROOT);
                long size = info.getLong("size");
                int versionCode = info.getInt("versionCode");
                if (info.getInt("schema") != 1 ||
                    !ABI.equals(info.getString("abi")) ||
                    !SPLIT_NAME.equals(info.getString("split")) ||
                    !activity.getPackageName().equals(info.getString("package")) ||
                    versionCode != appVersionCode(activity) ||
                    !expected.matches("[a-f0-9]{64}") ||
                    size <= 0 || size > MAX_BYTES ||
                    !isTrustedDownloadUrl(download))
                    throw new IllegalStateException("El módulo publicado no coincide con esta versión de MOAI.");

                show(activity, feedback, "Descargando módulo Flycast ARM32...");
                File apk = new File(activity.getCacheDir(), "moai-flycast-core-arm32.apk");
                String actual = downloadAndHash(download, apk, size, activity, feedback);
                if (!expected.equals(actual)) {
                    apk.delete();
                    throw new SecurityException("SHA-256 incorrecto: no se instalará el módulo.");
                }
                show(activity, feedback, "Descarga verificada. Android solicitará confirmar la instalación.");
                commitInstall(activity, apk);
            } catch (Exception error) {
                show(activity, feedback, "No se instaló Flycast: " + error.getMessage());
            } finally {
                busy.set(false);
            }
        }, "MOAI-Flycast-Download").start();
    }

    public static void uninstall(Activity activity, Callback feedback) {
        if (!isInstalled(activity)) {
            feedback.status("No hay ningún núcleo Flycast que desinstalar.");
            return;
        }
        if (!busy.compareAndSet(false, true)) {
            feedback.status("Ya hay otra operación en curso.");
            return;
        }
        try {
            PackageInstaller installer = activity.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_INHERIT_EXISTING);
            params.setAppPackageName(activity.getPackageName());
            int id = installer.createSession(params);
            try (PackageInstaller.Session session = installer.openSession(id)) {
                session.removeSplit(SPLIT_NAME);
                session.commit(statusSender(activity, id));
            }
            feedback.status("Android solicitará confirmar la eliminación del núcleo.");
        } catch (Exception error) {
            feedback.status("No se pudo desinstalar Flycast: " + error.getMessage());
        } finally {
            busy.set(false);
        }
    }

    private static JSONObject readMetadata() throws Exception {
        HttpURLConnection conn = (HttpURLConnection)new URL(MANIFEST_URL).openConnection();
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(18000);
        try {
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK)
                throw new IllegalStateException("El servidor de módulos todavía no publicó Flycast ARM32 (HTTP " + conn.getResponseCode() + ").");
            if (conn.getContentLengthLong() > 16 * 1024)
                throw new IllegalStateException("Metadatos demasiado grandes.");
            try (InputStream input = conn.getInputStream()) {
                byte[] buf = new byte[16 * 1024 + 1];
                int n = 0, k;
                while (n < buf.length && (k = input.read(buf, n, buf.length - n)) > 0) n += k;
                if (n > 16 * 1024)
                    throw new IllegalStateException("Metadatos demasiado grandes.");
                return new JSONObject(new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8));
            }
        } finally { conn.disconnect(); }
    }

    private static boolean isTrustedDownloadUrl(String address) {
        try {
            URL u = new URL(address);
            if (!"https".equalsIgnoreCase(u.getProtocol()) || u.getUserInfo() != null)
                return false;
            return "github.com".equalsIgnoreCase(u.getHost()) &&
                   u.getPath().startsWith("/Ferdinando789/MOAI-Flycast-Catalogo/releases/download/");
        } catch (Exception e) { return false; }
    }

    private static String downloadAndHash(String url, File destination, long size,
                                          Activity activity, Callback feedback) throws Exception {
        HttpURLConnection conn = (HttpURLConnection)new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        try {
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK)
                throw new IllegalStateException("No se pudo descargar núcleo (HTTP " + conn.getResponseCode() + ").");
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            long count = 0, lastProgress = 0;
            try (InputStream in = new BufferedInputStream(conn.getInputStream());
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(destination))) {
                byte[] block = new byte[64 * 1024];
                int n;
                while ((n = in.read(block)) != -1) {
                    count += n;
                    if (count > MAX_BYTES || count > size)
                        throw new IllegalStateException("La descarga superó el tamaño declarado.");
                    out.write(block, 0, n);
                    sha.update(block, 0, n);
                    if (count - lastProgress >= 4 * 1024 * 1024) {
                        lastProgress = count;
                        show(activity, feedback, "Flycast: " + (count * 100 / size) + "% descargado");
                    }
                }
            }
            if (count != size)
                throw new IllegalStateException("La descarga quedó incompleta.");
            StringBuilder hash = new StringBuilder();
            for (byte b : sha.digest()) hash.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return hash.toString();
        } finally { conn.disconnect(); }
    }

    private static void commitInstall(Activity activity, File apk) throws Exception {
        PackageInstaller installer = activity.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
            new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_INHERIT_EXISTING);
        params.setAppPackageName(activity.getPackageName());
        params.setSize(apk.length());
        // API 34 supports adding native-only splits without killing the host.
        if (Build.VERSION.SDK_INT >= 34) params.setDontKillApp(true);
        int id = installer.createSession(params);
        boolean committed = false;
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (InputStream in = new BufferedInputStream(new FileInputStream(apk));
                 OutputStream out = session.openWrite("flycast_core.apk", 0, apk.length())) {
                byte[] bytes = new byte[64 * 1024];
                int len;
                while ((len = in.read(bytes)) != -1) out.write(bytes, 0, len);
                session.fsync(out);
            }
            // Android requires all split-APK output streams closed before commit.
            session.commit(statusSender(activity, id));
            committed = true;
        } finally {
            if (!committed) installer.abandonSession(id);
        }
    }

    private static android.content.IntentSender statusSender(Activity activity, int sessionId) {
        Intent intent = new Intent(activity, MoaiFlycastInstallReceiver.class);
        intent.setAction("com.infomak.moailite.FLYCAST_CORE_INSTALL_RESULT");
        intent.putExtra("session", sessionId);
        PendingIntent pi = PendingIntent.getBroadcast(activity, sessionId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        return pi.getIntentSender();
    }

    private static int appVersionCode(Context context) throws Exception {
        PackageInfo pkg = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
        return Build.VERSION.SDK_INT >= 28 ? (int)pkg.getLongVersionCode() : pkg.versionCode;
    }

    private static void show(Activity activity, Callback feedback, String text) {
        activity.runOnUiThread(() -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) feedback.status(text);
        });
    }
}

