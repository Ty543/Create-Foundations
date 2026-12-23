package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import java.util.*;

final class Dashboard extends Screen {
    static boolean hud=true;
    boolean radial,finish,consentOnly;
    int page,part,hover=-1,x,y,zoom=48,keyboard=-1;
    float rotation;
    Dashboard(boolean radial){super(Component.literal("Foundry"));this.radial=radial;}
    static Dashboard consent(){var screen=new Dashboard(false);screen.consentOnly=true;return screen;}
    @Override public boolean isPauseScreen(){return false;}
    void button(String text,int dx,int dy,int width,String help,Runnable go){addRenderableWidget(new Keycap(text,x+dx,y+dy,width,help,go));}
    void act(String text,int dx,int dy,int action,String help){button(text,dx,dy,67,help,()->Client.send(action));}
    @Override protected void init(){
        x=(width-302)/2;y=(height-222)/2;
        var stack=Suit.worn(minecraft.player);
        if(consentOnly||!(stack.getItem() instanceof Suit)){
            consentOnly=true;
            button("Accept",8,80,67,"Accept a pending rescue or relocation",()->Client.send(191));
            button("Deny",80,80,67,"Deny a pending rescue or relocation",()->Client.send(192));
            button("Override",152,80,80,"Owner override: dismount, eject or clear consent",()->Client.send(193));
            return;
        }
        boolean omni=stack.is(Foundry.item("omni"));
        if(radial){
            if(omni){button("Forms",6,8,52,"Select a frame",()->page=0);button("Shells",6,26,52,"Call a linked shell",()->page=1);}
            button("Drive",244,8,52,"Toggle ability",()->{Client.send(0);onClose();});
            button("Inspect",244,26,52,"Open suit controls",()->{radial=false;rebuildWidgets();});
            return;
        }
        button("<",8,175,19,"Previous part",()->part=(part+7)%8);button(">",124,175,19,"Next part",()->part=(part+1)%8);
        button("Front",8,195,32,"Reset view",()->rotation=0);button("Side",42,195,32,"Side view",()->rotation=4.5f);button("Back",76,195,32,"Rear view",()->rotation=9);
        button("Map",110,195,33,"Survey and manage waypoints",()->minecraft.setScreen(new Survey()));
        button(finish?"Controls":"Finish",90,26,52,"Markings, power and paint",()->{finish=!finish;rebuildWidgets();});
        int current=Suit.active(stack).index();
        if(current==28)button("Drones",10,26,50,"Assign or recall utility units",()->minecraft.setScreen(new Fleet()));
        if(current==21)button("Dismount",10,26,58,"Leave a docked contraption seat",()->Client.send(190));
        if(current==27){
            button("Produce",10,26,52,"Craft the held result from inventory",()->Client.send(188));
            button("Cancel",10,43,46,"Return reserved factory inputs",()->Client.send(189));
        }
        if(omni&&!Suit.read(stack).contains("shell")){
            button("Detach",10,26,48,"Deploy the selected Omni piece",()->Client.send(171+part));
            button("Recall",10,43,46,"Reattach the selected piece",()->Client.send(179+part));
            button("All",10,60,36,"Recall every deployed piece",()->Client.send(187));
        }
        if(current==5||current==17||current==25){
            button("Flight",10,26,45,"Cycle cruise, hover and glide",()->Client.send(84));
            button("Roll",10,43,36,"Airborne lateral roll, 180 FE",()->Client.send(85));
        }
        if(finish){
            button("Badge",155,65,67,"Cycle original insignia",()->Client.send(120+part));
            button("Digit",226,65,67,"Cycle stencilled digit",()->Client.send(128+part));
            button("Name",155,82,67,"Copy an offhand name tag",()->Client.send(136+part));
            button("Clear",226,82,67,"Reset this section’s finish",()->Client.send(144+part));
            button("Paint",155,99,67,"Cycle finish",()->Client.send(60+part));
            act("Fit core",226,99,83,"Power down and hold one replacement in your offhand");
            act("Cell",155,201,57,"Install a power cell");act("Drive",226,201,0,"Toggle power");
            return;
        }
        act("Drive",155,65,0,"Activate or deactivate");act(Suit.read(stack).contains("shell")?"Eject":"Exit",226,65,1,"Exit frame or recover outer shell into inventory");
        act("Cell",155,82,57,"Install a power cell");act("Economy",226,82,51,"Toggle reduced power use");
        act("Visor",155,99,53,"Night vision while powered");act("Camo",226,99,52,"Toggle Wraith camouflage mode");
        act("Set home",155,116,56,"Record this block");act("Autopilot",226,116,54,"Guide flight toward home");
        button("Paint",155,133,67,"Next finish on selected part",()->Client.send(60+part));
        button("Exchange",226,133,67,"Swap this part with offhand frame",()->Client.send(70+part));
        act("Store",155,150,80,"Save current form colors and controls");act("Recall",226,150,81,"Restore form settings");
        act("Inertia",155,167,55,"Adjust flight response");
        button("HUD",226,167,67,"Toggle helmet display",()->hud=!hud);
        if(omni){act("Adapt",155,184,50,"Automatic underwater form");act("Return",226,184,47,"Return outer shell to dock");}
        act("Rescue",226,201,82,"Offer nearby player transport");
        button("Accept",8,8,52,"Accept a pending rescue or relocation",()->Client.send(191));
        button("Deny",62,8,46,"Deny a pending rescue or relocation",()->Client.send(192));
        button("Override",110,8,58,"Owner override: dismount, eject or clear consent",()->Client.send(193));
        button("Wheel",155,201,67,"Open command wheel",()->{radial=true;rebuildWidgets();});
    }
    @Override public void tick(){if(!consentOnly&&!(Suit.worn(minecraft.player).getItem() instanceof Suit))onClose();}
    @Override public boolean keyReleased(int code,int scan,int mods){
        if(radial&&Client.WHEEL.matches(code,scan)){if(hover>=0)Client.send(hover);onClose();return true;}
        return super.keyReleased(code,scan,mods);
    }
    @Override public boolean keyPressed(int code,int scan,int mod){
        if(radial&&code==258){page=1-page;keyboard=-1;hover=-1;return true;}
        if(radial&&code>=262&&code<=265){
            boolean omni=Suit.worn(minecraft.player).is(Foundry.item("omni"));
            int length=omni?page==0?22:7:4;
            keyboard=keyboard<0?0:Math.floorMod(keyboard+((code==262||code==264)?1:-1),length);
            hover=omni?(page==0?10:40)+keyboard:new int[]{0,1,57,51}[keyboard];
            return true;
        }
        if(radial&&code==257&&hover>=0){Client.send(hover);onClose();return true;}
        return super.keyPressed(code,scan,mod);
    }
    @Override public void mouseMoved(double mx,double my){keyboard=-1;super.mouseMoved(mx,my);}
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(radial){
            boolean omni=Suit.worn(minecraft.player).is(Foundry.item("omni"));
            int length=omni?page==0?22:7:4;
            for(int i=0;i<length;i++){
                double angle=2*Math.PI*i/length-Math.PI/2;
                if(Math.abs(mx-width/2-(int)(Math.cos(angle)*93))<12&&Math.abs(my-height/2-(int)(Math.sin(angle)*93))<12){
                    Client.send(omni?(page==0?10:40)+i:new int[]{0,1,57,51}[i]);onClose();return true;
                }
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(!radial&&mx<x+150){rotation+=dx*.08f;return true;}return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(radial){keyboard=-1;hover=-1;page=1-page;}else zoom=Math.clamp(zoom+(int)dy*5,24,95);return true;
    }
    void label(GuiGraphics g,String s,int u,int v,int c){g.drawString(font,s,x+u,y+v,c);}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float pt){}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        super.renderBackground(g,mx,my,pt);
        var p=minecraft.player;var stack=Suit.worn(p);
        if(consentOnly||!(stack.getItem() instanceof Suit)){
            Keycap.panel(g,x,y,302,140);
            g.drawString(font,"FOUNDRY / CONSENT",x+10,y+10,0xffe3b777);
            g.drawString(font,"Accept, deny or override a pending request",x+10,y+28,0xffefe9dc);
            g.drawString(font,"Works while your frame is on a stand",x+10,y+42,0xff90a8b2);
            super.render(g,mx,my,pt);
            return;
        }
        var n=Suit.read(stack);var f=Suit.active(stack);
        int c=0xff000000|f.color(),white=0xffefe9dc;
        if(radial){
            int cx=width/2,cy=height/2;hover=-1;
            boolean omni=stack.is(Foundry.item("omni"));
            int length=omni?page==0?22:7:4;
            String desc=f.id();
            for(int i=0;i<length;i++){
                double angle=2*Math.PI*i/length-Math.PI/2;
                int dx=cx+(int)(Math.cos(angle)*93),dy=cy+(int)(Math.sin(angle)*93);
                var choice=omni?Catalog.get(i+(page==0?0:23)):f;
                boolean over=keyboard>=0?i==keyboard:Math.abs(mx-dx)<12&&Math.abs(my-dy)<12;
                int id=omni?(page==0?10:40)+i:new int[]{0,1,57,51}[i];
                if(over){hover=id;desc=omni?choice.id():new String[]{"Drive","Exit","Cell","Economy"}[i];}
                g.fill(dx-12,dy-12,dx+12,dy+12,over?0xffffdc98:choice==f?c:0xff566069);
                g.fill(dx-11,dy-11,dx+11,dy+11,0xf0142029);
                g.renderItem(new ItemStack(Foundry.item(omni?choice.id():new String[]{f.id(),"suitcase","cell","core"}[i])),dx-8,dy-8);
                if(omni&&page==1&&!n.contains("dock"+(i+23)))g.drawString(font,"-",dx+6,dy+2,0xffff5342);
            }
            g.drawCenteredString(font,desc.toUpperCase(Locale.ROOT),cx,cy-14,c);
            long wait=Math.max(n.getLong("ready"),n.getLong("next"))-p.level().getGameTime();
            String status=wait>0?"WAIT "+((wait+19)/20)+" s":omni&&page==0?"100 FE / CHANGE":n.getBoolean("on")?"LIVE":"IDLE";
            g.drawCenteredString(font,status,cx,cy+29,wait>0?0xffffae76:0xff90a8b2);
            g.drawCenteredString(font,n.getInt(n.contains("shell")?"reserve":"energy")+" FE",cx,cy,white);
            g.drawCenteredString(font,omni?page==0?"FORM  /  TAB":"SHELL  /  TAB":"EQUIPMENT",cx,cy+15,0xff90a8b2);
        }else{
            Keycap.panel(g,x,y,302,222);label(g,"FOUNDRY / "+f.id().toUpperCase(Locale.ROOT),10,10,c);
            g.fill(x+8,y+24,x+144,y+170,0xff101b24);
            for(int a=0;a<8;a++)g.fill(x+8,y+27+a*19,x+144,y+28+a*19,0xff1e2b35);
            InventoryScreen.renderEntityInInventoryFollowsAngle(g,x+8,y+24,x+144,y+170,f.shell()||f.index()==21?zoom*2/3:zoom,.03f,rotation,0,p);
            g.drawCenteredString(font,Catalog.PARTS.get(part).toUpperCase(Locale.ROOT),x+75,y+178,c);
            int mass=0,armor=0;
            for(int i=0;i<8;i++){var item=Operations.part(n,f,i);mass+=item.mass();armor+=item.armor();}
            label(g,Math.round(mass/8f)+" kg     "+Math.round(armor/8f)+" DEF",155,13,white);
            if(finish){
                var drive=Power.type(n);var base=((Suit)stack.getItem()).form;
                label(g,"Mark   "+new String[]{"None","Chevron","Star","Relay","Stripe"}[Math.clamp(n.getInt("badge"+part),0,4)],155,120,c);
                label(g,"ID   "+(n.getInt("number"+part)>0?String.valueOf(n.getInt("number"+part)-1):"-")+" "+font.plainSubstrByWidth(n.getString("title"+part),88),155,132,white);
                label(g,"Core   "+drive.label(),155,150,c);
                label(g,Power.capacity(base,n)+" FE capacity",155,162,white);
                label(g,"Drain "+drive.use()+"%",155,174,white);
                label(g,"Charge "+drive.charge()+"%",155,186,white);
            }
            label(g,"Power  "+n.getInt(n.contains("shell")?"reserve":"energy")+" FE",155,26,white);
            label(g,"Heat "+n.getInt("heat")+" C   Hull "+n.getInt("integrity")+"%",155,38,white);
            label(g,"Part "+(100-n.getInt(Catalog.PARTS.get(part)))+"%   "+(n.getBoolean("on")?"LIVE":"IDLE"),155,50,c);
        }
        super.render(g,mx,my,pt);
    }
}
