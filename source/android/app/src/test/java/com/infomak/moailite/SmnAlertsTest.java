package com.infomak.moailite;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SmnAlertsTest {
    private byte[] xml(String text){return text.getBytes(StandardCharsets.UTF_8);}
    private String cap(String type,String id,String references,String status){
        return "<alert xmlns='urn:oasis:names:tc:emergency:cap:1.2'><identifier>"+id
            +"</identifier><status>"+status+"</status><msgType>"+type+"</msgType><scope>Public</scope>"
            +"<references>"+references+"</references><info><language>es-AR</language><category>Met</category><event>Tormentas</event>"
            +"<severity>Severe</severity><onset>2026-12-20T09:00:00-03:00</onset><expires>2026-12-20T23:00:00-03:00</expires>"
            +"<description>Texto oficial de ejemplo</description><area><polygon>-35,-59 -35,-58 -34,-58 -34,-59 -35,-59"
            +"</polygon></area></info></alert>";
    }
    @Test public void appliesOnlyInAreaAndWithinPeriod()throws Exception{
        SmnAlerts.Alert alert=SmnAlerts.parse(xml(cap("Alert","a","","Actual"))).get(0);
        WeatherStore.City local=new WeatherStore.City("Buenos Aires",-34.6,-58.38);
        WeatherStore.City far=new WeatherStore.City("Rosario",-32.95,-60.65);
        assertTrue(alert.affects(local,alert.from));
        assertFalse(alert.affects(far,alert.from));
        assertFalse(alert.affects(local,alert.until));
        assertFalse(alert.affects(local,alert.from-25*3600000L));
        assertEquals("Severa",alert.level());
        assertTrue(SmnAlerts.parse(xml(cap("Alert","a","","Test"))).isEmpty());
    }
    @Test public void cancelRemovesEarlierAlert()throws Exception{
        List<SmnAlerts.Alert> items=new ArrayList<>(SmnAlerts.parse(xml(cap("Alert","a","","Actual"))));
        items.addAll(SmnAlerts.parse(xml(cap("Cancel","b","smn@smn.gob.ar,a,2026-12-20T09:00:00-03:00","Actual"))));
        assertTrue(SmnAlerts.latest(items).isEmpty());
    }
    @Test public void restrictedFeedAndNoExternalEntities()throws Exception{
        String prefix="<rss><channel><title>Servicio Meteorologico Nacional</title><item><link>";
        String suffix="</link></item></channel></rss>";
        String official="https://ssl.smn.gob.ar/feeds/CAP/xml_generados/CAP_1.xml";
        assertEquals(Collections.singletonList(official),SmnAlerts.feedLinks(xml(prefix+official+suffix)));
        try{SmnAlerts.feedLinks(xml(prefix+"https://example.org/a.xml"+suffix));fail();}catch(java.io.IOException expected){}
        try{SmnAlerts.parse(xml("<!DOCTYPE alert SYSTEM 'https://example.org/a'><alert/>"));fail();}catch(java.io.IOException expected){}
    }
}
