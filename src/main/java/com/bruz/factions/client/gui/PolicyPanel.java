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
    private int offset,rowCount;private final Set<String> expanded=new HashSet<>();
    private record Entry(String category,int index,boolean header){}
    private List<Entry> entries=List.of();
    private final List<Button> rows=new ArrayList<>();
    private List<Policy> filtered=List.of();private List<Row> personalRows=List.of();
    PolicyPanel(FactionScreen parent,String scope,String label){super("Permissions / "+label,parent.view);this.parent=parent;this.scope=scope;this.label=label;}
    @Override void update(GuiView next){parent.view=next;if(!next.can("permission.view")||!next.member()){minecraft.setScreen(parent);return;}super.update(next);}
    @Override void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui policy "+scope);}
    @Override protected void init(){
        resetLayout();
        rows.clear();int w=(journalWidth()-44)/2;
        button(20,34,w,ROW_H,"Universal",!universal,()->{universal=true;offset=0;query="";rebuildWidgets();});
        button(24+w,34,w,ROW_H,"Personal",universal,()->{universal=false;offset=0;query="";rebuildWidgets();});
        EditBox search=field(20,56,journalWidth()-40,ROW_H,Component.literal("Search nodes"));search.setHint(Component.literal(universal?"Search turtle, blast, environment...":"Search subject or node..."));search.setMaxLength(64);search.setValue(query);addRenderableWidget(search);
        rowCount=Math.max(1,(journalHeight()-135)/ROW);
        for(int i=0;i<rowCount;i++){int n=i;rows.add(rowButton(20,80+i*ROW,journalWidth()-40-BAR-2,ROW_H,"",true,()->edit(n)));}
        int y=journalHeight()-53,w2=(journalWidth()-44)/2;
        button(20,y,w2,ROW_H,"Back",true,this::onClose);
        button(24+w2,y,w2,ROW_H,universal?"Refresh":"New rule",universal||view.isOwner(),universal?this::refresh:this::personal);
        scrollList(20,80,journalWidth()-40,rowCount*ROW,rowCount,()->entries.size(),()->offset,v->{offset=v;updateRows();});
        search.setResponder(s->{query=s;offset=0;updateRows();});
        updateRows();
        if(!scope.equals(view.settings().get("policyScope")))refresh();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);
        boolean loaded=scope.equals(view.settings().get("policyScope"));
        filtered=loaded?view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().contains(q)).toList():List.of();
        personalRows=loaded?view.rows("Rules").stream().filter(r->(r.title()+" "+r.subtitle()).toLowerCase(Locale.ROOT).contains(q)).toList():List.of();
        var categories=new TreeMap<String,List<Integer>>();
        int count=universal?filtered.size():personalRows.size();
        for(int i=0;i<count;i++){
            String node=universal?filtered.get(i).node():personalRows.get(i).data().getOrDefault("node","");
            String cat=node.contains(".")?node.substring(0,node.indexOf('.')):node;
            categories.computeIfAbsent(cat,k->new ArrayList<>()).add(i);
        }
        var all=new ArrayList<Entry>();for(var cat:categories.entrySet()){
            all.add(new Entry(cat.getKey(),-1,true));
            if(expanded.contains(cat.getKey())||!q.isBlank())for(int i:cat.getValue())all.add(new Entry(cat.getKey(),i,false));
        }
        entries=all;offset=clampOffset(offset,entries.size(),rowCount);
        for(int i=0;i<rows.size();i++){
            Button b=rows.get(i);int n=offset+i;b.visible=n<entries.size();if(!b.visible){b.active=false;continue;}
            Entry e=entries.get(n);categoryButton(b,e.header);b.active=e.header||view.isOwner();
            String line,tooltip;
            if(e.header){line=(expanded.contains(e.category)||!q.isBlank()?"v  ":">  ")+e.category.toUpperCase(Locale.ROOT);tooltip=e.category;}
            else if(universal){Policy p=filtered.get(e.index);line="  "+p.node()+"  | "+p.effective().toUpperCase(Locale.ROOT);tooltip="Explicit: "+p.explicit()+" / Effective: "+p.effective()+" ("+p.source()+")";}
            else{Row r=personalRows.get(e.index);line="  "+r.title()+" | "+r.subtitle();tooltip=r.title()+" / "+r.subtitle();}
            b.setMessage(Component.literal(line));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(tooltip)));
        }
    }
    private void edit(int index){
        int n=offset+index;if(n>=entries.size())return;Entry e=entries.get(n);
        if(e.header){if(!expanded.add(e.category))expanded.remove(e.category);updateRows();return;}
        if(!view.isOwner())return;
        if(universal){
            Policy p=filtered.get(e.index);minecraft.setScreen(new RolePermissionPanel(this,p.node(),scope,label,"universal",null));
        }else{
            Row r=personalRows.get(e.index);String subject=r.data().get("subject"),node=r.data().get("node");
            minecraft.setScreen(new RolePermissionPanel(this,node,scope,label,subject,()->prompt("Priority (0-100)",r.data().get("priority"),3,p->send("f perm priority "+scope+" "+subject+" "+q(p)))));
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
        choose("Choose permission",nodes,n->minecraft.setScreen(new RolePermissionPanel(this,n,scope,label,subject,null)));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);
        if(!scope.equals(view.settings().get("policyScope")))text(g,"Loading permission details...",20,84,journalWidth()-40,MUTED);
        else if(universal&&filtered.isEmpty())text(g,"No matching universal nodes.",20,90,journalWidth()-40,MUTED);
        else if(!universal&&personalRows.isEmpty())text(g,"No matching explicit rules.",20,90,journalWidth()-40,MUTED);
        if(!universal&&"true".equals(view.settings().get("policyRuleLimit"))&&feedback.isEmpty())text(g,"Rule list capped",20,journalHeight()-28,journalWidth()-40,MUTED);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
