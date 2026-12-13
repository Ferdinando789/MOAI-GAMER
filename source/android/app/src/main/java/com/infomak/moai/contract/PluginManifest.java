package com.infomak.moai.contract;
import java.util.List;
public final class PluginManifest {
    private final String id;
    private final String nombre;
    private final String version;
    private final int minContrato;
    private final int maxContrato;
    private final List<PluginChannel> canales;
    private final String clase;
    private final String tag;
    public PluginManifest(String id, String nombre, String version, int minContrato, int maxContrato, List<PluginChannel> canales, String clase) {
        this(id,nombre,version,minContrato,maxContrato,canales,clase,"");
    }
    public PluginManifest(String id, String nombre, String version, int minContrato, int maxContrato, List<PluginChannel> canales, String clase, String tag) {
        this.id=id; this.nombre=nombre; this.version=version; this.minContrato=minContrato; this.maxContrato=maxContrato; this.canales=canales; this.clase=clase;
        this.tag=tag;
    }
    public String getId(){return id;}
    public String getNombre(){return nombre;}
    public String getVersion(){return version;}
    public int getMinContrato(){return minContrato;}
    public int getMaxContrato(){return maxContrato;}
    public List<PluginChannel> getCanales(){return canales;}
    public String getClase(){return clase;}
    public String getTag(){return tag;}
}
