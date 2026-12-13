package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.IntConsumer;
import java.util.ArrayList;
import java.util.List;

abstract class FactionPanel extends Screen {
    protected GuiView view;
    protected String feedback="";
    protected static final int BG=0xFF392419,PANEL=0xFFF1DEB7,LINE=0xFFB99A68,TEXT=0xFF39281D,MUTED=0xFF705C45;
    static final int ROW=22, ROW_H=20, DOUBLE_ROW=26, BAR=8;
    private record FieldBounds(EditBox field,int x,int y,int w,int h){}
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
    private void drawControls(GuiGraphics g){
        for(var f:fields){
            g.fill(f.x,f.y,f.x+f.w,f.y+f.h,0xFF795A3D);
            g.fill(f.x+1,f.y+1,f.x+f.w-1,f.y+f.h-1,f.field.isFocused()?0xFF49382B:0xFF382B22);
            g.fill(f.x+1,f.y+1,f.x+f.w-1,f.y+2,0xFF231A14);
            if(f.field.isFocused())g.fill(f.x,f.y+f.h-1,f.x+f.w,f.y+f.h,0xFFE0B66C);
        }
        for(var s:scrolls){
            int x=s.barX(),y=s.y,h=s.h;
            g.fill(x+2,y,x+6,y+h,0xFFDCC49B);
            if(s.max()>0){
                int top=s.top();
                g.fill(x+1,top,x+7,top+s.thumb(),0xFF977348);
                g.fill(x+2,top+1,x+3,top+s.thumb()-1,0xFFCAAA73);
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
    int journalWidth(){return Math.max(1,Math.min(438,width-12));}
    int journalHeight(){return Math.max(1,Math.min(248,Math.min(height-8,Math.max(184,height*4/5))));}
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
        g.fill(0,0,width,height,0x330C0805);
        g.pose().pushPose();g.pose().translate(originX(),originY(),0);
        int l=bookLeft(),r=bookRight(),b=journalHeight()-7,m=bookMiddle();
        g.fill(l+3,9,r+3,b+3,0x9921130D);
        g.fill(l,5,r,b,0xFF37251C);
        g.fill(l+1,6,r-1,b-1,0xFF795032);
        g.fill(l+3,8,r-3,b-3,0xFFA87946);
        g.fill(l+5,10,r-5,b-5,0xFFC6A16D);
        g.fill(l+7,11,r-7,b-7,0xFFE2C393);
        g.fill(l+9,13,r-9,b-9,PANEL);
        g.fill(l+10,14,r-10,b-10,0xFFF5E3BD);
        g.fill(l+12,15,r-12,16,0xFFFBEDCD);
        g.fill(l+10,b-11,r-10,b-10,0xFFDBC092);
        if(spread()){
            g.fill(m-4,13,m+4,b-9,0xFFE2C89C);
            g.fill(m-2,13,m+2,b-9,0xFFC7A577);
            g.fill(m-1,13,m,b-9,0xFF94704B);
            g.fill(m+2,13,m+3,b-9,0xFFFBEBCD);
        }
        for(int i=0;i<4;i++){
            int x=i%2==0?l+3:r-11,y=i<2?8:b-11;
            g.fill(x,y,x+8,y+5,0xFF936536);
            g.fill(x+1,y+1,x+7,y+4,0xFFDDB574);
            g.fill(x+3,y+1,x+5,y+4,0xFFFBE0A2);
        }
        int x=l+15;
        text(g,getTitle().getString(),x,20,(spread()?m:r)-x-10,TEXT);
        g.fill(x,31,spread()?m-8:r-13,32,LINE);
        if(spread())g.fill(m+8,31,r-13,32,LINE);
        int fy=journalHeight()-28;
        if(!feedback.isEmpty()){g.fill(x,fy-3,r-13,fy-2,LINE);text(g,feedback,x,fy,r-x-13,MUTED);}
    }
    void endFrame(GuiGraphics g){drawControls(g);g.pose().popPose();}
    void textTooltip(GuiGraphics g,int mx,int my){if(clippedText!=null)g.renderTooltip(font,Component.literal(clippedText),mx,my);}
    EditBox field(int x,int y,int w,int h,Component label){
        EditBox box=new EditBox(font,originX()+x+5,originY()+y+(h-8)/2,Math.max(1,w-10),8,label);
        box.setBordered(false);box.setTextColor(0xFFF9EEDB);box.setTextColorUneditable(0xFFB8A58D);
        fields.add(new FieldBounds(box,x,y,w,h));
        return box;
    }
    Button button(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=new FlatButton(originX()+x,originY()+y,Math.max(1,w),h,Component.literal(title),v->action.run(),accent());
        b.active=enabled;b.setTooltip(Tooltip.create(Component.literal(title)));addRenderableWidget(b);return b;
    }
    /** Journal widgets retain vanilla keyboard and narration behaviour. */
    static final class FlatButton extends Button {
        private final int accent;
        FlatButton(int x,int y,int w,int h,Component label,OnPress action,int accent){super(x,y,w,h,label,action,DEFAULT_NARRATION);this.accent=accent;}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hover=active&&isHoveredOrFocused();
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String[] lines=getMessage().getString().split("\\n",2);
            String label=fit(font,lines[0],Math.max(0,w-10));
            boolean danger=lines[0].matches("(?i)^(delete|disband|unclaim|kick|ban|leave|transfer|revoke).*");
            int ink=active?(danger?0xFF923D32:0xFF594021):0xFF9B896C;
            if(lines[0].contains(" | ALLOW")||lines[0].equalsIgnoreCase("allow"))ink=active?0xFF356437:0xFF9B896C;
            else if(lines[0].contains(" | DENY")||lines[0].equalsIgnoreCase("deny"))ink=active?0xFF923D32:0xFF9B896C;
            if(hover){g.fill(x,y,x+w,y+h,0x22AB7944);g.fill(x,y+3,x+2,y+h-3,0xFFAD793F);}
            if(isFocused())g.fill(x,y+h-1,x+w,y+h,0xFFAD793F);
            int ty=lines.length>1&&h>=24?y+4:y+(h-8)/2;
            g.drawString(font,label,x+5,ty,ink,false);
            if(active&&!label.isEmpty())g.fill(x+5,ty+9,x+5+font.width(label),ty+10,ink);
            if(lines.length>1&&h>=24)g.drawString(font,fit(font,lines[1],Math.max(0,w-10)),x+5,y+15,MUTED,false);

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
            g.fill(xx+2,yy+2,xx+w,yy+h+1,0x66302118);
            g.fill(xx,yy,xx+w,yy+h,0xFF543828);
            g.fill(xx+1,yy+1,xx+w-1,yy+h-1,selected?0xFF58644A:hover?0xFF9A7046:0xFF745038);
            g.fill(xx+2,yy+2,xx+w-2,yy+3,selected?0xFFF0D18C:0xFFB78D56);
            g.fill(xx+2,yy+h-3,xx+w-2,yy+h-2,0xFF4A3527);
            if(selected||hover)g.fill(xx+2,yy+3,xx+4,yy+h-3,0xFFF0D18C);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String label=fit(font,getMessage().getString(),w-10);int ty=yy+(h-8)/2;
            g.drawString(font,label,xx+6,ty,0xFFF5E4BE,false);
            g.fill(xx+6,ty+9,xx+6+font.width(label),ty+10,0xFFF5E4BE);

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
