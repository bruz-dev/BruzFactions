package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.IntConsumer;
import java.util.ArrayList;
import java.util.List;

abstract class FactionPanel extends Screen {
    protected GuiView view;
    protected String feedback="";
    // Exchange palette, with separate colours for meaning and focus.
    static final int INK=0xFF1D1010, PANEL=0xFF38201C, LINE=0xFFA46A3F,
        TEXT=0xFFFFEDD0, MUTED=0xFFCFA68F, GOLD=0xFFF7CF80, LIST_BG=0xFF241413,
        CARD=0xFF4A2B23, CARD_EDGE=0xFF70432E, GOOD=0xFFA9DEAD, WARN=0xFFFFA193;
    static final int ROW=24, ROW_H=20, DOUBLE_ROW=32, BAR=8;
    private record FieldBounds(EditBox field,int x,int y,int w,int h,boolean search){}
    private final List<FieldBounds> fields=new ArrayList<>();
    private record Scroll(int x,int y,int w,int h,int visible,IntSupplier count,IntSupplier offset,IntConsumer move){
        int max(){return Math.max(0,count.getAsInt()-visible);}
        int thumb(){return Math.min(h,Math.max(12,(int)((long)h*visible/Math.max(visible,count.getAsInt()))));}
        int travel(){return Math.max(0,h-thumb());}
        int top(){return y+(max()==0?0:(int)Math.round((double)travel()*Math.clamp(offset.getAsInt(),0,max())/max()));}
        int barX(){return x+w-BAR;}
        boolean inside(double px,double py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    }
    private final List<Scroll> scrolls=new ArrayList<>();
    private int draggedBar=-1;private double dragGrab;
    void resetLayout(){fields.clear();scrolls.clear();}
    void scrollList(int x,int y,int w,int h,int visible,IntSupplier count,IntSupplier offset,IntConsumer move){
        scrolls.add(new Scroll(x,y,w,Math.max(1,h),Math.max(1,visible),count,offset,move));
    }
    static int clampOffset(int offset,int count,int visible){return Math.clamp(offset,0,Math.max(0,count-visible));}
    static void border(GuiGraphics g,int x,int y,int w,int h,int color){
        if(w<2||h<2)return;
        g.fill(x,y,x+w,y+1,color);g.fill(x,y+h-1,x+w,y+h,color);
        g.fill(x,y+1,x+1,y+h-1,color);g.fill(x+w-1,y+1,x+w,y+h-1,color);
    }
    static void listCard(GuiGraphics g,int x,int y,int w,int h,boolean selected,boolean category){
        g.fill(x,y,x+w,y+h,selected?0xFF74412A:category?0xFF583022:CARD);
        border(g,x,y,w,h,selected?GOLD:category?LINE:CARD_EDGE);
        if(category||selected)g.fill(x+1,y+1,x+3,y+h-1,selected?GOLD:LINE);
    }
    private static void plate(GuiGraphics g,int x,int y,int w,int h,boolean active,boolean focus,boolean selected){
        g.fill(x,y,x+w,y+h,INK);
        int top=selected?0xFFF8D690:focus?0xFF985234:active?0xFF743D2A:0xFF412924;
        int bottom=selected?0xFFD9954C:focus?0xFF67321F:active?0xFF50251C:0xFF32201C;
        g.fillGradient(x+1,y+1,x+w-1,y+h-2,top,bottom);
        g.fill(x+1,y+1,x+w-1,y+2,selected?TEXT:active?LINE:CARD_EDGE);
        if(focus)border(g,x,y,w,h,selected?TEXT:GOLD);
    }
    private void drawListFrames(GuiGraphics g){
        for(var s:scrolls){
            g.fill(s.x-2,s.y-2,s.x+s.w+1,s.y+s.h+1,LIST_BG);
            border(g,s.x-2,s.y-2,s.w+3,s.h+3,LINE);
            border(g,s.x-1,s.y-1,s.w+1,s.h+1,CARD_EDGE);
            g.fill(s.x-2,s.y-2,s.x+3,s.y-1,GOLD);g.fill(s.x+s.w-4,s.y+s.h,s.x+s.w+1,s.y+s.h+1,GOLD);
        }
    }
    private void drawControls(GuiGraphics g){
        for(var f:fields){
            boolean focus=f.field.isFocused();
            g.fill(f.x,f.y,f.x+f.w,f.y+f.h,focus?0xFF311B17:LIST_BG);
            border(g,f.x,f.y,f.w,f.h,focus?GOLD:LINE);
            g.fill(f.x+1,f.y+1,f.x+f.w-1,f.y+2,INK);
            if(f.search)JournalArt.SEARCH.draw(g,f.x+5,f.y+(f.h-9)/2,focus?GOLD:MUTED);
        }
        for(var s:scrolls){
            int x=s.barX(),y=s.y,h=s.h;

            if(s.max()>0){
                int top=s.top();
                g.fill(x+2,y,x+6,y+h,INK);
                g.fill(x+1,top,x+7,top+s.thumb(),LINE);
                g.fill(x+2,top+1,x+3,top+s.thumb()-1,GOLD);
            }
        }
    }
    private void moveBar(Scroll s,double py){
        if(s.travel()>0){int next=Math.clamp((int)Math.round((py-s.y-dragGrab)*s.max()/s.travel()),0,s.max());if(next!=s.offset.getAsInt())s.move.accept(next);}
    }
    boolean scrollClick(double mx,double my,int button){
        if(button!=0)return false;
        double x=mx-originX(),y=my-originY();
        for(int i=0;i<scrolls.size();i++){
            Scroll s=scrolls.get(i);
            if(s.max()==0||!s.inside(x,y)||x<s.barX())continue;
            draggedBar=i;dragGrab=y>=s.top()&&y<s.top()+s.thumb()?y-s.top():s.thumb()/2.0;
            moveBar(s,y);return true;
        }
        return false;
    }
    boolean scrollDrag(double my,int button){
        if(button!=0||draggedBar<0||draggedBar>=scrolls.size())return false;
        moveBar(scrolls.get(draggedBar),my-originY());return true;
    }
    boolean scrollRelease(int button){if(button==0&&draggedBar>=0){draggedBar=-1;return true;}return false;}
    @Override public boolean mouseClicked(double x,double y,int button){
        if(scrollClick(x,y,button))return true;
        if(button==0)for(var f:fields){
            double lx=x-originX(),ly=y-originY();
            if(lx>=f.x&&lx<f.x+f.w&&ly>=f.y&&ly<f.y+f.h){
                double fx=Math.clamp(x,f.field.getX(),f.field.getX()+f.field.getWidth()-1);
                return super.mouseClicked(fx,f.field.getY()+4,button);
            }
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){return scrollDrag(y,button)||super.mouseDragged(x,y,button,dx,dy);}
    @Override public boolean mouseReleased(double x,double y,int button){return scrollRelease(button)||super.mouseReleased(x,y,button);}
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        if(vertical!=0)for(var s:scrolls)if(s.inside(mx-originX(),my-originY())){
            int next=clampOffset(s.offset.getAsInt()+(int)Math.copySign(Math.max(1,Math.ceil(Math.abs(vertical))),-vertical),s.count.getAsInt(),s.visible);
            if(next!=s.offset.getAsInt())s.move.accept(next);
            return true;
        }
        return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    private String clippedText; private int localMouseX,localMouseY;
    FactionPanel(String title,GuiView view){super(Component.literal(title));this.view=view;}
    void update(GuiView next){view=next;rebuildWidgets();}
    int accent(){var format=ChatFormatting.getByName(view.color());Integer rgb=format==null?null:format.getColor();return 0xFF000000|(rgb==null?0x80B8C9:rgb);}
    // Every journal screen shares a bounded, centered coordinate space. Widgets
    // remain in screen coordinates so vanilla input, focus and narration work.
    int journalWidth(){return Math.max(1,Math.min(484,width-12));}
    int journalHeight(){return Math.max(1,Math.min(284,height-12));}
    int originX(){return (width-journalWidth())/2;}
    int originY(){return (height-journalHeight())/2;}
    int bookLeft(){return 5;}
    int bookRight(){return journalWidth()-7;}
    int bookMiddle(){return (bookLeft()+bookRight())/2;}
    boolean spread(){return false;}
    static String fit(net.minecraft.client.gui.Font font,String value,int w){
        String s=value==null?"":value.replace('\n',' ').replace('\r',' ');
        if(w<=0)return "";
        if(font.width(s)<=w)return s;
        String ellipsis="...";
        return w<font.width(ellipsis)?font.plainSubstrByWidth(s,w):font.plainSubstrByWidth(s,w-font.width(ellipsis))+ellipsis;
    }
    void text(GuiGraphics g,String s,int x,int y,int w,int color){
        if(y<16||y+9>journalHeight()-14)return;
        int available=Math.max(0,Math.min(w,bookRight()-12-x));
        String full=s==null?"":s;String label=fit(font,full,available);
        g.drawString(font,label,x,y,color,false);
        if(!label.equals(full)&&localMouseX>=x&&localMouseX<x+available&&localMouseY>=y&&localMouseY<y+10)clippedText=full;
    }
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){}
    void frame(GuiGraphics g,int mx,int my){
        clippedText=null;localMouseX=mx-originX();localMouseY=my-originY();
        g.fillGradient(0,0,width,height,0x66150B08,0xB00D0706);
        g.pose().pushPose();g.pose().translate(originX(),originY(),0);
        int l=bookLeft(),r=bookRight(),b=journalHeight()-7,m=bookMiddle();
        int fy=journalHeight()-28;
        g.fill(l+3,9,r+3,b+3,0x990B0605);
        g.fill(l,5,r,b,INK);
        g.fillGradient(l+2,7,r-2,b-2,0xFF935031,0xFF51281C);
        border(g,l+3,8,r-l-6,b-11,LINE);
        g.fill(l+7,12,r-7,b-7,INK);
        g.fillGradient(l+8,13,r-8,31,0xFF673222,0xFF472219);
        g.fill(l+8,31,r-8,32,LINE);
        g.fillGradient(l+8,32,r-8,fy-4,PANEL,0xFF2D1917);
        if(spread()){
            g.fill(m-1,32,m+1,fy-4,INK);
            g.fill(m+1,32,m+2,fy-4,CARD_EDGE);
        }
        for(int i=0;i<4;i++){
            int x=i%2==0?l+3:r-10,y=i<2?8:b-10;
            g.fill(x,y,x+7,y+7,INK);
            g.fill(x+1,y+1,x+6,y+6,LINE);
            g.fill(x+2,y+2,x+5,y+5,GOLD);
            g.fill(x+2,y+2,x+4,y+3,TEXT);
        }
        int x=l+15;
        JournalArt.BANNER.draw(g,x,18,GOLD);
        text(g,header(),x+14,18,r-x-28,TEXT);
        drawListFrames(g);
        g.fill(l+8,fy-4,r-8,fy-3,CARD_EDGE);
        text(g,feedback.isEmpty()?hint():feedback,x,fy,r-x-13,feedback.isEmpty()?MUTED:GOLD);
    }
    String header(){return getTitle().getString();}
    String hint(){return "Esc  /  Back";}
    void endFrame(GuiGraphics g){drawControls(g);g.pose().popPose();}
    void textTooltip(GuiGraphics g,int mx,int my){if(clippedText!=null)g.renderTooltip(font,Component.literal(clippedText),mx,my);}
    EditBox field(int x,int y,int w,int h,Component label){
        boolean search=label.getString().startsWith("Search");
        int inset=search?19:5;
        EditBox box=new EditBox(font,originX()+x+inset,originY()+y+(h-8)/2,Math.max(1,w-inset-5),8,label);
        box.setBordered(false);box.setTextColor(TEXT);box.setTextColorUneditable(0xFFB8A58D);
        fields.add(new FieldBounds(box,x,y,w,h,search));
        return box;
    }
    Button button(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=new FlatButton(originX()+x,originY()+y,Math.max(1,w),h,Component.literal(title),v->action.run());
        b.active=enabled;b.setTooltip(Tooltip.create(Component.literal(title)));addRenderableWidget(b);return b;
    }
    Button rowButton(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=button(x,y,w,h,title,enabled,action);((FlatButton)b).card=true;return b;
    }
    static void categoryButton(Button b,boolean category){((FlatButton)b).category=category;}
    static void permissionState(Button b,String state){((FlatButton)b).trailing=state;}
    static void selectedButton(Button b,boolean selected){((FlatButton)b).selected=selected;}
    /** Journal widgets retain vanilla keyboard and narration behaviour. */
    static final class FlatButton extends Button {
        private boolean card,category,selected;
        private String trailing="";
        FlatButton(int x,int y,int w,int h,Component label,OnPress action){super(x,y,w,h,label,action,DEFAULT_NARRATION);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hover=active&&isHoveredOrFocused();
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String[] lines=getMessage().getString().split("\\n",2);
            int reserve=trailing.isEmpty()?0:font.width(trailing)+12;
            int pad=w<45?3:6;
            String label=fit(font,lines[0],w-pad*2-reserve);
            int ink=category||!card?GOLD:TEXT;
            String verb=lines[0].split(" ",2)[0].toLowerCase(Locale.ROOT);
            if(lines.length==1){
                ink=switch(verb){
                    case "delete","disband","unclaim","kick","ban","leave","transfer","revoke","remove","deny" -> WARN;
                    case "allow" -> GOOD;
                    default -> ink;
                };
                if(lines[0].contains(" | ALLOW"))ink=GOOD;
                if(lines[0].contains(" | DENY"))ink=WARN;
            }
            if(!active)ink=0xFFAA9180;
            if(card){
                listCard(g,x,y,w,h,selected||hover,category);
                if(!active)g.fill(x+1,y+1,x+w-1,y+h-1,0x660F0806);
                if(selected&&hover)border(g,x,y,w,h,TEXT);
            }else plate(g,x,y,w,h,active,hover,false);
            int ty=lines.length>1&&h>=24?y+4:y+(h-8)/2;
            int tx=!card?x+(w-font.width(label))/2:x+pad;
            g.drawString(font,label,tx,ty,ink,false);
            if(!trailing.isEmpty()){
                int state=trailing.equalsIgnoreCase("allow")?GOOD:trailing.equalsIgnoreCase("deny")?WARN:MUTED;
                int left=x+w-5-font.width(trailing);
                g.fill(left-3,ty-2,x+w-2,ty+10,LIST_BG);
                g.drawString(font,trailing,left,ty,state,false);
            }
            if(lines.length>1&&h>=24)g.drawString(font,fit(font,lines[1],w-12),x+6,y+16,MUTED,false);
        }
    }
    Button bookmark(int x,int y,int w,int h,String label,boolean selected,Runnable action){
        Button b=new BookmarkButton(originX()+x,originY()+y,w,h,Component.literal(label),v->action.run(),selected);
        b.setTooltip(Tooltip.create(Component.literal(label)));addRenderableWidget(b);return b;
    }
    static final class BookmarkButton extends Button {
        private final boolean selected;
        BookmarkButton(int x,int y,int w,int h,Component label,OnPress action,boolean selected){
            super(x,y,w,h,label,action,DEFAULT_NARRATION);
            this.selected=selected;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int xx=getX(),yy=getY();boolean hover=isHoveredOrFocused();
            int w=getWidth(),h=getHeight();
            plate(g,xx,yy,w,h,true,hover,selected);
            int ink=selected?INK:hover?GOLD:TEXT;
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String label=getMessage().getString();
            JournalArt.tab(label).draw(g,xx+5,yy+(h-9)/2,selected?INK:GOLD);
            g.drawString(font,fit(font,label,w-21),xx+18,yy+(h-8)/2,ink,false);
        }
    }
    void send(String command){
        var connection=minecraft.getConnection();
        if(connection==null){feedback="Not connected.";return;}
        feedback="Request sent...";
        // These exact player operations otherwise open the CLI confirmation flow.
        // The journal action uses the same server-side permission and state checks.
        if(command.equals("f disband")||command.startsWith("f transfer ")||command.startsWith("f role delete ")||command.startsWith("f group delete "))
            connection.sendCommand("f ui execute "+command.substring(2));
        else connection.sendCommand(command);
        refresh();
    }
    void bulk(String action,java.util.Collection<String> refs,String value,String role,String node,String state){
        var req=new com.bruz.factions.JournalActions.Request(view.settings().get("factionId"),action,java.util.List.copyOf(refs),value,role,node,state);
        feedback="Request sent...";
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(com.bruz.factions.JournalActions.packet(req));
    }
    void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui refresh");}
    static String q(String value){return "\""+value.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
    void prompt(String title,String initial,int max,Consumer<String> onSave){minecraft.setScreen(new TextPanel(this,title,initial,max,onSave));}
    void choose(String title,java.util.List<String> values,Consumer<String> chosen){minecraft.setScreen(new ChoicePanel(this,title,values,chosen));}
    @Override public boolean isPauseScreen(){return false;}
}
