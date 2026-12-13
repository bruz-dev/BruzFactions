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
        int x=22,w=width-44,y=Math.max(84,height/2-5),ww=(w-8)/3;
        for(int i=0;i<3;i++){String value=List.of("allow","deny","unset").get(i);button(x+i*(ww+4),y,ww,21,value,view.isOwner()&&loaded(),()->send("f perm set "+scope+" "+subject()+" "+q(node)+" "+value));}
        button(x,height-53,w,18,"Back",true,this::onClose);
        if(!loaded())refresh();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g);text(g,role.title()+" / "+node,22,42,width-44,TEXT);text(g,"Scope: "+scope,22,55,width-44,MUTED);
        text(g,loaded()?"Explicit setting: "+state().toUpperCase(Locale.ROOT):"Loading server policy...",22,68,width-44,TEXT);
        if(height>=210)text(g,exact().size()+" permission(s) affected. Unset restores inheritance.",22,height-80,width-44,MUTED);
        if(loaded()&&universal()&&!node.endsWith(".*")&&height>=230){
            view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().equals(node)).findFirst().ifPresent(p->text(g,"Effective: "+p.effective()+" / "+p.source(),22,height-69,width-44,TEXT));
        }
        if(!universal()&&"true".equals(view.settings().get("policyRuleLimit")))text(g,"Rule list limited: unset may be incomplete.",22,height-67,width-44,MUTED);
        super.render(g,mx,my,partial);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
