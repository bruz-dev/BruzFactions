package com.bruz.factions.client.gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

final class TextPanel extends FactionPanel {
    private final FactionPanel parent;private final String initial;private final int max;private final Consumer<String> save;
    private EditBox field;
    TextPanel(FactionPanel parent,String title,String initial,int max,Consumer<String> save){super(title,parent.view);this.parent=parent;this.initial=initial;this.max=max;this.save=save;}
    @Override protected void init(){int w=Math.min(width-30,340),x=(width-w)/2,y=height/2-22;
        field=new EditBox(font,x,y,w,22,Component.literal("Value"));field.setMaxLength(max);field.setValue(initial);addRenderableWidget(field);setInitialFocus(field);
        button(x,y+30,(w-6)/2,20,"Cancel",true,this::onClose);
        button(x+(w+6)/2,y+30,(w-6)/2,20,"Save",true,()->{String v=field.getValue();minecraft.setScreen(parent);save.accept(v);});
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){frame(g);text(g,getTitle().getString(),(width-Math.min(width-30,340))/2,height/2-38,width-20,TEXT);super.render(g,mx,my,partial);}
    @Override public void onClose(){minecraft.setScreen(parent);}
}
