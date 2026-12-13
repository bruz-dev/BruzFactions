package com.bruz.factions.client.gui;

import com.bruz.factions.core.State;
import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;

/** Displays the selected scope's explicit state; one action expands a category. */
final class RolePermissionPanel extends FactionPanel {
    private final RoleJournal parent;private final Row role;private final String node,scope;
    RolePermissionPanel(RoleJournal parent,Row role,String node,String scope){super("Permission settings",parent.view);this.parent=parent;this.role=role;this.node=node;this.scope=scope;}
    private boolean universal(){return role.ref().equals("universal");}
    @Override void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui policy "+scope);}
    @Override void update(GuiView next){parent.view=next;if(!next.member()||!next.can("permission.view")){minecraft.setScreen(parent);return;}super.update(next);}
    private boolean loaded(){return scope.equals(view.settings().get("policyScope"));}
    private String subject(){return role.data().get("subject");}
    private List<String> exact(){return (universal()?State.UNIVERSAL:State.ALL).stream().filter(n->State.matches(node,n)).toList();}
    private String explicit(String n){
        if(universal())return view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().equals(n)).findFirst().map(GuiView.Policy::explicit).orElse("unset");
        return view.rows("Rules").stream().filter(r->subject().equals(r.data().get("subject"))&&n.equals(r.data().get("node"))).findFirst().map(r->r.data().get("state")).orElse("unset");
    }
    private String state(){var states=exact().stream().map(this::explicit).distinct().toList();return states.size()==1?states.getFirst():"mixed";}
    @Override protected void init(){
        int x=22,w=journalWidth()-44,y=Math.max(82,journalHeight()/2-12),ww=(w-8)/3;
        for(int i=0;i<3;i++){String value=List.of("Allow","Deny","Unset").get(i);button(x+i*(ww+4),y,ww,21,value,view.isOwner()&&loaded(),()->send("f perm set "+scope+" "+subject()+" "+q(node)+" "+value.toLowerCase(Locale.ROOT)));}
        button(x,journalHeight()-53,w,18,"Back",true,this::onClose);
        if(!loaded())refresh();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);text(g,role.title()+" / "+node,22,42,journalWidth()-44,TEXT);text(g,"Scope: "+scope,22,55,journalWidth()-44,MUTED);
        text(g,loaded()?"Explicit setting: "+state().toUpperCase(Locale.ROOT):"Loading server policy...",22,68,journalWidth()-44,TEXT);
        if(journalHeight()>=210)text(g,exact().size()+" permission(s) affected. Unset restores inheritance.",22,journalHeight()-80,journalWidth()-44,MUTED);
        if(loaded()&&universal()&&!node.endsWith(".*")&&journalHeight()>=230){
            view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().equals(node)).findFirst().ifPresent(p->text(g,"Effective: "+p.effective()+" / "+p.source(),22,journalHeight()-69,journalWidth()-44,TEXT));
        }
        if(!universal()&&journalHeight()>=205&&"true".equals(view.settings().get("policyRuleLimit")))text(g,"Rule list limited: unset may be incomplete.",22,journalHeight()-67,journalWidth()-44,MUTED);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
