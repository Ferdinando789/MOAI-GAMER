package com.infomak.moailite;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.text.Html;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;

/** Public Cuenta DNI listings. No customer data, cookies or bank sign-in. */
final class HomeDeals {
    static final String BANK="https://www.bancoprovincia.com.ar";
    static final String PAGE=BANK+"/cuentadni/contenidos/cdniBeneficios/";
    static final String DETAILS=BANK+"/cuentadni/Home/GetBeneficioData2?idBeneficio=";
    static final Pattern CARD=Pattern.compile("class=\"callModalCDNI [^\"]*\" id=\"([a-zA-Z0-9_]+)-(\\d{1,8})\"[^>]*>\\s*<div class=\"tituloBeneficio\">([^<]+)<");
    static final Pattern DATE=Pattern.compile("/Date\\(([0-9]{13})\\)/");
    static final String[] featured={"supermercados_martesymiercoles","especialypf","especialgastronomia"};
    static final String[] labels={"Supermercados","YPF Full · Comidas","Gastronomía"};
    static class Item {
        final String key,id,title;
        Item(String key,String id,String title){this.key=key;this.id=id;this.title=title;}
        String label(){
            for(int i=0;i<featured.length;i++)if(key.equals(featured[i]))return labels[i];
            return title;
        }
    }
    static List<Item> listings(String html){
        Matcher m=CARD.matcher(html);
        Map<String,Item> data=new LinkedHashMap<>();
        while(m.find()&&data.size()<80)data.put(m.group(1),new Item(m.group(1),m.group(2),plain(m.group(3))));
        List<Item> result=new ArrayList<>();
        for(String key:featured)if(data.containsKey(key))result.add(data.remove(key));
        result.addAll(data.values());
        return result;
    }
    static long date(String raw){
        Matcher m=DATE.matcher(raw);
        if(!m.matches())throw new IllegalArgumentException();
        return Long.parseLong(m.group(1));
    }
    static boolean valid(Item item,JSONObject b,long now){
        try{
            return b!=null&&item.id.equals(b.getString("id"))&&item.key.equals(b.getString("url"))
                &&now>=date(b.getString("fecha_desde"))&&now<date(b.getString("fecha_hasta"))+86400000L
                &&!b.getString("legal").trim().isEmpty();
        }catch(Exception e){return false;}
    }
    private static String plain(String value){return Html.fromHtml(value,Html.FROM_HTML_MODE_COMPACT).toString().trim();}
    private static String get(String url)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(7000);c.setReadTimeout(8000);c.setInstanceFollowRedirects(false);
        try{
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){if(out.size()+n>512000)throw new IOException();out.write(buf,0,n);}
                return out.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    final Activity host;
    final Runnable update;
    final ExecutorService pool=Executors.newFixedThreadPool(3);
    final Map<String,JSONObject> details=new HashMap<>();
    List<Item> items=Collections.emptyList();
    long fetched;
    boolean busy,closed;
    HomeDeals(Activity a,Runnable update){host=a;this.update=update;}
    void close(){closed=true;pool.shutdownNow();}
    void refresh(boolean force){
        long now=System.currentTimeMillis();
        if(closed||busy||!force&&now>=fetched&&now-fetched<(items.isEmpty()?300000:3600000))return;
        busy=true;fetched=now;
        pool.execute(()->{
            List<Item> result=new ArrayList<>();
            try{result.addAll(listings(get(PAGE)));}catch(Exception ignored){}
            host.runOnUiThread(()->{
                if(closed)return;
                busy=false;items=result;details.clear();update.run();
                for(int i=0;i<Math.min(3,items.size());i++)load(items.get(i),false);
            });
        });
    }
    void load(Item item,boolean open){
        pool.execute(()->{
            JSONObject value=null;
            try{value=new JSONObject(get(DETAILS+item.id)).getJSONObject("Entity").getJSONObject("Beneficio");}catch(Exception ignored){}
            final JSONObject b=value;
            host.runOnUiThread(()->{
                if(closed||!items.contains(item)||host.isFinishing())return;
                if(valid(item,b,System.currentTimeMillis()))details.put(item.id,b);
                update.run();
                if(open&&host.hasWindowFocus())show(item);
            });
        });
    }
    JSONObject current(Item item){
        JSONObject b=details.get(item.id);
        return valid(item,b,System.currentTimeMillis())?b:null;
    }
    String subtitle(Item item){
        JSONObject b=current(item);
        if(b==null)return "Consultar condiciones";
        int n=b.optInt("porcentaje");
        return (n>0&&n<=100?n+"% · ":"")+plain(b.optString("titulo_fecha","Ver condiciones"));
    }
    void select(Item item){
        if(current(item)!=null){show(item);return;}
        Toast.makeText(host,"Consultando a Banco Provincia…",Toast.LENGTH_SHORT).show();
        load(item,true);
    }
    void all(){
        if(items.isEmpty()){
            refresh(true);
            new AlertDialog.Builder(host).setTitle("Cuenta DNI · Banco Provincia")
                .setMessage("Consultá los beneficios vigentes en el sitio del banco. Se necesita conexión.")
                .setPositiveButton("Abrir sitio",(d,w)->site("")).setNegativeButton("Volver",null).show();
            return;
        }
        List<Item> snapshot=items;
        String[] names=new String[items.size()];
        for(int i=0;i<names.length;i++)names[i]=snapshot.get(i).title;
        new AlertDialog.Builder(host).setTitle("Banco Provincia · Cuenta DNI")
            .setItems(names,(d,i)->select(snapshot.get(i))).setNegativeButton("Volver",null).show();
    }
    void show(Item item){
        JSONObject b=current(item);
        String body=b==null?"Sin condiciones confirmadas. Consultá el sitio oficial antes de comprar.":
            subtitle(item)+"\n"+plain(b.optString("bajada"))+"\n\n"+plain(b.optString("legal"));
        new AlertDialog.Builder(host).setTitle("Cuenta DNI · "+item.label()).setMessage(body)
            .setPositiveButton("Banco Provincia",(d,w)->site("#"+item.key)).setNegativeButton("Volver",null).show();
    }
    void site(String hash){
        try{host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(PAGE+hash)));}
        catch(ActivityNotFoundException|SecurityException ex){Toast.makeText(host,"Sin navegador. Visitá bancoprovincia.com.ar → Cuenta DNI",Toast.LENGTH_LONG).show();}
    }
}
