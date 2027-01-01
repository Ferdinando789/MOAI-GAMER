package com.infomak.moailite;

import android.content.Context;
import com.infomak.moai.contract.PluginChannel;
import com.infomak.moai.contract.PluginManifest;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** moai_int 1.0.0 supplies the playable IDs, but only the public manifest has country and category. */
final class InternationalCatalog {
    private InternationalCatalog() {}

    static List<PluginChannel> withMetadata(Context context, PluginManifest plugin) throws Exception {
        if (!SourceChannels.INTERNATIONAL.equals(plugin.getId())) throw new IOException("Fuente internacional inválida");
        List<PluginChannel> channels = plugin.getCanales();
        boolean complete = true;
        for (PluginChannel channel : channels) {
            if (channel.getPais() == null || channel.getPais().trim().isEmpty()) {
                complete = false;
                break;
            }
        }
        if (complete) return channels;

        AtomicFile cache = new AtomicFile(new File(context.getCacheDir(), "moai_int-catalog.json"));
        if (cache.getBaseFile().isFile()) {
            try (InputStream input = cache.openRead()) {
                return merge(plugin, MoaiDarioPluginUpdates.readManifest(SourceChannels.INTERNATIONAL, input));
            } catch (Exception invalidCache) {
                // Mismatched or damaged metadata must never be paired with a new plugin.
                cache.delete();
            }
        }
        JSONObject manifest = MoaiDarioPluginUpdates.officialManifest(SourceChannels.INTERNATIONAL);
        List<PluginChannel> result = merge(plugin, manifest);
        FileOutputStream out = null;
        try {
            out = cache.startWrite();
            out.write(manifest.toString().getBytes("UTF-8"));
            cache.finishWrite(out);
        } catch (IOException error) {
            if (out != null) cache.failWrite(out);
        }
        return result;
    }

    static List<PluginChannel> merge(PluginManifest plugin, JSONObject metadata) throws Exception {
        if (!SourceChannels.INTERNATIONAL.equals(metadata.getString("id"))
                || !plugin.getVersion().equals(metadata.getString("version"))
                || !plugin.getClase().equals(metadata.getString("clase"))) {
            throw new IOException("El catálogo internacional corresponde a otra versión");
        }
        JSONArray channels = metadata.getJSONArray("canales");
        Map<String, JSONObject> byId = new HashMap<>();
        for (int i = 0; i < channels.length(); i++) {
            JSONObject item = channels.getJSONObject(i);
            String id = item.getString("id");
            if (id.isEmpty() || byId.put(id, item) != null) throw new IOException("ID de canal inválido");
        }
        List<PluginChannel> result = new ArrayList<>(channels.length());
        for (PluginChannel original : plugin.getCanales()) {
            JSONObject item = byId.remove(original.getId());
            if (item == null) throw new IOException("Falta el canal en el catálogo internacional");
            String logo = item.optString("logo", "");
            result.add(new PluginChannel(original.getId(), original.getNombre(),
                    logo.startsWith("https://") ? logo : original.getLogo(),
                    item.getString("categoria"), item.getString("pais")));
        }
        if (!byId.isEmpty()) throw new IOException("Catálogo internacional incompleto");
        return result;
    }
}
