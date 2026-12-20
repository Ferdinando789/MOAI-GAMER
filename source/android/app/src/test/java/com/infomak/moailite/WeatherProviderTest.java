package com.infomak.moailite;

import java.io.IOException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class WeatherProviderTest {
    private static final long NOW=1_799_000_000_000L;
    private static final String GATEWAY="https://weather.example.org/forecast";
    private static final String FORECAST=
        "{\"timezone\":\"America/Argentina/Buenos_Aires\","
        +"\"current\":{\"time\":1799000000,\"temperature_2m\":25,\"weather_code\":1,\"is_day\":1},"
        +"\"hourly\":{\"time\":[1799003600],\"temperature_2m\":[26],\"weather_code\":[1],\"is_day\":[1]}}";
    private WeatherStore.City autoCity()throws Exception{
        return WeatherStore.detected("{\"success\":true,\"city\":\"Buenos Aires\",\"latitude\":-34.6037,\"longitude\":-58.3816}");
    }
    @Test public void usesDetectedCityWithMeteored()throws Exception{
        WeatherStore.Forecast forecast=WeatherStore.fetch(autoCity(),GATEWAY,url->{
            assertEquals(GATEWAY+"?latitude=-34.6&longitude=-58.38",url);
            return FORECAST;
        },url->{fail("No se necesita Open-Meteo");return "";},()->NOW);
        assertEquals("Meteored",forecast.source);
        assertEquals(1,forecast.hours.length());
        assertEquals("25 °C",forecast.sample.temperature(NOW));
    }
    @Test public void fallsBackForNetworkErrorsAndInvalidPayloads()throws Exception{
        for(String body:new String[]{null,"{}",FORECAST.replace("1799000000","1798000000")}){
            WeatherStore.Forecast forecast=WeatherStore.fetch(autoCity(),GATEWAY,url->{
                if(body==null)throw new IOException("HTTP 429");
                return body;
            },url->{
                assertTrue(url.contains("latitude=-34.6&longitude=-58.38"));
                return FORECAST;
            },()->NOW);
            assertEquals("Open-Meteo",forecast.source);
        }
    }
    @Test public void emptyConfigurationMakesNoPrimaryRequest()throws Exception{
        WeatherStore.Forecast forecast=WeatherStore.fetch(autoCity(),"",url->{fail();return "";},url->FORECAST,()->NOW);
        assertEquals("Open-Meteo",forecast.source);
    }
}
