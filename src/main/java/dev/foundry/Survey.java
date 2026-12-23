package dev.foundry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;

/** A north-up, player-centred map. Only sample columns already sent by the server. */
final class Survey extends Screen {
    private int x,y,slot,step=1;
    private int[] colors=new int[41*41];
    private BlockPos center;
    private Keycap select,clear,save;
    Survey(){super(Component.literal("Foundry navigation"));}
    private Keycap key(String name,int u,int v,int width,String help,Runnable run){
        return addRenderableWidget(new Keycap(name,x+u,y+v,width,help,run));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        x=(width-302)/2;y=(height-222)/2;
        key("Back",245,8,47,"Return to the editor",()->minecraft.setScreen(new Dashboard(false)));
        for(int i=0;i<8;i++){
            int id=i;
            key(i==0?"Home":"WP "+i,186+(i%2)*55,32+i/2*18,51,"Inspect waypoint "+i,()->slot=id);
        }
        save=key("Record here",186,141,106,"Save current position in this slot",()->Client.send(90+slot));
        select=key("Navigate",186,159,106,"Select as flight or jump target",()->Client.send(100+slot));
        clear=key("Erase",186,177,106,"Remove this waypoint",()->Client.send(110+slot));
        key("Autopilot",186,195,106,"Start or stop powered flight guidance",()->Client.send(54));
        key("−",9,195,20,"Zoom out",()->{step=Math.min(8,step*2);sample();});
        key("+",153,195,20,"Zoom in",()->{step=Math.max(1,step/2);sample();});
        sample();
    }
    private void sample(){
        var p=minecraft.player;if(p==null)return;
        center=p.blockPosition();var level=p.level();
        for(int j=0;j<41;j++)for(int i=0;i<41;i++){
            var pos=center.offset((i-20)*step,0,(j-20)*step);int color=0xff121c24;
            if(level.hasChunkAt(pos)){
                int top=level.getHeight(Heightmap.Types.WORLD_SURFACE,pos.getX(),pos.getZ())-1;
                var surface=pos.atY(top);
                var state=level.getBlockState(surface);
                int shade=Math.clamp(100+(top-center.getY())*5,45,170);
                color=!state.getFluidState().isEmpty()?0xff155484:state.isAir()?0xff14212f:
                    0xff000000|(shade/3<<16)|(shade<<8)|(shade+12);
            }
            colors[j*41+i]=color;
        }
    }
    @Override public void tick(){
        var player=minecraft.player;
        if(player==null||!(Suit.worn(player).getItem() instanceof Suit)){onClose();return;}
        if(player.tickCount%10==0)sample();
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float pt){}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        super.renderBackground(g,mx,my,pt);Keycap.panel(g,x,y,302,222);
        var p=minecraft.player;var n=Suit.read(Suit.worn(p));int gold=0xfff9c777,white=0xffeee7d7;
        g.drawString(font,"SURVEY  /  NORTH ↑",x+10,y+12,gold);
        for(int j=0;j<41;j++)for(int i=0;i<41;i++){
            int u=x+9+i*4,v=y+27+j*4;
            g.fill(u,v,u+4,v+4,colors[j*41+i]);
        }
        for(int i=0;i<=40;i+=10){
            g.vLine(x+11+i*4,y+27,y+190,0x3098eeed);g.hLine(x+9,x+172,y+29+i*4,0x3098eeed);
        }
        g.drawCenteredString(font,"+",x+91,y+105,white);
        for(int i=0;i<8;i++){
            if(!p.level().dimension().location().toString().equals(n.getString("world"+i)))continue;
            var target=BlockPos.of(n.getLong("waypoint"+i));
            int u=(target.getX()-center.getX())*4/step,v=(target.getZ()-center.getZ())*4/step;
            if(Math.abs(u)<=80&&Math.abs(v)<=80)g.drawCenteredString(font,""+i,x+91+u,y+105+v,i==slot?gold:white);
        }
        boolean set=n.contains("waypoint"+slot);
        select.active=clear.active=set;
        save.setMessage(Component.literal(set?"Overwrite here":"Record here"));
        g.drawString(font,"Slot "+slot+(set&&n.getInt("destination")==slot?" / TARGET":""),x+186,y+107,gold);
        g.drawString(font,set?font.plainSubstrByWidth(n.getString("world"+slot).replace("minecraft:",""),106):"Vacant",x+186,y+118,white);
        if(set)g.drawString(font,font.plainSubstrByWidth(BlockPos.of(n.getLong("waypoint"+slot)).toShortString(),106),x+186,y+129,white);
        g.drawCenteredString(font,(step*40)+" m / "+(n.getBoolean("auto")?"AUTO":"MANUAL"),x+91,y+199,white);
        super.render(g,mx,my,pt);
    }
}
