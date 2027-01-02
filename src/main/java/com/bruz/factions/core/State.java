package com.bruz.factions.core;

import java.util.*;
import java.util.function.Predicate;

/** Server-thread-confined model. No Minecraft dependencies. */
public final class State {
    public static final Set<String> TERRITORY = nodes("block:break,place,modify container:open,insert,extract access:door,trapdoor,gate,button,lever,bed,pressure_plate machine:use,configure,assemble,disassemble,wrench computer:use,program,peripheral transport:operate,configure,dock fluid:place,pickup explosive:place,ignite map:view waystone:use,arrive,configure");
    /** Actorless rules are never evaluated through player/rank permissions. */
    public static final Set<String> UNIVERSAL = nodes("turtle:enter,dig,place,interact,transfer automation:break,place,transfer,interact environment:tnt,creeper,fire,fluid,piston,hopper,mob_griefing,farmland outside:assemble,disassemble,unknown_explosion");
    public static final Set<String> ADMIN = nodes("faction:rename,configure member:invite,kick,ban role:create,delete,modify,assign permission:view,modify claim:create,remove,configure group:create,delete,modify location:view,create,delete,modify communication:motd log:view");
    private static final Map<String,String> UNIVERSAL_WILDCARDS=new HashMap<>();
    public static final Set<String> ALL = new TreeSet<>();
    static { ALL.addAll(TERRITORY); ALL.addAll(ADMIN); for(String n:UNIVERSAL)UNIVERSAL_WILDCARDS.put(n,n.substring(0,n.indexOf('.'))+".*"); }
    static Set<String> nodes(String input) { var out=new TreeSet<String>(); for(String s:input.split(" ")) {var p=s.split(":");for(String n:p[1].split(","))out.add(p[0]+"."+n);}return Collections.unmodifiableSet(out); }
    public static String key(String s){return s.toLowerCase(Locale.ROOT);}
    public static String name(String s){if(!s.matches("[A-Za-z0-9_-]{1,32}") || Set.of("here","everyone","members","outsiders","universal").contains(key(s)))throw fail("Use 1–32 letters, digits, underscores or hyphens; reserved names are not allowed.");return s;}
    public static IllegalArgumentException fail(String s){return new IllegalArgumentException(s);}
    public static void require(boolean b,String s){if(!b)throw fail(s);}
    public static String factionName(String s){
        require(s!=null&&s.matches("[A-Za-z0-9_-](?:[A-Za-z0-9_ -]{0,30}[A-Za-z0-9_-])?")&&!Set.of("here","everyone","members","outsiders","universal").contains(key(s)),"Use 1–32 letters, digits, underscores, hyphens or internal spaces; no leading/trailing spaces or reserved names.");
        return s;
    }
    public static String id(){return UUID.randomUUID().toString();}
    public int schema=1;
    public Map<String,Faction> factions=new LinkedHashMap<>();
    public Map<String,Map<Long,Claim>> claims=new HashMap<>();
    public Map<String,String> players=new LinkedHashMap<>();
    public List<Audit> audit=new ArrayList<>();
    private transient Map<String,Faction> membership=new HashMap<>();
    private transient Map<String,Faction> byName=new HashMap<>();
    private transient Map<String,Set<Claim>> claimsByFaction=new HashMap<>();
    private transient Map<String,List<Claim>> sortedClaims=new HashMap<>();
    private void indexClaim(Claim c){claimsByFaction.computeIfAbsent(c.faction,k->new HashSet<>()).add(c);sortedClaims.remove(c.faction);}
    private void unindexClaim(Claim c){var set=claimsByFaction.get(c.faction);if(set!=null){set.remove(c);if(set.isEmpty())claimsByFaction.remove(c.faction);}sortedClaims.remove(c.faction);}
    public int claimCount(Faction f){var set=claimsByFaction.get(f.id);return set==null?0:set.size();}
    public static class Rules { public Map<String,Rule> rules=new LinkedHashMap<>(); }
    public static class Rule { public Integer priority; public String displayName; public Map<String,String> nodes=new TreeMap<>(); }
    public static class Rank { public String id=State.id(), name; public int priority=40; public Set<String> automaticFactions=new LinkedHashSet<>(); public Rank(){} public Rank(String n){name=n;} }
    public static class Faction extends Rules {
        public String id=State.id(),name,owner,description="",tag="",color="white",recruitment="invite",visibility="public",motd="",defaultRank;
        public int limit=-1;
        public boolean legacyMemberAccess=true;
        public int defaultsVersion;
        public Map<String,Integer> builtinPriorities=new HashMap<>();
        public String mapVisibility="private";
        public Map<String,Set<String>> members=new LinkedHashMap<>();
        public Set<String> invites=new LinkedHashSet<>(), bans=new LinkedHashSet<>();
        public Map<String,Rank> ranks=new LinkedHashMap<>();
        public Map<String,Group> groups=new LinkedHashMap<>();
        public Map<String,Location> locations=new LinkedHashMap<>();
        public Rank rank(String n){return find(ranks.values(),r->r.name.equalsIgnoreCase(n),"Unknown role: "+n);}
        public Group group(String n){return find(groups.values(),g->g.name.equalsIgnoreCase(n),"Unknown group: "+n);}
        public Location location(String n){return find(locations.values(),g->g.name.equalsIgnoreCase(n),"Unknown location: "+n);}
        public Set<String> roles(String p){return members.getOrDefault(p,Set.of());}
        public int builtinPriority(String subject){return builtinPriorities.getOrDefault(subject,subject.equals("everyone")?0:10);}
    }
    public static class Group extends Rules { public String id=State.id(), name,color="white"; public String mapVisibility="inherit"; public int priority=50; }
    public static class Claim extends Rules { public String faction,dimension,name="",group; public int priority=60; public int x,y,z; public Integer anchorX,anchorZ; public int radius;
        public int physicalX(){return anchorX==null?x:anchorX;} public int physicalZ(){return anchorZ==null?z:anchorZ;}
        public boolean sameAnchor(Claim other){return dimension.equals(other.dimension)&&physicalX()==other.physicalX()&&y==other.y&&physicalZ()==other.physicalZ();} public long chunk(){return pack(x>>4,z>>4);} public String ref(){return dimension+" "+(x>>4)+" "+(z>>4);} public String defaultName(){return dimension+"/"+(x>>4)+","+(z>>4);} public String displayName(){return name==null||name.isBlank()?defaultName():name;} }
    public static class Location { public String id=State.id(),name,dimension,description=""; public int x,y,z; }
    public record Audit(long time,String faction,String actor,String category,String message){}
    public record Decision(boolean allowed,String source,List<String> trace){}
    record Candidate(String source,int priority,int scope,int specificity,boolean allowed){}
    static <T> T find(Collection<T> items,Predicate<T> match,String error){return items.stream().filter(match).findFirst().orElseThrow(()->fail(error));}
    /** Migrate old wildcard records without changing their previous effective values. */
    static void expandLegacy(Rules scope){
        for(var e:scope.rules.entrySet()){
            Set<String> catalog=e.getKey().equals("universal")?UNIVERSAL:ALL;
            var nodes=e.getValue().nodes;
            nodes.keySet().removeIf(n->n.startsWith("blast.")||n.startsWith("entity.")||n.startsWith("item.")||n.equals("communication.announce"));
            for(var old:new ArrayList<>(nodes.entrySet()))if(old.getKey().startsWith("rank.")){nodes.putIfAbsent("role."+old.getKey().substring(5),old.getValue());nodes.remove(old.getKey());}
            for(var rule:new ArrayList<>(nodes.entrySet()))if(rule.getKey().endsWith(".*")){
                for(String n:catalog)if(matches(rule.getKey(),n))nodes.putIfAbsent(n,rule.getValue());
                nodes.remove(rule.getKey());
            }
        }
    }
    public Set<String> effectiveRoles(Faction f,String player){
        Set<String> roles=new LinkedHashSet<>(f.roles(player));
        Faction current=factionOf(player);
        if(current!=null&&current!=f)for(Rank role:f.ranks.values())
            if(role.automaticFactions.contains(current.id))roles.add(role.id);
        return roles;
    }
    public int roleCount(Faction f,Rank role){
        int count=0;
        for(var roles:f.members.values())if(roles.contains(role.id))count++;
        for(String id:role.automaticFactions){Faction foreign=factions.get(id);if(foreign!=null&&foreign!=f)count+=foreign.members.size();}
        return count;
    }
    public Map<String,Integer> roleCounts(Faction f){
        var counts=new HashMap<String,Integer>();
        for(var roles:f.members.values())for(String id:roles)counts.merge(id,1,Integer::sum);
        for(var role:f.ranks.values())for(String id:role.automaticFactions){Faction foreign=factions.get(id);if(foreign!=null&&foreign!=f)counts.merge(role.id,foreign.members.size(),Integer::sum);}
        return counts;
    }
    public void rebuild(){membership=new HashMap<>();byName=new HashMap<>();claimsByFaction=new HashMap<>();sortedClaims=new HashMap<>();for(Faction f:factions.values()){expandLegacy(f);seedDefaults(f);f.groups.values().forEach(State::expandLegacy);require(byName.put(key(f.name),f)==null,"Duplicate faction name");require(f.members.containsKey(f.owner),"Owner is not a member");require(f.ranks.containsKey(f.defaultRank),"Missing default rank");for(var e:f.members.entrySet()){require(membership.put(e.getKey(),f)==null,"Player in multiple factions");require(f.ranks.keySet().containsAll(e.getValue()),"Missing assigned rank");}}for(var dim:claims.entrySet())for(var e:dim.getValue().entrySet()){Claim c=e.getValue();expandLegacy(c);require(dim.getKey().equals(c.dimension)&&e.getKey()==c.chunk(),"Invalid claim key");Faction f=factions.get(c.faction);require(f!=null,"Orphan claim");indexClaim(c);require(c.group==null||f.groups.containsKey(c.group),"Orphan group");require(c.radius==0||c.radius==2,"Invalid claim radius");if(c.radius==2){require(c.anchorX!=null&&c.anchorZ!=null,"Missing large claim anchor");Claim center=claim(c.dimension,c.physicalX()>>4,c.physicalZ()>>4);require(center!=null&&center.radius==2&&center.sameAnchor(c)&&center.faction.equals(c.faction),"Invalid large claim anchor");require(Math.abs((c.x>>4)-(c.physicalX()>>4))<=2&&Math.abs((c.z>>4)-(c.physicalZ()>>4))<=2,"Claim outside anchor footprint");if(center==c)for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){Claim part=claim(c.dimension,(c.x>>4)+dx,(c.z>>4)+dz);require(part!=null&&part.radius==2&&part.sameAnchor(c)&&part.faction.equals(c.faction),"Incomplete large claim footprint");}}}}
    public Faction factionOf(String p){return membership.get(p);}
    public Faction faction(String n){Faction f=byName.get(key(n));if(f==null)f=factions.get(n);require(f!=null,"Unknown faction: "+n);return f;}
    public Faction own(String p){Faction f=factionOf(p);require(f!=null,"You are not in a faction.");return f;}
    public Faction create(String n,String owner){factionName(n);require(factionOf(owner)==null,"Already in a faction.");require(!byName.containsKey(key(n)),"Faction name already exists.");Faction f=new Faction();f.name=n;f.owner=owner;f.legacyMemberAccess=false;seedDefaults(f);Rank r=new Rank("default");r.priority=20;f.ranks.put(r.id,r);f.defaultRank=r.id;f.members.put(owner,new LinkedHashSet<>(Set.of(r.id)));factions.put(f.id,f);byName.put(key(f.name),f);membership.put(owner,f);return f;}
    public static String baseline(String subject,String node){
        if(subject.equals("everyone")&&TERRITORY.contains(node))return Set.of("waystone.use","waystone.arrive").contains(node)?"allow":"deny";
        if(subject.equals("members")&&ALL.contains(node))return TERRITORY.contains(node)||node.equals("location.view")?"allow":"deny";
        if(subject.equals("universal")&&UNIVERSAL.contains(node))return universalDefault(node)?"allow":"deny";
        return null;
    }
    public static void fillBaseline(Faction f){
        for(String subject:List.of("everyone","members","universal")){
            Rule rule=f.rules.computeIfAbsent(subject,k->new Rule());
            for(String node:subject.equals("universal")?UNIVERSAL:ALL){
                String value=baseline(subject,node);if(value!=null)rule.nodes.putIfAbsent(node,value);
            }
        }
    }
    private static void seedDefaults(Faction f){if(f.defaultsVersion<2){fillBaseline(f);f.defaultsVersion=2;}}
    public static void resetRules(Faction f,Rules scope,String subject){
        scope.rules.remove(subject);
        if(scope!=f)return;
        Rule rule=new Rule();
        for(String n:subject.equals("universal")?UNIVERSAL:ALL){String value=baseline(subject,n);if(value!=null)rule.nodes.put(n,value);}
        if(!rule.nodes.isEmpty())scope.rules.put(subject,rule);
    }
    public void rename(Faction f,String n){factionName(n);require(!byName.containsKey(key(n))||byName.get(key(n))==f,"Name already exists.");byName.remove(key(f.name));f.name=n;byName.put(key(n),f);}
    public void join(Faction f,String p,boolean force){require(factionOf(p)==null,"Already in a faction.");require(force||!f.bans.contains(p),"You are banned from that faction.");require(force||f.recruitment.equals("open")||f.recruitment.equals("invite")&&f.invites.contains(p),"Recruitment is closed or invitation required.");f.invites.remove(p);f.members.put(p,new LinkedHashSet<>(Set.of(f.defaultRank)));membership.put(p,f);}
    public void removeMember(Faction f,String p){require(f.members.containsKey(p),"Not a member.");require(!f.owner.equals(p),"Transfer ownership first.");f.members.remove(p);membership.remove(p);}
    public void transfer(Faction f,String p){require(f.members.containsKey(p),"Target must be a member.");f.owner=p;}
    public void delete(Faction f){require(claimCount(f)==0,"Remove all physical claims before disbanding.");factions.remove(f.id);byName.remove(key(f.name));f.members.keySet().forEach(membership::remove);sortedClaims.remove(f.id);claimsByFaction.remove(f.id);}
    public static long pack(int x,int z){return (x&0xffffffffL)|((long)z<<32);}
    public Claim claim(String dim,int x,int z){var map=claims.get(dim);return map==null?null:map.get(pack(x,z));}
    public List<Claim> owned(Faction f){return sortedClaims.computeIfAbsent(f.id,k->claimsByFaction.getOrDefault(k,Set.of()).stream().sorted(Comparator.comparing(Claim::ref)).toList());}
    public Claim resolve(Faction f,String ref,String dim,int x,int z){Claim c=null;if(ref.equalsIgnoreCase("here"))c=claim(dim,x,z);else {String[] p=ref.split(" ");if(p.length==3){try{c=claim(p[0],Integer.parseInt(p[1]),Integer.parseInt(p[2]));}catch(NumberFormatException e){throw fail("Invalid chunk coordinates.");}}else if(f!=null)c=owned(f).stream().filter(v->v.displayName().equalsIgnoreCase(ref)).findFirst().orElse(null);}
        require(c!=null&&(f==null||c.faction.equals(f.id)),"Claim not found or not owned by your faction.");return c;}
    public Claim addClaim(Faction f,String dim,int x,int y,int z,int defaultLimit){
        return addArea(f,dim,x,y,z,0,defaultLimit).getFirst();
    }
    /** Validate the entire footprint before mutating any chunk. Coordinates are block coordinates. */
    public List<Claim> addArea(Faction f,String dim,int x,int y,int z,int radius,int defaultLimit){
        require(radius==0||radius==2,"Invalid claim radius.");
        int cx=x>>4,cz=z>>4,count=(radius*2+1)*(radius*2+1);
        require((long)claimCount(f)+count<=(f.limit<0?defaultLimit:f.limit),"Claim limit reached (requires "+count+" free chunks).");
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)
            require(claim(dim,cx+dx,cz+dz)==null,"Chunk already claimed: "+(cx+dx)+", "+(cz+dz));
        var created=new ArrayList<Claim>();var map=claims.computeIfAbsent(dim,k->new HashMap<>());
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            Claim c=new Claim();c.faction=f.id;c.dimension=dim;c.x=x+dx*16;c.y=y;c.z=z+dz*16;c.radius=radius;
            if(radius>0){c.anchorX=x;c.anchorZ=z;}
            map.put(c.chunk(),c);indexClaim(c);created.add(c);
        }
        return List.copyOf(created);
    }
    public List<Claim> footprint(Claim c){
        var map=claims.get(c.dimension);if(map==null)return List.of();
        var area=new ArrayList<Claim>(c.radius==2?25:1);int cx=c.physicalX()>>4,cz=c.physicalZ()>>4;
        for(int dx=-c.radius;dx<=c.radius;dx++)for(int dz=-c.radius;dz<=c.radius;dz++){Claim part=map.get(pack(cx+dx,cz+dz));if(part!=null&&part.sameAnchor(c))area.add(part);}
        return List.copyOf(area);
    }
    public List<Claim> removeFootprint(String dim,int x,int y,int z){
        Claim c=claim(dim,x>>4,z>>4);
        if(c==null||c.physicalX()!=x||c.y!=y||c.physicalZ()!=z)return List.of();
        var area=footprint(c);area.forEach(v->{claims.get(dim).remove(v.chunk());unindexClaim(v);});if(claims.get(dim).isEmpty())claims.remove(dim);return area;
    }
    public void transferFootprint(Claim c,Faction target){
        for(Claim part:footprint(c)){unindexClaim(part);part.faction=target.id;part.group=null;part.name="";part.priority=60;part.rules.clear();indexClaim(part);}
    }
    public Claim removeAnchor(String dim,int x,int y,int z){
        var c=claim(dim,x>>4,z>>4);
        return removeFootprint(dim,x,y,z).isEmpty()?null:c;
    }
    public void log(String f,String actor,String category,String msg){audit.add(new Audit(System.currentTimeMillis(),f,actor,category,msg));if(audit.size()>10000)audit.subList(0,1000).clear();}
    public static boolean individualSubject(String subject){return subject!=null&&(subject.startsWith("player:")||subject.startsWith("playername:"));}
    public static String individualName(String name){
        require(name!=null&&name.matches("[A-Za-z0-9_]{3,16}"),"Use a Minecraft username (3–16 letters, digits or underscores).");
        return name;
    }
    public static Rule individualRule(Faction f,String subject){
        require(individualSubject(subject)&&f.rules.containsKey(subject),"Individual permission entry not found.");
        return f.rules.get(subject);
    }
    public String individualLabel(String subject,Rule rule){
        return subject.startsWith("playername:")?Objects.toString(rule.displayName,subject.substring(11)):players.getOrDefault(subject.substring(7),Objects.toString(rule.displayName,subject.substring(7)));
    }
    /** Unknown/offline names are reservations; no invented UUID or external account lookup. */
    public String addIndividual(Faction f,String name,String onlineId,int priority){
        individualName(name);require(priority>=0&&priority<=100,"Priority must be 0–100.");
        String pending="playername:"+key(name),subject=onlineId==null?pending:"player:"+onlineId;
        require(!f.rules.containsKey(pending)&&!f.rules.containsKey(subject),"An individual permission entry already exists.");
        for(var entry:f.rules.entrySet())if(individualSubject(entry.getKey())&&individualLabel(entry.getKey(),entry.getValue()).equalsIgnoreCase(name))throw fail("An individual permission entry already exists.");
        require(f.rules.keySet().stream().filter(State::individualSubject).count()<128,"Maximum 128 individual permission entries per faction.");
        Rule rule=new Rule();rule.priority=priority;rule.displayName=name;f.rules.put(subject,rule);return subject;
    }
    /** Bind a reservation to the actual UUID at login, never by a guessed/offline UUID. */
    public int bindIndividuals(String playerId,String actualName){
        String pending="playername:"+key(actualName),bound="player:"+playerId;int changed=0;
        for(Faction f:factions.values()){
            Rule rule=f.rules.remove(pending);if(rule==null)continue;
            // Preserve an already configured UUID entry if a rename produces a collision.
            f.rules.putIfAbsent(bound,rule);changed++;
        }
        return changed;
    }
    public String playerName(String p){return players.getOrDefault(p,p);}
    public String player(String n){if(players.containsKey(n))return n;return players.entrySet().stream().filter(e->e.getValue().equalsIgnoreCase(n)).map(Map.Entry::getKey).findFirst().orElseThrow(()->fail("Unknown player (must have joined server): "+n));}
    /** Map authorization is independent of faction directory visibility. */
    public boolean mapVisible(Claim c,String player) {
        Faction f=factions.get(c.faction);
        if(f==null)return false;
        if(f.members.containsKey(player))return true;
        Group g=c.group==null?null:f.groups.get(c.group);
        String mode=g==null?"inherit":g.mapVisibility;
        if(mode==null||mode.equals("inherit"))mode=f.mapVisibility;
        if(!"public".equals(mode)&&!"shared".equals(mode))return false;
        return "public".equals(mode)||decision(f,c,player,"map.view",false).allowed();
    }
    public static boolean matches(String pattern,String node){return pattern.equals(node)||pattern.endsWith(".*")&&node.startsWith(pattern.substring(0,pattern.length()-1));}
    public static void validateNode(String n){require(ALL.stream().anyMatch(x->matches(n,x)),"Unknown permission node: "+n);}
    public static boolean adminPattern(String n){return ADMIN.stream().anyMatch(x->matches(n,x));}
    public static boolean internal(String s){return s.equals("members")||s.startsWith("rank:");}
    public static int defaultPriority(Faction f,String s){if(s.startsWith("rank:")){Rank r=f.ranks.get(s.substring(5));return r==null?40:r.priority;}if(individualSubject(s))return 50;if(s.startsWith("foreignrank:"))return 30;if(s.startsWith("faction:"))return 20;return f.builtinPriority(s);}
    public static int permissionPriority(Faction f,Rules scope,String subject,Rule rule){
        // New territorial permissions use one priority for the entire region.
        if(subject.equals("everyone")){
            if(scope instanceof Claim c)return c.priority;
            if(scope instanceof Group g)return g.priority;
        }
        // Legacy targeted regional rules retain their subject and priority within their own scope.
        if(scope==f&&(subject.startsWith("rank:")||Set.of("everyone","members","outsiders").contains(subject)))return defaultPriority(f,subject);
        return rule==null||rule.priority==null?defaultPriority(f,subject):rule.priority;
    }
    public static void setRegionPriority(Rules scope,int priority){
        require(priority>=0&&priority<=100,"Priority must be 0–100.");
        if(scope instanceof Claim c)c.priority=priority;
        else if(scope instanceof Group g)g.priority=priority;
        else throw fail("Choose a group or chunk.");
    }
    public static void validateSubjectWrite(Faction f,Rules scope,String subject,String value){
        require(scope==f||subject.equals("everyone")||value.equals("unset"),"Regional permissions apply to everyone. Edit roles at faction scope.");
    }
    public static boolean universalPattern(String node){return UNIVERSAL.stream().anyMatch(n->matches(node,n));}
    public static boolean universalDefault(String node){
        return node.equals("environment.tnt");
    }
    public static void setUniversal(Rules scope,String node,String value){
        require(universalPattern(node),"Unknown universal node: "+node);
        require(Set.of("allow","deny","unset").contains(value),"Invalid state.");
        Rule rule=scope.rules.computeIfAbsent("universal",k->new Rule());
        for(String exact:UNIVERSAL)if(matches(node,exact)){if(value.equals("unset")){if(scope instanceof Faction)rule.nodes.put(exact,baseline("universal",exact));else rule.nodes.remove(exact);}else rule.nodes.put(exact,value);}
        if(rule.nodes.isEmpty())scope.rules.remove("universal");
    }
    /** Nearest scope wins; exact beats wildcard within a scope. No owner bypass. */
    public Decision universal(Faction f,Claim c,Group g,String node,boolean explain){
        require(UNIVERSAL.contains(node),"Use an exact universal permission node.");
        if(c!=null)g=c.group==null?null:f.groups.get(c.group);
        List<String> trace=explain?new ArrayList<>():List.of();
        boolean allow=universalDefault(node);String source="Default";
        if(explain)trace.add("Default: "+(allow?"allow":"deny"));
        Rules[] scopes={f,g,c};
        for(int i=0;i<scopes.length;i++){
            if(scopes[i]==null)continue;
            Rule r=scopes[i].rules.get("universal");if(r==null)continue;
            String value=r.nodes.get(node);
            
            if(value==null)continue;
            allow=value.equals("allow");source=switch(i){case 0->"Faction";case 1->"Group";default->"Claim";};
            if(explain)trace.add(source+": "+value);
        }
        return new Decision(allow,source,trace);
    }
    private static String universalValue(Rules scope,String node,String wildcard){
        if(scope==null)return null;
        Rule r=scope.rules.get("universal");if(r==null)return null;
        return r.nodes.get(node);
    }
    public boolean universalAllowed(Claim c,String node){
        if(!UNIVERSAL.contains(node))return false;
        Faction f=factions.get(c.faction);
        if(f==null)return false;
        String wildcard=UNIVERSAL_WILDCARDS.get(node);
        String value=universalValue(c,node,wildcard);
        if(value==null&&c.group!=null)value=universalValue(f.groups.get(c.group),node,wildcard);
        if(value==null)value=universalValue(f,node,wildcard);
        return value==null?universalDefault(node):value.equals("allow");
    }
    public Decision universal(Claim c,String node,boolean explain){return universal(factions.get(c.faction),c,null,node,explain);}
    public static void setRule(Faction f,Rules scope,String s,String n,String value){require(!s.equals("universal"),"Use universal rules.");validateNode(n);require(Set.of("allow","deny","unset").contains(value),"Invalid state.");require(!adminPattern(n)||scope==f&&internal(s),"Administrative permissions require internal faction-scope membership rules.");Rule r=scope.rules.computeIfAbsent(s,k->new Rule());for(String exact:ALL)if(matches(n,exact)){if(value.equals("unset")){String base=scope==f?baseline(s,exact):null;if(base==null)r.nodes.remove(exact);else r.nodes.put(exact,base);}else r.nodes.put(exact,value);}}
    public Decision decision(Faction f,Claim c,String p,String n,boolean explain){return decision(f,c,c==null||c.group==null?null:f.groups.get(c.group),p,n,explain);}
    public Decision decision(Faction f,Claim c,Group g,String p,String n,boolean explain){
        if(n.startsWith("blast.")||n.startsWith("entity.")||n.startsWith("item."))return new Decision(true,"Unrestricted",List.of());
        if(!ALL.contains(n))return new Decision(false,"Unknown node",List.of());
        if(f.owner.equals(p))return new Decision(true,"Owner",List.of("Owner: allow"));
        boolean admin=ADMIN.contains(n), member=f.members.containsKey(p);
        if(admin&&!member)return new Decision(false,"Not a member",List.of());
        List<String> subjects=new ArrayList<>();if(!admin)subjects.add("everyone");subjects.add(member?"members":"outsiders");
        if(member||!admin)for(String r:effectiveRoles(f,p))subjects.add("rank:"+r);
        if(!admin){subjects.add("player:"+p);Faction foreign=factionOf(p);if(foreign!=null&&foreign!=f){subjects.add("faction:"+foreign.id);for(String r:foreign.roles(p))subjects.add("foreignrank:"+foreign.id+":"+r);}}
        List<String> trace=explain?new ArrayList<>():List.of(); Candidate best=null;
        if(!admin&&member&&f.legacyMemberAccess)best=new Candidate("Built-in member access",f.builtinPriority("members"),0,0,true);
        if(admin&&member&&f.legacyMemberAccess&&n.equals("location.view"))best=new Candidate("Built-in member access",10,0,0,true);
        if(explain&&best!=null)trace.add(best.source+" priority="+best.priority+" allow");
        Rules[] scopes=admin?new Rules[]{f}:new Rules[]{f,g,c};
        for(int i=0;i<scopes.length;i++){Rules scope=scopes[i];if(scope==null)continue;for(String subject:subjects){Rule rule=scope.rules.get(subject);if(rule==null)continue;int priority=permissionPriority(f,scope,subject,rule);String exact=rule.nodes.get(n);String v=exact;if(v==null)continue;Candidate a=new Candidate((i==0?"faction":i==1?"group":"claim")+"/"+subject,priority,i,exact==null?0:1,v.equals("allow"));if(explain)trace.add(a.source+" priority="+priority+" "+v+(exact==null?" (wildcard)":""));if(best==null||compare(a,best)>0)best=a;}}
        return new Decision(best!=null&&best.allowed,best==null?"Default deny":best.source,trace);
    }
    static int compare(Candidate a,Candidate b){int x=Integer.compare(a.scope,b.scope);if(x==0)x=Integer.compare(a.priority,b.priority);if(x==0)x=Integer.compare(a.specificity,b.specificity);if(x==0)x=Boolean.compare(!a.allowed,!b.allowed);return x;}
}
