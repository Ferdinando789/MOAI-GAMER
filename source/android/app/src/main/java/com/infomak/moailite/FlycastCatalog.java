package com.infomak.moailite;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Independent Flycast catalogue format; FBNeo parser and installed files stay unchanged. */
final class FlycastCatalog {
    static final String ROOT="https://raw.githubusercontent.com/Ferdinando789/MOAI-Flycast-Catalogo/main/";
    static final String URL=ROOT+"manifest.json";
    static final class Game {
        final String filename,name,system,url,sha256;
        final long size;
        Game(String filename,String name,String system,String url,long size,String sha256){this.filename=filename;this.name=name;this.system=system;this.url=url;this.size=size;this.sha256=sha256;}
    }
    static List<Game> parse(String json) throws Exception {
        JSONObject manifest=new JSONObject(json);
        if(manifest.optInt("schemaVersion",0)!=1)throw new IOException("Catálogo Flycast incompatible");
        JSONArray entries=manifest.getJSONArray("games");if(entries.length()>1000)throw new IOException("Catálogo demasiado grande");
        List<Game> games=new ArrayList<>();Set<String> names=new HashSet<>();
        for(int i=0;i<entries.length();i++){
            JSONObject item=entries.getJSONObject(i);String filename=item.getString("filename");
            if(!filename.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,150}\\.(?i:chd|cdi|gdi|zip|7z)")||!names.add(filename))throw new IOException("Archivo Flycast inválido o repetido");
            String system=item.getString("system");if(!system.equals("Dreamcast")&&!system.equals("Naomi")&&!system.equals("Naomi 2")&&!system.equals("Atomiswave"))throw new IOException("Sistema desconocido");
            String hash=item.getString("sha256");if(!hash.matches("[a-f0-9]{64}"))throw new IOException("SHA-256 incorrecto");
            long size=item.getLong("sizeBytes");if(size<=0||size>4L*1024*1024*1024)throw new IOException("Tamaño Flycast inválido");
            String address=ROOT+"games/"+filename;URL url=ArcadeStore.safeUrl(address);
            games.add(new Game(filename,item.optString("name",filename),system,url.toString(),size,hash));
        }
        return Collections.unmodifiableList(games);
    }
}
