package com.bruz.factions;

import com.bruz.factions.core.State;
import com.bruz.factions.core.State.*;
import com.mojang.brigadier.*;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.*;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static com.bruz.factions.BruzFactions.*;
import static com.bruz.factions.core.State.*;

/** Each grammar path is registered with Brigadier (not a greedy custom command parser). */
public final class FactionCommands {
    record Pending(String input,long expires,long revision,boolean admin,String dimension,int chunkX,int chunkZ){}
    static final Map<String,Pending> pending=new HashMap<>();
    static long revision; static String confirming;
    static final List<String> HELP=new ArrayList<>();
    static void clear(){pending.clear();confirming=null;revision=0;}
    static final Set<String> COLORS=Set.of("black","dark_blue","dark_green","dark_aqua","dark_red","dark_purple","gold","gray","dark_gray","blue","green","aqua","red","light_purple","yellow","white");
    static final List<String> CATEGORIES=List.of("faction","membership","ranks","permissions","claims","groups","locations","settings");
    static String get(CommandContext<CommandSourceStack> c,String k){try{return c.getArgument(k.replace("foreignrank","foreignrole").replace("rank","role"),String.class);}catch(IllegalArgumentException e){return null;}}
    static String val(CommandContext<CommandSourceStack> c,String k,String fallback){String v=get(c,k);return v==null?fallback:v;}
    static int integer(String v,int min,int max){try{int i=Integer.parseInt(v);require(i>=min&&i<=max,"Expected number "+min+".."+max);return i;}catch(NumberFormatException e){throw fail("Expected an integer.");}}
    static String text(String s,int max){require(s!=null&&s.length()<=max,"Maximum length: "+max);return s;}
    static String choice(String s,String... opts){require(Arrays.asList(opts).contains(s),"Expected "+String.join(" | ",opts));return s;}
    static String color(String s){require(COLORS.contains(s),"Unknown color.");return s;}
    static String actor(CommandSourceStack s){return s.getEntity() instanceof ServerPlayer p?p.getUUID().toString():"console";}
    static ServerPlayer player(CommandSourceStack s){require(s.getEntity() instanceof ServerPlayer,"This command requires a player.");return (ServerPlayer)s.getEntity();}
    static void say(CommandSourceStack s,String msg){s.sendSuccess(()->Component.literal("[Factions] "+msg),false);}
    static void mutation(CommandSourceStack s,Faction f,String cat,String msg){changed(f==null?"":f.id,actor(s),cat,msg);say(s,msg);}
    static void permit(Faction f,CommandSourceStack s,String n){require(state().decision(f,null,actor(s),n,false).allowed(),"Missing permission: "+n);}
    static void owner(Faction f,CommandSourceStack s){require(f.owner.equals(actor(s)),"Only the faction owner may perform this action.");}
    static int authority(Faction f,String p){if(f.owner.equals(p))return 101;return f.roles(p).stream().map(f.ranks::get).filter(Objects::nonNull).mapToInt(r->r.priority).max().orElse(-1);}
    static void subordinate(Faction f,CommandSourceStack s,String p){require(!p.equals(actor(s))&&authority(f,actor(s))>authority(f,p),"Target must have lower authority than you.");}
    static String known(CommandSourceStack s,String name){return state().player(name);}
    static String who(String id){return state().playerName(id);}
    static Faction visible(CommandSourceStack s,String ref){Faction f=ref==null?state().own(actor(s)):state().faction(ref);require(f.visibility.equals("public")||f.members.containsKey(actor(s))||s.hasPermission(2),"Faction is private.");return f;}
    static Claim claim(CommandSourceStack s,Faction f,String ref){var p=BlockPos.containing(s.getPosition());return state().resolve(f,ref==null?"here":ref,dim(s.getLevel()),p.getX()>>4,p.getZ()>>4);}
    static ServerLevel level(CommandSourceStack s,Claim c){for(ServerLevel l:s.getServer().getAllLevels())if(dim(l).equals(c.dimension))return l;throw fail("Dimension unavailable.");}
    static BlockPos anchor(Claim c){return new BlockPos(c.physicalX(),c.y,c.physicalZ());}
    static String label(Claim c){return c.displayName().equals(c.defaultName())?c.defaultName():c.displayName()+" — "+c.defaultName();}
    static void removeClaim(CommandSourceStack s,Claim c,boolean admin){var l=level(s,c);var p=anchor(c);require(l.hasChunkAt(p),"Claim anchor must be in a loaded chunk.");require(matchesAnchor(l.getBlockState(p),c),"Missing physical anchor; ask an administrator to repair the record.");String f=c.faction;boolean removed;authorizedAnchorRemoval=true;try{removed=l.destroyBlock(p,true);}finally{authorizedAnchorRemoval=false;}require(removed&&!matchesAnchor(l.getBlockState(p),c),"Could not remove anchor.");var area=state().removeFootprint(c.dimension,c.physicalX(),c.y,c.physicalZ());changed(f,actor(s),"claims","Unclaimed "+area.size()+" chunks at "+p);say(s,"Unclaimed "+area.size()+" chunks.");}
    static void page(CommandSourceStack s,List<String> lines,String p){int page=integer(p==null?"1":p,1,100000);int pages=Math.max(1,(lines.size()+9)/10);require(page<=pages,"Page exceeds "+pages);say(s,"Page "+page+"/"+pages+" ("+lines.size()+" entries)");for(String line:lines.stream().skip((long)(page-1)*10).limit(10).toList())say(s,line);}
    static boolean confirm(CommandContext<CommandSourceStack> c,boolean admin){var s=c.getSource();String id=actor(s);if(id.equals(confirming))return true;BlockPos pos=BlockPos.containing(s.getPosition());pending.put(id,new Pending(c.getInput(),System.currentTimeMillis()+30000,revision,admin,dim(s.getLevel()),pos.getX()>>4,pos.getZ()>>4));say(s,"Repeat using /"+(admin?"fa":"f")+" confirm within 30 seconds; /"+(admin?"fa":"f")+" cancel to abort.");return false;}
    static void runConfirm(CommandSourceStack s,boolean admin)throws Exception{String id=actor(s);Pending p=pending.remove(id);require(p!=null&&p.admin==admin&&p.expires>=System.currentTimeMillis(),"No current confirmation.");require(p.revision==revision,"Faction data changed; repeat original command.");BlockPos pos=BlockPos.containing(s.getPosition());require(p.dimension.equals(dim(s.getLevel()))&&p.chunkX==(pos.getX()>>4)&&p.chunkZ==(pos.getZ()>>4),"Position changed; repeat original command.");confirming=id;try{s.getServer().getCommands().getDispatcher().execute(p.input,s);}finally{confirming=null;}}
    static void reg(CommandDispatcher<CommandSourceStack> d,String root,String grammar,String op){
        LiteralArgumentBuilder<CommandSourceStack> b=Commands.literal(root);if(root.equals("fa"))b.requires(s->s.hasPermission(2));grammar=grammar.replaceAll("(?<![<A-Za-z])rank(?= |$)","role").replace("<rank","<role").replace("<foreignrank","<foreignrole");String[] tokens=grammar.isEmpty()?new String[0]:grammar.split(" ");ArgumentBuilder<CommandSourceStack,?> branch=null;
        for(int i=tokens.length-1;i>=0;i--){String token=tokens[i];ArgumentBuilder<CommandSourceStack,?> n;if(token.startsWith("<")){String k=token.substring(1,token.length()-1);boolean greedy=k.endsWith("...");if(greedy)k=k.substring(0,k.length()-3);final String arg=k.replace("foreignrole","foreignrank").replace("role","rank");var a=Commands.argument(k,greedy?StringArgumentType.greedyString():StringArgumentType.string());if(!greedy)a.suggests((ctx,builder)->{try{return SharedSuggestionProvider.suggest(suggestions(ctx,arg,op),builder);}catch(Exception e){return builder.buildFuture();}});n=a;}else n=Commands.literal(token);if(branch==null)n.executes(c->execute(c,op,root.equals("fa")));else n.then(branch);branch=n;}
        if(branch==null)b.executes(c->execute(c,op,root.equals("fa")));else b.then(branch);d.register(b);HELP.add("/"+root+(grammar.isEmpty()?"":" "+grammar));
    }
    static void variants(CommandDispatcher<CommandSourceStack>d,String root,String op,String... paths){for(String p:paths)reg(d,root,p,op);}
    static List<String> suggestions(CommandContext<CommandSourceStack> c,String arg,String op){if(!active())return List.of();var s=c.getSource();Faction f=state().factionOf(actor(s));boolean admin=c.getInput().startsWith("fa ")||c.getInput().startsWith("fadmin ");String foreign=get(c,"foreign");if(arg.startsWith("foreignrank")){foreign=get(c,arg.endsWith("2")?"foreign2":"foreign");if(foreign!=null)f=state().faction(foreign);}else if(admin&&get(c,"faction")!=null)f=state().faction(get(c,"faction"));
        String a=arg.replaceFirst("2$","");return switch(a){case "player" -> new ArrayList<>(state().players.values());case "entry" -> f==null||!state().decision(f,null,actor(s),"permission.view",false).allowed()?List.of():f.rules.keySet().stream().filter(State::individualSubject).map(GuiNetwork::quote).toList();case "faction","foreign" -> state().factions.values().stream().filter(v->admin||v.visibility.equals("public")||v==state().factionOf(actor(s))).map(v->v.name.contains(" ")?GuiNetwork.quote(v.name):v.name).toList();case "rank","foreignrank" -> f==null?List.of():java.util.stream.Stream.concat(f.ranks.values().stream().map(v->v.name),(op.equals("rank priority")||op.equals("rank info"))?java.util.stream.Stream.of("everyone","members","outsiders"):java.util.stream.Stream.empty()).toList();case "group" -> f==null?List.of():f.groups.values().stream().map(v->v.name).toList();case "location" -> f==null?List.of():f.locations.values().stream().map(v->v.name).toList();case "claim" -> {var out=new ArrayList<String>();out.add("here");if(f!=null)for(var v:state().owned(f)){out.add(v.displayName().matches("[A-Za-z0-9_-]+")?v.displayName():"\""+v.displayName()+"\"");out.add("\""+v.ref()+"\"");}yield out;}case "node" -> {
            boolean universal=op.endsWith(" universal");
            var nodes=universal?UNIVERSAL:ALL;
            var out=new TreeSet<>(nodes);
            if(!op.startsWith("perm check")&&!op.startsWith("perm explain"))nodes.forEach(v->out.add("\""+v.substring(0,v.indexOf('.'))+".*\""));
            yield new ArrayList<>(out);
        }case "state" -> List.of("allow","deny","unset");case "mode" -> switch(op){
            case "settings recruitment"->List.of("open","invite","closed");
            case "settings visibility"->List.of("public","private");
            case "map visibility"->List.of("private","public","shared");
            case "map visibility group"->List.of("inherit","private","public","shared");
            case "chat"->List.of("global","faction");
            case "debug","bypass"->List.of("on","off");
            default->List.of();
        };case "color" -> new ArrayList<>(COLORS);case "category" -> op.equals("perm nodes")?java.util.stream.Stream.concat(ALL.stream().map(v->v.substring(0,v.indexOf('.'))),java.util.stream.Stream.of("universal")).distinct().sorted().toList():CATEGORIES;default -> List.of();};}
    @SubscribeEvent public static void register(RegisterCommandsEvent e){var d=e.getDispatcher();HELP.clear();
        for(String p:new String[]{"","ui","ui refresh","ui execute <text...>","ui policy faction","ui policy group <group>","ui policy claim <claim>","help","help <filter>","info","info <faction>","list","list <page>","who <player>","map","map status","map show","map hide","map refresh","map visibility","map visibility <mode>","map visibility group <group> <mode>","confirm","cancel","create <name>","disband","rename <name>","transfer <player>","settings","settings description <text...>","settings color <color>","settings tag <name>","settings recruitment <mode>","settings visibility <mode>","join <faction>","leave","invite <player>","kick <player>","members","members <faction>","invite list","invite revoke <player>","invite decline <faction>","ban <player>","unban <player>","bans","chat","chat <mode>","message <text...>","motd","motd <text...>","individual list","individual add <player> <priority>","individual priority <entry> <priority>","individual set <entry> <node> <state>","individual remove <entry>","rank list","rank info <rank>","rank create <name>","rank delete <rank>","rank rename <rank> <name>","rank copy <rank> <name>","rank priority <rank> <priority>","rank assign <player> <rank>","rank unassign <player> <rank>","rank default <rank>","rank link <rank> <foreign>","rank unlink <rank> <foreign>","claim","claim info","claim info <claim>","claim list","claim list <page>","claim rename <claim>","claim rename <claim> <name>","claim locate <claim>","claim limits","claim priority <claim> <priority>","unclaim","unclaim <claim>","group list","group info <group>","group create <name>","group delete <group>","group rename <group> <name>","group add <group> <claim>","group remove <group> <claim>","group color <group> <color>","group priority <group> <priority>","location list","location info <location>","location create <name>","location delete <location>","location rename <location> <name>","location move <location>","location description <location> <text...>","location locate <location>","log","log <page>","log player <player>","log player <player> <page>","log claim <claim>","log claim <claim> <page>","log category <category>","log category <category> <page>","perm nodes","perm nodes <category>","perm list"})reg(d,"f",p,op(p));
        String[] scopes={"faction","group <group>","claim <claim>"};String[] subjects={"everyone","members","outsiders","rank <rank>","player <player>","faction <foreign>","faction <foreign> rank <foreignrank>"};
        for(String sc:scopes){String typeScope=sc.split(" ")[0];
            for(String action:new String[]{"info","check","explain","set","reset"}){
                String prefix="perm "+action+" "+sc+" universal";
                String operation="perm "+action+" "+typeScope+" universal";
                if(action.equals("info")||action.equals("check")||action.equals("reset"))reg(d,"f",prefix,operation);
                if(!action.equals("info"))reg(d,"f",prefix+" <node>"+(action.equals("set")?" <state>":""),operation);
            }
            reg(d,"f","perm list "+sc,"perm list "+sc.split(" ")[0]);for(String action:new String[]{"check","explain"}){reg(d,"f","perm "+action+" "+sc+" <player> <node>","perm "+action+" "+sc.split(" ")[0]);if(action.equals("check"))reg(d,"f","perm check "+sc+" <player>","perm check "+sc.split(" ")[0]);}
            for(String sub:subjects){String type=sub.startsWith("faction <foreign> rank")?"foreignrank":sub.split(" ")[0];String base=sc+" "+sub;String suffix=" "+sc.split(" ")[0]+" "+type;for(String action:new String[]{"info","set","priority","reset"}){String extra=switch(action){case "set"->" <node> <state>";case "priority"->" <priority>";default->"";};reg(d,"f","perm "+action+" "+base+extra,"perm "+action+suffix);if(action.equals("reset"))reg(d,"f","perm reset "+base+" <node>","perm reset"+suffix);}
                for(String sc2:scopes)for(String sub2:subjects){String type2=sub2.startsWith("faction <foreign> rank")?"foreignrank":sub2.split(" ")[0];String dest=(sc2+" "+sub2).replaceAll("<([a-z]+)>","<$12>");reg(d,"f","perm copy "+base+" to "+dest,"perm copy"+suffix+" "+sc2.split(" ")[0]+" "+type2);}
            }
        }
        for(String p:new String[]{"","help","help <filter>","reload","save","bypass","bypass <mode>","confirm","cancel","stats","validate","faction list","faction info <faction>","faction create <name> <player>","faction delete <faction>","faction rename <faction> <name>","faction transfer <faction> <player>","faction limit <faction> <amount>","member info <player>","member add <faction> <player>","member remove <player>","rank assign <faction> <player> <rank>","rank unassign <faction> <player> <rank>","claim info <claim>","claim remove <claim>","claim transfer <claim> <faction>","claim repair <claim>","claim validate","claim validate <faction>","claim locate <claim>","log","log <page>","log faction <faction>","log faction <faction> <page>","log player <player>","log player <player> <page>","debug","debug <mode>","profile","backup","backups","restore <backup>"})reg(d,"fa",p,op(p));
        for(String sc:new String[]{"faction <faction>","group <faction> <group>","claim <claim>"})for(String action:new String[]{"check","explain"}){reg(d,"fa","perm "+action+" "+sc+" <player> <node>","perm "+action+" "+sc.split(" ")[0]);if(action.equals("check"))reg(d,"fa","perm check "+sc+" <player>","perm check "+sc.split(" ")[0]);}
        for(String sc:new String[]{"faction <faction>","group <faction> <group>","claim <claim>"})for(String action:new String[]{"check","explain"}){
            String op="perm "+action+" "+sc.split(" ")[0]+" universal";
            reg(d,"fa","perm "+action+" "+sc+" universal <node>",op);
            if(action.equals("check"))reg(d,"fa","perm check "+sc+" universal",op);
        }
        var root=d.getRoot().getChild("f");d.register(Commands.literal("faction").redirect(root).executes(c->execute(c,"",false)));d.register(Commands.literal("factions").redirect(root).executes(c->execute(c,"",false)));d.register(Commands.literal("fadmin").requires(s->s.hasPermission(2)).redirect(d.getRoot().getChild("fa")).executes(c->execute(c,"",true)));
    }
    static String op(String grammar){return Arrays.stream(grammar.split(" ")).takeWhile(v->!v.startsWith("<")).collect(Collectors.joining(" "));}
    static int execute(CommandContext<CommandSourceStack> c,String op,boolean admin){try{require(active(),"Faction system unavailable.");if(admin){require(c.getSource().hasPermission(2),"Operator permission required.");admin(c,op);}else play(c,op);return 1;}catch(Exception ex){c.getSource().sendFailure(Component.literal("[Factions] "+(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage())));if(!(ex instanceof IllegalArgumentException))LOGGER.warn("Faction command failed: {}",op,ex);return 0;}}
    static void play(CommandContext<CommandSourceStack> c,String op)throws Exception{
        var s=c.getSource();String id=actor(s);String n=get(c,"name"),p=get(c,"player"),ref=get(c,"claim"),page=get(c,"page");State st=state();Faction current=st.factionOf(id);
        switch(op){
            case "" -> {if(s.getEntity() instanceof ServerPlayer sp)GuiNetwork.send(sp,true);else help(s,false,get(c,"filter"));return;}
            case "ui execute" -> {player(s);String action=get(c,"text");require(action!=null&&(action.equals("disband")||action.startsWith("transfer ")||action.startsWith("role delete ")||action.startsWith("group delete ")),"Unsupported journal action.");String previous=confirming;pending.remove(id);confirming=id;try{s.getServer().getCommands().getDispatcher().execute("f "+action,s);}finally{confirming=previous;}return;}
            case "ui","ui refresh" -> {GuiNetwork.send(player(s),op.equals("ui"));return;}
            case "ui policy faction","ui policy group","ui policy claim" -> {
                Faction own=st.own(id);permit(own,s,"permission.view");
                String scope=switch(op){
                    case "ui policy group"->"group "+GuiNetwork.quote(own.group(get(c,"group")).name);
                    case "ui policy claim"->"claim "+GuiNetwork.quote(claim(s,own,ref).ref());
                    default->"faction";
                };
                GuiNetwork.send(player(s),false,scope);return;
            }
            case "help" -> {help(s,false,get(c,"filter"));return;}
            case "confirm" -> {runConfirm(s,false);return;}
            case "cancel" -> {pending.remove(id);say(s,"Confirmation cancelled.");return;}
            case "create" -> {player(s);Faction created=st.create(n,id);mutation(s,created,"faction","Created "+created.name);return;}
            case "list" -> {page(s,st.factions.values().stream().filter(v->v.visibility.equals("public")||v==st.factionOf(id)).map(v->v.name+" ("+v.members.size()+" members)").toList(),page);return;}
            case "info" -> {info(s,visible(s,get(c,"faction")));return;}
            case "who" -> {String uid=known(s,p);Faction target=st.factionOf(uid);say(s,who(uid)+": "+(target==null?"No faction":target.visibility.equals("private")&&target!=current?"Private faction":target.name));return;}
            case "join" -> {player(s);Faction target=st.faction(get(c,"faction"));st.join(target,id,false);mutation(s,target,"membership",who(id)+" joined");return;}
            case "invite list" -> {if(current!=null)say(s,"Outgoing: "+current.invites.stream().map(FactionCommands::who).toList());say(s,"Incoming: "+st.factions.values().stream().filter(v->v.invites.contains(id)).map(v->v.name).toList());return;}
            case "invite decline" -> {Faction target=st.faction(get(c,"faction"));require(target.invites.remove(id),"No invitation.");mutation(s,target,"membership",who(id)+" declined invitation");return;}
            case "members" -> {Faction target=visible(s,get(c,"faction"));page(s,target.members.keySet().stream().map(v->memberLine(target,v)).toList(),null);return;}
            case "map" -> {map(s,null);return;}
            case "map status" -> {long count=st.claims.values().stream().flatMap(v->v.values().stream()).filter(cl->st.mapVisible(cl,id)).count();say(s,"JourneyMap server API: "+(ClaimMapBridge.available?"ready":"not initialized")+" | Visible claims: "+count+" | Overlay: "+(ClaimMapBridge.disabled.contains(player(s).getUUID())?"hidden":"enabled"));return;}
            case "map show","map hide","map refresh" -> {UUID uid=player(s).getUUID();if(op.equals("map hide"))ClaimMapBridge.disabled.add(uid);else if(op.equals("map show"))ClaimMapBridge.disabled.remove(uid);ClaimMapBridge.invalidate.accept(uid);say(s,ClaimMapBridge.available?"Map preference updated; resync queued.":"JourneyMap server API not initialized.");return;}
            case "map visibility","map visibility group" -> {
                Faction own=st.own(id);permit(own,s,"faction.configure");
                String mode=get(c,"mode");
                if(mode==null){say(s,"Faction map visibility: "+own.mapVisibility);return;}
                if(op.equals("map visibility"))own.mapVisibility=choice(mode,"private","public","shared");
                else own.group(get(c,"group")).mapVisibility=choice(mode,"inherit","private","public","shared");
                mutation(s,own,"settings","Map visibility updated: "+mode);return;
            }
            case "claim","claim info" -> {if(ref==null||ref.equals("here")){BlockPos pos=BlockPos.containing(s.getPosition());if(st.claim(dim(s.getLevel()),pos.getX()>>4,pos.getZ()>>4)==null){say(s,"Wilderness. Place a Claim Block to claim this chunk.");return;}}Claim cl=claim(s,current!=null&&ref!=null&&!ref.equals("here")&&!ref.contains(" ")?current:null,ref);Faction target=st.factions.get(cl.faction);if(ref!=null&&!ref.equals("here")){BlockPos here=BlockPos.containing(s.getPosition());boolean local=cl.dimension.equals(dim(s.getLevel()))&&(cl.x>>4)==(here.getX()>>4)&&(cl.z>>4)==(here.getZ()>>4);require(local||st.mapVisible(cl,id),"Claim not found or not owned by your faction.");}say(s,label(cl)+" — "+target.name+(target==current?" | group: "+(cl.group==null?"none":target.groups.get(cl.group).name)+" | anchor "+cl.physicalX()+","+cl.y+","+cl.physicalZ():""));return;}
            case "perm nodes" -> {String cat=get(c,"category");say(s,"universal".equals(cat)?String.join(", ",UNIVERSAL):ALL.stream().filter(v->cat==null||v.startsWith(cat+".")).collect(Collectors.joining(", ")));if(cat==null)say(s,"Use /f perm nodes universal for actorless settings.");return;}
        }
        Faction f=st.own(id);
        if(op.startsWith("perm ")){permissions(c,op,false);return;}
        if(op.startsWith("individual ")){individual(c,f,op);return;}
        switch(op){
            case "disband" -> {owner(f,s);require(st.claimCount(f)==0,"Remove all physical claims first.");if(!confirm(c,false))return;st.delete(f);mutation(s,f,"faction","Disbanded "+f.name);}
            case "rename" -> {permit(f,s,"faction.rename");st.rename(f,n);mutation(s,f,"faction","Renamed to "+n);}
            case "transfer" -> {owner(f,s);String uid=known(s,p);require(f.members.containsKey(uid),"Target must be a member.");if(!confirm(c,false))return;st.transfer(f,uid);mutation(s,f,"faction","Ownership transferred to "+who(uid));}
            case "leave" -> {st.removeMember(f,id);mutation(s,f,"membership",who(id)+" left");chat.remove(player(s).getUUID());}
            case "settings" -> say(s,"Description: "+f.description+" | Color: "+f.color+" | Tag: "+f.tag+" | Recruitment: "+f.recruitment+" | Visibility: "+f.visibility);
            case "settings description","settings color","settings tag","settings recruitment","settings visibility" -> {permit(f,s,"faction.configure");switch(op){case "settings description"->f.description=text(get(c,"text"),256);case "settings color"->f.color=color(get(c,"color"));case "settings tag"->f.tag=text(n,12);case "settings recruitment"->f.recruitment=choice(get(c,"mode"),"open","invite","closed");case "settings visibility"->f.visibility=choice(get(c,"mode"),"public","private");}mutation(s,f,"settings",op+" updated");}
            case "invite" -> {permit(f,s,"member.invite");String uid=known(s,p);require(st.factionOf(uid)==null&&!f.bans.contains(uid),"Player is already in a faction or banned.");require(f.invites.add(uid),"Already invited.");mutation(s,f,"membership","Invited "+who(uid));var target=s.getServer().getPlayerList().getPlayer(UUID.fromString(uid));if(target!=null)tell(target,"Invited to "+f.name+". /f join "+GuiNetwork.quote(f.name));}
            case "invite revoke" -> {permit(f,s,"member.invite");String uid=known(s,p);require(f.invites.remove(uid),"Not invited.");mutation(s,f,"membership","Revoked invite to "+who(uid));}
            case "kick","ban","unban" -> {permit(f,s,op.equals("kick")?"member.kick":"member.ban");String uid=known(s,p);if(op.equals("unban")){require(f.bans.remove(uid),"Not banned.");}else{require(!uid.equals(id),"Cannot target yourself.");if(f.members.containsKey(uid)){subordinate(f,s,uid);st.removeMember(f,uid);}else require(!op.equals("kick"),"Not a member.");if(op.equals("ban")){f.bans.add(uid);f.invites.remove(uid);}}mutation(s,f,"membership",op+": "+who(uid));}
            case "bans" -> {permit(f,s,"member.ban");say(s,"Banned: "+f.bans.stream().map(FactionCommands::who).toList());}
            case "chat" -> {UUID uuid=player(s).getUUID();String mode=val(c,"mode",chat.contains(uuid)?"global":"faction");if(choice(mode,"global","faction").equals("faction"))chat.add(uuid);else chat.remove(uuid);say(s,"Chat: "+mode);}
            case "message" -> Protection.message(player(s),text(get(c,"text"),512));
            case "motd" -> {if(get(c,"text")==null)say(s,f.motd);else{permit(f,s,"communication.motd");f.motd=text(get(c,"text"),256);mutation(s,f,"settings","MOTD updated");}}
            case "rank list" -> say(s,"everyone ("+f.builtinPriority("everyone")+"), members ("+f.builtinPriority("members")+"), outsiders ("+f.builtinPriority("outsiders")+"), "+f.ranks.values().stream().map(r->r.name+" ("+r.priority+")").collect(Collectors.joining(", ")));
            case "rank info" -> {String name=get(c,"rank");if(Set.of("everyone","members","outsiders").contains(name)){int count=name.equals("everyone")?st.players.size():name.equals("members")?f.members.size():Math.max(0,st.players.size()-f.members.size());say(s,name+" priority="+f.builtinPriority(name)+"; players="+count);return;}Rank r=f.rank(name);say(s,r.name+" priority="+r.priority+"; players="+st.roleCount(f,r)+"; default="+r.id.equals(f.defaultRank));}
            case "rank create","rank delete","rank rename","rank copy","rank priority","rank assign","rank unassign","rank default","rank link","rank unlink" -> {rank(c,f,op,false);}
            case "claim list" -> page(s,st.owned(f).stream().map(FactionCommands::label).toList(),page);
            case "claim limits" -> say(s,st.claimCount(f)+" / "+(f.limit<0?store.config.claimLimit:f.limit));
            case "claim rename" -> {permit(f,s,"claim.configure");Claim cl=claim(s,f,ref);if(n==null||n.equalsIgnoreCase(cl.defaultName()))cl.name="";else{name(n);require(st.owned(f).stream().noneMatch(v->v!=cl&&v.displayName().equalsIgnoreCase(n)),"Claim name already used.");cl.name=n;}mutation(s,f,"claims","Renamed claim: "+label(cl));}
            case "claim priority" -> {owner(f,s);Claim cl=claim(s,f,ref);setRegionPriority(cl,integer(get(c,"priority"),0,100));mutation(s,f,"permissions","Chunk priority updated");}
            case "group priority" -> {owner(f,s);Group g=f.group(get(c,"group"));setRegionPriority(g,integer(get(c,"priority"),0,100));mutation(s,f,"permissions","Group priority updated");}
            case "claim locate" -> {Claim cl=claim(s,f,ref);say(s,label(cl)+" anchor "+cl.physicalX()+" "+cl.y+" "+cl.physicalZ());}
            case "unclaim" -> {permit(f,s,"claim.remove");removeClaim(s,claim(s,f,ref),false);}
            case "group list" -> say(s,"Groups: "+f.groups.values().stream().map(g->g.name).toList());
            case "group info" -> {Group g=f.group(get(c,"group"));say(s,g.name+" | "+g.color+" | claims: "+st.owned(f).stream().filter(v->g.id.equals(v.group)).map(FactionCommands::label).toList());}
            case "group create","group delete","group rename","group add","group remove","group color" -> {String action=op.substring(6);permit(f,s,"group."+(action.equals("create")||action.equals("delete")?action:"modify"));if(action.equals("create")){name(n);require(f.groups.values().stream().noneMatch(g->g.name.equalsIgnoreCase(n)),"Group name exists.");Group g=new Group();g.name=n;f.groups.put(g.id,g);}else{Group g=f.group(get(c,"group"));switch(action){case "delete"->{if(!confirm(c,false))return;st.owned(f).stream().filter(v->g.id.equals(v.group)).forEach(v->v.group=null);f.groups.remove(g.id);}case "rename"->{name(n);require(f.groups.values().stream().noneMatch(v->v!=g&&v.name.equalsIgnoreCase(n)),"Group name exists.");g.name=n;}case "add"->{Claim cl=claim(s,f,ref);cl.group=g.id;}case "remove"->{Claim cl=claim(s,f,ref);require(g.id.equals(cl.group),"Claim not in group.");cl.group=null;}case "color"->g.color=color(get(c,"color"));}}mutation(s,f,"groups",op+" completed");}
            case "location list" -> {permit(f,s,"location.view");say(s,"Locations: "+f.locations.values().stream().map(v->v.name).toList());}
            case "location info","location locate" -> {permit(f,s,"location.view");Location l=f.location(get(c,"location"));say(s,l.name+" — "+l.dimension+" "+l.x+" "+l.y+" "+l.z+" | "+l.description);}
            case "location create","location delete","location rename","location move","location description" -> {String action=op.substring(9);permit(f,s,"location."+(action.equals("create")||action.equals("delete")?action:"modify"));if(action.equals("create")){name(n);require(f.locations.values().stream().noneMatch(v->v.name.equalsIgnoreCase(n)),"Location name exists.");Location l=new Location();l.name=n;position(s,l);f.locations.put(l.id,l);}else{Location l=f.location(get(c,"location"));switch(action){case "delete"->f.locations.remove(l.id);case "rename"->{name(n);require(f.locations.values().stream().noneMatch(v->v!=l&&v.name.equalsIgnoreCase(n)),"Location name exists.");l.name=n;}case "move"->position(s,l);case "description"->l.description=text(get(c,"text"),256);}}mutation(s,f,"locations",op+" completed");}
            case "log","log player","log claim","log category" -> {permit(f,s,"log.view");logs(c,op,f);}
            default -> throw fail("Unknown command.");
        }
    }
    static void help(CommandSourceStack s,boolean admin,String filter){String root=admin?"/fa":"/f";if(filter==null){say(s,admin?"faction, member, role, claim, perm, log, reload, save, bypass, stats, validate, debug, profile, backup, backups, restore, confirm, cancel":"ui, create, join, info, list, who, members, invite, leave, kick, ban, unban, settings, rename, transfer, disband, chat, message, motd, role, individual, claim, unclaim, map, group, perm, location, log, confirm, cancel");say(s,"Use "+root+" help <command> for syntax. Tab completes commands.");return;}var lines=HELP.stream().filter(v->v.startsWith(root+" "+filter+" ")||v.equals(root+" "+filter)).toList();if(filter.equals("perm")){say(s,"perm list [scope] | info <scope> <subject> | set <scope> <subject> <node> <state> | priority <scope> <subject> <priority> | reset <scope> <subject> [node] | copy <scope> <subject> to <scope> <subject> | check <scope> <player> [node] | explain <scope> <player> <node>");say(s,"Universal: /f perm set <scope> universal <node> <allow|deny|unset>; check/explain <scope> universal [node]. Scopes: faction, group <group>, claim <claim>. Subjects: everyone, members, outsiders, role <role>, player <player>, faction <faction>, faction <faction> role <role>.");return;}require(!lines.isEmpty(),"No matching command.");lines.forEach(v->say(s,v));}
    static void info(CommandSourceStack s,Faction f){say(s,f.name+" ["+f.tag+"] | Owner: "+who(f.owner)+" | Members: "+f.members.size()+" | Claims: "+state().owned(f).size()+" | "+f.recruitment+" | "+f.description);}
    static String memberLine(Faction f,String p){return who(p)+(f.owner.equals(p)?" (owner)":"")+" — "+f.roles(p).stream().map(f.ranks::get).filter(Objects::nonNull).map(r->r.name).toList();}
    static void toggle(CommandSourceStack s,Set<UUID> set,String mode,String label){UUID id=player(s).getUUID();if(mode==null)mode=set.contains(id)?"off":"on";if(choice(mode,"on","off").equals("on"))set.add(id);else set.remove(id);say(s,label+": "+mode);}
    static void position(CommandSourceStack s,Location l){BlockPos p=player(s).blockPosition();l.dimension=dim(s.getLevel());l.x=p.getX();l.y=p.getY();l.z=p.getZ();}
    static void map(CommandSourceStack s,Group group){BlockPos p=player(s).blockPosition();int x=p.getX()>>4,z=p.getZ()>>4;Faction f=state().factionOf(actor(s));say(s,"Map "+dim(s.getLevel())+" centered on "+x+","+z+" (north up)");for(int dz=-4;dz<=4;dz++){StringBuilder row=new StringBuilder();for(int dx=-4;dx<=4;dx++){Claim cl=state().claim(dim(s.getLevel()),x+dx,z+dz);row.append(dx==0&&dz==0?'@':cl==null||!state().mapVisible(cl,actor(s))?'.':f!=null&&f.id.equals(cl.faction)?group==null||group.id.equals(cl.group)?'+':'o':'#').append(' ');}say(s,row.toString());}say(s,"@ you | + own/group | o other own | # foreign | . wilderness");if(group!=null)say(s,"Group claims: "+state().owned(f).stream().filter(v->group.id.equals(v.group)).map(FactionCommands::label).toList());}
    static void rank(CommandContext<CommandSourceStack> c,Faction f,String op,boolean admin){var s=c.getSource();String action=op.substring(5),n=get(c,"name");if(!admin)owner(f,s);String roleName=get(c,"rank");if(action.equals("priority")&&Set.of("everyone","members","outsiders").contains(roleName)){f.builtinPriorities.put(roleName,integer(get(c,"priority"),0,100));mutation(s,f,"ranks","Role priority updated");return;}if(action.equals("create")||action.equals("copy")){name(n);require(f.ranks.values().stream().noneMatch(r->r.name.equalsIgnoreCase(n)),"Role name exists.");Rank r=new Rank();r.name=n;if(action.equals("copy")){Rank src=f.rank(get(c,"rank"));r.priority=src.priority;Rule rule=f.rules.get("rank:"+src.id);if(rule!=null)f.rules.put("rank:"+r.id,cloneRule(rule));}f.ranks.put(r.id,r);}else{Rank r=f.rank(get(c,"rank"));switch(action){case "delete"->{require(!r.id.equals(f.defaultRank),"Change default role first.");if(!confirm(c,admin))return;f.ranks.remove(r.id);f.members.values().forEach(v->v.remove(r.id));f.rules.remove("rank:"+r.id);f.groups.values().forEach(g->g.rules.remove("rank:"+r.id));state().owned(f).forEach(cl->cl.rules.remove("rank:"+r.id));}case "rename"->{name(n);require(f.ranks.values().stream().noneMatch(v->v!=r&&v.name.equalsIgnoreCase(n)),"Rank name exists.");r.name=n;}case "priority"->r.priority=integer(get(c,"priority"),0,100);case "default"->f.defaultRank=r.id;case "link","unlink"->{Faction other=state().faction(get(c,"foreign"));require(other!=f,"Use member assignments for your own faction.");if(action.equals("link")){require(other.visibility.equals("public")||r.automaticFactions.contains(other.id),"Target faction is private.");r.automaticFactions.add(other.id);}else r.automaticFactions.remove(other.id);}case "assign","unassign"->{String p=known(s,get(c,"player"));require(f.members.containsKey(p),"Not a member.");if(action.equals("assign"))f.members.get(p).add(r.id);else f.members.get(p).remove(r.id);}}}mutation(s,f,"ranks",op.replaceFirst("rank","role")+" completed");}
    static Rule cloneRule(Rule r){Rule n=new Rule();n.priority=r.priority;n.nodes.putAll(r.nodes);return n;}
    record Target(Faction faction,Rules scope,Claim claim,Group group){}
    static Target target(CommandContext<CommandSourceStack> c,String type,String suffix,boolean admin){var s=c.getSource();Faction f=admin?(get(c,"faction")!=null?state().faction(get(c,"faction")):null):state().own(actor(s));if(type.equals("claim")){Claim cl=claim(s,f,get(c,"claim"+suffix));f=state().factions.get(cl.faction);return new Target(f,cl,cl,cl.group==null?null:f.groups.get(cl.group));}require(f!=null,"Faction required.");if(type.equals("group")){Group g=f.group(get(c,"group"+suffix));return new Target(f,g,null,g);}return new Target(f,f,null,null);}
    static void individual(CommandContext<CommandSourceStack> c,Faction f,String op){
        var source=c.getSource();var st=state();
        if(op.equals("individual list")){permit(f,source,"permission.view");for(var entry:f.rules.entrySet())if(individualSubject(entry.getKey()))say(source,st.individualLabel(entry.getKey(),entry.getValue())+" | priority "+permissionPriority(f,f,entry.getKey(),entry.getValue())+" | "+GuiNetwork.quote(entry.getKey())+" | "+entry.getValue().nodes);return;}
        owner(f,source);
        if(op.equals("individual add")){
            String name=individualName(get(c,"player"));var online=source.getServer().getPlayerList().getPlayerByName(name);
            String subject=st.addIndividual(f,name,online==null?null:online.getUUID().toString(),integer(get(c,"priority"),0,100));
            mutation(source,f,"permissions","Added individual permissions for "+st.individualLabel(subject,f.rules.get(subject)));return;
        }
        String subject=get(c,"entry");Rule rule=individualRule(f,subject);String label=st.individualLabel(subject,rule);
        switch(op){
            case "individual priority"->rule.priority=integer(get(c,"priority"),0,100);
            case "individual set"->setRule(f,f,subject,get(c,"node"),get(c,"state"));
            case "individual remove"->f.rules.remove(subject);
            default->throw fail("Unknown individual permission operation.");
        }
        mutation(source,f,"permissions","Individual permissions updated: "+label);
    }
    static String subject(CommandContext<CommandSourceStack> c,Faction f,String type,String suffix){return switch(type){case "everyone","members","outsiders"->type;case "rank"->"rank:"+f.rank(get(c,"rank"+suffix)).id;case "player"->"player:"+known(c.getSource(),get(c,"player"+suffix));case "faction"->"faction:"+state().faction(get(c,"foreign"+suffix)).id;case "foreignrank"->{Faction other=state().faction(get(c,"foreign"+suffix));yield "foreignrank:"+other.id+":"+other.rank(get(c,"foreignrank"+suffix)).id;}default->throw fail("Invalid subject");};}
    static String subjectLabel(Faction f,String key){String[] a=key.split(":");try{return switch(a[0]){case "rank"->"role "+f.ranks.get(a[1]).name;case "player"->"player "+who(a[1]);case "playername"->"player "+state().individualLabel(key,f.rules.getOrDefault(key,new Rule()));case "faction"->"faction "+state().factions.get(a[1]).name;case "foreignrank"->"faction "+state().factions.get(a[1]).name+" role "+state().factions.get(a[1]).ranks.get(a[2]).name;default->key;};}catch(Exception e){return key+" (stale subject)";}}
    static void permissions(CommandContext<CommandSourceStack> c,String op,boolean admin){var s=c.getSource();String[] a=op.split(" ");String action=a[1];Target t=target(c,a.length>=3?a[2]:"faction","",admin);Faction f=t.faction;String n=get(c,"node");if(!admin){if(Set.of("set","priority","reset","copy").contains(action))owner(f,s);else permit(f,s,"permission.view");}
        if(a.length==4&&a[3].equals("universal")){
            if(action.equals("set")||action.equals("reset")){
                if(n==null){if(!confirm(c,admin))return;resetRules(f,t.scope,"universal");}
                else setUniversal(t.scope,n,action.equals("reset")?"unset":get(c,"state"));
                mutation(s,f,"permissions","Universal "+(n==null?"rules reset":n+" = "+(action.equals("reset")?"unset":get(c,"state"))));return;
            }
            if(action.equals("info")){Rule r=t.scope.rules.get("universal");say(s,"Universal explicit rules: "+(r==null?"none":r.nodes));return;}
            if(n!=null)require(UNIVERSAL.contains(n),"Use an exact universal permission node.");
            for(String node:n==null?UNIVERSAL:Set.of(n)){Decision d=state().universal(f,t.claim,t.group,node,action.equals("explain"));say(s,node+": "+(d.allowed()?"ALLOW":"DENY")+" — "+d.source());if(action.equals("explain"))d.trace().forEach(v->say(s,v));}return;
        }
        if(action.equals("list")){if(t.scope.rules.isEmpty())say(s,"No explicit rules in this scope.");else t.scope.rules.forEach((k,r)->say(s,subjectLabel(f,k)+(k.equals("universal")?" (scope precedence)":" @"+(permissionPriority(f,t.scope,k,r)))+" "+r.nodes));return;}
        if(action.equals("check")||action.equals("explain")){String p=known(s,get(c,"player"));if(n!=null)require(ALL.contains(n),"Use an exact permission node.");for(String node:n==null?ALL:Set.of(n)){Decision d=state().decision(f,t.claim,t.group,p,node,action.equals("explain"));say(s,node+": "+(d.allowed()?"ALLOW":"DENY")+" — "+d.source());if(action.equals("explain"))d.trace().forEach(v->say(s,v));}return;}
        String sub=subject(c,f,a[3],"");Rule rule=t.scope.rules.get(sub);switch(action){case "info"->say(s,subjectLabel(f,sub)+" @"+(permissionPriority(f,t.scope,sub,rule))+" "+(rule==null?"No explicit rules":rule.nodes));case "set"->{validateSubjectWrite(f,t.scope,sub,get(c,"state"));setRule(f,t.scope,sub,n,get(c,"state"));mutation(s,f,"permissions",subjectLabel(f,sub)+" "+n+" = "+get(c,"state"));}case "priority"->{int value=integer(get(c,"priority"),0,100);if(t.scope!=f){require(sub.equals("everyone"),"Regional priority applies to everyone.");setRegionPriority(t.scope,value);}else if(sub.startsWith("rank:"))f.ranks.get(sub.substring(5)).priority=value;else if(Set.of("everyone","members","outsiders").contains(sub))f.builtinPriorities.put(sub,value);else t.scope.rules.computeIfAbsent(sub,k->new Rule()).priority=value;mutation(s,f,"permissions","Priority set to "+value);}case "reset"->{if(n==null){if(!confirm(c,admin))return;resetRules(f,t.scope,sub);}else{setRule(f,t.scope,sub,n,"unset");}mutation(s,f,"permissions","Reset permission rules for "+subjectLabel(f,sub));}case "copy"->{require(rule!=null,"Source has no explicit rules.");Target dest=target(c,a[4],"2",admin);String to=subject(c,dest.faction,a[5],"2");validateSubjectWrite(dest.faction,dest.scope,to,"allow");for(String node:rule.nodes.keySet()){validateNode(node);require(!adminPattern(node)||dest.scope==dest.faction&&internal(to),"Cannot copy administrative permissions to this scope/subject.");}dest.scope.rules.put(to,cloneRule(rule));if(dest.scope==dest.faction)fillBaseline(dest.faction);mutation(s,f,"permissions","Copied rules to "+subjectLabel(dest.faction,to));}default->throw fail("Unknown permission command.");}}
    static void logs(CommandContext<CommandSourceStack> c,String op,Faction f){var s=c.getSource();String p=get(c,"player")!=null?known(s,get(c,"player")):null,cat=get(c,"category");String ref=get(c,"claim")!=null?claim(s,f,get(c,"claim")).ref():null;List<String> lines=state().audit.reversed().stream().filter(v->f==null||f.id.equals(v.faction())).filter(v->p==null||p.equals(v.actor())).filter(v->cat==null||cat.equals(v.category())).filter(v->ref==null||v.message().contains(ref)).map(v->java.time.Instant.ofEpochMilli(v.time())+" "+who(v.actor())+" ["+v.category()+"] "+v.message()).toList();page(s,lines,get(c,"page"));}
    static void admin(CommandContext<CommandSourceStack> c,String op)throws Exception{var s=c.getSource();String id=actor(s),p=get(c,"player"),ref=get(c,"claim"),fn=get(c,"faction"),n=get(c,"name");State st=state();Faction f=fn==null?null:st.faction(fn);if(op.startsWith("perm ")){permissions(c,op,true);return;}switch(op){
        case "","help"->help(s,true,get(c,"filter"));case "confirm"->runConfirm(s,true);case "cancel"->{pending.remove(id);say(s,"Cancelled.");}
        case "reload"->{store.reloadConfig();mutation(s,null,"settings","Reloaded configuration (not state)");}
        case "save"->{store.save();say(s,"Saved faction data.");}
        case "bypass"->{toggle(s,bypass,get(c,"mode"),"Protection bypass");mutation(s,null,"settings","Bypass changed");}
        case "debug"->{toggle(s,debug,get(c,"mode"),"Permission denial debug");mutation(s,null,"settings","Debug changed");}
        case "stats","profile"->{long count=st.claims.values().stream().mapToLong(Map::size).sum();say(s,"Factions: "+st.factions.size()+" | Claims: "+count+" | Known players: "+st.players.size()+" | Dirty: "+store.dirty);if(op.equals("profile")){long start=System.nanoTime();int hits=0;BlockPos pos=BlockPos.containing(s.getPosition());String dim=dim(s.getLevel());for(int i=0;i<10000;i++)if(st.claim(dim,(pos.getX()>>4)+(i%31)-15,(pos.getZ()>>4)+(i%31)-15)!=null)hits++;say(s,"10,000 indexed lookups: "+((System.nanoTime()-start)/1000000.0)+" ms ("+hits+" hits). Use spark for live MSPT.");}}
        case "validate","claim validate"->{st.rebuild();int checked=0,missing=0,unloaded=0;for(Faction faction:st.factions.values()){if(f!=null&&faction!=f)continue;for(Claim cl:st.owned(faction)){ServerLevel l;try{l=level(s,cl);}catch(IllegalArgumentException ex){unloaded++;continue;}if(!l.hasChunkAt(anchor(cl))){unloaded++;continue;}checked++;if(!matchesAnchor(l.getBlockState(anchor(cl)),cl)){missing++;say(s,"Missing anchor: "+cl.ref());}}}say(s,"Validated indexes. Checked "+checked+", missing "+missing+", not loaded "+unloaded);}
        case "faction list"->page(s,st.factions.values().stream().map(v->v.name+" | "+v.id).toList(),null);
        case "faction info"->info(s,f);
        case "faction create"->{Faction created=st.create(n,known(s,p));mutation(s,created,"faction","Admin created "+n);}
        case "faction delete"->{require(st.claimCount(f)==0,"Remove claims before deleting faction.");if(!confirm(c,true))return;st.delete(f);mutation(s,f,"faction","Admin deleted "+f.name);}
        case "faction rename"->{st.rename(f,n);mutation(s,f,"faction","Admin renamed to "+n);}
        case "faction transfer"->{String uid=known(s,p);require(f.members.containsKey(uid),"Target must be a member.");if(!confirm(c,true))return;st.transfer(f,uid);mutation(s,f,"faction","Admin transferred ownership to "+who(uid));}
        case "faction limit"->{f.limit=integer(get(c,"amount"),-1,100000);mutation(s,f,"settings","Claim limit: "+f.limit);}
        case "member info"->{String uid=known(s,p);Faction target=st.factionOf(uid);say(s,target==null?who(uid)+" — no faction":target.name+" | "+memberLine(target,uid));}
        case "member add"->{String uid=known(s,p);st.join(f,uid,true);mutation(s,f,"membership","Admin added "+who(uid));}
        case "member remove"->{String uid=known(s,p);Faction target=st.own(uid);st.removeMember(target,uid);mutation(s,target,"membership","Admin removed "+who(uid));}
        case "rank assign","rank unassign"->rank(c,f,op,true);
        case "claim info","claim locate"->{Claim cl=claim(s,null,ref);say(s,label(cl)+" | "+st.factions.get(cl.faction).name+" | anchor "+cl.physicalX()+" "+cl.y+" "+cl.physicalZ());}
        case "claim remove"->{Claim cl=claim(s,null,ref);if(!confirm(c,true))return;removeClaim(s,cl,true);}
        case "claim transfer"->{Claim cl=claim(s,null,ref);require(!cl.faction.equals(f.id),"Already owned by target.");var area=st.footprint(cl);require((long)st.claimCount(f)+area.size()<=(f.limit<0?store.config.claimLimit:f.limit),"Target claim limit reached.");if(!confirm(c,true))return;String previous=cl.faction;st.transferFootprint(cl,f);changed(previous,id,"claims","Admin transferred out "+cl.ref());mutation(s,f,"claims","Admin transferred in "+cl.ref());}
        case "claim repair"->{Claim cl=claim(s,null,ref);var l=level(s,cl);BlockPos pos=anchor(cl);require(l.hasChunkAt(pos),"Chunk must be loaded.");if(matchesAnchor(l.getBlockState(pos),cl)){say(s,"Anchor already valid.");return;}require(l.getBlockState(pos).isAir(),"Anchor location occupied; clear it manually first.");require(l.setBlockAndUpdate(pos,(cl.radius==2?LARGE_CLAIM.get():CLAIM.get()).defaultBlockState()),"Failed to repair physical anchor.");mutation(s,st.factions.get(cl.faction),"claims","Repaired anchor "+cl.ref());}
        case "log","log faction","log player"->logs(c,op,f);
        case "backup"->say(s,"Created "+store.backup());case "backups"->page(s,store.backups(),null);
        case "restore"->{if(!confirm(c,true))return;store.restore(get(c,"backup"));mutation(s,null,"settings","Restored metadata from "+get(c,"backup"));store.save();pending.clear();bypass.clear();chat.clear();}
        default->throw fail("Unknown administration command.");}}
}
