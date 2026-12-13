package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.IntConsumer;
import java.util.ArrayList;
import java.util.List;

abstract class FactionPanel extends Screen {
    protected GuiView view;
    protected String feedback="";
    protected static final int BG=0xFF231A15,PANEL=0xFF332820,LINE=0xFF806546,TEXT=0xFFF0DFC1,MUTED=0xFFC0AA8B,GOLD=0xFFE0B978,LIST_BG=0xFF211913,CARD=0xFF403127,CARD_EDGE=0xFF614B38;
    static final int ROW=24, ROW_H=20, DOUBLE_ROW=32, BAR=8;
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
    static void border(GuiGraphics g,int x,int y,int w,int h,int color){
        if(w<2||h<2)return;
        g.fill(x,y,x+w,y+1,color);g.fill(x,y+h-1,x+w,y+h,color);
        g.fill(x,y+1,x+1,y+h-1,color);g.fill(x+w-1,y+1,x+w,y+h-1,color);
    }
    static void listCard(GuiGraphics g,int x,int y,int w,int h,boolean selected,boolean category){
        g.fill(x,y,x+w,y+h,selected?0xFF6B5033:category?0xFF4C3829:CARD);
        border(g,x,y,w,h,selected?GOLD:category?LINE:CARD_EDGE);
        if(category)g.fill(x+1,y+1,x+3,y+h-1,GOLD);
    }
    private void drawListFrames(GuiGraphics g){
        for(var s:scrolls){
            g.fill(s.x-2,s.y-2,s.x+s.w+1,s.y+s.h+1,LIST_BG);
            border(g,s.x-2,s.y-2,s.w+3,s.h+3,LINE);
            border(g,s.x-1,s.y-1,s.w+1,s.h+1,0xFF4F3C2C);
            g.fill(s.x-2,s.y-2,s.x+3,s.y-1,GOLD);g.fill(s.x+s.w-4,s.y+s.h,s.x+s.w+1,s.y+s.h+1,GOLD);
        }
    }
    static Component heading(String value){return Component.literal(value.toUpperCase(Locale.ROOT)).withStyle(st->st.withFont(ResourceLocation.fromNamespaceAndPath("bruzfactions","journal_title")));}
    static void fancy(GuiGraphics g,net.minecraft.client.gui.Font font,String value,int x,int y,int w,float maxScale,int color){
        Component title=heading(value);
        int tw=font.width(title);if(tw<=0||w<=0)return;
        float scale=Math.min(maxScale,(float)w/tw);
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale,scale,1);
        g.drawString(font,title,0,0,color,false);g.pose().popPose();
    }
    private void drawControls(GuiGraphics g){
        for(var f:fields){
            g.fill(f.x,f.y,f.x+f.w,f.y+f.h,LINE);
            g.fill(f.x+1,f.y+1,f.x+f.w-1,f.y+f.h-1,f.field.isFocused()?0xFF31241B:0xFF211811);
            g.fill(f.x+1,f.y+1,f.x+f.w-1,f.y+2,0xFF160F0B);
            if(f.field.isFocused())g.fill(f.x,f.y+f.h-1,f.x+f.w,f.y+f.h,GOLD);
        }
        for(var s:scrolls){
            int x=s.barX(),y=s.y,h=s.h;
            g.fill(x+2,y,x+6,y+h,0xFF4B3829);
            if(s.max()>0){
                int top=s.top();
                g.fill(x+1,top,x+7,top+s.thumb(),0xFF88734F);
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
        g.fill(0,0,width,height,0x44080A0D);
        g.pose().pushPose();g.pose().translate(originX(),originY(),0);
        int l=bookLeft(),r=bookRight(),b=journalHeight()-7,m=bookMiddle();
        g.fill(l+3,9,r+3,b+3,0xAA07080A);
        g.fill(l,5,r,b,0xFF20150F);
        g.fill(l+1,6,r-1,b-1,0xFF795032);
        g.fill(l+3,8,r-3,b-3,0xFF715333);
        g.fill(l+5,10,r-5,b-5,0xFFA17A4C);
        g.fill(l+7,11,r-7,b-7,0xFF59412D);
        g.fill(l+9,13,r-9,b-9,PANEL);
        g.fill(l+10,14,r-10,b-10,PANEL);
        g.fill(l+12,15,r-12,16,0xFF594332);
        g.fill(l+10,b-11,r-10,b-10,0xFF251B14);
        // Subtle, deterministic worn leather and paper flecks, away from the text area.
        for(int i=0;i<32;i++){int px=l+6+Math.floorMod(i*53+17,Math.max(1,r-l-12));int py=i%2==0?9:b-9;g.fill(px,py,px+1+(i%3),py+1,i%3==0?0xFF916A42:0xFF4F3522);}
        if(spread()){
            g.fill(m-4,13,m+4,b-9,0xFF30231B);
            g.fill(m-2,13,m+2,b-9,0xFF251B14);
            g.fill(m-1,13,m,b-9,0xFF1D130E);
            g.fill(m+2,13,m+3,b-9,0xFF654B35);
        }
        for(int i=0;i<4;i++){
            int x=i%2==0?l+3:r-11,y=i<2?8:b-11;
            g.fill(x,y,x+8,y+5,0xFF685438);
            g.fill(x+1,y+1,x+7,y+4,0xFFB3925D);
            g.fill(x+3,y+1,x+5,y+4,GOLD);
        }
        int x=l+15;
        text(g,getTitle().getString(),x,20,(spread()?m:r)-x-10,TEXT);
        g.fill(x,31,spread()?m-8:r-13,32,LINE);
        if(spread())g.fill(m+8,31,r-13,32,LINE);
        drawListFrames(g);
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
    Button rowButton(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=button(x,y,w,h,title,enabled,action);((FlatButton)b).card=true;return b;
    }
    Button centerButton(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=button(x,y,w,h,title,enabled,action);((FlatButton)b).center=true;return b;
    }
    static void categoryButton(Button b,boolean category){((FlatButton)b).category=category;}
    static void permissionState(Button b,String state){((FlatButton)b).trailing=state;}
    static void selectedButton(Button b,boolean selected){((FlatButton)b).selected=selected;}
    /** Journal widgets retain vanilla keyboard and narration behaviour. */
    static final class FlatButton extends Button {
        private final int accent;
        private boolean card,center,category,selected;
        private String trailing="";
        FlatButton(int x,int y,int w,int h,Component label,OnPress action,int accent){super(x,y,w,h,label,action,DEFAULT_NARRATION);this.accent=accent;}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hover=active&&isHoveredOrFocused();
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String[] lines=getMessage().getString().split("\\n",2);
            int reserve=trailing.isEmpty()?0:font.width(trailing)+8;
            String label=fit(font,lines[0],Math.max(0,w-10-reserve));
            boolean danger=lines[0].matches("(?i)^(delete|disband|unclaim|kick|ban|leave|transfer|revoke).*");
            int ink=active?(danger?0xFFF09891:GOLD):0xFF9C846B;
            if(lines[0].contains(" | ALLOW")||lines[0].equalsIgnoreCase("allow"))ink=active?0xFF9DD2A0:0xFF9C846B;
            else if(lines[0].contains(" | DENY")||lines[0].equalsIgnoreCase("deny"))ink=active?0xFFF09891:0xFF9C846B;
            if(card){listCard(g,x,y,w,h,selected||hover,category);if(!danger&&!lines[0].contains(" | ALLOW")&&!lines[0].contains(" | DENY")&&!lines[0].equalsIgnoreCase("allow")&&!lines[0].equalsIgnoreCase("deny"))ink=active?(category?GOLD:TEXT):MUTED;}
            else if(hover){g.fill(x,y,x+w,y+h,0x336D4D31);g.fill(x,y+3,x+2,y+h-3,GOLD);}
            if(isFocused())g.fill(x,y+h-1,x+w,y+h,0xFFAD793F);
            int ty=lines.length>1&&h>=24?y+5:y+(h-8)/2,tx=center?x+(w-font.width(label))/2:x+5;
            g.drawString(font,label,tx,ty,ink,false);
            if(!trailing.isEmpty())g.drawString(font,trailing,x+w-5-font.width(trailing),ty,trailing.equalsIgnoreCase("allow")?0xFF9DD2A0:trailing.equalsIgnoreCase("deny")?0xFFF09891:MUTED,false);
            if(active&&!card&&!label.isEmpty())g.fill(tx,ty+9,tx+font.width(label),ty+10,ink);
            if(lines.length>1&&h>=24)g.drawString(font,fit(font,lines[1],Math.max(0,w-10)),x+5,y+17,MUTED,false);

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
            g.fill(xx,yy,xx+w,yy+h,0xFF20150F);
            g.fill(xx+1,yy+1,xx+w-1,yy+h-1,selected?0xFF62472D:hover?0xFF503A29:0xFF35261D);
            g.fill(xx+2,yy+2,xx+w-2,yy+3,selected?GOLD:LINE);
            g.fill(xx+2,yy+h-3,xx+w-2,yy+h-2,0xFF211913);
            if(selected||hover)g.fill(xx+2,yy+3,xx+4,yy+h-3,GOLD);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            g.enableScissor(xx+2,yy+2,xx+w-2,yy+h-2);
            fancy(g,font,getMessage().getString(),xx+5,yy+(h-9)/2,w-10,0.95f,selected?GOLD:TEXT);
            g.disableScissor();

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
