package com.infomak.moailite;

import android.os.Build;
import org.json.JSONObject;
import java.io.IOException;

/** Public APK channel; no account, password, source archive or signing key is downloaded. */
final class AppRelease {
    static final String ROOT="https://raw.githubusercontent.com/Ferdinando789/MOAI-Arcade-Catalogo/main/updates/";
    static final String CHANNEL=ROOT+"latest.json";
    static final long MAX_APK=80L*1024*1024;
    final int code,minSdk;
    final String version,url,sha256;
    final long size;
    final JSONObject json;
    AppRelease(JSONObject j) throws Exception {
        if(j.getInt("schemaVersion")!=1||!"com.infomak.moailite".equals(j.getString("applicationId")))throw new IOException("Canal de actualización incompatible");
        code=j.getInt("versionCode");version=j.getString("versionName");minSdk=j.getInt("minSdk");size=j.getLong("sizeBytes");sha256=j.getString("sha256");url=j.getString("url");
        if(code<=0||minSdk<24||size<=0||size>MAX_APK||!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")||!sha256.matches("[0-9a-f]{64}")||!url.equals(ROOT+"MOAI-Lite-Deluxe-v"+version+".apk"))throw new IOException("Datos de actualización inválidos");
        json=new JSONObject(j.toString());
    }
    boolean newerThan(long installed){return code>installed;}
    boolean compatible(){return minSdk<=Build.VERSION.SDK_INT;}
}
