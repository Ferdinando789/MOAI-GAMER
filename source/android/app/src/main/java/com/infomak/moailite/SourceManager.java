package com.infomak.moailite;

import android.content.Context;
import com.infomak.moai.contract.PluginChannel;
import com.infomak.moai.contract.ResolveResult;
import java.util.*;
import java.util.concurrent.*;

/** Independent source caches: failure of one extension does not hide the other. */
public final class SourceManager {
    private final Map<String, PluginManager> sources = new LinkedHashMap<>();
    private volatile String warning = "";
    private final Context context;
    final PuntoPlayPlugin punto;
    private final Map<String,List<PluginChannel>> catalogs=new LinkedHashMap<>();
    private volatile List<PluginChannel> snapshot=Collections.emptyList();

    public SourceManager(Context context) {
        this.context=context.getApplicationContext();
        punto=new PuntoPlayPlugin(this.context);
        sources.put("moai_ar", new PluginManager(context));
        String base = "https://raw.githubusercontent.com/dariomadeira/moaiplug_daddylive/main/";
        sources.put("moai_daddylive", new PluginManager(context, "moai_daddylive", base + "manifest.json", base + "plugin.dex"));
    }
    public synchronized List<PluginChannel> updateAndLoad() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(sources.size());
        Map<String, Future<List<PluginChannel>>> pending = new LinkedHashMap<>();
        try {
            for (Map.Entry<String, PluginManager> entry : sources.entrySet()) {
                if(!AppOptions.enabled(context,entry.getKey()))continue;
                pending.put(entry.getKey(), executor.submit(() -> entry.getValue().updateAndLoad().getCanales()));
            }
            List<PluginChannel> channels = new ArrayList<>();
            List<String> failed = new ArrayList<>();
            for (Map.Entry<String, Future<List<PluginChannel>>> entry : pending.entrySet()) {
                try {
                    List<PluginChannel> items=new ArrayList<>();
                    for (PluginChannel channel : entry.getValue().get())items.add(SourceChannels.wrap(entry.getKey(),channel));
                    catalogs.put(entry.getKey(),items);channels.addAll(items);
                } catch (ExecutionException e) {
                    failed.add(entry.getKey().equals("moai_ar") ? "Moai Argentina" : "DaddyLive");
                }
            }
            if(AppOptions.enabled(context,PuntoPlayPlugin.ID)){
                try{channels.addAll(punto.load());}
                catch(java.io.IOException e){failed.add("Punto Play Plus");}
            }
            warning = failed.isEmpty() ? "" : "Fuente no disponible: " + String.join(", ", failed);
            snapshot=Collections.unmodifiableList(new ArrayList<>(channels));
            if (channels.isEmpty()&&!failed.isEmpty()) throw new IllegalStateException(warning);
            return channels;
        } finally { executor.shutdownNow(); }
    }
    public String getWarning() { return warning; }
    public List<PluginChannel> snapshot(){return snapshot;}
    public synchronized void refresh(String id)throws Exception{
        List<PluginChannel> items=new ArrayList<>();for(PluginChannel c:sources.get(id).updateAndLoad().getCanales())items.add(SourceChannels.wrap(id,c));catalogs.put(id,items);
        List<PluginChannel> all=new ArrayList<>();for(String source:sources.keySet())if(AppOptions.enabled(context,source)&&catalogs.containsKey(source))all.addAll(catalogs.get(source));
        if(AppOptions.enabled(context,PuntoPlayPlugin.ID))all.addAll(punto.load());
        snapshot=Collections.unmodifiableList(all);
    }
    public ResolveResult resolve(String id) throws Exception {
        PluginManager source = sources.get(SourceChannels.source(id));
        if(!AppOptions.enabled(context,SourceChannels.source(id)))throw new IllegalStateException("Extensión desactivada");
        if(PuntoPlayPlugin.ID.equals(SourceChannels.source(id)))return punto.resolve(SourceChannels.localId(id));
        if (source == null) throw new IllegalArgumentException("Fuente desconocida");
        return source.resolve(SourceChannels.localId(id));
    }
}
