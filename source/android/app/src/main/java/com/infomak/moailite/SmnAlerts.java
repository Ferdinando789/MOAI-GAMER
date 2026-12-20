package com.infomak.moailite;

import android.os.Handler;
import android.os.Looper;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.net.*;
import java.text.*;
import java.util.*;
import java.util.concurrent.*;

/** Reads the public SMN CAP feed and matches alert areas on the device. */
final class SmnAlerts {
    static final String FEED="https://ssl.smn.gob.ar/CAP/AR.php";
    private static final String CAP="urn:oasis:names:tc:emergency:cap:1.2";
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private final Runnable changed;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Map<String,List<Alert>> documents=new HashMap<>();
    private volatile Snapshot snapshot=new Snapshot(Collections.emptyList(),0,false,0,0,"");
    private long lastAttempt;
    private int cursor;
    private boolean busy;
    private static final class Snapshot {
        final List<Alert> alerts;
        final long fetched;
        final boolean complete;
        final int reviewed,total;
        final String failure;
        Snapshot(List<Alert> alerts,long fetched,boolean complete,int reviewed,int total,String failure){
            this.alerts=alerts;this.fetched=fetched;this.complete=complete;
            this.reviewed=reviewed;this.total=total;this.failure=failure;
        }
    }
    static final class Alert {
        final String id,type,references,event,description,instructions,severity;
        final long from,until;
        final List<String> polygons,circles;
        Alert(String id,String type,String references,String event,String description,String instructions,String severity,
              long from,long until,List<String> polygons,List<String> circles){
            this.id=id;this.type=type;this.references=references;this.event=event;this.description=description;
            this.instructions=instructions;this.severity=severity;this.from=from;this.until=until;
            this.polygons=polygons;this.circles=circles;
        }
        int priority(){
            switch(severity){case "Extreme":return 4;case "Severe":return 3;case "Moderate":return 2;default:return 1;}
        }
        String level(){
            switch(severity){case "Extreme":return "Extrema";case "Severe":return "Severa";case "Moderate":return "Moderada";case "Minor":return "Menor";default:return "Sin nivel informado";}
        }
        boolean affects(WeatherStore.City city,long now){
            if(type.equals("Cancel")||until<=now||from>now+24*HOUR)return false;
            for(String polygon:polygons)if(inside(polygon,city.lat,city.lon))return true;
            for(String circle:circles)if(insideCircle(circle,city.lat,city.lon))return true;
            return false;
        }
    }
    SmnAlerts(Runnable changed){this.changed=changed;}
    void refresh(){
        long now=System.currentTimeMillis();
        long interval=5*MINUTE;
        if(busy||now>=lastAttempt&&now-lastAttempt<interval)return;
        busy=true;lastAttempt=now;
        worker.execute(()->{
            Snapshot next;
            try{next=fetch();}catch(Exception failure){next=new Snapshot(snapshot.alerts,snapshot.fetched,false,snapshot.reviewed,snapshot.total,"Feed del SMN no disponible");}
            Snapshot result=next;
            main.post(()->{snapshot=result;busy=false;changed.run();});
        });
    }
    List<Alert> forCity(WeatherStore.City city,long now){
        Snapshot data=snapshot;
        if(data.fetched<=0||now-data.fetched>HOUR)return Collections.emptyList();
        List<Alert> out=new ArrayList<>();
        for(Alert item:data.alerts)if(item.affects(city,now))out.add(item);
        out.sort(Comparator.comparing((Alert a)->a.from>now).thenComparing(Comparator.comparingInt(Alert::priority).reversed()).thenComparingLong(a->a.from));
        return out;
    }
    String status(WeatherStore.City city,long now){
        if(city==null)return "Alertas SMN · Detectá o elegí tu ciudad";
        List<Alert> local=forCity(city,now);
        if(!local.isEmpty()){
            Alert first=local.get(0);
            String text=(first.from>now?"Alerta SMN prevista · ":"Alerta SMN · ")+first.event;
            return now-snapshot.fetched>15*MINUTE||!snapshot.complete?text+" (consulta parcial)":text;
        }
        if(!snapshot.failure.isEmpty())return "Alertas SMN · "+snapshot.failure;
        if(snapshot.total>0&&!snapshot.complete)
            return "Alertas SMN · Revisados "+snapshot.reviewed+" de "+snapshot.total+" boletines";
        if(busy)return "Alertas SMN · Consultando…";
        if(!snapshot.complete||snapshot.fetched<=0||now-snapshot.fetched>15*MINUTE)
            return "Alertas SMN · Sin confirmación para tu zona";
        return "Alertas SMN · Sin avisos para tu zona";
    }
    private Snapshot fetch()throws Exception{
        List<String> urls=feedLinks(download(FEED));
        documents.keySet().retainAll(new HashSet<>(urls));
        int remaining=36;
        long deadline=android.os.SystemClock.elapsedRealtime()+45_000L;
        String failure="";
        int count=urls.size();
        int index=count==0?0:cursor%count;
        for(int visited=0;visited<count&&remaining>0&&android.os.SystemClock.elapsedRealtime()<deadline;visited++){
            String url=urls.get(index);
            index=(index+1)%count;
            if(documents.containsKey(url))continue;
            remaining--;
            try{documents.put(url,parse(download(url)));}
            catch(HttpFailure network){
                if(network.code==429||network.code==503){
                    failure="SMN temporalmente no disponible · revisados "+documents.size()+" de "+count;
                    break;
                }
            }
            catch(Exception unreadable){/* Other bulletins can still be checked. */}
        }
        cursor=index;
        List<Alert> alerts=new ArrayList<>();
        for(String url:urls)alerts.addAll(documents.getOrDefault(url,Collections.emptyList()));
        return new Snapshot(latest(alerts),System.currentTimeMillis(),documents.size()==count,documents.size(),count,failure);
    }
    static List<Alert> latest(List<Alert> items){
        Set<String> replaced=new HashSet<>();
        for(Alert a:items)if(a.type.equals("Update")||a.type.equals("Cancel"))
            for(String ref:a.references.split("\\s+")){
                String[] fields=ref.split(",",3);
                if(fields.length==3)replaced.add(fields[1]);
            }
        List<Alert> active=new ArrayList<>();
        for(Alert item:items)if(!replaced.contains(item.id)&&!item.type.equals("Cancel"))active.add(item);
        return active;
    }
    static List<String> feedLinks(byte[] body)throws Exception{
        Document doc=xml(body);
        if(!"rss".equals(doc.getDocumentElement().getNodeName()))throw new IOException("RSS inválido");
        Element channel=child(doc.getDocumentElement(),"channel");
        if(channel==null||!value(channel,"title").contains("Servicio Meteorologico Nacional"))
            throw new IOException("RSS del SMN inválido");
        Set<String> links=new LinkedHashSet<>();
        for(Element item:children(channel,"item")){
            String link=value(item,"link");
            if(!isBulletin(link))throw new IOException("Enlace CAP desconocido");
            links.add(link);
            if(links.size()>512)throw new IOException("RSS demasiado grande");
        }
        return new ArrayList<>(links);
    }
    private static boolean isBulletin(String url){
        return url.matches("https://ssl\\.smn\\.gob\\.ar/(?:feeds/CAP/xml_generados|CAP)/[A-Za-z0-9_.-]+\\.xml");
    }
    private static final class HttpFailure extends IOException {
        final int code;
        HttpFailure(int code){super("HTTP "+code+" del SMN");this.code=code;}
    }
    private static byte[] download(String address)throws IOException{
        if(!FEED.equals(address)&&!isBulletin(address))throw new IOException("Origen inválido");
        HttpURLConnection con=(HttpURLConnection)new URL(address).openConnection();
        con.setInstanceFollowRedirects(false);
        con.setConnectTimeout(5000);
        con.setReadTimeout(5000);
        con.setRequestProperty("User-Agent","MOAI-GAMER/SMN");
        try{
            int code=con.getResponseCode();
            if(code!=200)throw new HttpFailure(code);
            try(InputStream in=con.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(out.size()+n>1024*1024)throw new IOException("Boletín demasiado grande");
                    out.write(buf,0,n);
                }
                return out.toByteArray();
            }
        }finally{con.disconnect();}
    }
    private static Document xml(byte[] body)throws Exception{
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setExpandEntityReferences(false);
        String text=new String(body,java.nio.charset.StandardCharsets.UTF_8);
        if(text.contains("<!DOCTYPE"))throw new IOException("DTD no permitida");
        javax.xml.parsers.DocumentBuilder builder=f.newDocumentBuilder();
        builder.setEntityResolver((publicId,systemId)->{throw new org.xml.sax.SAXException("Entidad externa no permitida");});
        if(text.startsWith("\uFEFF"))text=text.substring(1);
        return builder.parse(new org.xml.sax.InputSource(new StringReader(text)));
    }
    static List<Alert> parse(byte[] body)throws Exception{
        Element root=xml(body).getDocumentElement();
        if(!"alert".equals(root.getLocalName())||!CAP.equals(root.getNamespaceURI()))
            throw new IOException("CAP inválido");
        if(!"Actual".equals(value(root,"status"))||!"Public".equals(value(root,"scope")))return Collections.emptyList();
        String type=value(root,"msgType"),id=value(root,"identifier"),references=value(root,"references");
        if(id.isEmpty())throw new IOException("CAP sin identificador");
        if(type.equals("Cancel"))return Collections.singletonList(new Alert(id,type,references,"","","","",0,0,Collections.emptyList(),Collections.emptyList()));
        if(!type.equals("Alert")&&!type.equals("Update"))return Collections.emptyList();
        List<Alert> items=new ArrayList<>();
        for(Element info:children(root,"info")){
            String category=value(info,"category"),language=value(info,"language");
            if(!category.equals("Met")||(!language.isEmpty()&&!language.toLowerCase(Locale.ROOT).startsWith("es")))continue;
            String event=value(info,"event");
            String start=value(info,"onset");
            if(start.isEmpty())start=value(info,"effective");
            if(start.isEmpty())start=value(root,"sent");
            long from=time(start),until=time(value(info,"expires"));
            if(event.isEmpty()||until<=from)throw new IOException("CAP sin vigencia válida");
            List<String> polygons=new ArrayList<>(),circles=new ArrayList<>();
            for(Element area:children(info,"area")){
                for(Element p:children(area,"polygon")){
                    String geometry=p.getTextContent().trim();
                    String[] points=geometry.split("\\s+");
                    if(points.length<4||points.length>20_000||!points[0].equals(points[points.length-1]))
                        throw new IOException("Polígono CAP inválido");
                    for(String point:points)coordinates(point);
                    polygons.add(geometry);
                }
                for(Element c:children(area,"circle")){
                    String geometry=c.getTextContent().trim();
                    String[] args=geometry.split("\\s+");
                    if(args.length!=2)throw new IOException("Círculo CAP inválido");
                    coordinates(args[0]);
                    double radius=Double.parseDouble(args[1]);
                    if(!Double.isFinite(radius)||radius<0)throw new IOException("Radio CAP inválido");
                    circles.add(geometry);
                }
                if(children(area,"polygon").isEmpty()&&children(area,"circle").isEmpty())
                    throw new IOException("CAP sin geometría verificable");
            }
            if(polygons.isEmpty()&&circles.isEmpty())throw new IOException("CAP sin zona verificable");
            items.add(new Alert(id,type,references,event,value(info,"description"),value(info,"instruction"),value(info,"severity"),from,until,polygons,circles));
        }
        return items;
    }
    private static long time(String iso)throws ParseException{
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX",Locale.ROOT);
        format.setLenient(false);
        ParsePosition pos=new ParsePosition(0);
        Date result=format.parse(iso,pos);
        if(result==null||pos.getIndex()!=iso.length())throw new ParseException(iso,0);
        return result.getTime();
    }
    private static Element child(Element parent,String name){
        for(Element e:children(parent,name))return e;
        return null;
    }
    private static List<Element> children(Element parent,String name){
        List<Element> items=new ArrayList<>();
        for(Node n=parent.getFirstChild();n!=null;n=n.getNextSibling())
            if(n instanceof Element&&name.equals(n.getLocalName()))items.add((Element)n);
        return items;
    }
    private static String value(Element parent,String name){
        Element e=child(parent,name);
        return e==null?"":e.getTextContent().trim();
    }
    static boolean inside(String polygon,double lat,double lon){
        String[] parts=polygon.trim().split("\\s+");
        if(parts.length<4||parts.length>20_000)return false;
        try{
            double[] prev=coordinates(parts[parts.length-1]);
            boolean found=false,boundary=false;
            for(String part:parts){
                double[] point=coordinates(part);
                double ax=prev[1],ay=prev[0],bx=point[1],by=point[0];
                if(Math.abs((lon-ax)*(by-ay)-(lat-ay)*(bx-ax))<1e-9&&
                        lon>=Math.min(ax,bx)&&lon<=Math.max(ax,bx)&&lat>=Math.min(ay,by)&&lat<=Math.max(ay,by))
                    boundary=true;
                if((ay>lat)!=(by>lat)&&lon<(bx-ax)*(lat-ay)/(by-ay)+ax)found=!found;
                prev=point;
            }
            return found||boundary;
        }catch(IllegalArgumentException invalid){return false;}
    }
    private static boolean insideCircle(String circle,double lat,double lon){
        try{
            String[] parts=circle.trim().split("\\s+");
            if(parts.length!=2)return false;
            double[] center=coordinates(parts[0]);
            double radius=Double.parseDouble(parts[1]);
            double dLat=Math.toRadians(center[0]-lat),dLon=Math.toRadians(center[1]-lon);
            double a=Math.pow(Math.sin(dLat/2),2)+Math.cos(Math.toRadians(lat))*Math.cos(Math.toRadians(center[0]))*Math.pow(Math.sin(dLon/2),2);
            return 12742*Math.asin(Math.sqrt(Math.min(1,a)))<=radius;
        }catch(IllegalArgumentException invalid){return false;}
    }
    private static double[] coordinates(String pair){
        String[] coords=pair.split(",",-1);
        if(coords.length!=2)throw new IllegalArgumentException();
        double lat=Double.parseDouble(coords[0]),lon=Double.parseDouble(coords[1]);
        if(!WeatherStore.valid(lat,lon))throw new IllegalArgumentException();
        return new double[]{lat,lon};
    }
}
