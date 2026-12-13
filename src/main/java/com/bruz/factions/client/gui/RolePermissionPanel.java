package com.bruz.factions.client.gui;

import com.bruz.factions.core.State;
import com.bruz.factions.gui.GuiView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import java.util.*;

/** Compact dropdown editor, shared by roles, regions and legacy policy screens. */
final class RolePermissionPanel extends FactionPanel {
    private final FactionPanel parent;
    private final String node,scope,subject;
    private final List<String> claims;
    private final Runnable priority;
    private boolean expanded,requested;
    RolePermissionPanel(FactionPanel parent,String node,String scope,String subject){
        this(parent,node,scope,subject,List.of(),null);
    }
    RolePermissionPanel(FactionPanel parent,String node,String subject,List<String> claims){
        this(parent,node,"",subject,List.copyOf(claims),null);
    }
    RolePermissionPanel(FactionPanel parent,String node,String scope,String region,String subject,Runnable priority){
        this(parent,node,scope,subject,List.of(),priority);
    }
    private RolePermissionPanel(FactionPanel parent,String node,String scope,String subject,List<String> claims,Runnable priority){
        super("Permission",parent.view);this.parent=parent;this.node=node;this.scope=scope;this.subject=subject;this.claims=claims;this.priority=priority;
    }
    @Override int journalWidth(){return Math.max(1,Math.min(290,width-12));}
    @Override int journalHeight(){return Math.min(144,height-8);}
    private boolean multi(){return !claims.isEmpty();}
    private boolean universal(){return "universal".equals(subject);}
    private boolean individual(){return subject.startsWith("individual ");}
    private String subjectPage(){return individual()?"Individual Permissions":"Roles";}
    @Override void refresh(){if(multi()||individual()){super.refresh();return;}var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui policy "+scope);}
    @Override void update(GuiView next){parent.view=next;if(!next.member()||!next.can("permission.view")){minecraft.setScreen(parent);return;}if(individual()&&next.rows(subjectPage()).stream().noneMatch(r->subject.equals(r.data().get("subject")))){minecraft.setScreen(parent);parent.update(next);return;}expanded=false;super.update(next);}
    private boolean loaded(){
        if(individual())return view.rows(subjectPage()).stream().anyMatch(r->subject.equals(r.data().get("subject"))&&!r.data().getOrDefault("permissionStates","").isEmpty());
        if(multi()||scope.equals(view.settings().get("policyScope")))return true;
        if(scope.equals("faction")){
            if(universal())return view.settings().containsKey("universalStates");
            return view.rows(subjectPage()).stream().anyMatch(r->subject.equals(r.data().get("subject"))&&!r.data().getOrDefault("permissionStates","").isEmpty());
        }
        return (universal()||subject.equals("everyone"))&&view.rows(scope.startsWith("group ")?"Groups":"Claims").stream().anyMatch(r->scope.equals(r.data().get("scope"))&&!r.data().getOrDefault("permissionStates","").isEmpty());
    }
    private boolean hasBaseline(){return scope.equals("faction")&&(universal()||subject.equals("everyone")||subject.equals("members"));}
    private String explicit(String n){
        if(universal())return view.policies().getOrDefault(scope,List.of()).stream().filter(p->p.node().equals(n)).findFirst().map(GuiView.Policy::explicit).orElse("unset");
        return view.rows("Rules").stream().filter(r->subject.equals(r.data().get("subject"))&&n.equals(r.data().get("node"))).findFirst().map(r->r.data().get("state")).orElse("unset");
    }
    private String encodedState(com.bruz.factions.gui.GuiView.Row row,Collection<String> catalog,String key,String n){
        int index=new ArrayList<>(new TreeSet<>(catalog)).indexOf(n);
        String data=row.data().getOrDefault(key,"");
        if(index<0||index>=data.length())return "Unknown";
        return switch(data.charAt(index)){case 'a'->"allow";case 'd'->"deny";case 'u'->"unset";default->"Unknown";};
    }
    private String regionState(List<com.bruz.factions.gui.GuiView.Row> regions){
        Collection<String> catalog=universal()?State.UNIVERSAL:State.TERRITORY;
        String key=universal()?"mechanicStates":"permissionStates";
        var states=new HashSet<String>();
        for(var row:regions)for(String n:catalog)if(State.matches(node,n))states.add(encodedState(row,catalog,key,n));
        if(states.isEmpty()||states.contains("Unknown"))return "Unknown";
        return states.size()==1?states.iterator().next():"Mixed";
    }
    private String state(){
        if(multi()){
            var regions=view.rows("Claims").stream().filter(row->claims.contains(row.ref())).toList();
            return regions.size()==claims.size()?regionState(regions):"Unknown";
        }
        if(!scope.equals("faction")&&(universal()||subject.equals("everyone"))){
            var row=view.rows(scope.startsWith("group ")?"Groups":"Claims").stream().filter(r->scope.equals(r.data().get("scope"))).findFirst();
            if(row.isPresent()&&!row.get().data().getOrDefault("permissionStates","").isEmpty())return regionState(List.of(row.get()));
        }
        if(scope.equals("faction")&&!universal()){
            var role=view.rows(subjectPage()).stream().filter(r->subject.equals(r.data().get("subject"))).findFirst();
            if(role.isPresent()&&!role.get().data().getOrDefault("permissionStates","").isEmpty()){
                var values=State.ALL.stream().filter(n->State.matches(node,n)).map(n->encodedState(role.get(),State.ALL,"permissionStates",n)).distinct().toList();
                return values.size()==1?values.getFirst():"Mixed";
            }
        }
        if(scope.equals("faction")&&universal()){
            String data=view.settings().getOrDefault("universalStates","");var sorted=new ArrayList<>(new TreeSet<>(State.UNIVERSAL));
            if(data.length()==sorted.size()){var values=new HashSet<String>();for(int i=0;i<sorted.size();i++)if(State.matches(node,sorted.get(i)))values.add(switch(data.charAt(i)){case 'a'->"allow";case 'd'->"deny";case 'u'->"unset";default->"Unknown";});return values.size()==1?values.iterator().next():"Mixed";}
        }
        if(!loaded())return "Loading";
        var states=(universal()?State.UNIVERSAL:State.ALL).stream().filter(n->State.matches(node,n)).map(this::explicit).distinct().toList();
        if(!universal()&&"true".equals(view.settings().get("policyRuleLimit"))&&(states.isEmpty()||states.contains("unset")))return "Unknown";
        return states.size()==1?states.getFirst():"Mixed";
    }
    private static String titleCase(String value){return value.isEmpty()?value:value.substring(0,1).toUpperCase(Locale.ROOT)+value.substring(1).toLowerCase(Locale.ROOT);}
    private void apply(String value){
        expanded=false;
        if(multi())bulk("permission",claims,"",subject,node,value);
        else if(individual())send("f individual set "+subject.substring("individual ".length())+" "+q(node)+" "+value);
        else send("f perm set "+scope+" "+subject+" "+q(node)+" "+value);
        rebuildWidgets();
    }
    @Override protected void init(){
        resetLayout();
        int w=journalWidth(),rightW=Math.min(88,w/3),x=w-rightW-17;
        rowButton(x,36,rightW,18,titleCase(state())+(expanded?"  ^":"  v"),view.isOwner()&&loaded(),()->{expanded=!expanded;rebuildWidgets();});
        if(expanded)for(int i=0;i<3;i++){
            String value=List.of("allow","deny","unset").get(i);
            Button b=rowButton(x,56+i*18,rightW,17,value.equals("unset")&&hasBaseline()?"Default":titleCase(value),view.isOwner()&&loaded(),()->apply(value));
            selectedButton(b,value.equalsIgnoreCase(state()));
        }
        if(priority!=null&&!expanded)button(20,64,x-25,16,"Subject priority",view.isOwner()&&loaded(),priority);
        centerButton(w/2-35,journalHeight()-35,70,17,"Back",true,this::onClose);
        if(!loaded()&&!requested){requested=true;refresh();}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        parent.render(g,-10000,-10000,partial);
        g.fill(0,0,width,height,0x77150D08);
        frame(g,mx,my);
        int w=journalWidth(),rightW=Math.min(88,w/3);
        text(g,node,20,42,w-rightW-44,TEXT);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
