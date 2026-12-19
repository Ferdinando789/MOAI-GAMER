package com.infomak.moailite;

import android.content.Context;
import android.util.AtomicFile;
import com.infomak.moai.contract.PluginChannel;
import com.infomak.moai.contract.ResolveResult;
import org.json.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Data-only source. Never installs or runs code from the provider. */
final class PuntoPlayPlugin {
    static final String ID="punto_play";
    private final AtomicFile file;
    private volatile Catalog active=new Catalog();
    PuntoPlayPlugin(Context context){
        file=new AtomicFile(new File(context.getNoBackupFilesDir(),"punto-play.list"));
    }
    static class Catalog {
        final List<PluginChannel> channels=new ArrayList<>();
        final Map<String,String> urls=new LinkedHashMap<>();
        void add(String name,String url,String country,String group,String externalId) throws IOException {
            name=name.trim(); url=url.trim(); country=country.trim(); group=group.trim();
            if(name.isEmpty()||name.length()>150||group.length()>100||country.length()>80||url.length()>8192)
                throw new IOException("Datos de canal inválidos");
            URI uri;
            try{uri=URI.create(url);}catch(Exception e){throw new IOException("Dirección inválida");}
            if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)
                throw new IOException("Se requieren señales HTTPS directas");
            if(country.isEmpty())country="Internacional";
            if(group.isEmpty())group="Punto Play Plus";
            String key=externalId.isEmpty()?country+"\n"+group+"\n"+name:externalId;
            String id=UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
            if(urls.containsKey(id)){
                if(urls.get(id).equals(url))return;
                throw new IOException("Hay canales con el mismo identificador");
            }
            if(urls.size()>=5000)throw new IOException("Máximo 5000 canales");
            urls.put(id,url);
            channels.add(SourceChannels.wrap(ID,new PluginChannel(id,name,"",group,country)));
        }
    }
    private static String attr(String line,String key){
        Matcher m=Pattern.compile("(?i)\\s"+key+"=\"([^\"]*)\"").matcher(line);
        return m.find()?m.group(1):"";
    }
    private static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];
        for(int n;(n=in.read(buf))!=-1;){
            if(out.size()+n>2097152)throw new IOException("Máximo 2 MB");
            out.write(buf,0,n);
        }
        return out.toByteArray();
    }
    static Catalog parse(byte[] bytes)throws IOException{
        String raw=new String(bytes,StandardCharsets.UTF_8).replaceFirst("^\uFEFF","").trim();
        Catalog result=new Catalog();
        if(raw.startsWith("#EXTM3U")){
            String title=null,meta="";
            for(String line:raw.split("\\r?\\n")){
                line=line.trim();
                if(line.startsWith("#EXTINF:")){
                    int comma=line.indexOf(',');
                    if(title!=null||comma<0)throw new IOException("Ficha M3U incompleta");
                    meta=line.substring(0,comma);
                    title=line.substring(comma+1);
                }else if(!line.isEmpty()&&!line.startsWith("#")){
                    if(title==null)throw new IOException("Falta el nombre del canal");
                    result.add(title,line,attr(meta,"tvg-country"),attr(meta,"group-title"),attr(meta,"tvg-id"));
                    title=null;
                }
            }
            if(title!=null)throw new IOException("Falta una señal");
        }else{
            try{
                JSONArray rows=raw.startsWith("{")?new JSONObject(raw).getJSONArray("canales"):new JSONArray(raw);
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i);
                    result.add(row.getString("nombre"),row.getString("url"),row.optString("pais"),
                               row.optString("categoria"),row.optString("id"));
                }
            }catch(JSONException|StackOverflowError e){throw new IOException("Revisá el formato M3U o JSON");}
        }
        if(result.channels.isEmpty())throw new IOException("Lista sin canales");
        return result;
    }
    synchronized int install(InputStream in)throws IOException{
        byte[] data=read(in);
        Catalog next=parse(data);
        FileOutputStream out=file.startWrite();
        try{out.write(data);file.finishWrite(out);}
        catch(IOException e){file.failWrite(out);throw e;}
        active=next;
        return next.channels.size();
    }
    synchronized List<PluginChannel> load()throws IOException{
        try(InputStream in=file.openRead()){active=parse(read(in));}
        catch(FileNotFoundException missing){active=new Catalog();}
        return active.channels;
    }
    ResolveResult resolve(String localId)throws IOException{
        String url=active.urls.get(localId);
        if(url==null)throw new IOException("Canal fuera de la lista de Punto Play Plus");
        String path=URI.create(url).getPath().toLowerCase(Locale.ROOT);
        return new ResolveResult(url,Collections.emptyMap(),null,path.endsWith(".mpd")?"dash":"hls",0);
    }
}
