package com.infomak.moai.contract;
import java.util.Map;
public final class ResolveResult {
    private final String url;
    private final Map<String,String> headers;
    private final DrmInfo drm;
    private final String format;
    private final long ttlMs;
    public ResolveResult(String url, Map<String,String> headers, DrmInfo drm, String format, long ttlMs) {
        this.url=url; this.headers=headers; this.drm=drm; this.format=format; this.ttlMs=ttlMs;
    }
    public String getUrl(){return url;}
    public Map<String,String> getHeaders(){return headers;}
    public DrmInfo getDrm(){return drm;}
    public String getFormat(){return format;}
    public long getTtlMs(){return ttlMs;}
}
