package com.infomak.moai.contract;
public final class DrmInfo {
    private final String tipo;
    private final String licenceUrl;
    public DrmInfo(String tipo, String licenceUrl) { this.tipo = tipo; this.licenceUrl = licenceUrl; }
    public String getTipo() { return tipo; }
    public String getLicenceUrl() { return licenceUrl; }
}
