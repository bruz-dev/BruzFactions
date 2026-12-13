package com.bruz.factions.client.gui;

import com.bruz.factions.gui.GuiView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

abstract class FactionPanel extends Screen {
    protected GuiView view;
    protected String feedback="";
    protected static final int BG=0xFF392419,PANEL=0xFFEED5A3,LINE=0xFFAE8350,TEXT=0xFF41291A,MUTED=0xFF79593E;
    FactionPanel(String title,GuiView view){super(Component.literal(title));this.view=view;}
    void update(GuiView next){view=next;rebuildWidgets();}
    int accent(){var format=ChatFormatting.getByName(view.color());Integer rgb=format==null?null:format.getColor();return 0xFF000000|(rgb==null?0x80B8C9:rgb);}
    void text(GuiGraphics g,String s,int x,int y,int w,int color){g.drawString(font,font.plainSubstrByWidth(s==null?"":s,Math.max(0,w)),x,y,color,false);}
    /**
     * Screen.render invokes renderBackground before drawing widgets. Journal
     * subclasses already draw their frame and labels before calling super.render,
     * so the vanilla background pass would blur those foreground elements.
     * frame() supplies the journal's own background and world dimming instead.
     */
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        // Intentionally empty: no late blur or darkening over the journal.
    }
    int bookRight(){return width-7;}
    void frame(GuiGraphics g){
        int r=bookRight(),b=height-7,m=(r+7)/2;
        g.fill(0,0,width,height,0x990C0805);
        g.fill(5,8,r+3,b+3,0xFF21130D);
        g.fill(5,5,r,b,0xFF64351E);
        g.fill(7,7,r-2,b-2,0xFFAD773D);
        g.fill(10,10,r-5,b-5,0xFF80502C);
        g.fill(12,12,r-7,b-7,0xFFE1BD83);
        g.fill(14,13,r-9,b-9,0xFFFAE5B7);
        g.fill(15,15,r-10,b-11,0xFFF3DBAB);
        g.fill(m-3,13,m+3,b-9,0xFFB38450);
        g.fill(m-1,13,m+1,b-9,0xFF775032);
        g.fill(16,16,m-5,17,0xFFC69B64);g.fill(m+5,16,r-11,17,0xFFC69B64);
        g.fill(16,b-13,m-5,b-12,0xFFC69B64);g.fill(m+5,b-13,r-11,b-12,0xFFC69B64);
        for(int i=0;i<4;i++){
            int x=(i%2==0?7:r-17),y=(i<2?7:b-17);
            g.fill(x,y,x+10,y+10,0xFF50301B);
            g.fill(x+1,y+1,x+9,y+9,0xFFD4A456);
            g.fill(x+3,y+3,x+7,y+7,0xFFF9D98B);
            g.fill(x+4,y+4,x+6,y+6,0xFF89531F);
        }
        text(g,getTitle().getString(),20,20,r-40,TEXT);
        g.fill(19,31,r-14,32,LINE);
        g.fill(18,height-27,r-13,height-17,0xFFE6C995);
        text(g,feedback.isEmpty()?"Esc: close  |  Server-authorized changes":feedback,21,height-26,r-45,MUTED);
    }
    Button button(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=new FlatButton(x,y,Math.max(1,w),h,Component.literal(title),v->action.run(),accent());
        b.active=enabled;b.setTooltip(Tooltip.create(Component.literal(title)));addRenderableWidget(b);return b;
    }
    /** Journal widgets retain vanilla keyboard and narration behaviour. */
    static final class FlatButton extends Button {
        private final int accent;
        FlatButton(int x,int y,int w,int h,Component label,OnPress action,int accent){super(x,y,w,h,label,action,DEFAULT_NARRATION);this.accent=accent;}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hover=active&&isHoveredOrFocused();
            g.fill(x,y,x+w,y+h,active?(hover?0xFFF8E8BE:0xFFE5C38A):0xFFD6BA8F);
            g.fill(x,y,x+w,y+1,hover?0xFF9D682F:0xFFBC945D);
            g.fill(x,y+h-1,x+w,y+h,hover?0xFF9D682F:0xFFAD824E);
            if(isFocused())g.fill(x,y,x+2,y+h,accent);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String[] lines=getMessage().getString().split("\\n",2);
            String label=font.plainSubstrByWidth(lines[0],Math.max(0,w-10));
            int color=active?TEXT:0xFF957F62;
            if(label.contains(" | ALLOW"))color=0xFF356437;else if(label.contains(" | DENY"))color=0xFF993D2C;
            if(lines.length>1&&h>=24){g.drawString(font,label,x+5,y+5,color,false);g.drawString(font,font.plainSubstrByWidth(lines[1],Math.max(0,w-10)),x+5,y+16,MUTED,false);}else g.drawString(font,label,x+5,y+(h-8)/2,color,false);
        }
    }
    Button bookmark(int x,int y,int w,int h,String label,boolean selected,Runnable action){
        Button b=new BookmarkButton(x,y,w,h,Component.literal(label),v->action.run(),selected);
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
            g.fill(xx,yy,xx+getWidth(),yy+getHeight(),0xFF57351F);
            g.fill(xx+1,yy+1,xx+getWidth()-1,yy+getHeight()-1,selected?0xFF42734D:hover?0xFF9D6937:0xFF78502E);
            g.fill(xx+2,yy+2,xx+getWidth()-2,yy+3,0xFFD7AD65);
            g.fill(xx+2,yy+getHeight()-3,xx+getWidth()-2,yy+getHeight()-2,0xFFD7AD65);
            if(selected)g.fill(xx+2,yy+3,xx+4,yy+getHeight()-3,0xFFF3D78A);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String text=font.plainSubstrByWidth(getMessage().getString(),Math.max(0,getWidth()-10));
            g.drawString(font,text,xx+6,yy+(getHeight()-8)/2,0xFFF5E4BE,false);
        }
    }
    void send(String command){
        var connection=minecraft.getConnection();
        if(connection==null){feedback="Not connected.";return;}
        feedback="Request sent...";
        connection.sendCommand(command);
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
    void confirm(String question,Runnable action){minecraft.setScreen(new ConfirmScreen(ok->{minecraft.setScreen(this);if(ok)action.run();},Component.literal(question),Component.literal("This action changes the server's faction data.")));}
    void choose(String title,java.util.List<String> values,Consumer<String> chosen){minecraft.setScreen(new ChoicePanel(this,title,values,chosen));}
    @Override public boolean isPauseScreen(){return false;}
}
