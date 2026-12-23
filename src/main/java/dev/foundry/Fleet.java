package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class Fleet extends Screen {
    int x,y;
    final Keycap[][] grid=new Keycap[3][6];
    Fleet(){super(Component.literal("Foundry drone control"));}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        x=(width-300)/2;y=(height-217)/2;
        var help=new String[]{"Gather dropped items in sight","Consume plates to repair this shell","Crouch and aim at soft rock with the correct tool",
            "Hold a scanned plan offhand and crouch to build","Crouch and aim at your gantry to deliver from your main hand","Withdraw this drone"};
        for(int i=0;i<3;i++)for(int j=0;j<6;j++){
            int code=i*6+j;
            grid[i][j]=addRenderableWidget(new Keycap(Field.JOBS[j],x+8+(j%3)*95,y+44+i*48+j/3*16,93,help[j],()->Client.send(152+code)));
        }
        addRenderableWidget(new Keycap("Power",x+8,y+193,88,"Toggle the Overseer drive",()->Client.send(0)));
        addRenderableWidget(new Keycap("Recall all",x+102,y+193,95,"Withdraw all drones",()->Client.send(170)));
        addRenderableWidget(new Keycap("Back",x+203,y+193,88,"Return to editor",()->minecraft.setScreen(new Dashboard(false))));
    }
    @Override public void tick(){if(Suit.active(Suit.worn(minecraft.player)).index()!=28)onClose();}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float pt){}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        super.renderBackground(g,mx,my,pt);Keycap.panel(g,x,y,300,217);
        var p=minecraft.player;var n=Suit.read(Suit.worn(p));
        g.drawString(font,"OVERSEER  /  "+(n.getBoolean("on")?"LIVE":"OFFLINE"),x+9,y+9,0xfffcd481);
        g.drawString(font,n.getInt("reserve")+" FE",x+213,y+9,0xff81dfe3);
        g.drawString(font,p.getInventory().countItem(Foundry.item("plate"))+" plates   /   Hull "+n.getInt("integrity")+"%",x+9,y+20,0xffe1e6df);
        for(int i=0;i<3;i++){
            int job=n.getInt("drone"+i);
            g.drawString(font,"UNIT 0"+(i+1)+"   /   "+Field.JOBS[Math.clamp(job,0,5)],x+10,y+34+i*48,0xff84decb);
            for(int j=0;j<6;j++)grid[i][j].active=j!=job;
        }
        super.render(g,mx,my,pt);
    }
}
