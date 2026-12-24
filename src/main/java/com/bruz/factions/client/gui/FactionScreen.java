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
    private int onlineOffset;
    private List<Row> onlineRowsCache=List.of();
    private List<Row> online(){return onlineRowsCache;}
    private int onlineStart(){return view.description().isBlank()?67:80;}
    private int onlineStep(){return 18;}
    private int onlineRows(){return Math.max(1,(journalHeight()-34-onlineStart())/onlineStep());}
    private record TreeLine(Row row,String group,boolean header){}
    FactionScreen(GuiView view){super("Faction journal",view);if(!view.member())page="Directory";}
    @Override int bookLeft(){return 80;}
    @Override boolean spread(){return true;}
    private String factionId(){return view.settings().getOrDefault("factionId","");}
    private String section(){
        return switch(page){
            case "Directory","Invites" -> view.member()?"Overview":"Directory";
            case "Activity" -> "Settings";
            case "Individual Permissions" -> "Members";
            default -> page;
        };
    }
    @Override String header(){return "Factions  /  "+page;}
    @Override String hint(){
        if(page.equals("Territory"))return journalWidth()<405?"Drag: select / RMB: pan / Wheel: zoom":
            "Drag to select   /   Right-drag to pan   /   Scroll to zoom";
        if(view.truncated())return "Showing a partial list";
        return "Esc  /  Close journal";
    }
    void navigate(String target){
        page=target;query="";offset=0;feedback="";rebuildWidgets();
    }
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
        int step=Math.min(26,Math.max(14,(journalHeight()-76)/tabs.size()));
        for(int i=0;i<tabs.size();i++){String tab=tabs.get(i);bookmark(2,26+i*step,bookLeft()-2,step-2,tab,section().equals(tab),()->navigate(tab));}
        bookmark(2,journalHeight()-48,bookLeft()-2,20,"Refresh",false,this::refresh);
        switch(page){
            case "Overview"->overview();
            case "Territory"->territory();
            case "Settings"->settings();
            default->listPage();
        }
    }
    private void overview(){
        onlineRowsCache=view.rows("Members").stream().filter(m->"true".equals(m.data().get("online"))).toList();
        button(x2,94,rightW,ROW_H,"Faction directory",true,()->navigate("Directory"));
        button(x2,94+ROW,rightW,ROW_H,"Invitations",view.can("member.invite"),()->navigate("Invites"));
        onlineOffset=clampOffset(onlineOffset,online().size(),onlineRows());
        scrollList(x1,onlineStart(),leftW,onlineRows()*onlineStep(),onlineRows(),()->online().size(),()->onlineOffset,v->onlineOffset=v);
    }
    private void settings(){
        int y=51;
        button(x1,y,leftW,20,"Faction settings",true,()->minecraft.setScreen(new DetailPanel(this,"Settings",new Row("settings","Faction settings","Manage your faction",Map.of()))));
        button(x1,y+ROW,leftW,20,"Universal mechanics",view.can("permission.view"),()->minecraft.setScreen(new RoleJournal(this,new Row("universal","Universal mechanics","Faction-wide environmental and automation rules",Map.of("subject","universal","builtin","true")))));
        button(x2,y,rightW,20,"Activity log",view.can("log.view"),()->navigate("Activity"));
    }
    private void listPage(){
        search=field(x1,51,leftW,ROW_H,Component.literal("Search"));search.setMaxLength(64);search.setHint(Component.literal("Search..."));search.setValue(query);addRenderableWidget(search);
        rowsPerPage=Math.max(1,(journalHeight()-106)/DOUBLE_ROW);
        for(int i=0;i<rowsPerPage;i++){int index=i;items.add(rowButton(x1,74+i*DOUBLE_ROW,leftW-BAR-2,DOUBLE_ROW-4,"",true,()->openRow(index)));}
        scrollList(x1,74,leftW,rowsPerPage*DOUBLE_ROW,rowsPerPage,()->filtered.size(),()->offset,v->{offset=v;updateRows();});
        String action=switch(page){case "Members"->"Invite member";case "Roles"->"Create role";case "Directory"->"Create faction";case "Locations"->"Create location";default->"";};
        boolean enabled=switch(page){case "Members"->view.can("member.invite");case "Roles"->view.isOwner();case "Directory"->!view.member();case "Locations"->view.can("location.create");default->true;};
        if(!action.isEmpty()&&!(page.equals("Directory")&&view.member()))button(x2,51,rightW,20,action,enabled,this::primary);
        if(page.equals("Members"))button(x2,51+ROW,rightW,20,"Individual Permissions",view.can("permission.view"),()->navigate("Individual Permissions"));
        if(page.equals("Individual Permissions")){
            button(x2,51,rightW,20,"Add player",view.isOwner(),()->prompt("Player name","",16,name->prompt("Priority (0-100)","50",3,priority->send("f individual add "+q(name)+" "+q(priority)))));
        }
        if(!page.equals(section()))button(x2,journalHeight()-53,rightW,ROW_H,"Back",true,()->navigate(section()));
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
        else if(page.equals("Individual Permissions"))minecraft.setScreen(new RoleJournal(this,r,"Individual Permissions"));
        else minecraft.setScreen(new DetailPanel(this,page,r));
    }
    private void primary(){
        String command=switch(page){case "Members"->"f invite ";case "Roles"->"f role create ";case "Directory"->"f create ";case "Locations"->"f location create ";default->null;};
        if(command==null)return;prompt(switch(page){
            case "Members" -> "Player to invite";
            case "Roles" -> "Role name";
            case "Directory" -> "Faction name";
            default -> "Location name";
        },"",32,v->send(command+q(v)));
    }
    private List<Row> claims(){return view.rows("Claims");}
    private List<Row> dimensionCache=List.of();private String cachedDimension="";private GuiView cachedView;
    private List<Row> dimensionClaims(){if(cachedView!=view||!cachedDimension.equals(dimension)){dimensionCache=claims().stream().filter(r->dimension.equals(r.data().get("dimension"))).toList();cachedDimension=dimension;cachedView=view;}return dimensionCache;}
    private int coord(Row r,String key){return Integer.parseInt(r.data().getOrDefault(key,"0"));}
    private List<String> dimensions(){var dims=new TreeSet<String>();claims().stream().map(r->r.data().get("dimension")).filter(Objects::nonNull).forEach(dims::add);if(minecraft!=null&&minecraft.player!=null)dims.add(minecraft.player.level().dimension().location().toString());return List.copyOf(dims);}
    private void resetMap(){
        var player=minecraft.player;
        if(player!=null){dimension=player.level().dimension().location().toString();cx=player.blockPosition().getX()>>4;cz=player.blockPosition().getZ()>>4;}
        else{cx=0;cz=0;}
        fixedRadius();
    }
    private void fixedRadius(){cell=Math.max(2,Math.min(32,Math.min(mapW,mapH)/17));fitted=true;}
    private void territory(){
        if(!dimensions().contains(dimension)){dimension=dimensions().stream().findFirst().orElse("minecraft:overworld");fitted=false;}
        mapX=x1;mapY=74;mapW=leftW;mapH=Math.max(1,journalHeight()-139);
        if(!fitted)resetMap();
        int w=(leftW-8)/3;
        button(x1,51,w,ROW_H,"World",true,()->choose("Dimension",dimensions(),d->{dimension=d;var player=minecraft.player;cx=player==null?0:player.blockPosition().getX()>>4;cz=player==null?0:player.blockPosition().getZ()>>4;fixedRadius();rebuildWidgets();}));
        button(x1+w+4,51,w,ROW_H,"Reset",true,()->{resetMap();rebuildWidgets();});
        button(x1+2*(w+4),51,w,ROW_H,"Clear",true,()->{selected.clear();rebuildWidgets();});
        button(x2,51,rightW,ROW_H,"+ Create group",view.can("group.create"),()->prompt("Group name","",32,v->send("f group create "+q(v))));
        buildTree();treeY=74;treeRows=Math.max(1,(journalHeight()-153)/ROW);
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
        int y=journalHeight()-77,bw=(rightW-4)/2;
        button(x2,y,rightW,ROW_H,"Assign group",!selected.isEmpty()&&view.can("group.modify"),()->{
            List<String> groups=new ArrayList<>();groups.add("No group");groups.addAll(view.rows("Groups").stream().map(Row::ref).toList());
            choose("Assign selected chunks",groups,g->bulk("group",selected,g.equals("No group")?"":g,"","",""));
        });
        button(x2,y+ROW,bw,ROW_H,"Permissions",!selected.isEmpty()&&view.isOwner(),this::bulkPermission);
        button(x2+bw+4,y+ROW,bw,ROW_H,claims().stream().anyMatch(c->selected.contains(c.ref())&&"2".equals(c.data().get("radius")))?"Unclaim area":"Unclaim",!selected.isEmpty()&&view.can("claim.remove"),()->bulk("unclaim",selected,"","","",""));
    }
    private void bulkPermission(){
        List<Row> targets=claims().stream().filter(c->selected.contains(c.ref())).toList();
        if(targets.isEmpty())return;
        if(targets.size()==1)minecraft.setScreen(new RoleJournal(this,targets.getFirst(),"Claims"));
        else minecraft.setScreen(new RoleJournal(this,targets));
    }
    private final Map<String,List<Row>> groupCache=new HashMap<>();
    private List<Row> groupClaims(String group){return groupCache.getOrDefault(group,List.of());}
    private void buildTree(){
        tree.clear();groupCache.clear();for(Row c:claims())groupCache.computeIfAbsent(c.data().getOrDefault("group",""),k->new ArrayList<>()).add(c);for(Row g:view.rows("Groups")){tree.add(new TreeLine(g,g.title(),true));if(!collapsed.contains(g.title()))for(Row c:groupClaims(g.title()))tree.add(new TreeLine(c,g.title(),false));}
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
    final AtlasLayer atlas=new AtlasLayer();
    @Override public void removed(){atlas.release();super.removed();}
    private void drawTerritory(GuiGraphics g,int mx,int my){
        text(g,dimension.startsWith("minecraft:")?dimension.substring(10):dimension,x1,39,leftW,GOLD);text(g,view.claimCount()+" chunks / "+view.claimLimit(),x2,39,rightW,TEXT);
        boolean terrain=mapW>0&&view.settings().containsKey("atlas."+dimension);
        if(terrain)atlas.draw(g,dimension,mapX,mapY,mapW,mapH,cx,cz,cell);
        else mapFill(g,mapX,mapY,mapX+mapW,mapY+mapH,0xFF182627);
        int grid=terrain?(cell<5?0x26382B19:0x55382B19):0xFF344345;
        
        for(int x=Math.floorMod(mapPixelX(0)-mapX,cell)+mapX;x<mapX+mapW;x+=cell)mapFill(g,x,mapY,x+1,mapY+mapH,grid);
        for(int z=Math.floorMod(mapPixelZ(0)-mapY,cell)+mapY;z<mapY+mapH;z+=cell)mapFill(g,mapX,z,mapX+mapW,z+1,grid);
        for(Row r:dimensionClaims()){
            int x=mapPixelX(coord(r,"x")),z=mapPixelZ(coord(r,"z"));if(x>=mapX+mapW||z>=mapY+mapH||x+cell<=mapX||z+cell<=mapY)continue;
            mapFill(g,x,z,x+cell,z+cell,terrain?(color(r)&0xC0FFFFFF):color(r));if(cell>3){mapFill(g,x,z,x+cell,z+1,0x552D1D13);mapFill(g,x,z,x+1,z+cell,0x552D1D13);}
            if(selected.contains(r.ref())){mapFill(g,x,z,x+cell,z+cell,0x88FFCF44);mapFill(g,x,z,x+cell,z+1,0xFFFFE5A0);mapFill(g,x,z,x+1,z+cell,0xFFFFE5A0);mapFill(g,x+cell-1,z,x+cell,z+cell,0xFFFFE5A0);mapFill(g,x,z+cell-1,x+cell,z+cell,0xFFFFE5A0);}
        }
        if(dragging&&!treeDrag){int x=mapPixelX(Math.min(startX,lastX)),z=mapPixelZ(Math.min(startZ,lastZ)),w=(Math.abs(startX-lastX)+1)*cell,h=(Math.abs(startZ-lastZ)+1)*cell;mapFill(g,x,z,x+w,z+h,0x33F9BC3C);}
        
        if(inMap(mx-originX(),my-originY())){
            int hx=mapPixelX(chunkX(mx-originX())),hz=mapPixelZ(chunkZ(my-originY()));
            mapFill(g,hx,hz,hx+cell,hz+cell,0x55FFF1C2);
        }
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
        if(tree.isEmpty())text(g,"No groups or claims",x2+4,treeY+6,rightW-8,MUTED);
        int hovered=treeIndex(lx,ly);
        for(int i=0;i<treeRows&&treeOffset+i<tree.size();i++){
            TreeLine line=tree.get(treeOffset+i);if(line.header)continue;int y=treeY+i*ROW;
            boolean sel=selected.contains(line.row.ref());listCard(g,x2,y,rightW-BAR-22,ROW_H,sel,false);
            if(hovered==treeOffset+i)border(g,x2,y,rightW-BAR-22,ROW_H,TEXT);
            g.fill(x2+2,y+5,x2+6,y+15,color(line.row));
            text(g,line.row.title(),x2+9,y+6,rightW-BAR-34,TEXT);
            
        }
    }
    private void preview(GuiGraphics g,int mx,int my,int y){
        if(filtered.isEmpty())return;
        int index=offset;
        for(int i=0;i<items.size();i++){
            Button item=items.get(i);
            if(item.visible&&item.isMouseOver(mx,my)){index=offset+i;break;}
            if(item.visible&&item.isFocused())index=offset+i;
        }
        Row row=filtered.get(index);
        listCard(g,x2,y,rightW,35,false,false);
        JournalArt.tab(section()).draw(g,x2+6,y+6,GOLD);
        text(g,row.title(),x2+20,y+6,rightW-25,TEXT);
        text(g,row.subtitle(),x2+6,y+20,rightW-12,MUTED);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        frame(g,mx,my);
        if(page.equals("Overview")){
            g.fill(x1,37,x1+9,46,GOLD);
            g.fill(x1+1,38,x1+8,45,accent());
            text(g,view.faction(),x1+13,38,leftW-13,GOLD);
            text(g,view.settings().getOrDefault("online","0")+" / "+view.memberCount()+" online",x1,53,leftW,GOOD);
            if(!view.description().isBlank())text(g,view.description(),x1,66,leftW,MUTED);
            text(g,"Territory",x2,38,rightW,GOLD);
            text(g,view.claimCount()+" / "+view.claimLimit()+" claims",x2,51,rightW,TEXT);
            g.fill(x2,63,x2+rightW,70,INK);
            if(view.claimLimit()>0){
                int used=Math.clamp((long)(rightW-2)*view.claimCount()/view.claimLimit(),0,rightW-2);
                g.fill(x2+1,64,x2+1+used,69,view.claimCount()>=view.claimLimit()?WARN:GOLD);
            }
            text(g,"Community",x2,81,rightW,GOLD);
            if(journalHeight()>=222)JournalArt.fortress(g,x2,journalHeight()-36,rightW,accent());
            var online=online();onlineOffset=clampOffset(onlineOffset,online.size(),onlineRows());
            if(online.isEmpty())text(g,"No players online",x1+5,onlineStart()+4,leftW-BAR-10,MUTED);
            for(int i=0;i<onlineRows()&&onlineOffset+i<online.size();i++){
                Row member=online.get(onlineOffset+i);int y=onlineStart()+i*onlineStep(),w=leftW-BAR-2;
                listCard(g,x1,y,w,onlineStep()-2,false,false);
                String role=member.data().getOrDefault("highestRole","Members");
                int rw=Math.min(w/2,font.width(role));String fittedRole=font.plainSubstrByWidth(role,rw);
                text(g,member.title(),x1+5,y+4,w-rw-13,TEXT);
                text(g,fittedRole,x1+w-5-font.width(fittedRole),y+4,rw,GOLD);
            }
        }else if(page.equals("Territory"))drawTerritory(g,mx,my);
        else if(page.equals("Settings")){
            text(g,"Management",x1,38,leftW,GOLD);
            text(g,"History",x2,38,rightW,GOLD);
            text(g,"Recruitment",x1,111,leftW,GOLD);
            text(g,view.settings().getOrDefault("recruitment","-"),x1,124,leftW,TEXT);
            text(g,"Map visibility",x2,111,rightW,GOLD);
            text(g,view.settings().getOrDefault("mapVisibility","-"),x2,124,rightW,TEXT);
            if(journalHeight()>=222)JournalArt.fortress(g,x2,journalHeight()-36,rightW,accent());
        }else{
            text(g,filtered.size()==1?"1 result":filtered.size()+" results",x1,38,leftW,GOLD);
            if(filtered.isEmpty())text(g,query.isBlank()?"No entries":"No matches",x1+5,83,leftW-10,MUTED);
            boolean actions=switch(page){
                case "Directory" -> !view.member();
                case "Roles","Members","Locations","Individual Permissions" -> true;
                default -> false;
            };
            text(g,actions?"Actions":"Browse",x2,38,rightW,GOLD);
            int y=page.equals("Members")?104:actions?80:52;
            preview(g,mx,my,y);
            if(y+90<=journalHeight()-(page.equals(section())?36:59))
                JournalArt.fortress(g,x2,journalHeight()-(page.equals(section())?36:59),rightW,accent());
        }
        endFrame(g);super.render(g,mx,my,partial);
        if(page.equals("Territory")&&inMap(mx-originX(),my-originY())){
            int wx=(int)Math.floor(worldX(mx-originX())),wz=(int)Math.floor(worldZ(my-originY()));
            g.renderTooltip(font,Component.literal("World X/Z: "+wx+", "+wz+" | Chunk X/Z: "+(wx>>4)+", "+(wz>>4)),mx,my);
        }else textTooltip(g,mx,my);
    }
}
