package com.infomak.moailite;

import android.os.Build;
import org.json.JSONObject;
import java.io.IOException;

/** Signed MOAI GAMER release channel, pinned to the project's own public GitHub repo. */
final class AppRelease {
    static final String ROOT="https://raw.githubusercontent.com/Ferdinando789/MOAI-GAMER/main/updates/";
    static final String CHANNEL=ROOT+"latest.json";
    static final String RELEASE_ROOT="https://github.com/Ferdinando789/MOAI-GAMER/releases/download/";
    static final String PACKAGE="com.infomak.moailite.flycastnative";
    static final long MAX_APK=80L*1024*1024;
    final int code,minSdk;
    final String version,url,sha256;
    final long size;
    final JSONObject json;
    AppRelease(JSONObject j) throws Exception {
        if(j.getInt("schemaVersion")!=1||!PACKAGE.equals(j.getString("applicationId")))
            throw new IOException("Canal de actualización incompatible");
        code=j.getInt("versionCode");
        version=j.getString("versionName");
        minSdk=j.getInt("minSdk");
        size=j.getLong("sizeBytes");
        sha256=j.getString("sha256");
        url=j.getString("url");
        String expected=RELEASE_ROOT+"v"+version+"-arm32-test/MOAI-GAMER-v"+version+"-FULL.apk";
        if(code<=0||minSdk<24||size<=0||size>MAX_APK||
            !version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")||
            !sha256.matches("[0-9a-f]{64}")||!url.equals(expected))
            throw new IOException("Datos de actualización inválidos");
        json=new JSONObject(j.toString());
    }
    boolean newerThan(long installed){return code>installed;}
    boolean compatible(){return minSdk<=Build.VERSION.SDK_INT;}
}
