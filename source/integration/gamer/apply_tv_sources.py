#!/usr/bin/env python3
"""Patch official, dynamically updated Dario Madeira sources into MOAI GAMER tools.
No plugin, channel list or DRM keys are packaged with the APK.
"""
from pathlib import Path
import sys

root=Path(sys.argv[1])
java=root/"app/src/main/java/com/infomak/moailite/ToolsActivity.java"
text=java.read_text(encoding="utf-8")
# Maintain the two controls for the three plugins inside FUENTES DE CANALES.
# Each control already calls manager().refresh(source) independently.
# Never append a redundant combined update button at the end of the menu.
assert 'manager().refresh(' in text, "The existing source refresh handler is missing"
assert 'Actualizar ' in text, "The source-specific update buttons are missing"
assert 'Actualizar TV de Darío (Argentina + DaddyLive)' not in text, "Redundant update control still present"
java.write_text(text,encoding="utf-8")
helper=root/"app/src/main/java/com/infomak/moailite/MoaiDarioPluginUpdates.java"
helper.write_text(r'''package com.infomak.moailite;

import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import org.json.JSONObject;

/** Official remote manifest introspection, independent of the plugin loader.
 * Plugin .dex is downloaded only by SourceManager, which verifies it.
 */
public final class MoaiDarioPluginUpdates {
    private MoaiDarioPluginUpdates(){}
    private static final int MAX_MANIFEST_BYTES=4*1024*1024;
    public static String officialManifestUrl(String id) {
        if("moai_ar".equals(id))
            return "https://raw.githubusercontent.com/dariomadeira/moaiplug_ar/refs/heads/main/manifest.json";
        if("moai_daddylive".equals(id))
            return "https://raw.githubusercontent.com/dariomadeira/moaiplug_daddylive/refs/heads/main/manifest.json";
        if(SourceChannels.EXTRA.equals(id))
            return "https://raw.githubusercontent.com/dariomadeira/moai_int/main/manifest.json";
        throw new IllegalArgumentException("Fuente de TV desconocida");
    }
    /** Must run on a worker thread; checks version, id and sha256 syntax. */
    public static String officialVersion(String id)throws Exception {
        return officialManifest(id).getString("version");
    }
    static JSONObject officialManifest(String id)throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(officialManifestUrl(id)).openConnection();
        c.setConnectTimeout(10000);c.setReadTimeout(15000);
        c.setRequestProperty("Accept","application/json");
        try{
            if(c.getResponseCode()!=200)throw new IllegalStateException("manifest HTTP "+c.getResponseCode());
            if(c.getContentLengthLong()>MAX_MANIFEST_BYTES)throw new IllegalStateException("manifest demasiado grande");
            try(InputStream in=c.getInputStream()){
                return readManifest(id,in);
            }
        }finally{c.disconnect();}
    }

    static JSONObject readManifest(String id, InputStream in)throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();

        byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){
            if(bytes.size()+n>MAX_MANIFEST_BYTES)throw new IllegalStateException("manifest demasiado grande");
            bytes.write(buf,0,n);
        }
        JSONObject manifest=new JSONObject(bytes.toString("UTF-8"));
        if(!id.equals(manifest.optString("id")))throw new IllegalStateException("id distinto al oficial");
        if(manifest.optInt("minContrato",0)>1||manifest.optInt("maxContrato",0)<1)
            throw new IllegalStateException("contrato incompatible");
        String hash=manifest.optString("sha256","");
        if(!hash.matches("[0-9a-fA-F]{64}"))throw new IllegalStateException("falta SHA-256 válido");
        String version=manifest.optString("version","");
        if(!version.matches("[0-9]+(\\.[0-9]+){1,3}"))throw new IllegalStateException("versión inválida");
        return manifest;
    }
}
''',encoding="utf-8")
print("MOAI TV: official Dario refresh and SHA-256 manifest checks integrated; no DEX bundled")
