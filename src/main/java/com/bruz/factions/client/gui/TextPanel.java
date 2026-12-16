package com.bruz.factions.client.gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

final class TextPanel extends FactionPanel {
    private final FactionPanel parent;private final String initial;private final int max;private final Consumer<String> save;
    private EditBox field;
    TextPanel(FactionPanel parent,String title,String initial,int max,Consumer<String> save){super(title,parent.view);this.parent=parent;this.initial=initial;this.max=max;this.save=save;}
    @Override int journalWidth(){return Math.min(384,super.journalWidth());}
    @Override int journalHeight(){return Math.min(160,super.journalHeight());}
    @Override String hint(){return "Enter  /  Save     Esc  /  Cancel";}
    @Override protected void init(){
        resetLayout();int w=Math.min(journalWidth()-44,340),x=(journalWidth()-w)/2,y=journalHeight()/2-20;
        String draft=field==null?initial:field.getValue();
        field=field(x,y,w,22,Component.literal("Value"));field.setMaxLength(max);field.setValue(draft);addRenderableWidget(field);setInitialFocus(field);
        int half=(w-4)/2;
        button(x,y+ROW+4,half,ROW_H,"Cancel",true,this::onClose);
        button(x+half+4,y+ROW+4,half,ROW_H,"Save entry",true,this::saveEntry);
    }
    private void saveEntry(){String v=field.getValue();minecraft.setScreen(parent);save.accept(v);}
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(field.isFocused()&&(key==257||key==335)){saveEntry();return true;}return super.keyPressed(key,scan,modifiers);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){frame(g,mx,my);
        text(g,field.getValue().length()+" / "+max+" characters",22,journalHeight()/2-34,journalWidth()-44,MUTED);
        endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);}
    @Override public void onClose(){minecraft.setScreen(parent);}
}
