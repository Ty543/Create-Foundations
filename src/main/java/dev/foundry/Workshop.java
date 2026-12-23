package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.*;

final class Workshop extends AbstractContainerScreen<Console> {
    final Keycap[] keys=new Keycap[42];
    boolean tree;
    void switchView(){tree=!tree;rebuildWidgets();}
    void toggle(int u,int v,String title){
        addRenderableWidget(new Keycap(title,leftPos+u,topPos+v,54,"View research and assembly",this::switchView));
    }
    Workshop(Console menu,Inventory inv,Component component){super(menu,inv,component);imageWidth=294;imageHeight=211;}
    void key(int id,String label,int x,int y,int w,String hint){
        keys[id]=addRenderableWidget(new Keycap(label,leftPos+x,topPos+y,w,hint,()->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id)));
    }
    @Override protected void init(){
        super.init();
        Arrays.fill(keys,null);
        if(tree){
            toggle(231,7,"Close");
            for(int i=0;i<30;i++){
                var f=Catalog.get(i);
                int u=i<22?11+i%11*25:i==22?136:61+(i-23)*25;
                int v=i<22?30+i/11*24:i==22?83:110;
                key(i+12,"",u,v,22,f.id().toUpperCase(Locale.ROOT)+" • "+f.hint());
            }
            key(2,"Research",205,182,78,"Consume the research bill from the controller");
            return;
        }
        toggle(145,6,"Tree");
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
        if(tree)return;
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
    private void drawTree(GuiGraphics g,int mx,int my,float pt){
        var w=menu.works;int x=leftPos,y=topPos;
        int gold=0xfffed594,white=0xffedf1ed,active=0xff73e1ba;
        renderBackground(g,mx,my,pt);Keycap.panel(g,x,y,imageWidth,imageHeight);
        g.drawString(font,"RESEARCH   /   "+Integer.bitCount(w.studied)+" of 22",x+11,y+10,gold);
        g.hLine(x+21,x+272,y+75,0xff947858);
        g.vLine(x+147,y+74,y+106,0xff947858);
        g.hLine(x+72,x+222,y+105,0xff947858);
        g.drawString(font,"CORE",x+95,y+87,white);
        g.drawString(font,"SHELLS",x+11,y+114,white);
        var f=Catalog.get(w.selected);
        boolean unlocked=w.unlocked(w.selected),needsAll=w.selected>=22&&w.studied!=Catalog.ALL;
        int cost=f.shell()?4:1;
        boolean supplied=w.count(f.module())>0&&w.count("circuit")>=cost;
        keys[2].active=!unlocked&&!needsAll&&supplied;
        for(var child:children())if(child instanceof Keycap k)k.render(g,mx,my,pt);
        for(int i=0;i<30;i++){
            var key=keys[12+i];int u=key.getX(),v=key.getY();
            g.fill(u,v+15,u+22,v+17,w.unlocked(i)?active:0xff6c5551);
            if(i==w.selected)g.renderOutline(u-1,v-2,24,20,gold);
            g.renderItem(new ItemStack(Foundry.item(Catalog.get(i).id())),u+3,v-1);
        }
        g.drawString(font,f.id().toUpperCase(Locale.ROOT),x+11,y+136,0xff000000|f.color());
        g.drawString(font,unlocked?"Unlocked":needsAll?"Complete all frames":"Locked",x+156,y+136,unlocked?active:gold);
        g.drawWordWrap(font,Component.literal(f.hint()),x+11,y+148,270,white);
        String bill=w.selected==22?"Requires all 22 frame designs":cost+" circuit"+(cost==1?"":"s")+" + 1 "+f.module().replace('_',' ');
        g.drawString(font,bill,x+11,y+171,gold);
        g.drawString(font,unlocked?"Available for assembly":needsAll?"Research prerequisite":supplied?"Ready to research":"Add materials, then research",x+11,y+187,white);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(!tree)return super.mouseClicked(x,y,button);
        for(var child:List.copyOf(children()))if(child.mouseClicked(x,y,button))return true;
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button){return tree||super.mouseReleased(x,y,button);}
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(tree){
            if(code==256){switchView();return true;}
            if(code>=262&&code<=265){
                int next=Math.floorMod(menu.works.selected+(code==262||code==264?1:-1),30);
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,12+next);return true;
            }
            if(code==257&&keys[2].active)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,2);
            return true;
        }
        return super.keyPressed(code,scan,mods);
    }
    @Override public void render(GuiGraphics g,int x,int y,float pt){
        if(tree){drawTree(g,x,y,pt);return;}
        super.render(g,x,y,pt);renderTooltip(g,x,y);
        int i=0;
        for(var k:Works.needs(menu.works.job<0?menu.works.selected:menu.works.job,Foundry.COST.get()).keySet()){
            if(isHovering(10+i++*27,42,23,17,x,y))g.renderTooltip(font,new ItemStack(Foundry.item(k)),x,y);
        }
    }
}
