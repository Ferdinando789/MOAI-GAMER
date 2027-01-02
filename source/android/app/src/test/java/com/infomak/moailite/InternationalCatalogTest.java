package com.infomak.moailite;

import android.content.Context;
import com.infomak.moai.contract.PluginChannel;
import com.infomak.moai.contract.PluginManifest;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w960dp-h540dp-land-mdpi")
public class InternationalCatalogTest {
    private PluginChannel channel(String id) {
        return new PluginChannel(id, "News24", "", "General", "");
    }

    @Test public void onlyDarioInternationalRemainsAndUsesPreviousSwitch() {
        Context context = RuntimeEnvironment.getApplication();
        PluginChannel old = SourceChannels.wrap("moai_daddylive",channel("42"));
        PluginChannel current = SourceChannels.wrap(SourceChannels.INTERNATIONAL,channel("42"));
        assertEquals("moai_int:42", current.getId());
        assertEquals("42", SourceChannels.localId(current.getId()));
        assertEquals(SourceChannels.INTERNATIONAL_NAME, SourceChannels.label(current.getId()));
        List<PluginChannel> both = Arrays.asList(old, current);
        assertEquals(Collections.singletonList(current),AppOptions.visible(context,both));
        assertFalse(AppOptions.allowed(context,old));
        AppOptions.prefs(context).edit().putBoolean("moai_daddylive",false).apply();
        assertFalse(AppOptions.enabled(context,SourceChannels.INTERNATIONAL));
        assertTrue(AppOptions.visible(context,both).isEmpty());
        AppOptions.prefs(context).edit().putBoolean(AppOptions.optionKey(SourceChannels.INTERNATIONAL),true)
                .putStringSet("hidden_channels",Collections.singleton(old.getId())).apply();
        assertEquals(Collections.singletonList(current),AppOptions.visible(context,both));
    }

    @Test public void australiaUsesMetadataByIdNotPosition() throws Exception {
        PluginManifest plugin = new PluginManifest("moai_int","Moai Internacional","1.0.0",1,1,
                Arrays.asList(channel("au_news24"), channel("au_cricket_gold")), "test.Plugin");
        JSONArray items = new JSONArray()
                .put(new JSONObject().put("id","au_cricket_gold").put("pais","Australia").put("categoria","Deportes"))
                .put(new JSONObject().put("id","au_news24").put("pais","Australia").put("categoria","Noticias"));
        JSONObject data = new JSONObject().put("id","moai_int").put("version","1.0.0")
                .put("clase","test.Plugin").put("canales",items);
        List<PluginChannel> result = InternationalCatalog.merge(plugin,data);
        assertEquals("Noticias",CountryCatalog.category(result.get(0)));
        assertEquals("Australia",CountryCatalog.country(result.get(0)));
        assertEquals("Deportes",CountryCatalog.category(result.get(1)));
        assertEquals(1, CountryCatalog.channels(result,false,"Australia","Noticias","").size());
        data.put("version","1.0.1");
        assertThrows(java.io.IOException.class, () -> InternationalCatalog.merge(plugin,data));
        data.put("version","1.0.0");
        items.getJSONObject(0).put("id","au_news24");
        assertThrows(java.io.IOException.class, () -> InternationalCatalog.merge(plugin,data));
    }
}
