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
    private Button prev,next;private EditBox search;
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
        int y=journalHeight()-53;
        button(x1,y,leftW,18,"Faction directory",true,()->navigate("Directory"));
        button(x2,y,rightW,18,"Write message",true,()->prompt("Faction chat","",200,v->{if(!v.isBlank())send("f message "+v);}));
        if(journalHeight()>=190){
            button(x1,y-21,leftW,18,"Invitations",view.can("member.invite"),()->navigate("Invites"));
            button(x2,y-21,rightW,18,"Announcement",view.can("communication.announce"),()->prompt("Announcement","",200,v->{if(!v.isBlank())send("f announce "+v);}));
        }
    }
    private void settings(){
        int y=51;
        button(x1,y,leftW,20,"Faction settings",true,()->minecraft.setScreen(new DetailPanel(this,"Settings",new Row("settings","Faction settings","Manage your faction",Map.of()))));
        button(x1,y+24,leftW,20,"Universal policy",view.can("permission.view"),()->minecraft.setScreen(new PolicyPanel(this,"faction","Faction defaults")));
        button(x1,y+48,leftW,20,"Shared locations",view.can("location.view"),()->navigate("Locations"));
        button(x2,y,rightW,20,"Activity log",view.can("log.view"),()->navigate("Activity"));
    }
    private void listPage(){
        search=field(x1,51,leftW,19,Component.literal("Search"));search.setMaxLength(64);search.setHint(Component.literal("Search..."));search.setValue(query);addRenderableWidget(search);
        rowsPerPage=Math.max(1,(journalHeight()-128)/30);
        for(int i=0;i<rowsPerPage;i++){int index=i;items.add(button(x1,74+i*30,leftW,28,"",true,()->openRow(index)));}
        int w=(leftW-4)/2,y=journalHeight()-53;
        prev=button(x1,y,w,18,"Previous",false,()->{offset=Math.max(0,offset-rowsPerPage);updateRows();});
        next=button(x1+w+4,y,w,18,"Next",false,()->{offset+=rowsPerPage;updateRows();});
        String action=switch(page){case "Members"->"Invite member";case "Roles"->"Create role";case "Directory"->"Create faction";case "Locations"->"Create location";default->"";};
        boolean enabled=switch(page){case "Members"->view.can("member.invite");case "Roles"->view.isOwner();case "Directory"->!view.member();case "Locations"->view.can("location.create");default->true;};
        if(!action.isEmpty())button(x2,51,rightW,20,action,enabled,this::primary);
        if(page.equals("Roles"))button(x2,75,rightW,20,"Universal settings",view.can("permission.view"),()->minecraft.setScreen(new RoleJournal(this,new Row("universal","Universal","Ownerless mechanics",Map.of("subject","universal","builtin","true")))));
        search.setResponder(v->{query=v;offset=0;updateRows();});updateRows();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);filtered=view.rows(page).stream().filter(r->(r.title()+" "+r.subtitle()).toLowerCase(Locale.ROOT).contains(q)).toList();
        offset=Math.min(offset,Math.max(0,((filtered.size()-1)/rowsPerPage)*rowsPerPage));
        for(int i=0;i<items.size();i++){Button b=items.get(i);int n=offset+i;b.visible=n<filtered.size();b.active=b.visible;if(b.visible){Row r=filtered.get(n);b.setMessage(Component.literal(r.title()+"\n"+(page.equals("Roles")?"P"+r.data().get("priority")+" | "+r.data().get("count")+" players":r.subtitle())));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(r.title()+"\n"+r.subtitle())));}}
        prev.active=offset>0;next.active=offset+rowsPerPage<filtered.size();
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
    private List<String> dimensions(){return claims().stream().map(r->r.data().get("dimension")).filter(Objects::nonNull).distinct().sorted().toList();}
    private void fit(){
        List<Row> list=dimensionClaims();if(list.isEmpty()){cx=cz=0;cell=12;return;}
        int minX=list.stream().mapToInt(r->coord(r,"x")).min().orElse(0),maxX=list.stream().mapToInt(r->coord(r,"x")).max().orElse(0);
        int minZ=list.stream().mapToInt(r->coord(r,"z")).min().orElse(0),maxZ=list.stream().mapToInt(r->coord(r,"z")).max().orElse(0);
        cx=minX+(maxX-minX)/2;cz=minZ+(maxZ-minZ)/2;
        cell=Math.max(2,Math.min(24,Math.min(mapW/Math.max(3,maxX-minX+3),mapH/Math.max(3,maxZ-minZ+3))));fitted=true;
    }
    private void territory(){
        if(!dimensions().contains(dimension)){dimension=dimensions().stream().findFirst().orElse("minecraft:overworld");fitted=false;}
        mapX=x1;mapY=74;mapW=leftW;mapH=Math.max(1,journalHeight()-(journalHeight()>=210?154:146));
        if(!fitted)fit();
        int w=(leftW-6)/3;
        button(x1,51,w,18,"Dimension",true,()->choose("Dimension",dimensions(),d->{dimension=d;fitted=false;rebuildWidgets();}));
        button(x1+w+3,51,w,18,"Fit map",true,()->{fit();});
        button(x1+2*(w+3),51,w,18,"Clear",true,()->{selected.clear();rebuildWidgets();});
        button(x2,51,rightW,18,"+ Create group",view.can("group.create"),()->prompt("Group name","",32,v->send("f group create "+q(v))));
        buildTree();treeY=74;treeRows=Math.max(1,(journalHeight()-153)/18);
        treeOffset=Math.max(0,Math.min(treeOffset,Math.max(0,tree.size()-treeRows)));
        for(int i=0;i<treeRows&&treeOffset+i<tree.size();i++){
            TreeLine line=tree.get(treeOffset+i);int y=treeY+i*18;Row row=line.row;
            if(line.header){
                button(x2,y,rightW-22,16,(collapsed.contains(line.group)?"> ":"v ")+(line.group.isEmpty()?"Ungrouped":line.group)+" ("+groupClaims(line.group).size()+")",true,()->{if(!collapsed.add(line.group))collapsed.remove(line.group);anchorIndex=-1;rebuildWidgets();});
                button(x2+rightW-19,y,19,16,"...",row!=null,()->{if(row!=null)minecraft.setScreen(new DetailPanel(this,"Groups",row));});
            }else{
                button(x2+rightW-19,y,19,16,"...",true,()->minecraft.setScreen(new DetailPanel(this,"Claims",row)));
            }
        }
        int by=journalHeight()-75,bw=(rightW-4)/2;
        button(x2,by,bw,18,"Prev",treeOffset>0,()->{treeOffset=Math.max(0,treeOffset-treeRows);rebuildWidgets();});
        button(x2+bw+4,by,bw,18,"Next",treeOffset+treeRows<tree.size(),()->{treeOffset+=treeRows;rebuildWidgets();});
        int y=journalHeight()-53;int ww=(leftW-4)/2;
        button(x1,y,ww,18,"Assign group",!selected.isEmpty()&&view.can("group.modify"),()->{
            List<String> groups=new ArrayList<>();groups.add("No group");groups.addAll(view.rows("Groups").stream().map(Row::ref).toList());
            choose("Assign selected chunks",groups,g->bulk("group",selected,g.equals("No group")?"":g,"","",""));
        });
        button(x1+ww+4,y,ww,18,"Visibility",!selected.isEmpty()&&view.can("faction.configure"),()->choose("Map visibility",List.of("inherit","private","shared","public"),v->bulk("visibility",selected,v,"","","")));
        button(x2,y,bw,18,"Permissions",!selected.isEmpty()&&view.isOwner(),this::bulkPermission);
        button(x2+bw+4,y,bw,18,"Unclaim",!selected.isEmpty()&&view.can("claim.remove"),()->bulk("unclaim",selected,"","","",""));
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
    private int treeIndex(double x,double y){if(x<x2||x>=x2+rightW-22||y<treeY||y>=treeY+treeRows*18)return -1;int i=treeOffset+(int)(y-treeY)/18;return i<tree.size()&&!tree.get(i).header?i:-1;}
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
        mx-=originX();my-=originY();
        if(panning){int x=(int)((mx-panX)/cell),z=(int)((my-panY)/cell);cx-=x;cz-=z;panX+=x*cell;panY+=z*cell;return true;}
        if(dragging){if(treeDrag){int i=treeIndex(mx,my);if(i>=0){lastX=i;selectTree(i);}}else{lastX=chunkX(Math.clamp(mx,mapX,mapX+mapW-1));lastZ=chunkZ(Math.clamp(my,mapY,mapY+mapH-1));selectRect(lastX,lastZ);}return true;}
        return super.mouseDragged(mx+originX(),my+originY(),button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(panning){panning=false;return true;}
        if(dragging){dragging=false;if(treeDrag)anchorIndex=lastX;rebuildWidgets();return true;}
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        mx-=originX();my-=originY();
        if(page.equals("Territory")){
            if(inMap(mx,my)){cell=Math.clamp(cell+(vertical>0?2:-2),2,32);return true;}
            if(mx>=x2&&mx<x2+rightW){treeOffset=Math.clamp(treeOffset+(vertical<0?3:-3),0,Math.max(0,tree.size()-treeRows));rebuildWidgets();return true;}
        }else if(!items.isEmpty()&&mx>=x1&&mx<x1+leftW){offset=Math.max(0,offset+(vertical<0?rowsPerPage:-rowsPerPage));updateRows();return true;}
        return super.mouseScrolled(mx+originX(),my+originY(),horizontal,vertical);
    }
    private int color(Row r){var f=ChatFormatting.getByName(r.data().getOrDefault("color",view.color()));return 0xFF000000|(f==null||f.getColor()==null?0xA48B63:f.getColor());}
    private void mapFill(GuiGraphics g,int x,int y,int r,int b,int color){
        x=Math.max(x,mapX);y=Math.max(y,mapY);r=Math.min(r,mapX+mapW);b=Math.min(b,mapY+mapH);
        if(x<r&&y<b)g.fill(x,y,r,b,color);
    }
    private void drawTerritory(GuiGraphics g){
        text(g,dimension,x1,39,leftW,MUTED);text(g,view.claimCount()+" chunks / "+view.claimLimit(),x2,39,rightW,TEXT);
        mapFill(g,mapX,mapY,mapX+mapW,mapY+mapH,0xFFE3CCA0);
        
        for(int x=Math.floorMod(mapPixelX(0)-mapX,cell)+mapX;x<mapX+mapW;x+=cell)mapFill(g,x,mapY,x+1,mapY+mapH,0xFFC4AC82);
        for(int z=Math.floorMod(mapPixelZ(0)-mapY,cell)+mapY;z<mapY+mapH;z+=cell)mapFill(g,mapX,z,mapX+mapW,z+1,0xFFC4AC82);
        for(Row r:dimensionClaims()){
            int x=mapPixelX(coord(r,"x")),z=mapPixelZ(coord(r,"z"));if(x>=mapX+mapW||z>=mapY+mapH||x+cell<=mapX||z+cell<=mapY)continue;
            mapFill(g,x,z,x+cell,z+cell,color(r));if(cell>3){mapFill(g,x,z,x+cell,z+1,0x552D1D13);mapFill(g,x,z,x+1,z+cell,0x552D1D13);}
            if(selected.contains(r.ref())){mapFill(g,x,z,x+cell,z+cell,0x88FFCF44);mapFill(g,x,z,x+cell,z+1,0xFFFFE5A0);mapFill(g,x,z,x+1,z+cell,0xFFFFE5A0);mapFill(g,x+cell-1,z,x+cell,z+cell,0xFFFFE5A0);mapFill(g,x,z+cell-1,x+cell,z+cell,0xFFFFE5A0);}
        }
        if(dragging&&!treeDrag){int x=mapPixelX(Math.min(startX,lastX)),z=mapPixelZ(Math.min(startZ,lastZ)),w=(Math.abs(startX-lastX)+1)*cell,h=(Math.abs(startZ-lastZ)+1)*cell;mapFill(g,x,z,x+w,z+h,0x33F9BC3C);}
        
        text(g,selected.size()+" selected | Drag / Shift / Ctrl",x1,mapY+mapH+4,leftW,TEXT);
        if(journalHeight()>=210)text(g,"Wheel: zoom / Right drag: pan",x1,mapY+mapH+15,leftW,MUTED);
        for(int i=0;i<treeRows&&treeOffset+i<tree.size();i++){
            TreeLine line=tree.get(treeOffset+i);if(line.header)continue;int y=treeY+i*18;
            boolean sel=selected.contains(line.row.ref());g.fill(x2,y,x2+rightW-22,y+16,sel?0xFFE8B94E:0xFFEAD2A3);g.fill(x2+2,y+3,x2+6,y+13,color(line.row));
            text(g,line.row.title(),x2+9,y+4,rightW-34,TEXT);
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);if(!page.equals("Territory"))text(g,page,x1,39,leftW,TEXT);
        if(page.equals("Overview")){
            text(g,view.faction(),x1,51,leftW,TEXT);
            text(g,view.settings().getOrDefault("online","0")+" / "+view.memberCount()+" online",x1,64,leftW,TEXT);
            text(g,view.claimCount()+" / "+view.claimLimit()+" claims",x1,76,leftW,TEXT);
            int descriptionY=88;int descriptionLines=journalHeight()>=220?2:1;
            String description=view.description();
            if(descriptionLines==2&&font.width(description)>leftW){String first=font.plainSubstrByWidth(description,leftW);int space=first.lastIndexOf(' ');if(space>0)first=first.substring(0,space);text(g,first,x1,descriptionY,leftW,MUTED);text(g,description.substring(first.length()).stripLeading(),x1,descriptionY+11,leftW,MUTED);}
            else text(g,description,x1,descriptionY,leftW,MUTED);
            int y=102+(descriptionLines-1)*11,limit=journalHeight()-(journalHeight()>=190?82:59);for(Row member:view.rows("Members"))if("true".equals(member.data().get("online"))&&y<limit){text(g,member.title()+" | "+member.subtitle(),x1,y,leftW,MUTED);y+=12;}
            text(g,"Announcements",x2,39,rightW,TEXT);
            var latest=view.rows("Chat").reversed().stream().filter(m->"true".equals(m.data().get("announcement"))).findFirst();
            text(g,latest.map(Row::title).orElse("No announcements"),x2,51,rightW,0xFF994A20);
            latest.ifPresent(m->text(g,m.subtitle(),x2,63,rightW,MUTED));
            text(g,"Faction chat",x2,77,rightW,TEXT);
            int ty=89;for(Row message:view.rows("Chat").reversed()){if(ty+20>=limit)break;if("true".equals(message.data().get("announcement")))continue;text(g,message.title(),x2,ty,rightW,TEXT);text(g,message.subtitle(),x2,ty+10,rightW,MUTED);ty+=23;}
        }else if(page.equals("Territory"))drawTerritory(g);
        else if(page.equals("Settings"))text(g,"Journal and faction administration",x2,39,rightW,TEXT);
        else{
            fieldRule(g,x1,70,leftW);
            text(g,page.equals("Roles")?"Permissions and priority":page.equals("Members")?"Sorted by highest role":"Select an entry",x2,39,rightW,TEXT);
            if(filtered.isEmpty())text(g,"No entries",x1,78,leftW,MUTED);
            if(page.equals("Roles")&&journalHeight()>=190){text(g,"Everyone / Members / Outsiders",x2,102,rightW,MUTED);text(g,"Custom roles may follow factions.",x2,114,rightW,MUTED);}
            text(g,filtered.size()+" entries"+(view.truncated()?" (limited)":""),x2,journalHeight()-68,rightW,MUTED);
        }
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);
    }
}
