package com.infomak.moailite;

import android.content.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Small city-based weather cache. No location permission, image downloads or UI-thread I/O. */
final class WeatherStore {
    static final long REFRESH_MS=30*60_000L,MAX_AGE_MS=6*60*60_000L,RETRY_MS=5*60_000L;
    interface Listener {void changed();}
    interface Transport {String read(String address)throws Exception;}
    static final class City {
        final String label;final double lat,lon;
        City(String label,double lat,double lon){if(label==null||label.trim().isEmpty()||!valid(lat,lon))throw new IllegalArgumentException("Ciudad inválida");this.label=label;this.lat=lat;this.lon=lon;}
        String key(){return lat+","+lon;}
    }
    static final class Sample {
        final double temperature;final int code;final boolean day;final long observed,fetched;final String cityKey;
        Sample(double t,int c,boolean d,long o,long f,String key){temperature=t;code=c;day=d;observed=o;fetched=f;cityKey=key;}
        boolean usable(long now){return observed<=now+300_000L&&now-observed<=MAX_AGE_MS;}
        String temperature(long now){return usable(now)?Math.round(temperature)+" °C":"-- °C";}
    }
    private static WeatherStore instance;
    static synchronized WeatherStore get(Context c){if(instance==null)instance=new WeatherStore(c.getApplicationContext());return instance;}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("weather_clock",0);}
    private final SharedPreferences prefs;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Set<Listener> listeners=new HashSet<>();
    private final Transport transport;
    private boolean busy;
    private long lastAttempt;
    private Sample cached;
    private String error="";
    WeatherStore(Context c){this(c,WeatherStore::readHttps);}
    WeatherStore(Context c,Transport transport){this.prefs=prefs(c);this.transport=transport;try{JSONObject j=new JSONObject(prefs.getString("cache",""));cached=new Sample(j.getDouble("t"),j.getInt("code"),j.getBoolean("day"),j.getLong("observed"),j.getLong("fetched"),j.getString("city"));}catch(Exception ignored){}}
    boolean enabled(){return prefs.getBoolean("enabled",true);}
    void enabled(boolean on){prefs.edit().putBoolean("enabled",on).apply();notifyChanged();if(on)refresh(false);}
    City city(){try{return new City(prefs.getString("city","Buenos Aires, Argentina"),Double.parseDouble(prefs.getString("lat","-34.6037")),Double.parseDouble(prefs.getString("lon","-58.3816")));}catch(Exception e){return new City("Buenos Aires, Argentina",-34.6037,-58.3816);}}
    void city(City city){prefs.edit().putString("city",city.label).putString("lat",Double.toString(city.lat)).putString("lon",Double.toString(city.lon)).remove("cache").apply();cached=null;lastAttempt=0;error="";notifyChanged();refresh(false);}
    Sample sample(){return cached!=null&&cached.cityKey.equals(city().key())?cached:null;}
    String status(){Sample s=sample();long now=System.currentTimeMillis();if(!error.isEmpty())return s!=null&&s.usable(now)?"Sin conexión reciente · mostrando el último dato":"Clima no disponible · intentá nuevamente más tarde";if(busy)return "Actualizando clima…";return s==null?"Sin datos todavía":"Último dato: "+new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(s.observed));}
    void attach(Listener l){listeners.add(l);}
    void detach(Listener l){listeners.remove(l);}
    private void notifyChanged(){for(Listener l:new ArrayList<>(listeners))l.changed();}
    void refresh(boolean force){
        if(!enabled()||busy)return;long now=System.currentTimeMillis();Sample s=sample();
        if(!force&&s!=null&&s.usable(now)&&now>=s.fetched&&now-s.fetched<REFRESH_MS)return;
        if(lastAttempt>0&&now>=lastAttempt&&now-lastAttempt<(force?60_000L:RETRY_MS))return;
        City requested=city();lastAttempt=now;busy=true;notifyChanged();
        worker.execute(()->{Sample result=null;String failure="";try{result=parse(transport.read(forecastUrl(requested)),requested,System.currentTimeMillis());}catch(Exception e){failure="No se pudo actualizar";}
            final Sample received=result;final String message=failure;main.post(()->{busy=false;if(!requested.key().equals(city().key())){refresh(false);return;}if(!enabled())return;if(received!=null){cached=received;save(received);error="";}else error=message;notifyChanged();});});
    }
    private void save(Sample s){try{JSONObject j=new JSONObject();j.put("t",s.temperature).put("code",s.code).put("day",s.day).put("observed",s.observed).put("fetched",s.fetched).put("city",s.cityKey);prefs.edit().putString("cache",j.toString()).apply();}catch(Exception ignored){}}
    static boolean valid(double lat,double lon){return Double.isFinite(lat)&&Double.isFinite(lon)&&lat>=-90&&lat<=90&&lon>=-180&&lon<=180;}
    static String forecastUrl(City city){return "https://api.open-meteo.com/v1/forecast?latitude="+city.lat+"&longitude="+city.lon+"&current=temperature_2m,weather_code,is_day&temperature_unit=celsius&timeformat=unixtime&timezone=auto";}
    static Sample parse(String text,City city,long now)throws Exception{
        JSONObject j=new JSONObject(text).getJSONObject("current");double t=j.getDouble("temperature_2m");int code=j.getInt("weather_code"),day=j.getInt("is_day");long sec=j.getLong("time");
        if(!Double.isFinite(t)||t< -100||t>70||code<0||code>99||day<0||day>1||sec<0||sec>Long.MAX_VALUE/1000)throw new IOException("Clima inválido");
        Sample s=new Sample(t,code,day==1,sec*1000,now,city.key());if(!s.usable(now))throw new IOException("Clima vencido");return s;
    }
    static List<City> search(String query)throws Exception{return parseCities(readHttps("https://geocoding-api.open-meteo.com/v1/search?name="+URLEncoder.encode(query,"UTF-8")+"&count=8&language=es&format=json"));}
    static List<City> parseCities(String text)throws Exception{
        JSONArray a=new JSONObject(text).optJSONArray("results");List<City> out=new ArrayList<>();if(a==null)return out;
        for(int i=0;i<Math.min(a.length(),8);i++){JSONObject j=a.getJSONObject(i);double lat=j.optDouble("latitude"),lon=j.optDouble("longitude");String name=j.optString("name","");if(!valid(lat,lon)||name.trim().isEmpty())continue;String region=j.optString("admin1",""),country=j.optString("country","");out.add(new City(name+(region.isEmpty()?"":", "+region)+(country.isEmpty()?"":", "+country),lat,lon));}return out;
    }
    static String readHttps(String address)throws Exception{
        URL u=new URL(address);if(!"https".equals(u.getProtocol())||!(u.getHost().equals("api.open-meteo.com")||u.getHost().equals("geocoding-api.open-meteo.com")))throw new IOException("Proveedor inválido");
        HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","MOAI-Lite-Deluxe/Weather");
        try{if(c.getResponseCode()!=200)throw new IOException("Clima no disponible");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Respuesta demasiado grande");out.write(b,0,n);}return out.toString("UTF-8");}}finally{c.disconnect();}
    }
}
