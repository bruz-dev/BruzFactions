package com.bruz.factions.client.gui;

import com.bruz.factions.core.State;
import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Role-first permission browser. Qualifiers are bulk editing actions, not stored permissions. */
final class RoleJournal extends FactionPanel {
    private final FactionPanel parent;private Row role;
    private final String regionPage;private final List<String> bulkRefs;private boolean mechanics;
    private final String ref;private String query="";private final Set<String> expanded=new HashSet<>();private int offset,rows;
    private final List<Button> buttons=new ArrayList<>();private record Entry(String category,String node,boolean header){}
    private List<Entry> nodes=List.of();
    RoleJournal(FactionScreen parent,Row role){super("Role / "+role.title(),parent.view);this.parent=parent;this.role=role;this.ref=role.ref();this.regionPage="";this.bulkRefs=List.of();}
    RoleJournal(FactionPanel parent,Row region,String page){super((page.equals("Individual Permissions")?"Player / ":"Permissions / ")+region.title(),parent.view);this.parent=parent;this.role=region;this.ref=region.ref();this.regionPage=page;this.bulkRefs=List.of();}
    RoleJournal(FactionScreen parent,List<Row> claims){super("Territory permissions",parent.view);this.parent=parent;this.role=new Row("selection","Selected territory","",Map.of());this.ref="selection";this.regionPage="Claims";this.bulkRefs=claims.stream().map(Row::ref).toList();}
    private boolean individual(){return regionPage.equals("Individual Permissions");}
    private boolean regional(){return !regionPage.isEmpty()&&!individual();}
    private String rowPage(){return individual()?regionPage:regional()?regionPage:"Roles";}
    private boolean multi(){return !bulkRefs.isEmpty();}
    private String scopeKey(){return regional()?role.data().getOrDefault("scope",""):"faction";}
    private String priorityValue(){if(!multi())return role.data().getOrDefault("priority","40");var values=view.rows("Claims").stream().filter(c->bulkRefs.contains(c.ref())).map(c->c.data().getOrDefault("priority","60")).distinct().toList();return values.size()==1?values.getFirst():"";}
    @Override void refresh(){if(regional()&&!multi()){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui policy "+scopeKey());}else super.refresh();}
    @Override boolean spread(){return true;}
    boolean universal(){return regional()?mechanics:ref.equals("universal");}
    boolean builtin(){return "true".equals(role.data().get("builtin"));}
    @Override void update(GuiView nextView){
        parent.view=nextView;
        if(!nextView.member()||!nextView.can("permission.view")){minecraft.setScreen(parent);return;}
        if(!multi()&&(regional()||!universal())){
            var found=nextView.rows(rowPage()).stream().filter(r->r.ref().equals(ref)).findFirst();
            if(found.isEmpty()){minecraft.setScreen(parent);return;}role=found.get();
        }
        super.update(nextView);
    }
    private List<String> catalog(){return universal()?List.copyOf(State.UNIVERSAL):regional()||individual()?List.copyOf(State.TERRITORY):view.personalNodes().stream().filter(n->!(ref.equals("everyone")||ref.equals("outsiders"))||!State.adminPattern(n)).toList();}
    private boolean admin(String node){return State.adminPattern(node);}
    @Override protected void init(){
        resetLayout();
        buttons.clear();int middle=bookMiddle(),x=20,w=middle-x-9,x2=middle+10,w2=journalWidth()-x2-20;
        EditBox search=field(x,49,w,ROW_H,Component.literal("Search"));search.setHint(Component.literal("Search permissions..."));search.setMaxLength(64);search.setValue(query);addRenderableWidget(search);
        rows=Math.max(1,(journalHeight()-105)/ROW);
        for(int i=0;i<rows;i++){int index=i;buttons.add(rowButton(x,73+i*ROW,w-BAR-2,ROW_H,"",true,()->openEntry(index)));}
        int y=journalHeight()-53;
        scrollList(x,73,w,rows*ROW,rows,()->nodes.size(),()->offset,v->{offset=v;refreshRows();});
        button(x2,y,w2,ROW_H,"Back",true,this::onClose);
        if(individual()){
            button(x2,65,w2,ROW_H,"Change priority",view.isOwner(),()->prompt("Priority (0-100)",priorityValue(),3,p->send("f individual priority "+q(ref)+" "+q(p))));
            button(x2,65+ROW,w2,ROW_H,"Remove player permissions",view.isOwner(),()->{send("f individual remove "+q(ref));onClose();});
        }else if(regional()){
            button(x2,65,w2,ROW_H,mechanics?"Player permissions":"Universal mechanics",view.can("permission.view"),()->{mechanics=!mechanics;offset=0;query="";expanded.clear();rebuildWidgets();});
        }else if(!universal()){
            button(x2,65,w2,ROW_H,"Change priority",view.isOwner(),()->prompt("Priority (0-100)",role.data().getOrDefault("priority","40"),3,p->send("f role priority "+q(ref)+" "+q(p))));
            if(!builtin()){
                button(x2,65+ROW,w2,ROW_H,"Automatic faction links",view.isOwner(),this::links);
                button(x2,65+2*ROW,w2,ROW_H,"Role settings",view.isOwner(),()->choose("Role settings",List.of("Rename","Duplicate","Make default","Delete"),this::manage));
            }
        }
        search.setResponder(v->{query=v;offset=0;refreshRows();});refreshRows();
    }
    private String currentState(String node){
        var catalog=universal()?State.UNIVERSAL:regional()?State.TERRITORY:State.ALL;
        var states=new HashSet<String>();
        if(universal()&&!regional()){
            String data=view.settings().getOrDefault("universalStates","");var sorted=new ArrayList<>(new TreeSet<>(catalog));if(data.length()!=sorted.size())return "Unknown";
            for(int i=0;i<sorted.size();i++)if(State.matches(node,sorted.get(i)))states.add(switch(data.charAt(i)){case 'a'->"allow";case 'd'->"deny";case 'u'->"unset";default->"unknown";});
        }else{
            List<Row> targets=multi()?view.rows("Claims").stream().filter(c->bulkRefs.contains(c.ref())).toList():view.rows(rowPage()).stream().filter(c->c.ref().equals(ref)).toList();
            if(targets.isEmpty()||multi()&&targets.size()!=bulkRefs.size())return "Unknown";
            var sorted=new ArrayList<>(new TreeSet<>(catalog));String key=universal()?"mechanicStates":"permissionStates";
            for(var target:targets){String data=target.data().getOrDefault(key,"");if(data.length()!=sorted.size())return "Unknown";
                for(int i=0;i<sorted.size();i++)if(State.matches(node,sorted.get(i)))states.add(switch(data.charAt(i)){case 'a'->"allow";case 'd'->"deny";case 'u'->"unset";default->"unknown";});
            }
        }
        if(states.isEmpty())return "Unknown";
        if(states.size()>1)return "Mixed";
        String v=states.iterator().next();return v.substring(0,1).toUpperCase(Locale.ROOT)+v.substring(1);
    }
    private void refreshRows(){
        var categories=new TreeMap<String,List<String>>();
        String q=query.toLowerCase(Locale.ROOT);
        for(String n:new TreeSet<>(catalog()))if(n.contains(q))categories.computeIfAbsent(n.substring(0,n.indexOf('.')),k->new ArrayList<>()).add(n);
        var all=new ArrayList<Entry>();
        for(var group:categories.entrySet()){
            String cat=group.getKey();all.add(new Entry(cat,"",true));
            if(expanded.contains(cat)||!q.isBlank()){
                all.add(new Entry(cat,cat+".*",false));
                for(String n:group.getValue())all.add(new Entry(cat,n,false));
            }
        }
        nodes=all;offset=clampOffset(offset,nodes.size(),rows);
        for(int i=0;i<buttons.size();i++){
            Button b=buttons.get(i);int n=offset+i;b.visible=n<nodes.size();b.active=b.visible&&view.can("permission.view");
            if(b.visible){Entry e=nodes.get(n);boolean open=expanded.contains(e.category)||!q.isBlank();
                categoryButton(b,e.header);
                permissionState(b,e.header?"":currentState(e.node));
                String label=e.header?(open?"v  ":">  ")+e.category.toUpperCase(Locale.ROOT):"  "+(e.node.endsWith(".*")?"All "+e.category:e.node);
                b.setMessage(Component.literal(label));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(e.header?e.category:e.node+" = "+currentState(e.node)+(currentState(e.node).equals("Unset")?" (inherits other permission sources)":""))));
            }
        }
    }
    private void openEntry(int index){
        if(offset+index>=nodes.size())return;Entry e=nodes.get(offset+index);
        if(e.header){if(!expanded.add(e.category))expanded.remove(e.category);refreshRows();return;}
        scope(e.node);
    }
    private void scope(String node){
        if(!regional()&&!universal()&&admin(node)&&(ref.equals("everyone")||ref.equals("outsiders"))){feedback="Administrative permissions require internal member roles.";return;}
        String subject=universal()?"universal":regional()?"everyone":role.data().get("subject");
        if(multi())minecraft.setScreen(new RolePermissionPanel(this,node,subject,bulkRefs));
        else minecraft.setScreen(new RolePermissionPanel(this,node,scopeKey(),subject));
    }
    private void links(){
        choose("Automatic faction assignment",List.of("Link faction","Unlink faction"),action->{
            List<String> options;
            if(action.equals("Link faction"))options=view.rows("Directory").stream().map(Row::ref).filter(n->!n.equals(view.faction())).toList();
            else options=Arrays.stream(role.data().getOrDefault("links","").split(", ")).filter(n->!n.isBlank()).toList();
            choose(action,options,f->send("f role "+(action.equals("Link faction")?"link ":"unlink ")+q(ref)+" "+q(f)));
        });
    }
    private void manage(String action){
        switch(action){
            case "Rename"->prompt("Role name",ref,32,v->send("f role rename "+q(ref)+" "+q(v)));
            case "Duplicate"->prompt("New role name","",32,v->send("f role copy "+q(ref)+" "+q(v)));
            case "Make default"->send("f role default "+q(ref));
            case "Delete"->send("f role delete "+q(ref));
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);int x=bookMiddle()+10,w=journalWidth()-x-20;
        text(g,universal()?"Mechanics":"Permissions",20,37,(journalWidth()-50)/2,TEXT);text(g,role.title(),x,37,w,TEXT);text(g,regional()?(regionPage.equals("Claims")?"Overrides group and global":"Overrides global"):role.subtitle(),x,49,w,MUTED);
        if(!regional()&&!individual()&&!universal()&&!builtin()&&journalHeight()>=214){text(g,"Linked factions:",x,135,w,TEXT);text(g,role.data().getOrDefault("links",""),x,147,w,MUTED);}
        
        if(nodes.isEmpty())text(g,query.isBlank()?"No visible permissions":"No matches",20,77,(journalWidth()-50)/2,MUTED);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
