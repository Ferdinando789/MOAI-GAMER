package com.infomak.moailite;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.io.IOException;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class MetNorwayTest {
    private static final long NOW=1798848000000L;
    private static final WeatherStore.City CITY=new WeatherStore.City("San Justo",-34.68111,-58.56321);
    private static final String ZONE="America/Argentina/Buenos_Aires";
    private static final String MET="{\"properties\":{\"timeseries\":["+
        "{\"time\":\"2027-01-02T00:00:00Z\",\"data\":{\"instant\":{\"details\":{\"air_temperature\":25}},"+
        "\"next_1_hours\":{\"summary\":{\"symbol_code\":\"partlycloudy_night\"}}}},"+
        "{\"time\":\"2027-01-02T01:00:00Z\",\"data\":{\"instant\":{\"details\":{\"air_temperature\":24}},"+
        "\"next_6_hours\":{\"summary\":{\"symbol_code\":\"rainandthunder_night\"}}}}]}}";

    @Test public void openMeteoRemainsPrimary() throws Exception {
        long sec=NOW/1000;
        String body="{\"timezone\":\""+ZONE+"\",\"current\":{\"time\":"+sec+
            ",\"temperature_2m\":24,\"weather_code\":3,\"is_day\":0}}";
        WeatherStore.Reading result=WeatherStore.fetch(CITY,url->body,c->{fail("No se necesita respaldo");return "";},ZONE,()->NOW);
        assertEquals("Open-Meteo",result.source);
        assertEquals(24,result.current.temperature,0);
    }

    @Test public void metUsesSameCityAndParsesHourlyFallback() throws Exception {
        WeatherStore.Reading result=WeatherStore.fetch(CITY,url->{throw new IOException("HTTP 503");},
            city->{assertEquals(CITY.key(),city.key());return MET;},ZONE,()->NOW);
        assertEquals("MET Norway",result.source);
        assertEquals(ZONE,result.zone);
        assertFalse(result.current.day);
        assertEquals(25,result.current.temperature,0);
        assertEquals(95,result.hours.getJSONArray(0).getInt(2));
        assertTrue(MetNorway.url(CITY).endsWith("lat=-34.6811&lon=-58.5632"));
    }
}
