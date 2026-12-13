package com.bruz.factions;
import com.bruz.factions.core.State;
import com.bruz.factions.core.ClaimOutline;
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
    private record Territory(String dimension,String faction,String group){}
    private record Session(ServerPlayer player,String dimension){}
    private final Map<UUID,Session> sessions=new HashMap<>();
    private final Map<UUID,Map<String,ServerPolygon>> sent=new HashMap<>();
    private final Map<UUID,Long> revisions=new HashMap<>();
    private int cursor;
    private long geometryRevision=-1;
    private record GeometryKey(Territory territory,List<ClaimOutline.Point> chunks){}
    private final Map<GeometryKey,List<OverlayPolygon>> geometry=new HashMap<>();
    private final Map<Territory,List<State.Claim>> territoryIndex=new HashMap<>();
    public String getModId(){return BruzFactions.ID;}
    public void initialize(IServerAPI serverApi){
        api=serverApi.getOverlayApi();
        BruzFactions.LOGGER.info("BruzFactions JourneyMap server overlay API initialized");
        ClaimMapBridge.available=true;
        ClaimMapBridge.invalidate=id->{revisions.remove(id);sent.remove(id);};
        ClaimMapBridge.sync=this::tick;
        ClaimMapBridge.reset=()->{sent.clear();revisions.clear();sessions.clear();geometry.clear();territoryIndex.clear();geometryRevision=-1;cursor=0;};
    }
    private void tick(MinecraftServer server){
        if(!BruzFactions.active())return;
        var players=server.getPlayerList().getPlayers();
        if(players.isEmpty()){sent.clear();revisions.clear();sessions.clear();cursor=0;geometry.clear();territoryIndex.clear();geometryRevision=-1;return;}
        long rev=BruzFactions.mapRevision;
        if(geometryRevision!=rev){geometry.clear();territoryIndex.clear();for(var dim:BruzFactions.state().claims.values())for(var c:dim.values())territoryIndex.computeIfAbsent(new Territory(c.dimension,c.faction,c.group),k->new ArrayList<>()).add(c);geometryRevision=rev;}
        // Bound polygon rebuilds per tick and rotate fairly through the online roster.
        int budget=4,visited=0,size=players.size();
        cursor=Math.floorMod(cursor,size);
        while(visited<size&&budget>0){
            ServerPlayer p=players.get(cursor);cursor=(cursor+1)%size;visited++;
            UUID id=p.getUUID();if(p.tickCount<40)continue;
            var session=new Session(p,p.level().dimension().location().toString());
            if(!session.equals(sessions.put(id,session))){sent.remove(id);revisions.remove(id);}
            if(Objects.equals(revisions.get(id),rev))continue;
            budget--;
            try{refresh(p);revisions.put(id,rev);}catch(RuntimeException e){BruzFactions.LOGGER.warn("Claim overlay sync failed",e);sent.remove(id);revisions.remove(id);}
        }
        if(server.getTickCount()%100==0){
            var online=new HashSet<UUID>();for(var p:players)online.add(p.getUUID());
            sent.keySet().retainAll(online);revisions.keySet().retainAll(online);sessions.keySet().retainAll(online);
        }
    }
    private void refresh(ServerPlayer p){
        var id=p.getUUID();var st=BruzFactions.state();
        Map<String,ServerPolygon> next=new HashMap<>();
        // Visibility is applied before geometric merging; hidden chunks must
        // never contribute to an outsider's fill, outline, tooltip or hole.
        String playerId=id.toString();
        State.Faction member=st.factionOf(playerId);
        if(!ClaimMapBridge.disabled.contains(id))for(var entry:territoryIndex.entrySet()){
            var territory=entry.getKey();var allClaims=entry.getValue();
            var f=st.factions.get(territory.faction);if(f==null)continue;
            var g=territory.group==null?null:f.groups.get(territory.group);
            String mode=g==null?"inherit":g.mapVisibility;
            if(mode==null||mode.equals("inherit"))mode=f.mapVisibility;
            List<State.Claim> claims;
            if(member==f||"public".equals(mode))claims=allClaims;
            else if("shared".equals(mode))claims=allClaims.stream().filter(c->st.mapVisible(c,playerId)).toList();
            else continue;
            if(claims.isEmpty())continue;
            String key="territory:"+territory.dimension+":"+f.id+":"+(g==null?"ungrouped":g.id);
            var chunks=claims.stream().map(c->new ClaimOutline.Point(c.x>>4,c.z>>4)).sorted(Comparator.comparingInt(ClaimOutline.Point::x).thenComparingInt(ClaimOutline.Point::z)).toList();
            // Cache only geometry from already visibility-filtered chunks, never a broader set.
            var geometryKey=new GeometryKey(territory,chunks);var polygons=geometry.get(geometryKey);
            if(polygons==null){polygons=ClaimOutline.merge(chunks).stream()
                .map(poly->new OverlayPolygon(ring(poly.outer()),poly.holes().stream().map(ClaimMapPlugin::ring).toList())).toList();
                if(geometry.size()<128&&chunks.size()<=4096)geometry.put(geometryKey,polygons);}
            var format=ChatFormatting.getByName(g==null?f.color:g.color);
            int color=format==null||format.getColor()==null?0xFFFFFF:format.getColor();
            String label=g==null?f.name:g.name;
            if(g==null&&claims.size()==1&&!claims.getFirst().displayName().equals(claims.getFirst().defaultName()))label=claims.getFirst().displayName();
            // Keep long coordinate identifiers out of the map labels.
            String title=f.name+(g==null?"":" / "+g.name)+" • "+claims.size()+(claims.size()==1?" chunk":" chunks");
            if(claims.size()==1)title+=" / "+claims.getFirst().displayName();
            var props=new OverlayShapeProps(color,0.16f,color,2.0f,0.95f,1000,2,16384,EnumSet.of(Context.UI.Fullscreen,Context.UI.Minimap),EnumSet.allOf(Context.MapType.class),label,title);
            var dimension=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(territory.dimension));
            next.put(key,new ServerPolygon(key,dimension,polygons,props));
        }
        var old=sent.get(id);
        if(old==null){api.clearAll(p,getModId());old=Map.of();}
        for(String key:old.keySet())if(!next.containsKey(key))api.remove(p,getModId(),key);
        for(var e:next.entrySet())if(!e.getValue().equals(old.get(e.getKey())))api.show(p,getModId(),e.getValue());
        sent.put(id,next);
    }
    private static OverlayPoints ring(List<ClaimOutline.Point> points){
        return new OverlayPoints(points.stream().map(p->BlockPos.asLong(p.x()*16,64,p.z()*16)).toList());
    }
}
