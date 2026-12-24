package com.bruz.factions;

import com.bruz.factions.core.State;
import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.*;
import com.google.gson.Gson;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;
import java.util.function.Consumer;

public final class GuiNetwork {
    private static final Gson JSON=new Gson();
    private static final int LIMIT=128, MAX_JSON=220000;
    public static Consumer<GuiView> clientView=v->{};
    private record Request(int tick,long revision,String scope){}
    private static final Map<UUID,Request> requests=new HashMap<>();
    static void forget(UUID player){requests.remove(player);TerritoryAtlas.forget(player);}
    static void clear(){requests.clear();TerritoryAtlas.clear();}
    private GuiNetwork(){}
    public record ViewPacket(String json) implements CustomPacketPayload {
        public static final Type<ViewPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BruzFactions.ID,"faction_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf,ViewPacket> CODEC=StreamCodec.composite(ByteBufCodecs.stringUtf8(MAX_JSON),ViewPacket::json,ViewPacket::new);
        @Override public Type<ViewPacket> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("4");registrar.playToClient(ViewPacket.TYPE,ViewPacket.CODEC,(packet,context)->context.enqueueWork(()->clientView.accept(JSON.fromJson(packet.json(),GuiView.class))));
        registrar.playToClient(TerritoryAtlas.Tile.TYPE,TerritoryAtlas.Tile.CODEC,(tile,context)->context.enqueueWork(()->TerritoryAtlas.receive.accept(tile)));
        registrar.playToServer(TerritoryAtlas.Request.TYPE,TerritoryAtlas.Request.CODEC,(key,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)TerritoryAtlas.request(player,key);}));
        registrar.playToServer(JournalActions.Packet.TYPE,JournalActions.Packet.CODEC,(packet,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)JournalActions.handle(player,packet);}));
    }
    static void send(ServerPlayer player,boolean open){send(player,open,"");}
    static void send(ServerPlayer player,boolean open,String scope){
        int tick=player.getServer().getTickCount();
        var previous=requests.get(player.getUUID());
        if(previous!=null&&tick-previous.tick<2&&previous.revision==FactionCommands.revision&&Objects.equals(previous.scope,scope)){
            BruzFactions.tell(player,"GUI refresh throttled. Use Refresh again.");return;
        }
        requests.put(player.getUUID(),new Request(tick,FactionCommands.revision,scope));
        String json=JSON.toJson(snapshot(player,open,scope));
        if(json.length()>MAX_JSON||json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_JSON){
            BruzFactions.tell(player,"Faction view is too large; use the faction commands.");return;
        }
        PacketDistributor.sendToPlayer(player,new ViewPacket(json));
    }
    static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
    private static Row row(String ref,String title,String detail,String... kv){
        Map<String,String> data=new LinkedHashMap<>();
        for(int i=0;i<kv.length;i+=2)data.put(kv[i],Objects.toString(kv[i+1],""));
        return new Row(ref,title,detail,data);
    }
    private static List<Row> limited(List<Row> rows){return List.copyOf(rows.subList(0,Math.min(LIMIT,rows.size())));}
    // One character per sorted permission node avoids large per-region rule snapshots.
    private static String permissionStates(State.Rules scope,String subject,Collection<String> catalog){
        var rule=scope.rules.get(subject);var out=new StringBuilder();
        for(String node:new TreeSet<>(catalog)){
            String value=rule==null?"unset":rule.nodes.getOrDefault(node,"unset");
            out.append(value.equals("allow")?'a':value.equals("deny")?'d':'u');
        }
        return out.toString();
    }
    private static List<Policy> policy(State st,State.Faction f,State.Claim c,State.Group g,State.Rules scope){
        var out=new ArrayList<Policy>();var rule=scope.rules.get("universal");
        for(String node:State.UNIVERSAL){
            var effective=st.universal(f,c,g,node,false);
            String explicit=rule==null?"unset":rule.nodes.getOrDefault(node,"unset");
            out.add(new Policy(node,explicit,effective.allowed()?"allow":"deny",effective.source()));
        }
        return List.copyOf(out);
    }
    private static void putPolicy(State st,State.Faction f,State.Claim c,State.Group g,State.Rules scope,String key,Map<String,String> settings,Map<String,List<Row>> pages,Map<String,List<Policy>> policies){
        settings.put("policyScope",key);policies.put(key,policy(st,f,c,g,scope));
        List<Row> rows=new ArrayList<>();
        for(var entry:scope.rules.entrySet()){
            if(entry.getKey().equals("universal"))continue;
            String subject=commandSubject(st,f,entry.getKey());if(subject==null)continue;
            var rule=entry.getValue();
            for(var node:rule.nodes.entrySet()){
                if(!State.ALL.contains(node.getKey()))continue;
                if(rows.size()>=256)break;
                String priority=Integer.toString(State.permissionPriority(f,scope,entry.getKey(),rule));
                rows.add(row(subject+" "+node.getKey(),FactionCommands.subjectLabel(f,entry.getKey()),node.getKey()+" | "+node.getValue()+" | priority "+priority,
                    "subject",subject,"node",node.getKey(),"state",node.getValue(),"priority",priority));
            }
            if(rows.size()>=256)break;
        }
        settings.put("policyRuleLimit",Boolean.toString(rows.size()>=256));pages.put("Rules",List.copyOf(rows));
    }
    private static String commandSubject(State st,State.Faction f,String key){
        String[] parts=key.split(":");
        try{return switch(parts[0]){
            case "everyone","members","outsiders"->parts[0];
            case "rank"->"role "+quote(f.ranks.get(parts[1]).name);
            case "player"->"player "+quote(st.playerName(parts[1]));
            case "playername"->"individual "+quote(key);
            case "faction"->"faction "+quote(st.factions.get(parts[1]).name);
            case "foreignrank"->"faction "+quote(st.factions.get(parts[1]).name)+" role "+quote(st.factions.get(parts[1]).ranks.get(parts[2]).name);
            default->null;
        };}catch(RuntimeException e){return null;}
    }
    static GuiView snapshot(ServerPlayer player,boolean open,String requestedScope){
        State st=BruzFactions.state();String id=player.getUUID().toString();var f=st.factionOf(id);
        Map<String,List<Row>> pages=new LinkedHashMap<>();Map<String,List<Policy>> policies=new LinkedHashMap<>();
        Map<String,String> settings=new LinkedHashMap<>();Set<String> caps=new TreeSet<>();
        List<Row> directory=new ArrayList<>();
        int directoryCount=0;
        for(var other:st.factions.values())if(other.visibility.equals("public")||other.invites.contains(id)||other==f){
            directoryCount++;if(directory.size()>=LIMIT)continue;
            directory.add(row(other.name,other.name,other.members.size()+" members | "+other.recruitment,
                "invited",Boolean.toString(other.invites.contains(id)),"color",other.color,"description",other==f||other.visibility.equals("public")?other.description:""));}
        pages.put("Directory",limited(directory));boolean truncated=directoryCount>LIMIT;
        if(f==null)return new GuiView(open,"","white","","",false,0,0,0,caps,settings,pages,policies,List.of(),truncated);
        for(String node:State.ADMIN)if(st.decision(f,null,id,node,false).allowed())caps.add(node);
        boolean owner=f.owner.equals(id);
        TerritoryAtlas.advertise(player,settings);
        settings.put("factionId",f.id);settings.put("recruitment",f.recruitment);settings.put("visibility",f.visibility);
        settings.put("mapVisibility",Objects.toString(f.mapVisibility,"private"));settings.put("tag",f.tag);settings.put("motd",f.motd);
        settings.put("chat",BruzFactions.chat.contains(player.getUUID())?"faction":"global");
        if(caps.contains("permission.view"))settings.put("universalStates",permissionStates(f,"universal",State.UNIVERSAL));
        var members=new ArrayList<Row>();
        for(var e:f.members.entrySet()){
            String name=st.playerName(e.getKey());
            var assigned=e.getValue().stream().map(f.ranks::get).filter(Objects::nonNull).sorted(Comparator.comparingInt((State.Rank role)->role.priority).reversed().thenComparing(r->r.name)).toList();
            String roles=String.join(", ",assigned.stream().map(r->r.name).toList());
            String highest=e.getKey().equals(f.owner)?"Owner":assigned.isEmpty()||f.builtinPriority("members")>assigned.getFirst().priority?"Members":assigned.getFirst().name;
            int priority=e.getKey().equals(f.owner)?101:assigned.isEmpty()?f.builtinPriority("members"):Math.max(f.builtinPriority("members"),assigned.getFirst().priority);
            boolean online=player.getServer().getPlayerList().getPlayer(UUID.fromString(e.getKey()))!=null;
            members.add(row(name,name,(online?"Online":"Offline")+" | "+(e.getKey().equals(f.owner)?"Owner":roles),"roles",roles,"highestRole",highest,"priority",Integer.toString(priority),"online",Boolean.toString(online),"self",Boolean.toString(id.equals(e.getKey())),"owner",Boolean.toString(f.owner.equals(e.getKey()))));
        }
        members.sort(Comparator.comparing((Row row)->!"true".equals(row.data().get("online"))).thenComparing(Comparator.comparingInt((Row row)->Integer.parseInt(row.data().get("priority"))).reversed()).thenComparing(Row::title,String.CASE_INSENSITIVE_ORDER));
        settings.put("online",Long.toString(members.stream().filter(row->row.data().get("online").equals("true")).count()));
        pages.put("Members",List.copyOf(members.subList(0,Math.min(512,members.size()))));
        if(caps.contains("permission.view")){
            var individuals=new ArrayList<Row>();
            for(var entry:f.rules.entrySet())if(State.individualSubject(entry.getKey())){
                String subject=entry.getKey();var rule=entry.getValue();String name=st.individualLabel(subject,rule);
                boolean pending=subject.startsWith("playername:");
                int priority=State.permissionPriority(f,f,subject,rule);
                individuals.add(row(subject,name,"Priority "+priority+(pending?" | Awaiting login":""),"priority",Integer.toString(priority),"subject","individual "+quote(subject),"permissionStates",permissionStates(f,subject,State.ALL),"pending",Boolean.toString(pending)));
            }
            individuals.sort(Comparator.comparing(Row::title,String.CASE_INSENSITIVE_ORDER).thenComparing(Row::ref));
            pages.put("Individual Permissions",limited(individuals));truncated|=individuals.size()>LIMIT;
        }
        var ranks=new ArrayList<Row>();
        for(String builtin:List.of("everyone","members","outsiders")){
            int count=builtin.equals("everyone")?st.players.size():builtin.equals("members")?f.members.size():Math.max(0,st.players.size()-f.members.size());
            ranks.add(row(builtin,builtin,"Priority "+f.builtinPriority(builtin)+" | "+count+" players","priority",Integer.toString(f.builtinPriority(builtin)),"builtin","true","count",Integer.toString(count),"subject",builtin,"permissionStates",caps.contains("permission.view")?permissionStates(f,builtin,State.ALL):""));
        }
        var roleCounts=st.roleCounts(f);
        for(var r:f.ranks.values()){
            int count=roleCounts.getOrDefault(r.id,0);
            String links=String.join(", ",r.automaticFactions.stream().map(st.factions::get).filter(Objects::nonNull).map(other->other.name).toList());
            ranks.add(row(r.name,r.name,"Priority "+r.priority+" | "+count+" players"+(r.id.equals(f.defaultRank)?" | Default":""),"priority",Integer.toString(r.priority),"count",Integer.toString(count),"links",links,"subject","role "+quote(r.name),"builtin","false","permissionStates",caps.contains("permission.view")?permissionStates(f,"rank:"+r.id,State.ALL):""));
        }
        ranks.sort(Comparator.comparingInt((Row row)->Integer.parseInt(row.data().get("priority"))).reversed().thenComparing(Row::title,String.CASE_INSENSITIVE_ORDER));
        var custom=ranks.stream().filter(row->!"true".equals(row.data().get("builtin"))).toList();
        var visibleRoles=new ArrayList<Row>(ranks.stream().filter(row->"true".equals(row.data().get("builtin"))).toList());visibleRoles.addAll(custom.subList(0,Math.min(LIMIT-3,custom.size())));
        pages.put("Roles",List.copyOf(visibleRoles));pages.put("Ranks",limited(custom));
        var claims=st.owned(f);var claimRows=new ArrayList<Row>();var groups=new ArrayList<Row>();
        var scopes=new ArrayList<Row>();scopes.add(row("faction","Faction defaults","Applies to all claims"));
        boolean view=caps.contains("permission.view");
        if(view&&requestedScope.equals("faction"))putPolicy(st,f,null,null,f,requestedScope,settings,pages,policies);
        Map<String,Long> counts=new HashMap<>();
        for(var c:claims)if(c.group!=null)counts.merge(c.group,1L,Long::sum);
        for(var g:f.groups.values()){
            String scope="group "+quote(g.name);
            groups.add(row(g.name,g.name,counts.getOrDefault(g.id,0L)+" chunks | "+g.mapVisibility,"color",g.color,"scope",scope,"visibility",g.mapVisibility,"priority",Integer.toString(g.priority),"permissionStates",view?permissionStates(g,"everyone",State.TERRITORY):"","mechanicStates",view?permissionStates(g,"universal",State.UNIVERSAL):""));
            if(view&&groups.size()<=LIMIT)scopes.add(row(scope,g.name,"Claim group"));
            if(view&&requestedScope.equals(scope))putPolicy(st,f,null,g,g,scope,settings,pages,policies);
        }
        for(var c:claims){
            var g=c.group==null?null:f.groups.get(c.group);
            String scope="claim "+quote(c.ref());
            if(view&&requestedScope.equals(scope))putPolicy(st,f,c,g,c,scope,settings,pages,policies);
            if(claimRows.size()>=LIMIT)continue;
            claimRows.add(row(c.ref(),c.displayName(),(g==null?"Ungrouped":g.name),"group",g==null?"":g.name,"scope",scope,"priority",Integer.toString(c.priority),"permissionStates",view?permissionStates(c,"everyone",State.TERRITORY):"","mechanicStates",view?permissionStates(c,"universal",State.UNIVERSAL):"","anchor",c.physicalX()+" "+c.y+" "+c.physicalZ(),"radius",Integer.toString(c.radius),"dimension",c.dimension,"x",Integer.toString(c.x>>4),"z",Integer.toString(c.z>>4),"color",g==null?f.color:g.color));
            if(view&&claimRows.size()<=LIMIT)scopes.add(row(scope,c.displayName(),"Chunk | "+(g==null?"Ungrouped":g.name)));
        }
        pages.put("Claims",limited(claimRows));pages.put("Groups",limited(groups));pages.put("Permissions",List.copyOf(scopes));
        var locations=new ArrayList<Row>();
        if(caps.contains("location.view"))for(var l:f.locations.values())locations.add(row(l.name,l.name,l.dimension+" | "+l.x+" "+l.y+" "+l.z,"description",l.description));
        pages.put("Locations",limited(locations));
        var log=new ArrayList<Row>();
        if(caps.contains("log.view"))for(var event:st.audit.reversed()){
            if(!event.faction().equals(f.id))continue;
            log.add(row(Long.toString(event.time()),event.category(),event.message(),"actor",st.playerName(event.actor())));
            if(log.size()==LIMIT)break;
        }
        pages.put("Activity",List.copyOf(log));
        var invites=new ArrayList<Row>();
        if(caps.contains("member.invite"))for(String uid:f.invites)invites.add(row(st.playerName(uid),st.playerName(uid),"Pending invitation"));
        pages.put("Invites",limited(invites));
        truncated|=members.size()>512||ranks.size()>LIMIT||claims.size()>LIMIT||groups.size()>LIMIT||locations.size()>LIMIT||invites.size()>LIMIT;
        return new GuiView(open,f.name,f.color,f.description,st.playerName(f.owner),owner,f.members.size(),claims.size(),f.limit<0?BruzFactions.store.config.claimLimit:f.limit,caps,settings,pages,policies,view?List.copyOf(State.ALL):List.of(),truncated);
    }
}
