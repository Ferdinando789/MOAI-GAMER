package com.infomak.moai.contract;
public interface IPlugin {
    PluginManifest manifest();
    ResolveResult resolve(ResolveRequest request);
}
