package com.bruz.factions.client.gui;

import com.bruz.factions.core.State;
import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;

/** Small, modal permission editor over the originating journal. */
final class RolePermissionPanel extends FactionPanel {
    private final FactionPanel parent;
    private final String node,scope,region,subject;
    private final Runnable priority;
    RolePermissionPanel(RoleJournal parent,Row role,String node,String scope,String region){
        this(parent,node,scope,region,role.data().get("subject"),null);
    }
    RolePermissionPanel(FactionPanel parent,String node,String scope,String region,String subject,Runnable priority){
        super("Permission",parent.view);this.parent=parent;this.node=node;this.scope=scope;this.region=region;this.subject=subject;this.priority=priority;
    }
    @Override int journalWidth(){return Math.max(1,Math.min(306,width-12));}
    @Override int journalHeight(){return Math.min(132,height-8);}
    private boolean universal(){return "universal".equals(subject);}
    @Override void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui policy "+scope);}
    @Override void update(GuiView next){parent.view=next;if(!next.member()||!next.can("permission.view")){minecraft.setScreen(parent);return;}super.update(next);}
    private boolean loaded(){return scope.equals(view.settings().get("policyScope"));}
    private String explicit(String n){
        if(universal())return view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().equals(n)).findFirst().map(GuiView.Policy::explicit).orElse("unset");
        return view.rows("Rules").stream().filter(r->subject.equals(r.data().get("subject"))&&n.equals(r.data().get("node"))).findFirst().map(r->r.data().get("state")).orElse("unset");
    }
    private String state(){
        if(!loaded())return "Loading";
        var states=(universal()?State.UNIVERSAL:State.ALL).stream().filter(n->State.matches(node,n)).map(this::explicit).distinct().toList();
        if(!universal()&&"true".equals(view.settings().get("policyRuleLimit"))&&(states.isEmpty()||states.contains("unset")))return "Unknown";
        return states.size()==1?states.getFirst():"mixed";
    }
    @Override protected void init(){
        resetLayout();
        int w=journalWidth(),rightW=Math.min(78,w/3),x=w-rightW-17;
        for(int i=0;i<3;i++){
            String value=List.of("Allow","Deny","Unset").get(i);
            var b=rowButton(x,35+i*20,rightW,18,value,view.isOwner()&&loaded(),()->send("f perm set "+scope+" "+subject+" "+q(node)+" "+value.toLowerCase(Locale.ROOT)));
            selectedButton(b,value.equalsIgnoreCase(state()));
        }
        if(priority!=null)button(20,77,x-25,16,"Subject priority",view.isOwner()&&loaded(),priority);
        centerButton(w/2-35,journalHeight()-38,70,17,"Back",true,this::onClose);
        if(!loaded())refresh();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        parent.render(g,-10000,-10000,partial);
        g.fill(0,0,width,height,0x77080A0D);
        frame(g,mx,my);
        int w=journalWidth(),rightW=Math.min(78,w/3),leftW=w-rightW-44;
        String setting=node+" = "+state().toUpperCase(Locale.ROOT);
        if(font.width(setting)<=leftW)text(g,setting,20,42,leftW,GOLD);
        else{text(g,node,20,39,leftW,TEXT);text(g,"= "+state().toUpperCase(Locale.ROOT),20,51,leftW,GOLD);}
        text(g,"Region = "+region,20,65,leftW,TEXT);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
