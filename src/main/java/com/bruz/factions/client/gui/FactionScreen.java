package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.*;

final class FactionScreen extends FactionPanel {
    private static final List<String> NAV=List.of("Overview","Members","Ranks","Claims","Groups","Permissions","Locations","Settings");
    private String page="Overview",query="";
    private int offset,side,bodyX,bodyW,rowsPerPage;
    private final List<Button> rowButtons=new ArrayList<>();
    private List<Row> filtered=List.of();
    private Button previous,next;
    FactionScreen(GuiView view){super("Faction management",view);if(!view.member())page="Directory";}
    void navigate(String target){page=target;query="";offset=0;rebuildWidgets();}
    @Override void update(GuiView nextView){if(view.member()!=nextView.member())page=nextView.member()?"Overview":"Directory";super.update(nextView);}
    @Override protected void init(){
        if(!view.member()&&!page.equals("Directory"))page="Directory";
        rowButtons.clear();side=Math.min(112,Math.max(79,width/5));bodyX=side+14;bodyW=width-bodyX-10;
        var nav=view.member()?NAV:List.of("Directory");
        int step=Math.min(22,Math.max(13,(height-67)/nav.size()));
        for(int i=0;i<nav.size();i++){String p=nav.get(i);button(5,34+i*step,side-10,step-2,p,!p.equals(page),()->navigate(p));}
        button(width-72,4,64,20,"Refresh",true,this::refresh);
        if(page.equals("Overview")){overview();return;}
        if(page.equals("Settings")){button(bodyX,59,bodyW,20,"Faction settings",true,()->minecraft.setScreen(new DetailPanel(this,"Settings",new Row("settings","Faction settings","Manage your faction",Map.of()))));return;}
        if(page.equals("Permissions")&&!view.can("permission.view"))return;
        int y=54;
        EditBox search=new EditBox(font,bodyX,y,bodyW,20,Component.literal("Search"));
        search.setMaxLength(64);search.setHint(Component.literal("Search "+page.toLowerCase(Locale.ROOT)+"..."));search.setValue(query);addRenderableWidget(search);
        rowsPerPage=Math.max(1,(height-126)/24);
        for(int i=0;i<rowsPerPage;i++){
            final int index=i;
            rowButtons.add(button(bodyX,78+i*24,bodyW,22,"",true,()->openRow(index)));
        }
        int bottom=height-45,w=(bodyW-8)/3;
        previous=button(bodyX,bottom,w,20,"Previous",false,()->{offset=Math.max(0,offset-rowsPerPage);updateRows();});
        next=button(bodyX+w+4,bottom,w,20,"Next",false,()->{offset+=rowsPerPage;updateRows();});
        button(bodyX+(w+4)*2,bottom,w,20,primaryLabel(),primaryEnabled(),this::primary);
        search.setResponder(s->{query=s;offset=0;updateRows();});
        updateRows();
    }
    private void overview(){
        int y=86,w=(bodyW-6)/2,h=20;
        button(bodyX,y,w,h,"Members",true,()->navigate("Members"));
        button(bodyX+w+6,y,w,h,"Territory",true,()->navigate("Claims"));
        button(bodyX,y+24,w,h,"Directory",true,()->navigate("Directory"));
        button(bodyX+w+6,y+24,w,h,"Invites",view.can("member.invite"),()->navigate("Invites"));
        button(bodyX,y+48,w,h,"Activity",view.can("log.view"),()->navigate("Activity"));
        button(bodyX+w+6,y+48,w,h,"Settings",true,()->navigate("Settings"));
        if(height>=214){button(bodyX,y+72,w,h,"Confirm pending",true,()->send("f confirm"));button(bodyX+w+6,y+72,w,h,"Cancel pending",true,()->send("f cancel"));}
    }
    private List<Row> list(){return view.rows(page);}
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);filtered=list().stream().filter(r->(r.title()+" "+r.subtitle()).toLowerCase(Locale.ROOT).contains(q)).toList();
        offset=Math.min(offset,Math.max(0,((filtered.size()-1)/rowsPerPage)*rowsPerPage));
        for(int i=0;i<rowButtons.size();i++){Button b=rowButtons.get(i);int n=offset+i;boolean show=n<filtered.size();b.visible=show;b.active=show;if(show){Row row=filtered.get(n);b.setMessage(Component.literal(font.plainSubstrByWidth(row.title()+"  |  "+row.subtitle(),bodyW-12)));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(row.title()+"\n"+row.subtitle())));}}
        previous.active=offset>0;next.active=offset+rowsPerPage<filtered.size();
    }
    private void openRow(int i){
        int n=offset+i;if(n>=filtered.size())return;Row r=filtered.get(n);
        if(page.equals("Permissions")){minecraft.setScreen(new PolicyPanel(this,r.ref(),r.title()));return;}
        minecraft.setScreen(new DetailPanel(this,page,r));
    }
    private String primaryLabel(){return switch(page){case "Members"->"Invite";case "Ranks","Groups","Locations","Directory"->"Create";default->"Overview";};}
    private boolean primaryEnabled(){return switch(page){case "Members"->view.can("member.invite");case "Ranks"->view.isOwner();case "Groups"->view.can("group.create");case "Locations"->view.can("location.create");case "Directory"->!view.member();default->view.member();};}
    private void primary(){
        String command=switch(page){case "Members"->"f invite ";case "Ranks"->"f rank create ";case "Groups"->"f group create ";case "Locations"->"f location create ";case "Directory"->"f create ";default->null;};
        if(command==null){navigate("Overview");return;}
        prompt(primaryLabel()+" "+page,"",32,n->send(command+q(n)));
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        if(!rowButtons.isEmpty()&&mx>=bodyX){offset=Math.max(0,offset+(vertical<0?rowsPerPage:-rowsPerPage));updateRows();return true;}return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g);g.fill(0,29,side,height-20,PANEL);g.fill(side,29,side+1,height-20,LINE);
        text(g,page,bodyX,37,bodyW,TEXT);
        if(page.equals("Overview")){
            text(g,view.faction()+"  /  "+(view.isOwner()?"Owner":"Member"),bodyX,53,bodyW,accent());
            text(g,view.memberCount()+" members   |   "+view.claimCount()+"/"+view.claimLimit()+" chunks",bodyX,65,bodyW,TEXT);
            text(g,view.description().isBlank()?"Map visibility: "+view.settings().get("mapVisibility"):view.description(),bodyX,75,bodyW,MUTED);
        }else if(page.equals("Settings"))text(g,"Recruitment, map privacy, color and communication",bodyX,86,bodyW,MUTED);
        else if(page.equals("Permissions")&&!view.can("permission.view"))text(g,"You do not have permission.view.",bodyX,58,bodyW,MUTED);
        else{
            if(filtered.isEmpty())text(g,"No matching entries",bodyX,83,bodyW,MUTED);
            if(view.truncated())text(g,"Large faction: limited snapshot; use commands for remaining entries.",bodyX,height-57,bodyW,MUTED);
            else text(g,filtered.size()+" entries  |  Click for details",bodyX,height-57,bodyW,MUTED);
        }
        super.render(g,mx,my,partial);
    }
}
