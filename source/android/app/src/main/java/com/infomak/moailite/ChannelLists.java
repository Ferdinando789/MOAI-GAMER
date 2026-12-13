package com.infomak.moailite;
import com.infomak.moai.contract.PluginChannel;
import java.util.*;

public final class ChannelLists {
    private ChannelLists() {}
    public static List<PluginChannel> visit(List<PluginChannel> history,PluginChannel channel) {
        List<PluginChannel> out=new ArrayList<>();out.add(channel);
        for(PluginChannel c:history)if(!c.getId().equals(channel.getId())&&out.size()<20)out.add(c);
        return out;
    }
    public static PluginChannel previous(List<PluginChannel> history,String current,boolean adult) {
        for(PluginChannel c:history)if(!c.getId().equals(current)&&CountryCatalog.allowed(c,adult))return c;
        return null;
    }
    public static List<PluginChannel> visible(List<PluginChannel> saved,List<PluginChannel> catalog,boolean adult) {
        Map<String,PluginChannel> byId=new HashMap<>();for(PluginChannel c:catalog)byId.put(c.getId(),c);
        List<PluginChannel> out=new ArrayList<>();
        for(PluginChannel old:saved){PluginChannel c=byId.get(old.getId());if(c!=null&&CountryCatalog.allowed(c,adult))out.add(c);}
        return out;
    }
}
