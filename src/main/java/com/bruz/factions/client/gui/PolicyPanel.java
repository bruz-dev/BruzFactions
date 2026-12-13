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
    private List<Policy> filtered=List.of();private List<Row> personalRows=List.of();
    PolicyPanel(FactionScreen parent,String scope,String label){super("Permissions / "+label,parent.view);this.parent=parent;this.scope=scope;this.label=label;}
    @Override void update(GuiView next){parent.view=next;if(!next.can("permission.view")||!next.member()){minecraft.setScreen(parent);return;}super.update(next);}
    @Override void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui policy "+scope);}
    @Override protected void init(){
        rows.clear();int w=(journalWidth()-44)/2;
        button(20,34,w,20,"Universal",!universal,()->{universal=true;offset=0;query="";rebuildWidgets();});
        button(24+w,34,w,20,"Personal",universal,()->{universal=false;offset=0;query="";rebuildWidgets();});
        EditBox search=field(20,60,journalWidth()-40,20,Component.literal("Search nodes"));search.setHint(Component.literal(universal?"Search turtle, blast, environment...":"Search subject or node..."));search.setMaxLength(64);search.setValue(query);addRenderableWidget(search);
        rowCount=Math.max(1,(journalHeight()-139)/23);
        for(int i=0;i<rowCount;i++){int n=i;rows.add(button(20,87+i*23,journalWidth()-40,21,"",true,()->edit(n)));}
        int y=journalHeight()-53,w4=(journalWidth()-52)/4;
        button(20,y,w4,20,"Back",true,this::onClose);
        prev=button(24+w4,y,w4,20,"Previous",false,()->{offset=Math.max(0,offset-rowCount);updateRows();});
        next=button(28+w4*2,y,w4,20,"Next",false,()->{offset+=rowCount;updateRows();});
        button(32+w4*3,y,w4,20,universal?"Refresh":"New rule",universal||view.isOwner(),universal?this::refresh:this::personal);
        search.setResponder(s->{query=s;offset=0;updateRows();});
        updateRows();
        if(!scope.equals(view.settings().get("policyScope")))refresh();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);
        boolean loaded=scope.equals(view.settings().get("policyScope"));
        filtered=loaded?view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().contains(q)).toList():List.of();
        personalRows=loaded?view.rows("Rules").stream().filter(r->(r.title()+" "+r.subtitle()).toLowerCase(Locale.ROOT).contains(q)).toList():List.of();
        int count=universal?filtered.size():personalRows.size();
        offset=Math.min(offset,Math.max(0,((count-1)/rowCount)*rowCount));
        for(int i=0;i<rows.size();i++){
            Button b=rows.get(i);int n=offset+i;b.visible=n<count;b.active=b.visible&&view.isOwner();
            if(!b.visible)continue;
            String line,tooltip;
            if(universal){
                Policy p=filtered.get(n);line=p.node()+"  |  "+p.effective().toUpperCase(Locale.ROOT)+" / "+p.source();
                tooltip="Explicit: "+p.explicit()+"\nEffective: "+p.effective()+" ("+p.source()+")\nClick to change the rule.";
            }else{Row r=personalRows.get(n);line=r.title()+"  |  "+r.subtitle();tooltip=r.title()+"\n"+r.subtitle();}
            b.setMessage(Component.literal(line));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(tooltip)));
        }
        prev.active=offset>0;next.active=offset+rowCount<count;
    }
    private void edit(int index){
        if(!view.isOwner())return;
        int n=offset+index;
        if(universal){
            if(n>=filtered.size())return;
            Policy p=filtered.get(n);choose(p.node()+" ("+p.effective()+")",List.of("allow","deny","unset"),v->send("f perm set "+scope+" universal "+q(p.node())+" "+v));
        }else{
            if(n>=personalRows.size())return;
            Row r=personalRows.get(n);String subject=r.data().get("subject"),node=r.data().get("node");
            choose(r.title()+" / "+node,List.of("allow","deny","unset","Change subject priority"),v->{
                if(v.equals("Change subject priority"))prompt("Priority (0-100)",r.data().get("priority"),3,p->send("f perm priority "+scope+" "+subject+" "+q(p)));
                else send("f perm set "+scope+" "+subject+" "+q(node)+" "+v);
            });
        }
    }
    private List<String> names(String page){return view.rows(page).stream().map(Row::ref).toList();}
    private void personal(){
        choose("Who does this rule apply to?",List.of("everyone","members","outsiders","role","player","faction","foreign role"),kind->{
            switch(kind){
                case "role"->choose("Select role",names("Ranks"),n->node("role "+q(n)));
                case "player"->prompt("Player name","",32,n->node("player "+q(n)));
                case "faction"->choose("Select faction",names("Directory"),n->node("faction "+q(n)));
                case "foreign role"->choose("Select faction",names("Directory"),n->prompt("Foreign role name","",32,r->node("faction "+q(n)+" role "+q(r))));
                default->node(kind);
            }
        });
    }
    private void node(String subject){
        List<String> nodes=new ArrayList<>(view.personalNodes());
        if(!scope.equals("faction")||!(subject.equals("members")||subject.startsWith("role ")))nodes.removeIf(com.bruz.factions.core.State.ADMIN::contains);
        var patterns=new TreeSet<String>();for(String node:nodes)patterns.add(node.substring(0,node.indexOf('.'))+".*");nodes.addAll(patterns);Collections.sort(nodes);
        choose("Choose permission",nodes,n->choose(n,List.of("allow","deny","unset"),v->send("f perm set "+scope+" "+subject+" "+q(n)+" "+v)));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);fieldRule(g,20,80,journalWidth()-40);
        if(!scope.equals(view.settings().get("policyScope")))text(g,"Loading permission details...",20,90,journalWidth()-40,MUTED);
        else if(universal&&filtered.isEmpty())text(g,"No matching universal nodes.",20,90,journalWidth()-40,MUTED);
        else if(!universal&&personalRows.isEmpty())text(g,"No matching explicit rules. Use New rule to add one.",20,90,journalWidth()-40,MUTED);
        if(!universal&&journalHeight()>=190&&"true".equals(view.settings().get("policyRuleLimit")))text(g,"Rule list capped; use commands for remaining rules.",20,journalHeight()-65,journalWidth()-40,MUTED);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
