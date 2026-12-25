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
    private boolean locating;
    private long locateAttempt;
    private int generation;
    private String locationError="";
    boolean automatic(){return prefs.getBoolean("autoCity",false);}
    boolean chosen(){return prefs.contains("city");}
    void automatic(boolean on){
        generation++;
        prefs.edit().putBoolean("autoCity",on).apply();
        locateAttempt=0;locationError="";
        if(on)locate();
        notifyChanged();
    }
    static City detected(String body)throws Exception{
        JSONObject j=new JSONObject(body);
        if(!j.optBoolean("success"))throw new IOException();
        return new City(j.getString("city"),Math.round(j.getDouble("latitude")*100)/100d,
                Math.round(j.getDouble("longitude")*100)/100d);
    }
    private void locate(){
        long now=System.currentTimeMillis();
        if(!automatic()||locating||!enabled()||now-locateAttempt<(locationError.isEmpty()?3600000:RETRY_MS))return;
        locating=true;locateAttempt=now;
        int request=generation;
        worker.execute(()->{
            City city=null;
            try{city=detected(transport.read("https://ipwho.is/?fields=success,city,latitude,longitude"));}catch(Exception ignored){}
            City found=city;
            main.post(()->{
                locating=false;
                if(!automatic()||!enabled()||request!=generation){locate();return;}
                locationError=found==null?"No se pudo detectar la ciudad. Elegila manualmente.":"";
                if(found!=null&&(!chosen()||!city().key().equals(found.key())||!city().label.equals(found.label)))setCity(found);
                else notifyChanged();
            });
        });
    }
    TimeZone zone(){return TimeZone.getTimeZone(prefs.getString("zone",TimeZone.getDefault().getID()));}
    JSONArray upcomingHours(long now){return upcoming("forecast",now);}
    JSONArray upcomingDays(long now){
        Calendar date=Calendar.getInstance(zone());
        date.setTimeInMillis(now);
        date.set(Calendar.HOUR_OF_DAY,0);date.set(Calendar.MINUTE,0);
        date.set(Calendar.SECOND,0);date.set(Calendar.MILLISECOND,0);
        date.add(Calendar.DATE,1);
        return upcoming("daily",date.getTimeInMillis()-1);
    }
    private JSONArray upcoming(String key,long after){
        JSONArray result=new JSONArray();
        Sample current=sample();
        if(!enabled()||current==null||!current.usable(System.currentTimeMillis()))return result;
        try{
            JSONArray stored=new JSONArray(prefs.getString(key,"[]"));
            for(int i=0;i<stored.length();i++){
                JSONArray row=stored.optJSONArray(i);
                if(row!=null&&row.optLong(0)>after)result.put(row);
            }
        }catch(JSONException ignored){}
        return result;
    }
    static JSONArray forecast(JSONObject body,long now){
        JSONArray out=new JSONArray();
        try{
            JSONObject h=body.getJSONObject("hourly");
            JSONArray times=h.getJSONArray("time"),temps=h.getJSONArray("temperature_2m"),codes=h.getJSONArray("weather_code"),days=h.getJSONArray("is_day");
            JSONArray rain=h.optJSONArray("precipitation_probability");
            for(int i=0;i<times.length()&&out.length()<24;i++){
                long t=times.getLong(i)*1000;
                double value=temps.optDouble(i);
                int code=codes.optInt(i,-1);
                if(t>now&&t<=now+86400000L&&Double.isFinite(value)&&value>=-100&&value<=70&&code>=0&&code<=99)
                    out.put(new JSONArray().put(t).put(Math.round(value)).put(code).put(days.optInt(i)).put(rain==null?-1:rain.optInt(i,-1)));
            }
        }catch(Exception ignored){}
        return out;
    }
    static JSONArray dailyForecast(JSONObject body,long now,TimeZone zone){
        JSONArray result=new JSONArray();
        JSONObject daily=body.optJSONObject("daily");
        if(daily==null)return result;
        JSONArray times=daily.optJSONArray("time"),min=daily.optJSONArray("temperature_2m_min"),
            max=daily.optJSONArray("temperature_2m_max"),code=daily.optJSONArray("weather_code");
        if(times==null||min==null||max==null||code==null)return result;
        java.text.SimpleDateFormat date=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);
        date.setTimeZone(zone);
        String today=date.format(new Date(now));
        for(int i=0;i<times.length()&&result.length()<5;i++){
            long timestamp=times.optLong(i)*1000L;
            double lo=min.optDouble(i),hi=max.optDouble(i);
            int condition=code.optInt(i,-1);
            if(timestamp<=0||date.format(new Date(timestamp)).compareTo(today)<=0
                ||!(lo>=-100&&hi<=70&&lo<=hi)||condition<0||condition>99)continue;
            result.put(new JSONArray().put(timestamp).put(Math.round(lo)).put(Math.round(hi)).put(condition));
        }
        return result;
    }
    private static WeatherStore instance;
    static synchronized WeatherStore get(Context c){if(instance==null)instance=new WeatherStore(c.getApplicationContext());return instance;}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("weather_clock",0);}
    private final SharedPreferences prefs;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Set<Listener> listeners=new HashSet<>();
    private final Transport transport;
    private final MetNorway met;
    private boolean busy;
    private long lastAttempt;
    private Sample cached;
    private String error="";
    WeatherStore(Context c){this(c,WeatherStore::readHttps);}
    WeatherStore(Context c,Transport transport){this.prefs=prefs(c);this.transport=transport;this.met=new MetNorway(prefs);try{JSONObject j=new JSONObject(prefs.getString("cache",""));cached=new Sample(j.getDouble("t"),j.getInt("code"),j.getBoolean("day"),j.getLong("observed"),j.getLong("fetched"),j.getString("city"));}catch(Exception ignored){}}
    boolean enabled(){return prefs.getBoolean("enabled",true);}
    void enabled(boolean on){prefs.edit().putBoolean("enabled",on).apply();notifyChanged();if(on)refresh(false);}
    City city(){try{return new City(prefs.getString("city","Buenos Aires, Argentina"),Double.parseDouble(prefs.getString("lat","-34.6037")),Double.parseDouble(prefs.getString("lon","-58.3816")));}catch(Exception e){return new City("Buenos Aires, Argentina",-34.6037,-58.3816);}}
    void city(City city){automatic(false);setCity(city);}
    private void setCity(City city){prefs.edit().remove("forecast").remove("daily").remove("zone").remove("source").putString("city",city.label).putString("lat",Double.toString(city.lat)).putString("lon",Double.toString(city.lon)).remove("cache").apply();cached=null;lastAttempt=0;error="";notifyChanged();refresh(false);}
    Sample sample(){return cached!=null&&cached.cityKey.equals(city().key())?cached:null;}
    String status(){if(locating)return "Detectando ciudad…";if(!locationError.isEmpty())return locationError;Sample s=sample();long now=System.currentTimeMillis();if(!error.isEmpty())return s!=null&&s.usable(now)?"Sin conexión reciente · mostrando el último dato":"Clima no disponible · intentá nuevamente más tarde";if(busy)return "Actualizando clima…";return s==null?"Sin datos todavía":"Último dato: "+new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(s.observed))+" · "+prefs.getString("source","Open-Meteo");}
    void attach(Listener l){listeners.add(l);}
    void detach(Listener l){listeners.remove(l);}
    private void notifyChanged(){for(Listener l:new ArrayList<>(listeners))l.changed();}
    void refresh(boolean force){
        if(force)locateAttempt=0;
        locate();
        if(!enabled()||busy||automatic()&&!chosen())return;long now=System.currentTimeMillis();Sample s=sample();
        if(!force&&prefs.contains("daily")&&s!=null&&s.usable(now)&&now>=s.fetched&&now-s.fetched<REFRESH_MS)return;
        if(lastAttempt>0&&now>=lastAttempt&&now-lastAttempt<(force?60_000L:RETRY_MS))return;
        City requested=city();lastAttempt=now;busy=true;notifyChanged();
        String fallbackZone=zone().getID();
        worker.execute(()->{
            Reading reading=null;
            try{reading=fetch(requested,transport,met::read,fallbackZone,System::currentTimeMillis);}
            catch(Exception ignored){}
            Reading received=reading;
            main.post(()->{
                busy=false;
                if(!requested.key().equals(city().key())){refresh(false);return;}
                if(!enabled())return;
                if(received!=null){
                    cached=received.current;
                    prefs.edit().putString("forecast",received.hours.toString())
                        .putString("daily",received.days.toString()).putString("zone",received.zone).putString("source",received.source).apply();
                    save(received.current);
                    error="";
                }else error="No se pudo actualizar";
                notifyChanged();
            });
        });
    }
    interface Backup {String read(City city)throws Exception;}
    static final class Reading {
        final Sample current;
        final JSONArray hours,days;
        final String zone,source;
        Reading(Sample current,JSONArray hours,JSONArray days,String zone,String source){
            this.current=current;this.hours=hours;this.days=days;this.zone=zone;this.source=source;
        }
    }
    static Reading fetch(City city,Transport primary,Backup backup,String localZone,java.util.function.LongSupplier clock)throws Exception{
        try{
            String body=primary.read(forecastUrl(city));
            long now=clock.getAsLong();
            JSONObject json=new JSONObject(body);
            String zone=json.optString("timezone",localZone);
            return new Reading(parse(body,city,now),forecast(json,now),dailyForecast(json,now,TimeZone.getTimeZone(zone)),zone,"Open-Meteo");
        }catch(InterruptedException stopped){throw stopped;}
        catch(Exception error){
            String body=backup.read(city);
            return MetNorway.parse(body,city,clock.getAsLong(),localZone);
        }
    }
    private void save(Sample s){try{JSONObject j=new JSONObject();j.put("t",s.temperature).put("code",s.code).put("day",s.day).put("observed",s.observed).put("fetched",s.fetched).put("city",s.cityKey);prefs.edit().putString("cache",j.toString()).apply();}catch(Exception ignored){}}
    static boolean valid(double lat,double lon){return Double.isFinite(lat)&&Double.isFinite(lon)&&lat>=-90&&lat<=90&&lon>=-180&&lon<=180;}
    static String forecastUrl(City city){return "https://api.open-meteo.com/v1/forecast?latitude="+city.lat+"&longitude="+city.lon+"&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code,is_day,precipitation_probability&daily=temperature_2m_min,temperature_2m_max,weather_code&forecast_days=6&temperature_unit=celsius&timeformat=unixtime&timezone=auto";}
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
        URL u=new URL(address);if(!"https".equals(u.getProtocol())||!(u.getHost().equals("ipwho.is")||u.getHost().equals("api.open-meteo.com")||u.getHost().equals("geocoding-api.open-meteo.com")))throw new IOException("Proveedor inválido");
        HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","MOAI-GAMER/Weather");
        try{if(c.getResponseCode()!=200)throw new IOException("Clima no disponible");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Respuesta demasiado grande");out.write(b,0,n);}return out.toString("UTF-8");}}finally{c.disconnect();}
    }
}
