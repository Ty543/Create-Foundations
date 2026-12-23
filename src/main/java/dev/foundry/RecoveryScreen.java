package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class RecoveryScreen extends AbstractContainerScreen<RecoveryMenu> {
    final Keycap[] keys=new Keycap[3];
    int selected;
    RecoveryScreen(RecoveryMenu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=230;imageHeight=180;}
    void key(int action,int x,int y,int width,String label,String hint){
        keys[action]=addRenderableWidget(new Keycap(label,x+leftPos,y+topPos,width,hint,()->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action)));
    }
    @Override protected void init(){
        super.init();
        key(0,14,58,64,"Recover","Return the selected vault frame");
        key(1,83,58,64,"All","Recover every stored frame that fits");
        key(2,152,58,64,"Craft","Open the Foundry workbench grid");
    }
    int occupied(){
        int n=0;for(int i=0;i<RecoveryMenu.VAULT;i++)if(!menu.getSlot(i).getItem().isEmpty())n++;
        return n;
    }
    @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
        Keycap.panel(g,leftPos,topPos,230,180);
        int gold=0xfff5c67b,blue=0xff87dace,white=0xffe6e7e1;
        g.drawCenteredString(font,"FOUNDRY   /   RECOVERY",leftPos+115,topPos+11,gold);
        for(var slot:menu.slots){int x=leftPos+slot.x,y=topPos+slot.y;g.fill(x-1,y-1,x+17,y+17,0xff516473);g.fill(x,y,x+16,y+16,0xff101923);}
        int count=occupied();
        keys[0].active=count>0;keys[1].active=count>0;
        g.drawCenteredString(font,count==0?"Vault empty":count+" frame"+(count==1?"":"s")+" held",leftPos+115,topPos+80,blue);
        var stack=menu.getSlot(Math.clamp(selected,0,RecoveryMenu.VAULT-1)).getItem();
        String detail=stack.isEmpty()?"Select a vault slot, then Recover":Suit.active(stack).id().toUpperCase(java.util.Locale.ROOT)+"  /  "+Suit.read(stack).getInt("energy")+" FE";
        g.drawCenteredString(font,detail,leftPos+115,topPos+170,white);
        if(!stack.isEmpty()){
            int x=leftPos+menu.getSlot(selected).x,y=topPos+menu.getSlot(selected).y;
            g.renderOutline(x-2,y-2,20,20,gold);
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public boolean mouseClicked(double mx,double my,int button){
        for(int i=0;i<RecoveryMenu.VAULT;i++){
            var slot=menu.getSlot(i);
            if(isHovering(slot.x,slot.y,16,16,(int)mx,(int)my)&&!slot.getItem().isEmpty()){
                selected=i;minecraft.gameMode.handleInventoryButtonClick(menu.containerId,10+i);return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(code==263){selected=Math.floorMod(selected-1,RecoveryMenu.VAULT);return true;}
        if(code==262){selected=Math.floorMod(selected+1,RecoveryMenu.VAULT);return true;}
        if(code==257&&keys[0].active){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,10+selected);return true;}
        if(code==65&&keys[1].active){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1);return true;}
        if(code==67){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,2);return true;}
        return super.keyPressed(code,scan,mods);
    }
    @Override public void render(GuiGraphics g,int x,int y,float dt){super.render(g,x,y,dt);renderTooltip(g,x,y);}
}
