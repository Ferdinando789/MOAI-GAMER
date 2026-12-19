package com.infomak.moailite;

import com.infomak.moai.contract.PluginChannel;

/** Keeps plugin-local IDs separate and normalizes non-country source groups. */
public final class SourceChannels {
    private SourceChannels() {}
    public static PluginChannel wrap(String source, PluginChannel c) {
        String country = c.getPais();
        String category = c.getCategoria();
        String folded = CountryCatalog.fold(country);
        if (CountryCatalog.isAdultLabel(country)) category = "Adultos";
        if (folded.isEmpty() || folded.equals("general") || CountryCatalog.isAdultLabel(country))
            country = "Internacional";
        return new PluginChannel(source + ":" + c.getId(), c.getNombre(), c.getLogo(), category, country);
    }
    public static String source(String id) {
        int split = id.indexOf(':');
        return split < 0 ? "moai_ar" : id.substring(0, split);
    }
    /** User-facing origin of a channel; never guess DaddyLive from its title. */
    public static String label(String id) {
        String origin = source(id);
        if (PuntoPlayPlugin.ID.equals(origin)) return "Punto Play Plus";
        if ("moai_daddylive".equals(origin)) return "DaddyLive";
        if ("moai_ar".equals(origin)) return "Moai Argentina";
        return origin.isEmpty() ? "Otra fuente" : origin.replace('_', ' ');
    }
    public static String localId(String id) {
        int split = id.indexOf(':');
        return split < 0 ? id : id.substring(split + 1);
    }
}
