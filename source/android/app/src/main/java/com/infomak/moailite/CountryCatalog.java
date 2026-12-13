package com.infomak.moailite;

import com.infomak.moai.contract.PluginChannel;
import java.text.Normalizer;
import java.util.*;

/** Builds navigation only from channels permitted by the current adult filter. */
public final class CountryCatalog {
    public static final String ALL = "__all_countries__";
    private static final Map<String,String> COUNTRY_NAMES = new HashMap<>();
    private static final Map<String,String> FLAGS = new HashMap<>();
    private static final Map<String,String> ISO_CODES = new HashMap<>();
    private static final java.util.regex.Pattern MARKS=java.util.regex.Pattern.compile("\\p{M}+");
    static {
        Locale spanish = new Locale("es");
        for (String iso : Locale.getISOCountries()) {
            Locale locale = new Locale("",iso);
            String label = locale.getDisplayCountry(spanish);
            ISO_CODES.put(fold(label),iso.toLowerCase(Locale.ROOT));
            COUNTRY_NAMES.put(fold(iso),label);
            COUNTRY_NAMES.put(fold(locale.getISO3Country()),label);
            COUNTRY_NAMES.put(fold(label),label);
            COUNTRY_NAMES.put(fold(locale.getDisplayCountry(Locale.ENGLISH)),label);
            FLAGS.put(label,new String(Character.toChars(0x1F1E6+iso.charAt(0)-'A'))
                    +new String(Character.toChars(0x1F1E6+iso.charAt(1)-'A')));
        }
        COUNTRY_NAMES.put("usa","Estados Unidos");
        COUNTRY_NAMES.put("ee. uu.","Estados Unidos");
        COUNTRY_NAMES.put("eeuu","Estados Unidos");
        COUNTRY_NAMES.put("republica checa",new Locale("","CZ").getDisplayCountry(spanish));
        COUNTRY_NAMES.put("emiratos arabes",new Locale("","AE").getDisplayCountry(spanish));
    }
    private CountryCatalog() {}
    public static String fold(String text) {
        return MARKS.matcher(Normalizer.normalize(text==null?"":text.trim(),Normalizer.Form.NFD))
                .replaceAll("").toLowerCase(Locale.ROOT);
    }
    public static String country(PluginChannel channel) {
        String raw=channel.getPais()==null?"":channel.getPais().trim();
        return raw.isEmpty()?"Sin país":COUNTRY_NAMES.getOrDefault(fold(raw),raw);
    }
    static String iso(String label){
        String key=fold(label);String normalized=COUNTRY_NAMES.getOrDefault(key,label);
        String iso=ISO_CODES.get(fold(normalized));if(iso!=null)return iso;
        switch(key){case "kosovo":return "xk";case "inglaterra":case "england":return "gb-eng";case "escocia":case "scotland":return "gb-sct";case "gales":case "wales":return "gb-wls";case "uk":case "united kingdom":return "gb";default:return "";}
    }
    public static String flag(String label) { return FLAGS.getOrDefault(label,""); }
    public static String category(PluginChannel channel) {
        String raw=channel.getCategoria();
        return raw==null||raw.trim().isEmpty()?"General":raw.trim();
    }
    public static boolean allowed(PluginChannel channel,boolean adult) {
        if(adult)return true;
        return !isAdultLabel(category(channel)) && !isAdultLabel(channel.getPais());
    }
    public static boolean isAdultLabel(String label) {
        return Arrays.asList("adultos","adulto","adult","xxx","+18","18+").contains(fold(label));
    }
    public static LinkedHashMap<String,Integer> countries(List<PluginChannel> channels,boolean adult) {
        Map<String,Integer> grouped=new TreeMap<>();
        for(PluginChannel c:channels)if(allowed(c,adult)){
            String label=country(c);grouped.put(label,grouped.getOrDefault(label,0)+1);
        }
        return new LinkedHashMap<>(grouped);
    }
    public static boolean matchesCountry(PluginChannel channel,String selected) {
        return ALL.equals(selected)||country(channel).equals(selected);
    }
    public static List<String> categories(List<PluginChannel> channels,boolean adult,String selected) {
        Set<String> result=new LinkedHashSet<>();
        for(PluginChannel c:channels)if(allowed(c,adult)&&matchesCountry(c,selected))result.add(category(c));
        return new ArrayList<>(result);
    }
    public static List<PluginChannel> channels(List<PluginChannel> channels,boolean adult,
                                               String selected,String category,String query) {
        List<PluginChannel> out=new ArrayList<>();
        String q=fold(query);
        for(PluginChannel c:channels)
            if(allowed(c,adult)&&matchesCountry(c,selected)
                &&("Todos".equals(category)||category(c).equals(category))
                &&(q.isEmpty()||fold(c.getNombre()).contains(q)))out.add(c);
        return out;
    }
}
