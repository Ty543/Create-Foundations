package dev.foundry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;

final class Keycap extends Button {
    Keycap(String label,int x,int y,int w,String hint,Runnable fn){
        super(x,y,w,15,Component.literal(label),button->fn.run(),DEFAULT_NARRATION);
        setTooltip(Tooltip.create(Component.literal(hint)));
    }
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt){
        boolean focus=isHoveredOrFocused()&&active;
        int x=getX(),y=getY(),w=getWidth();
        g.fill(x,y,x+w,y+15,focus?0xffd79a58:0xff111921);
        g.fill(x+1,y+1,x+w-1,y+14,focus?0xff83502c:active?0xff354450:0xff222c35);
        g.fill(x+1,y+1,x+w-1,y+2,focus?0xfffbd297:0xff546471);
        g.drawCenteredString(Minecraft.getInstance().font,getMessage(),x+w/2,y+4,active?0xfff8eedc:0xff879298);
    }
    static void panel(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x-2,y-2,x+w+2,y+h+2,0xff11151a);
        g.fill(x,y,x+w,y+h,0xff53616a);g.fill(x+1,y+1,x+w-1,y+h-1,0xff1d2832);
        g.fill(x+2,y+2,x+w-2,y+4,0xffce8d51);
        for(int a:new int[]{x+4,x+w-7})for(int b:new int[]{y+5,y+h-7})g.fill(a,b,a+3,b+3,0xffba8b5e);
    }
}
