package com.bruz.factions.core;
import java.util.*;
import static com.bruz.factions.core.State.*;
/** Standalone regression test suite: no Minecraft runtime or third-party test library. */
public final class CoreTest {
    static int checks;
    static void check(boolean b,String reason){checks++;if(!b)throw new AssertionError(reason);}
    static void rejected(Runnable r){checks++;try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        State s=new State();String a=id(),b=id(),c=id(),d=id();var f=s.create("Ironworks",a);var foreign=s.create("Market",c);
        rejected(()->s.create("ironworks",d));rejected(()->s.create("Other",a));rejected(()->s.join(f,b,false));f.invites.add(b);s.join(f,b,false);check(s.factionOf(b)==f,"membership index");check(!f.invites.contains(b),"invite consumed");
        check(s.decision(f,null,a,"claim.create",false).allowed(),"owner admin");check(!s.decision(f,null,b,"claim.create",false).allowed(),"default admin deny");check(s.decision(f,null,b,"block.break",false).allowed(),"member build default");check(!s.decision(f,null,c,"block.break",false).allowed(),"outsider deny");
        var cl=s.addClaim(f,"minecraft:overworld",-1,64,-17,3);check(s.claim("minecraft:overworld",-1,-2)==cl,"negative coordinates");var nether=s.addClaim(f,"minecraft:the_nether",-1,64,-17,3);check(nether!=cl,"dimension separation");rejected(()->s.addClaim(f,"minecraft:overworld",-2,100,-18,3));var extra=s.addClaim(f,"minecraft:overworld",32,64,0,3);rejected(()->s.addClaim(f,"minecraft:overworld",48,64,0,3));check(s.removeAnchor("minecraft:overworld",-1,65,-17)==null,"exact anchor only");
        Group g=new Group();g.name="warehouse";f.groups.put(g.id,g);cl.group=g.id;Rank r=new Rank("engineer");r.priority=40;f.ranks.put(r.id,r);f.members.get(b).add(r.id);
        setRule(f,f,"rank:"+r.id,"container.*","allow");setRule(f,g,"rank:"+r.id,"container.open","deny");check(!s.decision(f,cl,b,"container.open",true).allowed(),"group specificity");setRule(f,cl,"rank:"+r.id,"container.open","allow");check(s.decision(f,cl,b,"container.open",false).allowed(),"claim specificity");
        setRule(f,cl,"rank:"+r.id,"container.*","deny");check(!s.decision(f,cl,b,"container.open",false).allowed(),"qualifier overwrites exact node");check(!cl.rules.get("rank:"+r.id).nodes.containsKey("container.*"),"qualifier is not stored");setRule(f,cl,"rank:"+r.id,"container.open","unset");check(!s.decision(f,cl,b,"container.open",false).allowed(),"unset inherits broader scope");
        setRule(f,cl,"player:"+b,"container.open","allow");check(s.decision(f,cl,b,"container.open",false).allowed(),"player priority");cl.rules.get("player:"+b).priority=40;setRule(f,cl,"rank:"+r.id,"container.open","deny");check(!s.decision(f,cl,b,"container.open",false).allowed(),"deny tie");
        setRule(f,f,"faction:"+foreign.id,"container.open","allow");check(s.decision(f,cl,c,"container.open",false).allowed(),"foreign faction sharing");s.rename(foreign,"Traders");check(s.decision(f,cl,c,"container.open",false).allowed(),"stable faction reference");
        setRule(f,f,"rank:"+r.id,"member.invite","allow");check(s.decision(f,cl,b,"member.invite",false).allowed(),"internal administrative delegation");rejected(()->setRule(f,g,"rank:"+r.id,"member.kick","allow"));rejected(()->setRule(f,f,"faction:"+foreign.id,"member.kick","allow"));rejected(()->setRule(f,f,"everyone","unknown.node","allow"));
        Rank foreignRank=foreign.ranks.get(foreign.defaultRank);setRule(f,g,"foreignrank:"+foreign.id+":"+foreignRank.id,"machine.use","allow");check(s.decision(f,cl,c,"machine.use",false).allowed(),"foreign rank");foreignRank.name="renamed";check(s.decision(f,cl,c,"machine.use",false).allowed(),"stable rank reference");
        // Region-wide permissions apply to members and visitors at the region priority.
        setRule(f,f,"rank:"+r.id,"access.door","deny");
        setRule(f,g,"everyone","access.door","allow");
        check(s.decision(f,cl,b,"access.door",false).allowed(),"group priority beats lower role");
        check(s.decision(f,cl,c,"access.door",false).allowed(),"group applies to outsiders");
        check(!s.decision(f,extra,c,"access.door",false).allowed(),"group does not apply outside its territory");
        r.priority=70;check(!s.decision(f,cl,b,"access.door",false).allowed(),"higher role beats group");
        setRegionPriority(cl,80);setRule(f,cl,"everyone","access.door","allow");
        check(s.decision(f,cl,b,"access.door",false).allowed(),"higher chunk beats role");
        setRule(f,cl,"everyone","access.door","unset");
        check(!s.decision(f,cl,b,"access.door",false).allowed(),"unset restores role precedence");
        setRegionPriority(cl,50);setRule(f,cl,"everyone","access.door","deny");
        check(!s.decision(f,cl,c,"access.door",false).allowed(),"equal priority chunk overrides group");
        setRule(f,cl,"everyone","access.door","unset");
        r.priority=40;setRegionPriority(cl,60);
        f.rules.get("rank:"+r.id).priority=99;
        check(permissionPriority(f,f,"rank:"+r.id,f.rules.get("rank:"+r.id))==40,"role priority overrides legacy per-rule priority");
        f.rules.get("rank:"+r.id).priority=null;
        rejected(()->validateSubjectWrite(f,g,"rank:"+r.id,"allow"));
        validateSubjectWrite(f,g,"rank:"+r.id,"unset");
        rejected(()->setRegionPriority(cl,101));
        check(!s.mapVisible(cl,c),"claims private by default");
        check(s.mapVisible(cl,b),"members see private claims");
        f.mapVisibility="public";check(s.mapVisible(cl,c),"public visible");
        g.mapVisibility="private";check(!s.mapVisible(cl,c),"group can hide public faction");
        g.mapVisibility="public";check(s.mapVisible(cl,c),"group public override");
        check(s.mapVisible(extra,c),"ungrouped inherits public faction");
        g.mapVisibility="shared";check(!s.mapVisible(cl,c),"shared denies without rule");
        setRule(f,cl,"faction:"+foreign.id,"map.view","allow");check(s.mapVisible(cl,c),"explicit sharing");
        g.mapVisibility="private";check(!s.mapVisible(cl,c),"private overrides share permission");
        g.mapVisibility="inherit";f.mapVisibility=null;check(!s.mapVisible(cl,c),"legacy absent visibility defaults private");
        f.mapVisibility="private";check(!s.mapVisible(extra,c),"ungrouped inherits private faction");check(s.mapVisible(cl,a),"owner sees private claim");
        check(cl.defaultName().equals("minecraft:overworld/-1,-2"),"dimension and chunk default name");
        check(s.resolve(f,cl.defaultName(),cl.dimension,0,0)==cl,"resolve default name");
        cl.name="mine";check(s.resolve(f,"mine",cl.dimension,0,0)==cl,"renamed claim");
        cl.name="";check(cl.displayName().equals(cl.defaultName()),"reset name");
        check(!s.universalAllowed(cl,"turtle.dig"),"turtles default deny");
        check(s.universalAllowed(cl,"blast.resistance"),"resistance defaults on");
        check(s.universalAllowed(cl,"environment.tnt"),"TNT defaults allowed");
        check(!s.universalAllowed(cl,"environment.creeper"),"creepers default deny");
        rejected(()->setRule(f,f,"members","turtle.dig","allow"));
        rejected(()->setUniversal(f,"block.break","allow"));
        rejected(()->s.universal(f,cl,g,"turtle.*",false));
        check(!s.decision(f,cl,a,"turtle.dig",false).allowed(),"owner cannot resolve universal as personal rule");
        setUniversal(f,"turtle.*","allow");check(s.universalAllowed(cl,"turtle.dig"),"faction universal wildcard");
        setUniversal(g,"turtle.dig","deny");check(!s.universalAllowed(cl,"turtle.dig"),"group override");
        setUniversal(cl,"turtle.*","allow");check(s.universalAllowed(cl,"turtle.dig"),"claim category operation beats broader exact");check(!cl.rules.get("universal").nodes.containsKey("turtle.*"),"universal qualifier not stored");
        setUniversal(cl,"turtle.dig","deny");check(!s.universalAllowed(cl,"turtle.dig"),"exact node edits one category member");
        setUniversal(cl,"turtle.dig","unset");check(s.universalAllowed(cl,"turtle.dig"),"unset inherits wildcard");
        setUniversal(cl,"turtle.*","unset");check(!s.universalAllowed(cl,"turtle.dig"),"unset inherits group");
        setUniversal(g,"turtle.dig","unset");check(s.universalAllowed(cl,"turtle.dig"),"unset inherits faction");
        setUniversal(cl,"blast.resistance","deny");check(!s.universalAllowed(cl,"blast.resistance"),"claim resistance off");
        for(String node:UNIVERSAL)check(s.universalAllowed(cl,node)==s.universal(cl,node,true).allowed(),"fast and diagnostic universal agreement: "+node);
        // Automatic role follows actual faction membership and never grants administration.
        Rank linked=new Rank("partner");linked.priority=80;f.ranks.put(linked.id,linked);
        linked.automaticFactions.add(foreign.id);setRule(f,f,"rank:"+linked.id,"block.*","allow");
        setRule(f,f,"rank:"+linked.id,"member.invite","allow");
        String visitor=id();s.join(foreign,visitor,true);
        check(s.decision(f,cl,visitor,"block.break",false).allowed(),"linked faction gets role");
        check(!s.decision(f,cl,visitor,"member.invite",false).allowed(),"linked outsiders cannot administer");
        check(s.roleCount(f,linked)==2,"dynamic role member count");
        s.removeMember(foreign,visitor);check(!s.decision(f,cl,visitor,"block.break",false).allowed(),"leave revokes linked role");
        check(s.roleCount(f,linked)==1,"dynamic count updates");
        s.join(foreign,visitor,true);check(s.decision(f,cl,visitor,"block.break",false).allowed(),"rejoin restores linked role");
        linked.automaticFactions.remove(foreign.id);check(!s.decision(f,cl,visitor,"block.break",false).allowed(),"unlink revokes role");
        setRule(f,f,"rank:"+linked.id,"block.*","unset");check(f.rules.get("rank:"+linked.id).nodes.keySet().stream().noneMatch(n->n.startsWith("block.")),"qualifier reset removes exact nodes");
        Rule legacy=new Rule();legacy.nodes.put("block.*","deny");legacy.nodes.put("block.break","allow");legacy.nodes.put("rank.create","allow");f.rules.put("rank:"+linked.id,legacy);s.rebuild();
        check(!legacy.nodes.containsKey("block.*")&&legacy.nodes.get("block.break").equals("allow")&&legacy.nodes.get("block.place").equals("deny"),"migration preserves old exact overrides");
        check(legacy.nodes.containsKey("role.create")&&!legacy.nodes.containsKey("rank.create"),"legacy administrative node migration");
        f.builtinPriorities.put("members",25);check(defaultPriority(f,"members")==25,"editable built-in priority");
        rejected(()->s.removeMember(f,a));rejected(()->s.delete(f));s.transfer(f,b);check(s.decision(f,null,b,"faction.configure",false).allowed(),"ownership transfer");s.removeMember(f,a);check(s.factionOf(a)==null,"leave index");
        check(s.removeAnchor(cl.dimension,cl.x,cl.y,cl.z)==cl,"anchor removal");check(s.claim(cl.dimension,-1,-2)==null,"release on removal");check(s.claim(nether.dimension,-1,-2)==nether,"other dimension unaffected");s.rebuild();
        check(pack(-1,0)!=pack(0,-1)&&pack(Integer.MIN_VALUE,Integer.MAX_VALUE)!=pack(Integer.MAX_VALUE,Integer.MIN_VALUE),"chunk packing");
        System.out.println("PASS: "+checks+" core regression checks");
    }
}
