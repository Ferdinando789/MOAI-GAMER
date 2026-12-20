package com.infomak.moailite;

import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/** Locationforecast fallback. Uses the provider's expiry and revalidates cached data. */
final class MetNorway {
    private static final String BASE="https://api.met.no/weatherapi/locationforecast/2.0/compact";
    private static final String AGENT="MOAI-GAMER/0.1.131 (https://github.com/Ferdinando789/MOAI-GAMER)";
    private final SharedPreferences prefs;

    MetNorway(SharedPreferences prefs){this.prefs=prefs;}

    static String url(WeatherStore.City city){
        return String.format(Locale.ROOT,"%s?lat=%.4f&lon=%.4f",BASE,city.lat,city.lon);
    }

    String read(WeatherStore.City city)throws Exception{
        String address=url(city);
        boolean same=address.equals(prefs.getString("met_address",""));
        String body=same?prefs.getString("met_body",""):"";
        long now=System.currentTimeMillis();
        if(!body.isEmpty()&&now<prefs.getLong("met_expires",0))return body;
        if(now<prefs.getLong("met_retry",0))throw new IOException("MET Norway en espera");
        HttpURLConnection connection=(HttpURLConnection)new URL(address).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestProperty("User-Agent",AGENT);
        connection.setRequestProperty("Accept","application/json");
        if(!body.isEmpty()){
            String modified=prefs.getString("met_modified","");
            if(!modified.isEmpty())connection.setRequestProperty("If-Modified-Since",modified);
        }
        try{
            int code=connection.getResponseCode();
            long expires=connection.getExpiration();
            if(expires<=now)expires=now+WeatherStore.REFRESH_MS;
            if(code==304&&!body.isEmpty()){
                prefs.edit().putLong("met_expires",expires).apply();
                return body;
            }
            if(code!=200){
                if(code==429||code==503){
                    long seconds=0;
                    try{seconds=Long.parseLong(connection.getHeaderField("Retry-After"));}catch(NumberFormatException ignored){}
                    long delay=seconds>0?Math.min(seconds,86400)*1000:WeatherStore.REFRESH_MS;
                    prefs.edit().putLong("met_retry",Math.max(now+delay,connection.getHeaderFieldDate("Retry-After",0))).apply();
                }
                throw new IOException("MET Norway HTTP "+code);
            }
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];
                for(int n;(n=in.read(b))!=-1;){
                    if(out.size()+n>256*1024)throw new IOException("Pronóstico demasiado grande");
                    out.write(b,0,n);
                }
                body=new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
            String modified=connection.getHeaderField("Last-Modified");
            prefs.edit().putString("met_address",address).putString("met_body",body)
                .putString("met_modified",modified==null?"":modified).putLong("met_expires",expires).remove("met_retry").apply();
            return body;
        }finally{connection.disconnect();}
    }

    static WeatherStore.Reading parse(String body,WeatherStore.City city,long now,String zone)throws Exception{
        JSONArray series=new JSONObject(body).getJSONObject("properties").getJSONArray("timeseries");
        SimpleDateFormat time=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.ROOT);
        time.setLenient(false);
        time.setTimeZone(TimeZone.getTimeZone("UTC"));
        WeatherStore.Sample current=null;
        JSONArray hours=new JSONArray();
        for(int i=0;i<series.length();i++){
            JSONObject hour=series.getJSONObject(i);
            long timestamp=time.parse(hour.getString("time")).getTime();
            if(timestamp<now-WeatherStore.MAX_AGE_MS||timestamp>now+86400000L)continue;
            JSONObject data=hour.getJSONObject("data");
            double temp=data.getJSONObject("instant").getJSONObject("details").getDouble("air_temperature");
            if(!Double.isFinite(temp)||temp<-100||temp>70)continue;
            String symbol="";
            for(String key:new String[]{"next_1_hours","next_6_hours","next_12_hours"}){
                JSONObject period=data.optJSONObject(key);
                JSONObject summary=period==null?null:period.optJSONObject("summary");
                if(summary!=null){symbol=summary.optString("symbol_code");if(!symbol.isEmpty())break;}
            }
            int iconCode=conditionCode(symbol);
            if(iconCode<0)continue;
            int day=symbol.endsWith("_night")||symbol.endsWith("_polartwilight")?0:1;
            if(timestamp<=now+300_000L&&(current==null||timestamp>current.observed))
                current=new WeatherStore.Sample(temp,iconCode,day==1,timestamp,now,city.key());
            if(timestamp>now&&hours.length()<12)
                hours.put(new JSONArray().put(timestamp).put(Math.round(temp)).put(iconCode).put(day));
        }
        if(current==null)throw new IOException("Pronóstico de MET Norway sin dato vigente");
        return new WeatherStore.Reading(current,hours,zone,"MET Norway");
    }

    static int conditionCode(String symbol){
        String name=symbol.split("_",2)[0];
        if(name.contains("thunder"))return 95;
        if(name.contains("snow"))return 73;
        if(name.contains("sleet"))return 66;
        if(name.contains("rain"))return name.startsWith("light")?61:name.startsWith("heavy")?65:63;
        switch(name){
            case "clearsky":return 0;
            case "fair":return 1;
            case "partlycloudy":return 2;
            case "cloudy":return 3;
            case "fog":return 45;
            default:return -1;
        }
    }
}
