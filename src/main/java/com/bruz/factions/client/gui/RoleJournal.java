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
    private final FactionScreen parent;private Row role;
    private final String ref;private String category="All",query="";private int offset,rows;
    private final List<Button> buttons=new ArrayList<>();private List<String> nodes=List.of();
    RoleJournal(FactionScreen parent,Row role){super("Role / "+role.title(),parent.view);this.parent=parent;this.role=role;this.ref=role.ref();}
    @Override boolean spread(){return true;}
    boolean universal(){return ref.equals("universal");}
    boolean builtin(){return "true".equals(role.data().get("builtin"));}
    @Override void update(GuiView nextView){
        parent.view=nextView;
        if(!nextView.member()){minecraft.setScreen(parent);return;}
        if(!universal()){
            var found=nextView.rows("Roles").stream().filter(r->r.ref().equals(ref)).findFirst();
            if(found.isEmpty()){minecraft.setScreen(parent);return;}role=found.get();
        }
        super.update(nextView);
    }
    private List<String> catalog(){return universal()?List.copyOf(State.UNIVERSAL):view.personalNodes();}
    private boolean admin(String node){return State.adminPattern(node);}
    @Override protected void init(){
        resetLayout();
        buttons.clear();int middle=bookMiddle(),x=20,w=middle-x-9,x2=middle+10,w2=journalWidth()-x2-20;
        button(x,49,w,ROW_H,"Category: "+category,view.can("permission.view"),()->{
            var categories=new TreeSet<String>();for(String n:catalog())categories.add(n.substring(0,n.indexOf('.')));
            var all=new ArrayList<String>();all.add("All");all.addAll(categories);choose("Permission category",all,c->{category=c;offset=0;rebuildWidgets();});
        });
        EditBox search=field(x,71,w,ROW_H,Component.literal("Search"));search.setHint(Component.literal("Search permissions..."));search.setMaxLength(64);search.setValue(query);addRenderableWidget(search);
        rows=Math.max(1,(journalHeight()-126)/ROW);
        for(int i=0;i<rows;i++){int index=i;buttons.add(button(x,93+i*ROW,w-BAR-2,ROW_H,"",true,()->{if(offset+index<nodes.size())scope(nodes.get(offset+index));}));}
        int y=journalHeight()-53;
        scrollList(x,93,w,rows*ROW,rows,()->nodes.size(),()->offset,v->{offset=v;refreshRows();});
        button(x2,y,w2,ROW_H,"Back",true,this::onClose);
        if(!universal()){
            button(x2,65,w2,ROW_H,"Change priority",view.isOwner(),()->prompt("Priority (0-100)",role.data().getOrDefault("priority","40"),3,p->send("f role priority "+q(ref)+" "+q(p))));
            if(!builtin()){
                button(x2,65+ROW,w2,ROW_H,"Automatic faction links",view.isOwner(),this::links);
                button(x2,65+2*ROW,w2,ROW_H,"Role settings",view.isOwner(),()->choose("Role settings",List.of("Rename","Duplicate","Make default","Delete"),this::manage));
            }
        }
        search.setResponder(v->{query=v;offset=0;refreshRows();});refreshRows();
    }
    private void refreshRows(){
        var all=new ArrayList<String>();String last="";
        for(String n:new TreeSet<>(catalog())){
            String cat=n.substring(0,n.indexOf('.'));
            if(!category.equals("All")&&!category.equals(cat))continue;
            if(!cat.equals(last)){all.add(cat+".*");last=cat;}all.add(n);
        }
        nodes=all.stream().filter(n->n.contains(query.toLowerCase(Locale.ROOT))).toList();
        offset=clampOffset(offset,nodes.size(),rows);
        for(int i=0;i<buttons.size();i++){
            Button b=buttons.get(i);int n=offset+i;b.visible=n<nodes.size();b.active=b.visible&&view.can("permission.view");
            if(b.visible){String node=nodes.get(n);b.setMessage(Component.literal(node.endsWith(".*")?"[All] "+node:node));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(node.endsWith(".*")?"Edit every permission in this category":node)));}
        }
    }
    private void scope(String node){
        if(!universal()&&admin(node)){
            if(ref.equals("everyone")||ref.equals("outsiders")){feedback="Administrative permissions require internal member roles.";return;}
            minecraft.setScreen(new RolePermissionPanel(this,role,node,"faction"));return;
        }
        choose("Where should "+node+" apply?",List.of("Faction","Territory","Group"),type->{
            if(type.equals("Faction"))minecraft.setScreen(new RolePermissionPanel(this,role,node,"faction"));
            else{
                String page=type.equals("Territory")?"Claims":"Groups",prefix=type.equals("Territory")?"claim ":"group ";
                var entries=view.rows(page);
                choose("Select "+type.toLowerCase(Locale.ROOT),entries.stream().map(r->r.title()+" | "+r.ref()).toList(),v->{
                    Row target=entries.stream().filter(r->(r.title()+" | "+r.ref()).equals(v)).findFirst().orElseThrow();
                    minecraft.setScreen(new RolePermissionPanel(this,role,node,prefix+q(target.ref())));
                });
            }
        });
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
        text(g,"Permissions",20,37,(journalWidth()-50)/2,TEXT);text(g,role.title(),x,37,w,TEXT);text(g,role.subtitle(),x,49,w,MUTED);
        if(!universal()&&!builtin()&&journalHeight()>=205){text(g,"Linked factions:",x,135,w,TEXT);text(g,role.data().getOrDefault("links",""),x,147,w,MUTED);}
        
        if(nodes.isEmpty())text(g,"No visible permissions",20,97,(journalWidth()-50)/2,MUTED);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
