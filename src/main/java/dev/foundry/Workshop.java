package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.*;

final class Workshop extends AbstractContainerScreen<Console> {
    final Keycap[] keys=new Keycap[12];
    Workshop(Console menu,Inventory inv,Component component){super(menu,inv,component);imageWidth=294;imageHeight=211;}
    void key(int id,String label,int x,int y,int w,String hint){
        keys[id]=addRenderableWidget(new Keycap(label,leftPos+x,topPos+y,w,hint,()->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id)));
    }
    @Override protected void init(){
        super.init();
        key(0,"<",10,24,17,"Previous design");key(1,">",151,24,17,"Next design");
        key(2,"Research",209,24,75,"Spend one module and one circuit (four for legendary shells)");
        key(3,"Build",209,42,75,"Queue this frame. Ingredients are consumed on completion.");
        key(4,"Cancel",209,60,75,"Cancel queued assembly and repeat mode");
        key(5,"Equip",209,82,75,"Stand on the powered platform with an empty chest slot");
        key(6,"Dock",209,99,75,"Move your worn suit to the empty output");
        key(7,"Export",209,120,75,"Toggle automated extraction from the output");
        key(8,"Repeat",209,137,75,"Build continuously while supplied");
        key(10,"Salvage",209,154,75,"Dismantle output. Recover half of base parts, rounded down.");
        key(11,"Link shell",209,171,75,"Bind the docked shell to your equipped Omni-Suit");
        if(minecraft.player.isCreative())key(9,"Prototype",209,188,75,"Produce a creative test frame");
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
        int x=leftPos,y=topPos;var w=menu.works;
        Keycap.panel(g,x,y,imageWidth,imageHeight);
        var f=Catalog.get(w.selected);int c=0xff000000|f.color();
        g.drawString(font,"FOUNDRY   /   ASSEMBLY",x+11,y+10,0xfff1cc92);
        g.drawString(font,Math.round(Math.abs(w.getSpeed()))+" RPM",x+218,y+10,0xff85d8d2);
        g.drawCenteredString(font,f.id().toUpperCase(Locale.ROOT),x+89,y+28,c);
        g.renderItem(new ItemStack(Foundry.item(f.id())),x+182,y+24);
        int index=w.job>=0?w.job:w.selected;
        String fault=w.structure(index);
        int j=0;boolean enough=true;
        for(var it:Works.needs(index,Foundry.COST.get()).entrySet()){
            int u=x+10+j*27;int count=w.count(it.getKey());boolean ok=count>=it.getValue();enough&=ok;
            g.renderItem(new ItemStack(Foundry.item(it.getKey())),u,y+42);
            g.drawString(font,""+it.getValue(),u+15,y+51,ok?0xff74d8b9:0xffffa073);
            j++;
        }
        String status=!fault.isEmpty()?fault:w.getSpeed()==0?"No rotation / overstressed":!w.unlocked(index)?"Research required":!enough?"Supply highlighted parts":w.job<0?"Ready":Catalog.get(index).id()+" / "+new String[]{"Boots","Legs","Torso","Arms","Back","Seal"}[Math.min(5,w.progress/2000)];
        g.drawString(font,status,x+10,y+63,0xfff0deb6);g.fill(x+10,y+75,x+201,y+79,0xff101920);g.fill(x+10,y+75,x+10+191*w.progress/Works.FINISH,y+79,c);
        g.drawString(font,"INPUTS     /     STORAGE",x+10,y+107,0xffa9bec7);
        for(var slot:menu.slots){int a=x+slot.x,b=y+slot.y;g.fill(a-1,b-1,a+17,b+17,0xff42515a);g.fill(a,b,a+16,b+16,0xff121a22);}
        var out=menu.getSlot(9).getItem();boolean empty=out.isEmpty();
        keys[2].active=!w.unlocked(w.selected);keys[3].active=empty&&w.job<0&&w.unlocked(w.selected);
        keys[4].active=w.job>=0;keys[5].active=out.getItem() instanceof Suit suit&&!suit.form.shell()&&w.getSpeed()!=0;keys[6].active=empty&&w.job<0&&Suit.worn(minecraft.player).getItem() instanceof Suit;
        keys[7].setMessage(Component.literal(w.auto?"Export ON":"Export OFF"));keys[8].setMessage(Component.literal(w.repeat?"Repeat ON":"Repeat OFF"));
        if(keys[9]!=null)keys[9].active=empty&&w.job<0;
        keys[10].active=!empty&&w.getSpeed()!=0;keys[11].active=out.getItem() instanceof Suit a&&a.form.shell();
    }
    @Override public void render(GuiGraphics g,int x,int y,float pt){
        super.render(g,x,y,pt);renderTooltip(g,x,y);
        int i=0;
        for(var k:Works.needs(menu.works.job<0?menu.works.selected:menu.works.job,Foundry.COST.get()).keySet()){
            if(isHovering(10+i++*27,42,23,17,x,y))g.renderTooltip(font,new ItemStack(Foundry.item(k)),x,y);
        }
    }
}
