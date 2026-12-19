package com.infomak.moailite;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class PuntoPlayTest {
    private InputStream stream(String text){return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));}
    @Test public void keepsListAndFavorites() throws Exception {
        Context c=RuntimeEnvironment.getApplication();
        PuntoPlayPlugin plugin=new PuntoPlayPlugin(c);
        String row="#EXTINF:-1 tvg-country=\"Argentina\" group-title=\"Aire\" tvg-id=\"a\",Señal\r\nhttps://example.org/a.m3u8\r\n";
        assertEquals(1,plugin.install(stream("\ufeff#EXTM3U\r\n"+row+row)));
        String id=plugin.load().get(0).getId();
        assertEquals("Punto Play Plus",SourceChannels.label(id));
        assertEquals("Argentina",plugin.load().get(0).getPais());
        for(String bad:new String[]{"[]","{}", "#EXTM3U\n#EXTINF:-1,X\nfile:///bad","<html>"}){
            try{plugin.install(stream(bad));fail();}catch(IOException expected){}
        }
        plugin=new PuntoPlayPlugin(c);
        assertEquals(id,plugin.load().get(0).getId());
        assertEquals("hls",plugin.resolve(SourceChannels.localId(id)).getFormat());
        plugin.install(stream("{\"canales\":[{\"id\":\"a\",\"nombre\":\"Otro\",\"url\":\"https://example.org/b.mpd\"}]}"));
        assertEquals(id,plugin.load().get(0).getId());
        assertEquals("dash",plugin.resolve(SourceChannels.localId(id)).getFormat());
    }
    @Test public void standalone() throws Exception {
        Context c=RuntimeEnvironment.getApplication();
        AppOptions.prefs(c).edit().putBoolean("moai_ar",false).putBoolean("moai_daddylive",false).commit();
        SourceManager m=new SourceManager(c);
        m.punto.install(stream("#EXTM3U\n#EXTINF:-1 group-title=\"Adultos\",Prueba\nhttps://example.org/test.m3u8"));
        String id=m.updateAndLoad().get(0).getId();
        assertFalse(CountryCatalog.allowed(m.snapshot().get(0),false));
        assertEquals("https://example.org/test.m3u8",m.resolve(id).getUrl());
        AppOptions.prefs(c).edit().putBoolean(PuntoPlayPlugin.ID,false).commit();
        assertTrue(m.updateAndLoad().isEmpty());
        try{m.resolve(id);fail();}catch(IllegalStateException expected){}
    }
}
