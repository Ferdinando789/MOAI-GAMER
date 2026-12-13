package com.infomak.moailite;
import com.infomak.moai.contract.PluginChannel;
import java.util.*;
public final class ChannelNavigation {
    private ChannelNavigation(){}
    public static PluginChannel step(List<PluginChannel> list,String id,int delta){if(list.isEmpty())return null;int p=-1;for(int i=0;i<list.size();i++)if(list.get(i).getId().equals(id)){p=i;break;}if(p<0)return list.get(delta>0?0:list.size()-1);return list.get(Math.floorMod(p+delta,list.size()));}
    public static List<PluginChannel> order(List<PluginChannel> catalog,List<String> ids){if(ids==null)return new ArrayList<>(catalog);Map<String,PluginChannel> map=new HashMap<>();for(PluginChannel p:catalog)map.put(p.getId(),p);List<PluginChannel> out=new ArrayList<>();for(String id:ids){PluginChannel p=map.remove(id);if(p!=null)out.add(p);}return out;}
    public static void move(List<PluginChannel> list,String id,int delta){for(int i=0;i<list.size();i++)if(list.get(i).getId().equals(id)){int to=Math.max(0,Math.min(list.size()-1,i+delta));Collections.swap(list,i,to);return;}}
}
