package com.infomak.moai.contract;
public final class PluginChannel {
    private final String id;
    private final String nombre;
    private final String logo;
    private final String categoria;
    private final String pais;
    public PluginChannel(String id, String nombre, String logo, String categoria, String pais) {
        this.id=id; this.nombre=nombre; this.logo=logo; this.categoria=categoria; this.pais=pais;
    }
    public String getId(){return id;}
    public String getNombre(){return nombre;}
    public String getLogo(){return logo;}
    public String getCategoria(){return categoria;}
    public String getPais(){return pais;}
}
