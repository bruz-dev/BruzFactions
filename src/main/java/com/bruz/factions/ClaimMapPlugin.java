package com.bruz.factions;
import com.bruz.factions.core.State;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.server.*;
import journeymap.api.v2.server.overlay.*;
import journeymap.api.v2.client.display.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.ChatFormatting;
import java.util.*;

@JourneyMapPlugin(apiVersion="2.0.0")
public final class ClaimMapPlugin implements IServerPlugin {
    private IServerOverlayAPI api;
    private final Map<UUID,Map<String,ServerPolygon>> sent=new HashMap<>();
    private final Map<UUID,Long> revisions=new HashMap<>();
    public String getModId(){return BruzFactions.ID;}
    public void initialize(IServerAPI serverApi){
        api=serverApi.getOverlayApi();
        BruzFactions.LOGGER.info("BruzFactions JourneyMap server overlay API initialized");
        ClaimMapBridge.available=true;
        ClaimMapBridge.invalidate=id->{revisions.remove(id);sent.remove(id);};
        ClaimMapBridge.sync=this::tick;
        ClaimMapBridge.reset=()->{sent.clear();revisions.clear();};
    }
    private void tick(MinecraftServer server){
        if(!BruzFactions.active())return;
        var online=new HashSet<UUID>();
        for(var p:server.getPlayerList().getPlayers()){
            UUID id=p.getUUID();online.add(id);
            if(p.tickCount<40)continue;
            long rev=FactionCommands.revision;
            if(Objects.equals(revisions.get(id),rev))continue;
            try{refresh(p);revisions.put(id,rev);}catch(RuntimeException e){BruzFactions.LOGGER.warn("Claim overlay sync failed",e);sent.remove(id);revisions.remove(id);}
        }
        sent.keySet().retainAll(online);revisions.keySet().retainAll(online);
    }
    private void refresh(ServerPlayer p){
        var id=p.getUUID();var st=BruzFactions.state();
        Map<String,ServerPolygon> next=new HashMap<>();
        if(!ClaimMapBridge.disabled.contains(id))for(var dim:st.claims.values())for(var c:dim.values()){
            if(!st.mapVisible(c,id.toString()))continue;
            var f=st.factions.get(c.faction);var g=c.group==null?null:f.groups.get(c.group);
            String key="claim:"+c.ref();
            int x=c.x&~15,z=c.z&~15,y=64;
            var ring=new OverlayPoints(List.of(BlockPos.asLong(x,y,z),BlockPos.asLong(x+16,y,z),BlockPos.asLong(x+16,y,z+16),BlockPos.asLong(x,y,z+16)));
            var format=ChatFormatting.getByName(g==null?f.color:g.color);
            int color=format==null||format.getColor()==null?0xFFFFFF:format.getColor();
            String label=c.name.isBlank()?(g==null?f.name:g.name):c.name;
            var props=new OverlayShapeProps(color,0.20f,color,1.5f,0.9f,1000,2,16384,EnumSet.of(Context.UI.Fullscreen,Context.UI.Minimap),EnumSet.allOf(Context.MapType.class),label,f.name+(g==null?"":" / "+g.name));
            var dimension=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(c.dimension));
            next.put(key,new ServerPolygon(key,dimension,List.of(new OverlayPolygon(ring,List.of())),props));
        }
        var old=sent.get(id);
        if(old==null){api.clearAll(p,getModId());old=Map.of();}
        for(String key:old.keySet())if(!next.containsKey(key))api.remove(p,getModId(),key);
        for(var e:next.entrySet())if(!e.getValue().equals(old.get(e.getKey())))api.show(p,getModId(),e.getValue());
        sent.put(id,next);
    }
}
