package com.bruz.factions.client.gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

final class TextPanel extends FactionPanel {
    private final FactionPanel parent;private final String initial;private final int max;private final Consumer<String> save;
    private EditBox field;
    TextPanel(FactionPanel parent,String title,String initial,int max,Consumer<String> save){super(title,parent.view);this.parent=parent;this.initial=initial;this.max=max;this.save=save;}
    @Override protected void init(){int w=Math.min(journalWidth()-44,340),x=(journalWidth()-w)/2,y=journalHeight()/2-12;
        field=field(x,y,w,22,Component.literal("Value"));field.setMaxLength(max);field.setValue(initial);addRenderableWidget(field);setInitialFocus(field);
        button(x,y+30,w,20,"Save entry",true,this::saveEntry);
    }
    private void saveEntry(){String v=field.getValue();minecraft.setScreen(parent);save.accept(v);}
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(key==257||key==335){saveEntry();return true;}return super.keyPressed(key,scan,modifiers);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){frame(g,mx,my);int w=Math.min(journalWidth()-44,340),x=(journalWidth()-w)/2;fieldRule(g,x,journalHeight()/2+10,w);text(g,"Enter to save / Esc to return",x,journalHeight()/2+44,w,MUTED);endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);}
    @Override public void onClose(){minecraft.setScreen(parent);}
}
