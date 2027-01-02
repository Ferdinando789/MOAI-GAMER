package com.infomak.moailite;

import android.content.Context;
import com.infomak.moai.contract.PluginChannel;
import com.infomak.moai.contract.PluginManifest;
import com.infomak.moai.contract.ResolveResult;
import java.util.*;
import java.util.concurrent.*;

/** Independent source caches: failure of one extension does not hide the other. */
public final class SourceManager {
    private final Map<String, PluginManager> sources = new LinkedHashMap<>();
    private volatile String warning = "";
    private final Context context;
    private final Map<String,List<PluginChannel>> catalogs=new LinkedHashMap<>();
    private volatile List<PluginChannel> snapshot=Collections.emptyList();

    public SourceManager(Context context) {
        this.context=context.getApplicationContext();
        sources.put("moai_ar", new PluginManager(context));
        String international = "https://raw.githubusercontent.com/dariomadeira/moai_int/main/";
        sources.put(SourceChannels.INTERNATIONAL, new PluginManager(context, SourceChannels.INTERNATIONAL,
                international + "manifest.json", international + "plugin.dex"));
    }

    private List<PluginChannel> load(String source) throws Exception {
        PluginManifest manifest = sources.get(source).updateAndLoad();
        List<PluginChannel> channels = SourceChannels.INTERNATIONAL.equals(source)
                ? InternationalCatalog.withMetadata(context, manifest) : manifest.getCanales();
        if (channels.isEmpty()) throw new IllegalStateException("Catálogo vacío");
        List<PluginChannel> items = new ArrayList<>(channels.size());
        for (PluginChannel channel : channels) items.add(SourceChannels.wrap(source, channel));
        return items;
    }

    public synchronized List<PluginChannel> updateAndLoad() throws Exception {
        List<String> active = new ArrayList<>();
        for (String source : sources.keySet()) {
            if (AppOptions.enabled(context, source)) active.add(source);
        }
        return loadSources(active);
    }

    public synchronized String refresh(String id) throws Exception {
        if (!sources.containsKey(id)) throw new IllegalArgumentException("Fuente desconocida");
        loadSources(Collections.singletonList(id));
        return warning;
    }

    private List<PluginChannel> loadSources(List<String> requested) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(sources.size());
        Map<String, Future<List<PluginChannel>>> pending = new LinkedHashMap<>();
        List<String> failed = new ArrayList<>();
        try {
            for (String source : requested) pending.put(source, executor.submit(() -> load(source)));
            for (Map.Entry<String, Future<List<PluginChannel>>> entry : pending.entrySet()) {
                try {
                    // Keep the previous list when just one provider fails to refresh.
                    catalogs.put(entry.getKey(), entry.getValue().get());
                } catch (ExecutionException error) {
                    failed.add(SourceChannels.isInternational(entry.getKey())
                            ? SourceChannels.INTERNATIONAL_NAME : "Moai Argentina");
                }
            }
        } finally {
            executor.shutdownNow();
        }
        List<PluginChannel> all = new ArrayList<>();
        for (String source : sources.keySet()) {
            if (AppOptions.enabled(context, source) && catalogs.containsKey(source)) all.addAll(catalogs.get(source));
        }
        snapshot = Collections.unmodifiableList(all);
        warning = failed.isEmpty() ? "" : "No se pudo actualizar: " + String.join(", ", failed);
        if (all.isEmpty() && !failed.isEmpty() && failed.size() == requested.size()) throw new IllegalStateException(warning);
        return all;
    }

    public String getWarning() { return warning; }
    public List<PluginChannel> snapshot() { return snapshot; }

    public ResolveResult resolve(String id) throws Exception {
        PluginManager source = sources.get(SourceChannels.source(id));
        if(!AppOptions.enabled(context,SourceChannels.source(id)))throw new IllegalStateException("Extensión desactivada");
        if (source == null) throw new IllegalArgumentException("Fuente desconocida");
        return source.resolve(SourceChannels.localId(id));
    }
}
