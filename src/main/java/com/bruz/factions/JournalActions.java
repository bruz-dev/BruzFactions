package com.bruz.factions;
import com.bruz.factions.core.State;
import com.google.gson.Gson;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static com.bruz.factions.core.State.require;

public final class JournalActions {
    private static final Gson JSON=new Gson();
    public record Request(String faction,String action,List<String> claims,String value,String role,String node,String state){}
    public record Packet(String json) implements CustomPacketPayload {
        public static final Type<Packet> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BruzFactions.ID,"journal_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Packet> CODEC=StreamCodec.composite(ByteBufCodecs.stringUtf8(32000),Packet::json,Packet::new);
        @Override public Type<Packet> type(){return TYPE;}
    }
    public static Packet packet(Request request){return new Packet(JSON.toJson(request));}
    static void handle(ServerPlayer player,Packet packet){
        try{
            var st=BruzFactions.state();String id=player.getUUID().toString();var f=st.own(id);
            Request r=JSON.fromJson(packet.json(),Request.class);
            require(r!=null&&f.id.equals(r.faction()),"Faction changed; reopen journal.");
            require(r.claims()!=null&&!r.claims().isEmpty()&&r.claims().size()<=128,"Select 1–128 chunks.");
            var claims=new ArrayList<State.Claim>();
            for(String ref:new LinkedHashSet<>(r.claims())){
                require(ref!=null&&ref.length()<=128&&ref.split(" ").length==3,"Invalid chunk reference.");
                claims.add(st.resolve(f,ref,"",0,0));
            }
            String capability=switch(r.action()){case "group"->"group.modify";case "unclaim"->"claim.remove";case "permission","priority"->"permission.modify";default->throw State.fail("Unknown journal action.");};
            require(Set.of("permission","priority").contains(r.action())?f.owner.equals(id):st.decision(f,null,id,capability,false).allowed(),"Missing permission: "+capability);
            int affected=claims.size();
            switch(r.action()){
                case "group"->{String group=r.value().isEmpty()?null:f.group(r.value()).id;claims.forEach(c->c.group=group);}
                case "permission"->{
                    boolean universal="universal".equals(r.role());
                    require(Set.of("allow","deny","unset").contains(r.state()),"Invalid permission state.");
                    if(universal){require(State.universalPattern(r.node()),"Unknown universal node.");for(var c:claims)State.setUniversal(c,r.node(),r.state());}
                    else{
                        State.validateNode(r.node());require(!State.adminPattern(r.node()),"Administrative nodes are faction-wide only.");
                        require("everyone".equals(r.role()),"Regional permissions apply to everyone.");
                        for(var c:claims)State.setRule(f,c,"everyone",r.node(),r.state());
                    }
                }
                case "priority"->{int priority=Integer.parseInt(r.value());require(priority>=0&&priority<=100,"Priority must be 0–100.");for(var c:claims)State.setRegionPriority(c,priority);}
                case "unclaim"->{
                    var source=player.createCommandSourceStack();
                    var anchors=new ArrayList<State.Claim>();for(var c:claims)if(anchors.stream().noneMatch(c::sameAnchor))anchors.add(c);
                    for(var c:anchors){var level=FactionCommands.level(source,c);var pos=FactionCommands.anchor(c);require(level.hasChunkAt(pos)&&BruzFactions.matchesAnchor(level.getBlockState(pos),c),"All anchors must be loaded and valid; no chunks were force-loaded.");}
                    affected=anchors.stream().mapToInt(c->st.footprint(c).size()).sum();
                    for(var c:anchors)FactionCommands.removeClaim(source,c,false);
                }
            }
            BruzFactions.changed(f.id,id,"claims","Journal "+r.action()+" on "+affected+" chunks");
            BruzFactions.tell(player,"Updated "+affected+" chunks.");
        }catch(Exception e){BruzFactions.tell(player,e.getMessage()==null?"Journal action failed.":e.getMessage());}
        GuiNetwork.send(player,false);
    }
}
