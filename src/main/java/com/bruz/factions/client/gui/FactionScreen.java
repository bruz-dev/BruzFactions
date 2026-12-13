package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import com.bruz.factions.gui.GuiView.Row;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Journal spread: two pages, five persistent bookmarks, one shared selection. */
final class FactionScreen extends FactionPanel {
    private static final List<String> TABS=List.of("Overview","Territory","Members","Roles","Settings");
    private String page="Overview",query="",dimension="";
    private int offset,treeOffset,cell=12,cx,cz,anchorIndex=-1;
    private boolean fitted,dragging,treeDrag,panning;
    private int startX,startZ,lastX,lastZ;
    private double panX,panY;
    private final Set<String> selected=new LinkedHashSet<>(),collapsed=new HashSet<>(),baseSelection=new LinkedHashSet<>();
    private final List<TreeLine> tree=new ArrayList<>();
    private final List<Button> items=new ArrayList<>();
    private List<Row> filtered=List.of();
    private int x1,x2,half,right,leftW,rightW,mapX,mapY,mapW,mapH,treeY,treeRows,rowsPerPage;
    private EditBox search;
    private int announcementOffset,onlineOffset;
    private List<Row> announcements(){return view.rows("Chat").reversed().stream().filter(m->"true".equals(m.data().get("announcement"))).toList();}
    private List<Row> online(){return view.rows("Members").stream().filter(m->"true".equals(m.data().get("online"))).toList();}
    private int overviewBottom(){return journalHeight()-53;}
    private int announceRows(){return Math.max(1,(overviewBottom()-51)/DOUBLE_ROW);}
    private int onlineStart(){return journalHeight()>=220?92:80;}
    private int onlineRows(){return Math.max(1,(overviewBottom()-ROW-onlineStart()-2)/ROW);}
    private record TreeLine(Row row,String group,boolean header){}
    FactionScreen(GuiView view){super("Faction journal",view);if(!view.member())page="Directory";}
    @Override int bookLeft(){return 67;}
    @Override boolean spread(){return true;}
    private String factionId(){return view.settings().getOrDefault("factionId","");}
    void navigate(String target){page=target;query="";offset=0;rebuildWidgets();}
    @Override void update(GuiView nextView){
        if(!Objects.equals(factionId(),nextView.settings().getOrDefault("factionId",""))){page=nextView.member()?"Overview":"Directory";selected.clear();collapsed.clear();fitted=false;dimension="";}
        view=nextView;Set<String> refs=new HashSet<>();view.rows("Claims").forEach(c->refs.add(c.ref()));selected.retainAll(refs);
        rebuildWidgets();
    }
    @Override protected void init(){
        resetLayout();
        if(!view.member())page="Directory";
        items.clear();right=bookRight();half=bookMiddle();x1=bookLeft()+15;x2=half+10;leftW=half-x1-8;rightW=right-x2-13;
        var tabs=view.member()?TABS:List.of("Directory");
        int step=Math.min(25,Math.max(12,(journalHeight()-83)/tabs.size()));
        for(int i=0;i<tabs.size();i++){String tab=tabs.get(i);bookmark(2,35+i*step,bookLeft()+2,step-2,tab,page.equals(tab),()->navigate(tab));}
        bookmark(2,journalHeight()-49,bookLeft()+2,18,"Refresh",false,this::refresh);
        switch(page){
            case "Overview"->overview();
            case "Territory"->territory();
            case "Settings"->settings();
            default->listPage();
        }
    }
    private void overview(){
        int y=overviewBottom();
        centerButton(x1,y,leftW,ROW_H,"Faction directory",true,()->navigate("Directory"));
        centerButton(x1,y-ROW,leftW,ROW_H,"Invitations",view.can("member.invite"),()->navigate("Invites"));
        centerButton(x2,y,rightW,ROW_H,"Post announcement",view.can("communication.announce"),()->prompt("Announcement","",200,v->{if(!v.isBlank())send("f announce "+v);}));
        announcementOffset=clampOffset(announcementOffset,announcements().size(),announceRows());
        scrollList(x2,51,rightW,announceRows()*DOUBLE_ROW,announceRows(),()->announcements().size(),()->announcementOffset,v->announcementOffset=v);
        if(overviewBottom()-ROW>=onlineStart()+ROW){
            onlineOffset=clampOffset(onlineOffset,online().size(),onlineRows());
            scrollList(x1,onlineStart(),leftW,onlineRows()*ROW,onlineRows(),()->online().size(),()->onlineOffset,v->onlineOffset=v);
        }
    }
    private void settings(){
        int y=51;
        button(x1,y,leftW,20,"Faction settings",true,()->minecraft.setScreen(new DetailPanel(this,"Settings",new Row("settings","Faction settings","Manage your faction",Map.of()))));
        button(x1,y+ROW,leftW,20,"Universal policy",view.can("permission.view"),()->minecraft.setScreen(new PolicyPanel(this,"faction","Faction defaults")));
        button(x2,y,rightW,20,"Activity log",view.can("log.view"),()->navigate("Activity"));
    }
    private void listPage(){
        search=field(x1,51,leftW,ROW_H,Component.literal("Search"));search.setMaxLength(64);search.setHint(Component.literal("Search..."));search.setValue(query);addRenderableWidget(search);
        rowsPerPage=Math.max(1,(journalHeight()-106)/DOUBLE_ROW);
        for(int i=0;i<rowsPerPage;i++){int index=i;items.add(rowButton(x1,74+i*DOUBLE_ROW,leftW-BAR-2,DOUBLE_ROW-4,"",true,()->openRow(index)));}
        scrollList(x1,74,leftW,rowsPerPage*DOUBLE_ROW,rowsPerPage,()->filtered.size(),()->offset,v->{offset=v;updateRows();});
        String action=switch(page){case "Members"->"Invite member";case "Roles"->"Create role";case "Directory"->"Create faction";case "Locations"->"Create location";default->"";};
        boolean enabled=switch(page){case "Members"->view.can("member.invite");case "Roles"->view.isOwner();case "Directory"->!view.member();case "Locations"->view.can("location.create");default->true;};
        if(!action.isEmpty())button(x2,51,rightW,20,action,enabled,this::primary);
        if(page.equals("Roles"))button(x2,51+ROW,rightW,ROW_H,"Universal settings",view.can("permission.view"),()->minecraft.setScreen(new RoleJournal(this,new Row("universal","Universal","Ownerless mechanics",Map.of("subject","universal","builtin","true")))));
        search.setResponder(v->{query=v;offset=0;updateRows();});updateRows();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);filtered=view.rows(page).stream().filter(r->(r.title()+" "+r.subtitle()).toLowerCase(Locale.ROOT).contains(q)).toList();
        offset=clampOffset(offset,filtered.size(),rowsPerPage);
        for(int i=0;i<items.size();i++){Button b=items.get(i);int n=offset+i;b.visible=n<filtered.size();b.active=b.visible;if(b.visible){Row r=filtered.get(n);b.setMessage(Component.literal(r.title()+"\n"+(page.equals("Roles")?"P"+r.data().get("priority")+" | "+r.data().get("count")+" players":r.subtitle())));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(r.title()+"\n"+r.subtitle())));}}
    }
    private void openRow(int index){
        if(offset+index>=filtered.size())return;Row r=filtered.get(offset+index);
        if(page.equals("Roles"))minecraft.setScreen(new RoleJournal(this,r));
        else minecraft.setScreen(new DetailPanel(this,page,r));
    }
    private void primary(){
        String command=switch(page){case "Members"->"f invite ";case "Roles"->"f role create ";case "Directory"->"f create ";case "Locations"->"f location create ";default->null;};
        if(command==null)return;prompt("New "+page.toLowerCase(Locale.ROOT),"",32,v->send(command+q(v)));
    }
    private List<Row> claims(){return view.rows("Claims");}
    private List<Row> dimensionClaims(){return claims().stream().filter(r->dimension.equals(r.data().get("dimension"))).toList();}
    private int coord(Row r,String key){return Integer.parseInt(r.data().getOrDefault(key,"0"));}
    private List<String> dimensions(){var dims=new TreeSet<String>();claims().stream().map(r->r.data().get("dimension")).filter(Objects::nonNull).forEach(dims::add);if(minecraft!=null&&minecraft.player!=null)dims.add(minecraft.player.level().dimension().location().toString());return List.copyOf(dims);}
    private void fit(){
        List<Row> list=dimensionClaims();if(list.isEmpty()){var player=minecraft.player;cx=player==null?0:player.blockPosition().getX()>>4;cz=player==null?0:player.blockPosition().getZ()>>4;cell=12;fitted=true;return;}
        int minX=list.stream().mapToInt(r->coord(r,"x")).min().orElse(0),maxX=list.stream().mapToInt(r->coord(r,"x")).max().orElse(0);
        int minZ=list.stream().mapToInt(r->coord(r,"z")).min().orElse(0),maxZ=list.stream().mapToInt(r->coord(r,"z")).max().orElse(0);
        cx=minX+(maxX-minX)/2;cz=minZ+(maxZ-minZ)/2;
        cell=Math.max(2,Math.min(24,Math.min(mapW/Math.max(3,maxX-minX+3),mapH/Math.max(3,maxZ-minZ+3))));fitted=true;
    }
    private void territory(){
        if(!dimensions().contains(dimension)){dimension=dimensions().stream().findFirst().orElse("minecraft:overworld");fitted=false;}
        mapX=x1;mapY=74;mapW=leftW;mapH=Math.max(1,journalHeight()-139);
        if(!fitted)fit();
        int w=(leftW-8)/3;
        button(x1,51,w,ROW_H,"Dimension",true,()->choose("Dimension",dimensions(),d->{dimension=d;fitted=false;rebuildWidgets();}));
        button(x1+w+4,51,w,ROW_H,"Fit map",true,()->{fit();});
        button(x1+2*(w+4),51,w,ROW_H,"Clear",true,()->{selected.clear();rebuildWidgets();});
        button(x2,51,rightW,ROW_H,"+ Create group",view.can("group.create"),()->prompt("Group name","",32,v->send("f group create "+q(v))));
        buildTree();treeY=74;treeRows=Math.max(1,(journalHeight()-151)/ROW);
        scrollList(x2,treeY,rightW,treeRows*ROW,treeRows,()->tree.size(),()->treeOffset,v->{treeOffset=v;rebuildWidgets();});
        treeOffset=Math.max(0,Math.min(treeOffset,Math.max(0,tree.size()-treeRows)));
        for(int i=0;i<treeRows&&treeOffset+i<tree.size();i++){
            TreeLine line=tree.get(treeOffset+i);int y=treeY+i*ROW;Row row=line.row;
            if(line.header){
                categoryButton(rowButton(x2,y,rightW-BAR-22,ROW_H,(collapsed.contains(line.group)?"> ":"v ")+(line.group.isEmpty()?"Ungrouped":line.group)+" ("+groupClaims(line.group).size()+")",true,()->{if(!collapsed.add(line.group))collapsed.remove(line.group);anchorIndex=-1;rebuildWidgets();}),true);
                rowButton(x2+rightW-BAR-19,y,19,ROW_H,"...",row!=null,()->{if(row!=null)minecraft.setScreen(new DetailPanel(this,"Groups",row));});
            }else{
                rowButton(x2+rightW-BAR-19,y,19,ROW_H,"...",true,()->minecraft.setScreen(new DetailPanel(this,"Claims",row)));
            }
        }
        int y=journalHeight()-75,bw=(rightW-4)/2;
        button(x2,y,rightW,ROW_H,"Assign group",!selected.isEmpty()&&view.can("group.modify"),()->{
            List<String> groups=new ArrayList<>();groups.add("No group");groups.addAll(view.rows("Groups").stream().map(Row::ref).toList());
            choose("Assign selected chunks",groups,g->bulk("group",selected,g.equals("No group")?"":g,"","",""));
        });
        button(x2,y+ROW,bw,ROW_H,"Permissions",!selected.isEmpty()&&view.isOwner(),this::bulkPermission);
        button(x2+bw+4,y+ROW,bw,ROW_H,"Unclaim",!selected.isEmpty()&&view.can("claim.remove"),()->bulk("unclaim",selected,"","","",""));
    }
    private void bulkPermission(){
        List<String> roles=new ArrayList<>();roles.add("universal");roles.addAll(view.rows("Roles").stream().map(Row::ref).toList());
        choose("Role or universal",roles,role->{
            var nodes=new TreeSet<String>(role.equals("universal")?com.bruz.factions.core.State.UNIVERSAL:com.bruz.factions.core.State.TERRITORY);
            for(String n:new ArrayList<>(nodes))nodes.add(n.substring(0,n.indexOf('.'))+".*");
            choose("Permission",List.copyOf(nodes),node->choose(node,List.of("allow","deny","unset"),value->bulk("permission",selected,"",role,node,value)));
        });
    }
    private List<Row> groupClaims(String group){return claims().stream().filter(r->r.data().getOrDefault("group","").equals(group)).toList();}
    private void buildTree(){
        tree.clear();for(Row g:view.rows("Groups")){tree.add(new TreeLine(g,g.title(),true));if(!collapsed.contains(g.title()))for(Row c:groupClaims(g.title()))tree.add(new TreeLine(c,g.title(),false));}
        if(!groupClaims("").isEmpty()){tree.add(new TreeLine(null,"",true));if(!collapsed.contains(""))for(Row c:groupClaims(""))tree.add(new TreeLine(c,"",false));}
    }
    private int mapPixelX(int x){return mapX+mapW/2+(x-cx)*cell-cell/2;}
    private int mapPixelZ(int z){return mapY+mapH/2+(z-cz)*cell-cell/2;}
    private int chunkX(double x){return cx+Math.floorDiv((int)Math.floor(x)-(mapX+mapW/2-cell/2),cell);}
    private int chunkZ(double y){return cz+Math.floorDiv((int)Math.floor(y)-(mapY+mapH/2-cell/2),cell);}
    private boolean inMap(double x,double y){return x>=mapX&&x<mapX+mapW&&y>=mapY&&y<mapY+mapH;}
    private int treeIndex(double x,double y){if(x<x2||x>=x2+rightW-BAR-22||y<treeY||y>=treeY+treeRows*ROW)return -1;int i=treeOffset+(int)(y-treeY)/ROW;return i<tree.size()&&!tree.get(i).header?i:-1;}
    private boolean toggle,additive;
    private void beginSelection(){baseSelection.clear();baseSelection.addAll(selected);toggle=Screen.hasControlDown();additive=Screen.hasShiftDown();if(!toggle&&!additive)baseSelection.clear();}
    private void applySelection(Collection<String> hits){selected.clear();selected.addAll(baseSelection);for(String ref:hits){if(toggle&&baseSelection.contains(ref))selected.remove(ref);else selected.add(ref);}}
    private void selectRect(int x,int z){
        var hits=new ArrayList<String>();for(Row r:dimensionClaims()){int rx=coord(r,"x"),rz=coord(r,"z");if(rx>=Math.min(startX,x)&&rx<=Math.max(startX,x)&&rz>=Math.min(startZ,z)&&rz<=Math.max(startZ,z))hits.add(r.ref());}applySelection(hits);
    }
    private void selectTree(int index){
        var hits=new ArrayList<String>();for(int i=Math.min(startX,index);i<=Math.max(startX,index);i++)if(i>=0&&i<tree.size()&&!tree.get(i).header)hits.add(tree.get(i).row.ref());applySelection(hits);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(scrollClick(mx,my,button))return true;
        mx-=originX();my-=originY();
        if(page.equals("Territory")&&inMap(mx,my)){
            if(button==2||button==1){panning=true;panX=mx;panY=my;return true;}
            if(button==0){beginSelection();dragging=true;treeDrag=false;startX=chunkX(mx);startZ=chunkZ(my);lastX=startX;lastZ=startZ;selectRect(lastX,lastZ);return true;}
        }
        if(page.equals("Territory")&&button==0){
            int index=treeIndex(mx,my);
            if(index>=0){beginSelection();treeDrag=true;dragging=true;startX=Screen.hasShiftDown()&&anchorIndex>=0?anchorIndex:index;lastX=index;selectTree(index);return true;}
        }
        return super.mouseClicked(mx+originX(),my+originY(),button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(scrollDrag(my,button))return true;
        mx-=originX();my-=originY();
        if(panning){int x=(int)((mx-panX)/cell),z=(int)((my-panY)/cell);cx-=x;cz-=z;panX+=x*cell;panY+=z*cell;return true;}
        if(dragging){if(treeDrag){int i=treeIndex(mx,my);if(i>=0){lastX=i;selectTree(i);}}else{lastX=chunkX(Math.clamp(mx,mapX,mapX+mapW-1));lastZ=chunkZ(Math.clamp(my,mapY,mapY+mapH-1));selectRect(lastX,lastZ);}return true;}
        return super.mouseDragged(mx+originX(),my+originY(),button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(scrollRelease(button))return true;
        if(panning){panning=false;return true;}
        if(dragging){dragging=false;if(treeDrag)anchorIndex=lastX;rebuildWidgets();return true;}
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        if(vertical!=0&&page.equals("Territory")&&inMap(mx-originX(),my-originY())){
            cell=Math.clamp(cell+(vertical>0?2:-2),2,32);return true;
        }
        return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    private int color(Row r){var f=ChatFormatting.getByName(r.data().getOrDefault("color",view.color()));return 0xFF000000|(f==null||f.getColor()==null?0xA48B63:f.getColor());}
    private void mapFill(GuiGraphics g,int x,int y,int r,int b,int color){
        x=Math.max(x,mapX);y=Math.max(y,mapY);r=Math.min(r,mapX+mapW);b=Math.min(b,mapY+mapH);
        if(x<r&&y<b)g.fill(x,y,r,b,color);
    }
    private double worldX(double x){return 16.0*(cx+(x-mapPixelX(cx))/cell);}
    private double worldZ(double z){return 16.0*(cz+(z-mapPixelZ(cz))/cell);}
    private void drawTerritory(GuiGraphics g,int mx,int my){
        text(g,dimension,x1,39,leftW,MUTED);text(g,view.claimCount()+" chunks / "+view.claimLimit(),x2,39,rightW,TEXT);
        mapFill(g,mapX,mapY,mapX+mapW,mapY+mapH,0xFF14191E);
        
        for(int x=Math.floorMod(mapPixelX(0)-mapX,cell)+mapX;x<mapX+mapW;x+=cell)mapFill(g,x,mapY,x+1,mapY+mapH,0xFF343C45);
        for(int z=Math.floorMod(mapPixelZ(0)-mapY,cell)+mapY;z<mapY+mapH;z+=cell)mapFill(g,mapX,z,mapX+mapW,z+1,0xFF343C45);
        for(Row r:dimensionClaims()){
            int x=mapPixelX(coord(r,"x")),z=mapPixelZ(coord(r,"z"));if(x>=mapX+mapW||z>=mapY+mapH||x+cell<=mapX||z+cell<=mapY)continue;
            mapFill(g,x,z,x+cell,z+cell,color(r));if(cell>3){mapFill(g,x,z,x+cell,z+1,0x552D1D13);mapFill(g,x,z,x+1,z+cell,0x552D1D13);}
            if(selected.contains(r.ref())){mapFill(g,x,z,x+cell,z+cell,0x88FFCF44);mapFill(g,x,z,x+cell,z+1,0xFFFFE5A0);mapFill(g,x,z,x+1,z+cell,0xFFFFE5A0);mapFill(g,x+cell-1,z,x+cell,z+cell,0xFFFFE5A0);mapFill(g,x,z+cell-1,x+cell,z+cell,0xFFFFE5A0);}
        }
        if(dragging&&!treeDrag){int x=mapPixelX(Math.min(startX,lastX)),z=mapPixelZ(Math.min(startZ,lastZ)),w=(Math.abs(startX-lastX)+1)*cell,h=(Math.abs(startZ-lastZ)+1)*cell;mapFill(g,x,z,x+w,z+h,0x33F9BC3C);}
        
        border(g,mapX-1,mapY-1,mapW+2,mapH+2,LINE);
        var player=minecraft.player;
        if(player!=null&&dimension.equals(player.level().dimension().location().toString())){
            int px=(int)Math.floor(mapPixelX(cx)+(player.getX()/16.0-cx)*cell);
            int pz=(int)Math.floor(mapPixelZ(cz)+(player.getZ()/16.0-cz)*cell);
            if(inMap(px,pz)){
                mapFill(g,px-3,pz-3,px+4,pz+4,0xFF0B0D11);
                mapFill(g,px-2,pz-2,px+3,pz+3,0xFFF4F2E8);
                mapFill(g,px-1,pz-1,px+2,pz+2,0xFF59CCE9);
            }
        }
        double lx=mx-originX(),ly=my-originY();
        if(inMap(lx,ly)){
            int wx=(int)Math.floor(worldX(lx)),wz=(int)Math.floor(worldZ(ly));
            String blocks="World: "+wx+", "+wz, chunks="Chunk: "+(wx>>4)+", "+(wz>>4);
            text(g,blocks,x1,mapY+mapH+4,leftW,TEXT);
            text(g,chunks,x1,mapY+mapH+16,leftW,MUTED);
        }else text(g,selected.size()+" selected",x1,mapY+mapH+4,leftW,TEXT);
        for(int i=0;i<treeRows&&treeOffset+i<tree.size();i++){
            TreeLine line=tree.get(treeOffset+i);if(line.header)continue;int y=treeY+i*ROW;
            boolean sel=selected.contains(line.row.ref());listCard(g,x2,y,rightW-BAR-22,ROW_H,sel,false);g.fill(x2+2,y+5,x2+6,y+15,color(line.row));
            text(g,line.row.title(),x2+9,y+6,rightW-BAR-34,TEXT);
            
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);if(!page.equals("Territory")&&!page.equals("Overview"))text(g,page,x1,39,leftW,TEXT);
        if(page.equals("Overview")){
            fancy(g,font,view.faction(),x1,38,leftW,1.65f,GOLD);
            text(g,view.settings().getOrDefault("online","0")+"/"+view.memberCount()+" online | "+view.claimCount()+"/"+view.claimLimit()+" claims",x1,55,leftW,TEXT);
            int descriptionY=67;int descriptionLines=journalHeight()>=220?2:1;
            String description=view.description();
            if(descriptionLines==2&&font.width(description)>leftW){String first=font.plainSubstrByWidth(description,leftW);int space=first.lastIndexOf(' ');if(space>0)first=first.substring(0,space);text(g,first,x1,descriptionY,leftW,MUTED);text(g,description.substring(first.length()).stripLeading(),x1,descriptionY+11,leftW,MUTED);}
            else text(g,description,x1,descriptionY,leftW,MUTED);
            var online=online();onlineOffset=clampOffset(onlineOffset,online.size(),Math.max(1,onlineRows()));
            if(online.isEmpty()&&overviewBottom()-ROW>=onlineStart()+ROW)text(g,"No players online",x1+5,onlineStart()+6,leftW-BAR-10,MUTED);
            for(int i=0;i<onlineRows()&&overviewBottom()-ROW>=onlineStart()+ROW&&onlineOffset+i<online.size();i++){
                Row member=online.get(onlineOffset+i);int y=onlineStart()+i*ROW;listCard(g,x1,y,leftW-BAR-2,ROW_H,false,false);text(g,member.title(),x1+6,y+6,leftW-BAR-14,TEXT);
            }
            text(g,"Announcements",x2,39,rightW,TEXT);
            var announcements=announcements();announcementOffset=clampOffset(announcementOffset,announcements.size(),announceRows());
            if(announcements.isEmpty())text(g,"No announcements",x2,51,rightW,MUTED);
            for(int i=0;i<announceRows()&&announcementOffset+i<announcements.size();i++){
                Row message=announcements.get(announcementOffset+i);int y=51+i*DOUBLE_ROW;
                listCard(g,x2,y,rightW-BAR-2,DOUBLE_ROW-4,false,false);
                text(g,message.title(),x2+5,y+5,rightW-BAR-12,GOLD);
                text(g,message.subtitle(),x2+5,y+17,rightW-BAR-12,TEXT);
            }
        }else if(page.equals("Territory"))drawTerritory(g,mx,my);
        else if(page.equals("Settings")){}
        else{
            
            
            if(filtered.isEmpty())text(g,"No entries",x1,78,leftW,MUTED);
        }
        endFrame(g);super.render(g,mx,my,partial);
        if(page.equals("Territory")&&inMap(mx-originX(),my-originY())){
            int wx=(int)Math.floor(worldX(mx-originX())),wz=(int)Math.floor(worldZ(my-originY()));
            g.renderTooltip(font,Component.literal("World X/Z: "+wx+", "+wz+" | Chunk X/Z: "+(wx>>4)+", "+(wz>>4)),mx,my);
        }else textTooltip(g,mx,my);
    }
}
