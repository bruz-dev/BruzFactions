package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Policy;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

final class PolicyPanel extends FactionPanel {
    private final FactionScreen parent;private final String scope,label;
    private String query="";private boolean universal=true;
    private int offset,rowCount;
    private final List<Button> rows=new ArrayList<>();private Button prev,next;
    private List<Policy> filtered=List.of();
    PolicyPanel(FactionScreen parent,String scope,String label){super("Permissions",parent.view);this.parent=parent;this.scope=scope;this.label=label;}
    @Override void update(GuiView next){parent.view=next;if(!next.can("permission.view")||!next.member()){minecraft.setScreen(parent);return;}super.update(next);}
    @Override protected void init(){
        rows.clear();int w=(width-30)/2;
        button(10,34,w,20,"Universal",!universal,()->{universal=true;offset=0;rebuildWidgets();});
        button(20+w,34,w,20,"Personal",universal,()->{universal=false;offset=0;rebuildWidgets();});
        if(universal){
            EditBox search=new EditBox(font,10,60,width-20,20,Component.literal("Search nodes"));search.setHint(Component.literal("Search turtle, blast, environment..."));search.setMaxLength(64);search.setValue(query);addRenderableWidget(search);
            rowCount=Math.max(1,(height-139)/23);
            for(int i=0;i<rowCount;i++){int n=i;rows.add(button(10,87+i*23,width-20,21,"",true,()->edit(n)));}
            search.setResponder(s->{query=s;offset=0;updateRows();});
        }else{
            button(10,82,width-20,20,"Set a personal permission",view.isOwner(),this::personal);
            button(10,106,width-20,20,"List current rules in chat",true,()->send("f perm list "+scope));
            if(height>=205)button(10,130,width-20,20,"Check a player's effective permissions",true,()->choose("Player",names("Members"),p->send("f perm check "+scope+" "+q(p))));
        }
        int y=height-45,w3=(width-28)/3;
        button(6,y,w3,20,"Back",true,this::onClose);
        prev=button(10+w3,y,w3,20,"Previous",false,()->{offset=Math.max(0,offset-rowCount);updateRows();});
        next=button(14+w3*2,y,w3,20,"Next",false,()->{offset+=rowCount;updateRows();});
        if(universal)updateRows();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);
        filtered=view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().contains(q)).toList();
        offset=Math.min(offset,Math.max(0,((filtered.size()-1)/rowCount)*rowCount));
        for(int i=0;i<rows.size();i++){
            Button b=rows.get(i);int n=offset+i;b.visible=n<filtered.size();b.active=b.visible&&view.isOwner();
            if(b.visible){Policy p=filtered.get(n);String line=p.node()+"  |  "+p.effective().toUpperCase(Locale.ROOT)+"  /  "+p.source();b.setMessage(Component.literal(font.plainSubstrByWidth(line,width-32)));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Explicit: "+p.explicit()+"\nEffective: "+p.effective()+" ("+p.source()+")\nClick to change the rule.")));}
        }
        if(prev!=null){prev.active=offset>0;next.active=offset+rowCount<filtered.size();}
    }
    private void edit(int index){
        if(!view.isOwner()||offset+index>=filtered.size())return;
        Policy p=filtered.get(offset+index);choose(p.node()+" ("+p.effective()+")",List.of("allow","deny","unset"),v->send("f perm set "+scope+" universal "+q(p.node())+" "+v));
    }
    private List<String> names(String page){return view.rows(page).stream().map(Row::ref).toList();}
    private void personal(){
        choose("Who does this rule apply to?",List.of("everyone","members","outsiders","rank","player","faction","foreign rank"),kind->{
            switch(kind){
                case "rank"->choose("Select rank",names("Ranks"),n->node("rank "+q(n)));
                case "player"->prompt("Player name","",32,n->node("player "+q(n)));
                case "faction"->choose("Select faction",names("Directory"),n->node("faction "+q(n)));
                case "foreign rank"->choose("Select faction",names("Directory"),n->prompt("Foreign rank name","",32,r->node("faction "+q(n)+" rank "+q(r))));
                default->node(kind);
            }
        });
    }
    private void node(String subject){
        List<String> nodes=new ArrayList<>(view.personalNodes());
        if(!scope.equals("faction")||!(subject.equals("members")||subject.startsWith("rank ")))nodes.removeIf(com.bruz.factions.core.State.ADMIN::contains);
        choose("Choose permission",nodes,n->choose(n,List.of("allow","deny","unset"),v->send("f perm set "+scope+" "+subject+" "+q(n)+" "+v)));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g);text(g,label,width/2,10,width/2-8,accent());
        if(universal&&filtered.isEmpty())text(g,"No available policy entries. Use commands for omitted scopes.",10,90,width-20,MUTED);
        if(!universal){text(g,"Rules for players, ranks and other factions.",10,61,width-20,TEXT);text(g,"Universal rules never use player identity.",10,71,width-20,MUTED);}
        super.render(g,mx,my,partial);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
