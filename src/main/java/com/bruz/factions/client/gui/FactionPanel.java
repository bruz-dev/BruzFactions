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
        Button b=Button.builder(Component.literal(font.plainSubstrByWidth(title,Math.max(1,w-8))),v->action.run()).bounds(x,y,Math.max(1,w),h).build();
        b.active=enabled;b.setTooltip(Tooltip.create(Component.literal(title)));addRenderableWidget(b);return b;
    }
    void send(String command){
        var connection=minecraft.getConnection();
        if(connection==null){feedback="Not connected.";return;}
        feedback="Request sent...";
        connection.sendCommand(command);
        connection.sendCommand("f ui refresh");
    }
    void refresh(){var c=minecraft.getConnection();if(c!=null)c.sendCommand("f ui refresh");}
    static String q(String value){return "\""+value.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
    void prompt(String title,String initial,int max,Consumer<String> onSave){minecraft.setScreen(new TextPanel(this,title,initial,max,onSave));}
    void confirm(String question,Runnable action){minecraft.setScreen(new ConfirmScreen(ok->{minecraft.setScreen(this);if(ok)action.run();},Component.literal(question),Component.literal("This action changes the server's faction data.")));}
    void choose(String title,java.util.List<String> values,Consumer<String> chosen){minecraft.setScreen(new ChoicePanel(this,title,values,chosen));}
    @Override public boolean isPauseScreen(){return false;}
}
