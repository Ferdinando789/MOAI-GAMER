package com.infomak.moailite;
import android.content.*;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.json.*;
import com.infomak.moai.contract.PluginChannel;
import java.io.*;
import java.net.*;
import java.text.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** XMLTV reader with explicit mappings and exact, unambiguous display-name matching. */
public final class EpgStore {
    private static JSONObject cached;
    private static final long LIMIT=32L*1024*1024;
    private EpgStore(){}
    public static void checkUrl(String text)throws Exception{URL u=new URL(text);if(!u.getProtocol().equals("https")&&!u.getProtocol().equals("http"))throw new IllegalArgumentException("Usá una URL HTTP o HTTPS");}
    public static synchronized JSONObject data(Context c){if(cached==null)try{File f=new File(c.getFilesDir(),"guide.json");if(f.length()>LIMIT)throw new IOException();cached=new JSONObject(new String(read(new FileInputStream(f),LIMIT),"UTF-8"));}catch(Exception e){cached=new JSONObject();}return cached;}
    private static byte[] read(InputStream in,long max)throws Exception{try(InputStream src=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=src.read(b))!=-1){if(out.size()+n>max)throw new IOException("Archivo demasiado grande");out.write(b,0,n);}return out.toByteArray();}}
    public static int update(Context c,String url)throws Exception{
        checkUrl(url);HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();conn.setConnectTimeout(12000);conn.setReadTimeout(20000);conn.setRequestProperty("Accept-Encoding","identity");
        try{int code=conn.getResponseCode();if(code<200||code>=300)throw new IOException("HTTP "+code);try(InputStream in=conn.getInputStream()){return importGuide(c,in);}}finally{conn.disconnect();}
    }
    public static int importGuide(Context c,InputStream input)throws Exception{
        BufferedInputStream b=new BufferedInputStream(input);b.mark(2);int first=b.read(),second=b.read();b.reset();InputStream decoded=first==31&&second==139?new GZIPInputStream(b):b;
        InputStream limited=new FilterInputStream(decoded){long count;private void add(int n)throws IOException{if(n>0&&(count+=n)>LIMIT)throw new IOException("Guía supera 32 MB");}public int read()throws IOException{int r=super.read();if(r>=0)add(1);return r;}public int read(byte[] a,int o,int n)throws IOException{int r=in.read(a,o,n);add(r);return r;}};
        JSONObject channels=new JSONObject(),programs=new JSONObject();long now=System.currentTimeMillis();int count=0,total=0;boolean tv=false;
        try(InputStream src=limited){XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,false);p.setInput(src,null);
            String cid=null,pid=null,title="";JSONArray names=null;long start=0,end=0;
            for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.nextToken()){
                if(e==XmlPullParser.DOCDECL)throw new IOException("XML con DTD no permitido");
                if(e==XmlPullParser.START_TAG){String tag=p.getName();if(tag.equals("tv"))tv=true;
                    else if(tag.equals("channel")){cid=p.getAttributeValue(null,"id");names=new JSONArray();}
                    else if(tag.equals("display-name")&&cid!=null){names.put(p.nextText());}
                    else if(tag.equals("programme")){if(++total>250000)throw new IOException("Demasiados programas");pid=p.getAttributeValue(null,"channel");start=time(p.getAttributeValue(null,"start"));end=time(p.getAttributeValue(null,"stop"));title="";}
                    else if(tag.equals("title")&&pid!=null)title=p.nextText();
                }else if(e==XmlPullParser.END_TAG){
                    if(p.getName().equals("channel")&&cid!=null){if(channels.length()>=10000)throw new IOException("Demasiados canales EPG");channels.put(cid,names);cid=null;}
                    if(p.getName().equals("programme")&&pid!=null){if(end>now&&start<now+48*3600000L&&end>start&&!title.isEmpty()){
                        JSONArray list=programs.optJSONArray(pid);if(list==null){list=new JSONArray();programs.put(pid,list);}if(list.length()<200){JSONObject item=new JSONObject();item.put("start",start);item.put("end",end);item.put("title",title);list.put(item);count++;}
                    }pid=null;}
                }
            }
        }
        if(!tv||channels.length()==0)throw new IOException("No es una guía XMLTV con canales");
        JSONObject root=new JSONObject();root.put("channels",channels);root.put("programs",programs);root.put("updated",now);
        File tmp=new File(c.getFilesDir(),"guide.tmp"),dest=new File(c.getFilesDir(),"guide.json");try(FileOutputStream out=new FileOutputStream(tmp)){out.write(root.toString().getBytes("UTF-8"));out.getFD().sync();}
        if(!tmp.renameTo(dest))throw new IOException("No se pudo guardar la guía");synchronized(EpgStore.class){cached=root;}return count;
    }
    static long time(String s){if(s==null)return 0;try{SimpleDateFormat f=new SimpleDateFormat("yyyyMMddHHmmss Z",Locale.US);f.setLenient(false);return f.parse(s.length()==14?s+" +0000":s).getTime();}catch(Exception e){return 0;}}
    public static Map<String,String> channels(Context c){Map<String,String> out=new TreeMap<>();JSONObject ch=data(c).optJSONObject("channels");if(ch!=null){Iterator<String> it=ch.keys();while(it.hasNext()){String id=it.next();JSONArray names=ch.optJSONArray(id);out.put(id,names!=null&&names.length()>0?names.optString(0):id);}}return out;}
    public static String summary(Context c,PluginChannel channel){
        JSONObject d=data(c),progs=d.optJSONObject("programs");String id="";try{id=new JSONObject(AppOptions.prefs(c).getString("epg_mapping","{}")).optString(channel.getId());}catch(Exception ignored){}
        if(id.isEmpty()){JSONObject ch=d.optJSONObject("channels");if(ch!=null){Iterator<String> it=ch.keys();String wanted=CountryCatalog.fold(channel.getNombre());while(it.hasNext()){String key=it.next();JSONArray ns=ch.optJSONArray(key);boolean match=false;for(int i=0;ns!=null&&i<ns.length();i++)if(CountryCatalog.fold(ns.optString(i)).equals(wanted))match=true;if(match){if(!id.isEmpty())return "Asociá este canal a la guía";id=key;}}}}
        JSONArray list=progs==null?null:progs.optJSONArray(id);JSONObject current=null,next=null;long now=System.currentTimeMillis();
        for(int i=0;list!=null&&i<list.length();i++){JSONObject item=list.optJSONObject(i);if(item==null)continue;long start=item.optLong("start"),end=item.optLong("end");if(start<=now&&end>now)current=item;else if(start>now&&(next==null||start<next.optLong("start")))next=item;}
        DateFormat clock=new SimpleDateFormat("HH:mm",Locale.getDefault());return (current==null?"Ahora: sin datos":"Ahora: "+current.optString("title"))+(next==null?"":"\nDespués "+clock.format(new Date(next.optLong("start")))+": "+next.optString("title"));
    }
}
