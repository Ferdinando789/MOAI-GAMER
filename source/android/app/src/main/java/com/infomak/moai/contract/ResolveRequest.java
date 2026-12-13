package com.infomak.moai.contract;
public final class ResolveRequest {
    private final String channelId;
    private final int fallbackIndex;
    public ResolveRequest(String channelId, int fallbackIndex) { this.channelId = channelId; this.fallbackIndex = fallbackIndex; }
    public String getChannelId() { return channelId; }
    public int getFallbackIndex() { return fallbackIndex; }
}
