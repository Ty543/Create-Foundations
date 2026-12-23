package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.*;

final class Workshop extends AbstractContainerScreen<Console> {
    final Keycap[] keys=new Keycap[47];
    boolean tree,production;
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
        if(production){
            addRenderableWidget(new Keycap("Close",leftPos+231,topPos+7,54,"Return to assembly",()->{production=false;rebuildWidgets();}));
            key(0,"<",10,32,21,"Previous design");key(1,">",139,32,21,"Next design");
            key(42,"Queue",170,32,55,"Append the selected unlocked design");
            key(43,"Undo",231,32,54,"Remove the last waiting order");
            key(44,"Parallel",11,109,128,"Opt in on two controllers four blocks apart on the east-west axis");
            key(45,"Inspection",151,109,133,"Hold automated exports until full power and repair");
            key(46,"Rotate",212,82,73,"Move the oldest waiting order to the end");
            key(4,"Cancel job",212,180,73,"Stop the active order and repeat mode. Waiting orders stay queued");
            return;
        }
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
        addRenderableWidget(new Keycap("Orders",leftPos+142,topPos+104,59,"Queue, parallel production and inspection",()->{production=true;rebuildWidgets();}));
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
        if(tree||production)return;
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
    private void drawOrders(GuiGraphics g,int mx,int my,float pt){
        var w=menu.works;int x=leftPos,y=topPos;
        renderBackground(g,mx,my,pt);Keycap.panel(g,x,y,imageWidth,imageHeight);
        int gold=0xffffce88,white=0xffedeade,blue=0xff76ded2;
        g.drawString(font,"PRODUCTION   /   "+w.queue.size()+" of "+Works.LIMIT+" waiting",x+11,y+10,gold);
        g.drawCenteredString(font,Catalog.get(w.selected).id().toUpperCase(Locale.ROOT),x+85,y+35,white);
        for(int i=0;i<Works.LIMIT;i++)g.fill(x+12+i*34,y+54,x+42+i*34,y+78,0xff141e29);
        int i=0;
        for(int entry:w.queue){
            var stack=new ItemStack(Foundry.item(Catalog.get(entry).id()));g.renderItem(stack,x+19+i*34,y+58);
            if(isHovering(12+i*34,54,30,24,mx,my))g.renderTooltip(font,stack,mx,my);
            i++;
        }
        String job=w.job<0?"Idle":Catalog.get(w.job).id()+" "+(w.progress*100/Works.FINISH)+"%";
        g.drawString(font,"Active   "+job,x+12,y+85,blue);
        g.drawString(font,"Arm boost   +"+(w.boosters()*25)+"%",x+12,y+133,gold);
        var result=w.inventory.getStackInSlot(Works.OUTPUT);
        String status=result.isEmpty()?"Awaiting output":!w.exportable()?"Inspection hold":w.auto?"Ready to export":"Manual collection";
        g.drawString(font,status,x+146,y+133,blue);
        g.drawWordWrap(font,Component.literal(w.parallel?"Supply each linked station separately. Both controllers must share an owner.":"Add arms north of the two top arms to shorten assembly time."),x+12,y+150,268,white);
        g.drawString(font,w.unlocked(w.selected)?"Design researched":"Research required",x+12,y+183,gold);
        keys[42].active=w.queue.size()<Works.LIMIT&&w.unlocked(w.selected);
        keys[43].active=!w.queue.isEmpty();keys[46].active=w.queue.size()>1;keys[4].active=w.job>=0;
        keys[44].setMessage(Component.literal("Parallel   "+(w.parallel?"ON":"OFF")));
        keys[45].setMessage(Component.literal("Inspection   "+(w.quality?"ON":"OFF")));
        for(var child:children())if(child instanceof Keycap k)k.render(g,mx,my,pt);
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
        if(!tree&&!production)return super.mouseClicked(x,y,button);
        for(var child:List.copyOf(children()))if(child.mouseClicked(x,y,button))return true;
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button){return tree||production||super.mouseReleased(x,y,button);}
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(production){
            if(code==256){production=false;rebuildWidgets();return true;}
            int key=switch(code){case 262->1;case 263->0;case 257->42;case 259->43;default->-1;};
            if(key>=0&&keys[key].active)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,key);
            return true;
        }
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
        if(production){drawOrders(g,x,y,pt);return;}
        if(tree){drawTree(g,x,y,pt);return;}
        super.render(g,x,y,pt);renderTooltip(g,x,y);
        int i=0;
        for(var k:Works.needs(menu.works.job<0?menu.works.selected:menu.works.job,Foundry.COST.get()).keySet()){
            if(isHovering(10+i++*27,42,23,17,x,y))g.renderTooltip(font,new ItemStack(Foundry.item(k)),x,y);
        }
    }
}
