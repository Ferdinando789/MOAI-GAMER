package com.infomak.moailite;

import com.infomak.moai.contract.PluginChannel;

/** Keeps plugin-local IDs separate and normalizes non-country source groups. */
public final class SourceChannels {
    public static final String INTERNATIONAL_NAME = "Moai Internacional";

    static final String INTERNATIONAL = "moai_daddylive";
    static final String EXTRA = "moai_int";

    // Keep the historical switch and backup key for both international catalogs.
    static String optionKey(String source) {
        return EXTRA.equals(source) ? INTERNATIONAL : source;
    }
    static boolean isInternational(String source) {
        return INTERNATIONAL.equals(optionKey(source));
    }

    private SourceChannels() {}
    public static PluginChannel wrap(String source, PluginChannel c) {
        String country = c.getPais();
        String category = c.getCategoria();
        String folded = CountryCatalog.fold(country);
        if (CountryCatalog.isAdultLabel(country)) category = "Adultos";
        if (folded.isEmpty() || folded.equals("general") || CountryCatalog.isAdultLabel(country))
            country = "Internacional";
        return new PluginChannel(source + ":" + c.getId(), c.getNombre(), logo(source, c), category, country);
    }
    // Artwork updates from dariomadeira/moaiplug_ar commit d69f67c.
    private static String logo(String source, PluginChannel channel) {
        if (!"moai_ar".equals(source)) return channel.getLogo();
        switch (channel.getId()) {
            case "amc_latin_america_1080p":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/3/34/AMC_logo_2019.svg/960px-AMC_logo_2019.svg.png";
            case "axn_latin_america_south_1080p":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/5/52/AXN_logo_%282015%29.svg/960px-AXN_logo_%282015%29.svg.png";
            case "usa_network":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/5/5d/USA_Network_2025_logo.svg/330px-USA_Network_2025_logo.svg.png";
            case "radio_10":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/1/14/Logo-radio10.svg/120px-Logo-radio10.svg.png";
            case "10_cordoba":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1d/Canal_10_C%C3%B3rdoba_%28Logo_2025%29.svg/250px-Canal_10_C%C3%B3rdoba_%28Logo_2025%29.svg.png";
            case "13_rio_cuarto":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b5/Canal_13_R%C3%ADo_Cuarto_%28Logo_2008%29.png/250px-Canal_13_R%C3%ADo_Cuarto_%28Logo_2008%29.png";
            case "2_posadas":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/5/52/Canal_2_Posadas_%28Logo_2022%29.png/330px-Canal_2_Posadas_%28Logo_2022%29.png";
            case "50_ng_federal":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/e/ed/Norte_Grande_Federal.png/250px-Norte_Grande_Federal.png";
            case "7_bahia_blanca":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/4/45/Eltrece_logotipo_2018.png/500px-Eltrece_logotipo_2018.png";
            case "7_jujuy":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9c/Canal_Siete_Jujuy_%28Logo_2026%29.png/330px-Canal_Siete_Jujuy_%28Logo_2026%29.png";
            case "e_latin_america_1080p":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/9/96/E%21_Logo_2012.svg/500px-E%21_Logo_2012.svg.png";
            case "fx_latin_america_south_720p":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/4/4d/FX_International_logo.svg/960px-FX_International_logo.svg.png";
            case "mtv_latin_america_1080p":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/6/68/MTV_2021_%28brand_version%29.svg/960px-MTV_2021_%28brand_version%29.svg.png";
            case "tve":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e7/TVE.svg/1920px-TVE.svg.png";
            case "mega_tv":
                return "https://upload.wikimedia.org/wikipedia/commons/thumb/8/8c/MEGA.svg/1280px-MEGA.svg.png";
            default:
                return channel.getLogo();
        }
    }
    public static String source(String id) {
        int split = id.indexOf(':');
        return split < 0 ? "moai_ar" : id.substring(0, split);
    }
    /** User-facing origin of a channel; never guess DaddyLive from its title. */
    public static String label(String id) {
        String origin = source(id);
        if (isInternational(origin)) return INTERNATIONAL_NAME;
        if ("moai_ar".equals(origin)) return "Moai Argentina";
        return origin.isEmpty() ? "Otra fuente" : origin.replace('_', ' ');
    }
    public static String localId(String id) {
        int split = id.indexOf(':');
        return split < 0 ? id : id.substring(split + 1);
    }
}
