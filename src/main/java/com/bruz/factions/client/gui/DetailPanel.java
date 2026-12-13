package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;

final class DetailPanel extends FactionPanel {
    private final FactionScreen parent;private final String page,ref;private Row row;private int offset;
    private record Action(String name,boolean enabled,Runnable run){}
    DetailPanel(FactionScreen parent,String page,Row row){super(page,parent.view);this.parent=parent;this.page=page;this.ref=row.ref();this.row=row;}
    @Override void update(GuiView next){
        parent.view=next;
        if(!next.member()&&!page.equals("Directory")){minecraft.setScreen(parent);return;}
        if(!page.equals("Settings")){var found=next.rows(page).stream().filter(r->r.ref().equals(ref)).findFirst();if(found.isEmpty()){minecraft.setScreen(parent);return;}row=found.get();}
        super.update(next);
    }
    private void add(List<Action> a,String name,boolean enabled,Runnable run){a.add(new Action(name,enabled,run));}
    private void edit(List<Action> a,String label,boolean enabled,String command,String initial,int max){add(a,label,enabled,()->prompt(label,initial,max,v->send(command+q(v))));}
    private void greedy(List<Action> a,String label,boolean enabled,String command,String initial){add(a,label,enabled,()->prompt(label,initial,256,v->send(command+v.replace('\n',' ').replace('\r',' '))));}
    private void choices(List<Action> a,String label,boolean enabled,String command,List<String> values){add(a,label,enabled,()->choose(label,values,v->send(command+q(v))));}
    private List<String> names(String tab){return view.rows(tab).stream().map(Row::ref).toList();}
    private void policy(List<Action> a,String scope){add(a,"Permissions",view.can("permission.view"),()->minecraft.setScreen(new PolicyPanel(parent,scope,row.title())));}
    private void destructive(List<Action> a,String label,boolean enabled,String command){add(a,label,enabled,()->confirm(label+"?",()->send(command)));}
    private List<Action> actions(){
        var a=new ArrayList<Action>();String target=q(row.ref());boolean owner=view.isOwner();
        switch(page){
            case "Directory"->{add(a,"Join faction",!view.member(),()->send("f join "+target));if("true".equals(row.data().get("invited")))add(a,"Decline invite",true,()->send("f invite decline "+target));}
            case "Members"->{
                boolean other=!"true".equals(row.data().get("self"))&&!"true".equals(row.data().get("owner"));
                choices(a,"Assign role",owner,"f role assign "+target+" ",names("Ranks"));
                choices(a,"Remove role",owner,"f role unassign "+target+" ",Arrays.stream(row.data().getOrDefault("roles","").split(", ")).filter(n->!n.isBlank()).toList());
                destructive(a,"Kick member",other&&view.can("member.kick"),"f kick "+target);
                destructive(a,"Ban player",other&&view.can("member.ban"),"f ban "+target);
                destructive(a,"Transfer ownership",owner&&other,"f transfer "+target);
            }
            case "Ranks"->{
                edit(a,"Rename",owner,"f role rename "+target+" ",row.title(),32);
                edit(a,"Priority",owner,"f role priority "+target+" ",row.data().getOrDefault("priority","40"),3);
                edit(a,"Duplicate role",owner,"f role copy "+target+" ","",32);
                add(a,"Set default role",owner,()->send("f role default "+target));
                destructive(a,"Delete role",owner,"f role delete "+target);
            }
            case "Claims"->{
                edit(a,"Rename claim",view.can("claim.configure"),"f claim rename "+target+" ",row.title(),32);
                add(a,"Reset name",view.can("claim.configure"),()->send("f claim rename "+target));
                add(a,"Assign group",view.can("group.modify"),()->choose("Assign group",names("Groups"),g->send("f group add "+q(g)+" "+target)));
                String group=row.data().getOrDefault("group","");
                add(a,"Remove from group",view.can("group.modify")&&!group.isBlank(),()->send("f group remove "+q(group)+" "+target));
                choices(a,"Map visibility",view.can("faction.configure"),"f map visibility claim "+target+" ",List.of("inherit","private","shared","public"));
                policy(a,row.data().get("scope"));destructive(a,"Unclaim chunk",view.can("claim.remove"),"f unclaim "+target);
            }
            case "Groups"->{
                edit(a,"Rename group",view.can("group.modify"),"f group rename "+target+" ",row.title(),32);
                choices(a,"Group color",view.can("group.modify"),"f group color "+target+" ",colors());
                choices(a,"Map visibility",view.can("faction.configure"),"f map visibility group "+target+" ",List.of("inherit","private","shared","public"));
                add(a,"Add claim",view.can("group.modify"),()->choose("Add claim",names("Claims"),c->send("f group add "+target+" "+q(c))));
                policy(a,row.data().get("scope"));destructive(a,"Delete group",view.can("group.delete"),"f group delete "+target);
            }
            case "Locations"->{
                edit(a,"Rename location",view.can("location.modify"),"f location rename "+target+" ",row.title(),32);
                greedy(a,"Description",view.can("location.modify"),"f location description "+target+" ",row.data().getOrDefault("description",""));
                destructive(a,"Move to my position",view.can("location.modify"),"f location move "+target);
                destructive(a,"Delete location",view.can("location.delete"),"f location delete "+target);
            }
            case "Invites"->destructive(a,"Revoke invitation",view.can("member.invite"),"f invite revoke "+target);
            case "Settings"->{
                boolean configure=view.can("faction.configure");
                edit(a,"Faction name",view.can("faction.rename"),"f rename ",view.faction(),32);
                greedy(a,"Description",configure,"f settings description ",view.description());
                edit(a,"Tag",configure,"f settings tag ",view.settings().getOrDefault("tag",""),12);
                choices(a,"Faction color",configure,"f settings color ",colors());
                choices(a,"Recruitment",configure,"f settings recruitment ",List.of("open","invite","closed"));
                choices(a,"Directory visibility",configure,"f settings visibility ",List.of("public","private"));
                choices(a,"Map visibility",configure,"f map visibility ",List.of("private","shared","public"));
                choices(a,"Chat channel",true,"f chat ",List.of("global","faction"));
                greedy(a,"Message of the day",view.can("communication.motd"),"f motd ",view.settings().getOrDefault("motd",""));
                policy(a,"faction");
                destructive(a,"Leave faction",!owner,"f leave");destructive(a,"Disband faction",owner,"f disband");
            }
        }
        return a;
    }
    private List<String> colors(){return List.of("white","gray","dark_gray","black","red","dark_red","gold","yellow","green","dark_green","aqua","dark_aqua","blue","dark_blue","light_purple","dark_purple");}
    @Override protected void init(){
        var actions=actions();int columns=2,w=(width-48)/columns,rows=Math.max(1,(height-119)/24),per=rows*columns;
        offset=Math.min(offset,Math.max(0,((actions.size()-1)/per)*per));
        for(int i=0;i<per&&offset+i<actions.size();i++){Action a=actions.get(offset+i);button(20+(i%columns)*(w+8),73+(i/columns)*24,w,21,a.name,a.enabled,a.run);}
        int y=height-53,ww=(width-56)/5;
        button(20,y,ww,20,"Back",true,this::onClose);
        button(20+(ww+4),y,ww,20,"Prev",offset>0,()->{offset-=per;rebuildWidgets();});
        button(20+(ww+4)*2,y,ww,20,"Next",offset+per<actions.size(),()->{offset+=per;rebuildWidgets();});
        button(20+(ww+4)*3,y,ww,20,"Confirm",true,()->send("f confirm"));
        button(20+(ww+4)*4,y,ww,20,"Cancel",true,()->send("f cancel"));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g);text(g,row.title(),10,36,width-20,accent());text(g,row.subtitle(),10,48,width-20,TEXT);
        String details=page.equals("Settings")?"Recruitment: "+view.settings().get("recruitment")+"  |  Map: "+view.settings().get("mapVisibility"):row.data().getOrDefault("description",row.data().getOrDefault("anchor",""));
        text(g,details,10,60,width-20,MUTED);super.render(g,mx,my,partial);
    }
    @Override public void onClose(){parent.view=view;minecraft.setScreen(parent);}
}
