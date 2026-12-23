package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class DepotScreen extends AbstractContainerScreen<DepotMenu> {
    final Keycap[] keys=new Keycap[7];
    DepotScreen(DepotMenu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=230;imageHeight=180;}
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(menu.depot.kind==4){
            int key=switch(code){case 82->0;case 67->1;case 88->2;case 80->3;case 263->4;case 262->5;case 70->6;default->-1;};
            if(key>=0&&keys[key]!=null&&keys[key].active){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,key);return true;}
        }
        return super.keyPressed(code,scan,mods);
    }
    void key(int action,int x,int y,int width,String label,String hint){
        keys[action]=addRenderableWidget(new Keycap(label,x+leftPos,y+topPos,width,hint,()->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action)));
    }
    @Override protected void init(){
        super.init();
        switch(menu.depot.kind){
            case 0->{for(int i=0;i<4;i++)key(i,12+i*54,58,46,"Swap","Store or equip the whole frame, including cargo");}
            case 1->{
                key(0,14,121,96,"","Enable the charging coil");
                key(1,14,88,24,"−","Reduce radius");key(2,192,88,24,"+","Increase radius");
                key(3,118,121,98,"","Share available power with other pilots");
            }
            case 3->{
                key(0,14,99,97,"Display","Place a worn traditional suit above the pad");
                key(1,119,99,97,"Retrieve","Return to inventory");
                key(2,14,118,97,"Pose","Cycle mannequin positions");
                key(3,119,118,97,"Light","Toggle display lighting");
                key(4,14,142,202,"Open rear hatch","Enter from behind before the panels close");
            }
            case 4->{
                key(4,14,88,24,"<","Previous section");key(5,192,88,24,">","Next section");
                key(0,14,121,64,"Repair","Spend a plate to restore hull and sections");
                key(1,83,121,64,"Charge","Draw power from an adjacent gantry");
                key(2,152,121,64,"Clean","Cool the worn frame");
                key(3,14,142,64,"Paint","Cycle finish on the selected section");
                key(6,83,142,133,"Refit","Spend a plate to restore the selected section");
            }
            case 2->{
                key(0,14,30,202,"","Cycle training drill");
                key(1,14,50,24,"−","Shorter spacing");key(2,192,50,24,"+","Longer spacing");
                key(3,14,70,24,"−","Fewer checkpoints");key(4,192,70,24,"+","More checkpoints");
                key(5,14,150,96,"Begin","Face along the course before starting");
                key(6,118,150,98,"Cancel run","Stop this drill");
            }
        }
    }
    void center(GuiGraphics g,String text,int y,int color){g.drawCenteredString(font,text,leftPos+115,topPos+y,color);}
    @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
        Keycap.panel(g,leftPos,topPos,230,180);int gold=0xfff5c67b,blue=0xff87dace,white=0xffe6e7e1;
        center(g,"FOUNDRY   /   "+getTitle().getString().toUpperCase(java.util.Locale.ROOT),11,gold);
        var v=menu.values;
        switch(menu.depot.kind){
            case 0->{
                for(var slot:menu.slots){int x=leftPos+slot.x,y=topPos+slot.y;g.fill(x-1,y-1,x+17,y+17,0xff516473);g.fill(x,y,x+16,y+16,0xff101923);}
                center(g,"Personal equipment",80,blue);
            }
            case 1->{
                center(g,v.get(4)+" RPM     /     "+(v.get(3)*2)+" FE/s",35,blue);
                center(g,v.get(8)!=0?"Redstone lock":v.get(4)==0?"Connect a powered gantry":v.get(1)==0?"Offline":v.get(3)>0?"Transmitting":"Waiting for demand",55,white);
                center(g,"Range   "+v.get(0)+" m",92,gold);
                keys[0].setMessage(Component.literal(v.get(1)==0?"Enable":"Disable"));
                keys[3].setMessage(Component.literal(v.get(2)==0?"Owner only":"All pilots"));
                keys[1].active=v.get(0)>2;keys[2].active=v.get(0)<12;
                center(g,"Redstone disables transmission",151,white);
            }
            case 3->{
                boolean occupied=v.get(9)>0;keys[0].active=!occupied;
                for(int i=1;i<5;i++)keys[i].active=occupied;
                center(g,occupied?Catalog.get(v.get(9)-1).id().toUpperCase(java.util.Locale.ROOT):"Display vacant",32,blue);
                if(occupied)center(g,v.get(10)+" FE   /   "+v.get(11)+"% hull",49,white);
                center(g,v.get(4)>0?v.get(4)+" RPM   /   "+v.get(3)+" FE/s":"Adjacent gantry needed for service",70,gold);
                keys[2].setMessage(Component.literal("Pose "+(v.get(12)+1)));
                keys[3].setMessage(Component.literal(v.get(13)==1?"Light on":"Light off"));
            }
            case 4->{
                boolean worn=v.get(20)>0;
                keys[0].active=worn&&v.get(4)>0&&(v.get(16)<100||v.get(21)>0);
                keys[1].active=worn&&v.get(4)>0&&v.get(14)<v.get(15);
                keys[2].active=worn&&v.get(17)>0;
                keys[3].active=worn;keys[6].active=worn&&v.get(21)>0&&v.get(18)>0&&v.get(22)==0;
                center(g,worn?Catalog.get(v.get(20)-1).id().toUpperCase(java.util.Locale.ROOT):"Wear a frame to service",32,blue);
                if(worn)center(g,v.get(14)+" / "+v.get(15)+" FE   hull "+v.get(16)+"%   "+v.get(17)+" C",49,white);
                center(g,v.get(4)>0?v.get(4)+" RPM   /   plates "+v.get(18):"Adjacent gantry needed for repair and charge",70,gold);
                center(g,Catalog.PARTS.get(Math.clamp(v.get(19),0,7)).toUpperCase(java.util.Locale.ROOT)+"   "+(100-v.get(21))+"%",92,blue);
                center(g,"R repair  C charge  X clean  P paint  F refit",160,white);
            }
            case 2->{
                keys[0].setMessage(Component.literal(Training.MODES[v.get(5)]));
                center(g,"Spacing   "+v.get(6)+" m",54,white);center(g,"Gates   "+v.get(7),74,white);
                keys[1].active=v.get(6)>2;keys[2].active=v.get(6)<6;
                keys[3].active=v.get(7)>2;keys[4].active=v.get(7)<10;
                center(g,new String[]{"Cross each ring in midair","Press against the climbing wall","Pass each ring underwater","Follow the alternating gates"}[v.get(5)],101,blue);
                center(g,"Face the course before starting",116,white);center(g,"Time limit   180 seconds",129,gold);
            }
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public void render(GuiGraphics g,int x,int y,float dt){super.render(g,x,y,dt);renderTooltip(g,x,y);}
}
