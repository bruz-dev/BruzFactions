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
    protected static final int BG=0xFF14191F,PANEL=0xFF202832,LINE=0xFF394653,TEXT=0xFFE8EEF3,MUTED=0xFF9EAFBC;
    FactionPanel(String title,GuiView view){super(Component.literal(title));this.view=view;}
    void update(GuiView next){view=next;rebuildWidgets();}
    int accent(){var format=ChatFormatting.getByName(view.color());Integer rgb=format==null?null:format.getColor();return 0xFF000000|(rgb==null?0x80B8C9:rgb);}
    void text(GuiGraphics g,String s,int x,int y,int w,int color){g.drawString(font,font.plainSubstrByWidth(s==null?"":s,Math.max(0,w)),x,y,color,false);}
    void frame(GuiGraphics g){g.fill(0,0,width,height,BG);g.fill(0,0,width,29,PANEL);g.fill(0,28,width,29,accent());g.fill(0,height-20,width,height,PANEL);text(g,"BRUZ / "+getTitle().getString(),9,10,width-86,TEXT);text(g,feedback.isEmpty()?"Esc to return  |  Changes are validated by the server":feedback,8,height-14,width-16,MUTED);}
    Button button(int x,int y,int w,int h,String title,boolean enabled,Runnable action){
        Button b=new FlatButton(x,y,Math.max(1,w),h,Component.literal(title),v->action.run(),accent());
        b.active=enabled;b.setTooltip(Tooltip.create(Component.literal(title)));addRenderableWidget(b);return b;
    }
    /** Flat industrial-themed widgets keep vanilla keyboard and narration behaviour. */
    static final class FlatButton extends Button {
        private final int accent;
        FlatButton(int x,int y,int w,int h,Component label,OnPress action,int accent){super(x,y,w,h,label,action,DEFAULT_NARRATION);this.accent=accent;}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hover=active&&isHoveredOrFocused();
            g.fill(x,y,x+w,y+h,active?(hover?0xFF344858:0xFF283541):0xFF202832);
            g.fill(x,y,x+w,y+1,hover?accent:0xFF394653);
            g.fill(x,y+h-1,x+w,y+h,hover?accent:0xFF192027);
            if(isFocused())g.fill(x,y,x+2,y+h,accent);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            String label=font.plainSubstrByWidth(getMessage().getString(),Math.max(0,w-10));
            int color=active?TEXT:0xFF75848F;
            if(label.contains(" | ALLOW"))color=0xFFA5D9B4;else if(label.contains(" | DENY"))color=0xFFE5AAAA;
            g.drawString(font,label,x+5,y+(h-8)/2,color,false);
        }
    }
    void send(String command){
        var connection=minecraft.getConnection();
        if(connection==null){feedback="Not connected.";return;}
        feedback="Request sent...";
        connection.sendCommand(command);
        refresh();
    }
    void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui refresh");}
    static String q(String value){return "\""+value.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
    void prompt(String title,String initial,int max,Consumer<String> onSave){minecraft.setScreen(new TextPanel(this,title,initial,max,onSave));}
    void confirm(String question,Runnable action){minecraft.setScreen(new ConfirmScreen(ok->{minecraft.setScreen(this);if(ok)action.run();},Component.literal(question),Component.literal("This action changes the server's faction data.")));}
    void choose(String title,java.util.List<String> values,Consumer<String> chosen){minecraft.setScreen(new ChoicePanel(this,title,values,chosen));}
    @Override public boolean isPauseScreen(){return false;}
}
