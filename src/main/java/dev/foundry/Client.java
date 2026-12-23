package dev.foundry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.Locale;

@EventBusSubscriber(modid=Foundry.ID,value=Dist.CLIENT)
public final class Client {
    static final net.neoforged.neoforge.common.ModConfigSpec.Builder SETTINGS=new net.neoforged.neoforge.common.ModConfigSpec.Builder();
    static final net.neoforged.neoforge.common.ModConfigSpec.BooleanValue LIMITED=SETTINGS.define("reducedMotion",false);
    static final net.neoforged.neoforge.common.ModConfigSpec.BooleanValue VISOR=SETTINGS.define("showHud",true);
    static final net.neoforged.neoforge.common.ModConfigSpec.IntValue DETAIL=SETTINGS.defineInRange("detailDistance",40,6,128);
    static final net.neoforged.neoforge.common.ModConfigSpec.DoubleValue ZOOM=SETTINGS.defineInRange("hudScale",1.,.6,1.6);
    static final net.neoforged.neoforge.common.ModConfigSpec.IntValue HUD_X=SETTINGS.defineInRange("hudLeftPercent",0,0,100);
    static final net.neoforged.neoforge.common.ModConfigSpec.IntValue HUD_Y=SETTINGS.defineInRange("hudTopPercent",0,0,100);
    static final net.neoforged.neoforge.common.ModConfigSpec.IntValue ALPHA=SETTINGS.defineInRange("hudPanelOpacity",70,0,100);
    static final net.neoforged.neoforge.common.ModConfigSpec.BooleanValue RAIN=SETTINGS.define("visorRain",false);
    static void configure(net.neoforged.fml.ModContainer container){
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT,SETTINGS.build());
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
    }
    static KeyMapping key(String s,int k){return new KeyMapping("key.create_foundry."+s,InputConstants.Type.KEYSYM,k,"key.categories.create_foundry");}
    @SubscribeEvent public static void ponder(FMLClientSetupEvent e){e.enqueueWork(()->net.createmod.ponder.foundation.PonderIndex.addPlugin(new Tutorial()));}
    static final KeyMapping OPTICS=key("optics",GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping FLIGHT=key("flight",GLFW.GLFW_KEY_UNKNOWN),ROLL=key("roll",GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping WHEEL=key("wheel",GLFW.GLFW_KEY_G),DRIVE=key("power",GLFW.GLFW_KEY_SEMICOLON),EDITOR=key("editor",GLFW.GLFW_KEY_J);
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(OPTICS);e.register(FLIGHT);e.register(ROLL);e.register(WHEEL);e.register(DRIVE);e.register(EDITOR);}
    @SubscribeEvent public static void menus(RegisterMenuScreensEvent e){e.register(Foundry.CONSOLE.get(),Workshop::new);e.register(Foundry.DEPOT_MENU.get(),DepotScreen::new);}
    @SubscribeEvent public static void add(EntityRenderersEvent.AddLayers e){
        Rig.parts.clear();
        for(var skin:e.getSkins()){
            PlayerRenderer renderer=e.getSkin(skin);
            if(renderer!=null)renderer.addLayer(new Rig<>(renderer));
        }
        ArmorStandRenderer stands=e.getRenderer(EntityType.ARMOR_STAND);
        if(stands!=null)stands.addLayer(new Rig<>(stands));
    }
    @SubscribeEvent public static void machinery(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(Foundry.WORKS.get(),ctx->(w,pt,pose,buf,light,overlay)->{
            var s=w.inventory.getStackInSlot(9);
            if(!(s.getItem() instanceof Suit)&&w.job<0)return;
            var form=w.job>=0?Catalog.get(w.job):Suit.active(s);
            float frac=w.job>=0?w.progress/(float)Works.FINISH:1;
            pose.pushPose();pose.translate(.5,2.11,1.5);pose.scale(.74f,-.74f,-.74f);
            Rig.draw(pose,buf,light,null,form,Suit.read(s),0,0,0,frac,false);pose.popPose();
            if(w.job>=0)for(int side:new int[]{-1,1}){
                pose.pushPose();pose.translate(.5+side*.42,3.1,1.5);
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side*(12+15*Mth.sin(frac*38))));
                pose.scale(.21f,.6f+(1-frac)*1.28f,.21f);pose.translate(-.5,-1,-.5);
                ctx.getBlockRenderDispatcher().renderSingleBlock(Foundry.block("arm").defaultBlockState(),pose,buf,light,overlay);pose.popPose();
            }
        });
    }
    static void send(int action){PacketDistributor.sendToServer(new Control(action));}
    static boolean hidden(Player p){
        if(p==null||!(Suit.worn(p).getItem() instanceof Suit)||Suit.active(Suit.worn(p)).index()!=3)return false;
        var n=Suit.read(Suit.worn(p));return n.getBoolean("on")&&!n.getBoolean("camo");
    }
    @EventBusSubscriber(modid=Foundry.ID,value=Dist.CLIENT)
    public static class Events {
        @SubscribeEvent public static void hide(RenderPlayerEvent.Pre e){if(hidden(e.getEntity())&&!(e.getEntity()==Minecraft.getInstance().player&&Minecraft.getInstance().screen instanceof Dashboard))e.setCanceled(true);}
        @SubscribeEvent public static void hands(RenderHandEvent e){if(hidden(Minecraft.getInstance().player))e.setCanceled(true);}
        @SubscribeEvent public static void optics(ComputeFovModifierEvent e){
            if(OPTICS.isDown()&&e.getPlayer()==Minecraft.getInstance().player&&Suit.worn(e.getPlayer()).getItem() instanceof Suit
                &&Suit.read(Suit.worn(e.getPlayer())).getBoolean("visor"))e.setNewFovModifier(e.getNewFovModifier()*.35f);
        }
        @SubscribeEvent public static void projections(RenderLevelStageEvent e){
            if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)return;
            var mc=Minecraft.getInstance();var player=mc.player;
            if(player==null||mc.options.hideGui||!(Suit.worn(player).getItem() instanceof Suit))return;
            var data=Suit.read(Suit.worn(player));int f=Suit.active(Suit.worn(player)).index();
            if(!data.getBoolean("on"))return;
            var plan=player.getOffhandItem();
            boolean project=(f==9||f==23||f==24||f==28&&(data.getInt("drone0")==3||data.getInt("drone1")==3||data.getInt("drone2")==3))&&plan.is(Foundry.item("blueprint"))&&data.contains("origin");
            boolean line=f==12&&data.contains("anchor");
            boolean barrier=f==14||f==29;
            if(!project&&!line&&!barrier)return;
            var matrices=e.getPoseStack();var camera=e.getCamera().getPosition();
            var source=mc.renderBuffers().bufferSource();var type=net.minecraft.client.renderer.RenderType.lines();
            var buffer=source.getBuffer(type);
            matrices.pushPose();matrices.translate(-camera.x,-camera.y,-camera.z);
            if(project){
                var origin=net.minecraft.core.BlockPos.of(data.getLong("origin"));
                var blocks=Suit.read(plan).getList("pattern",10);
                var held=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString();
                for(int i=0;i<Math.min(27,blocks.size());i++){
                    var part=blocks.getCompound(i);var pos=origin.offset(net.minecraft.core.BlockPos.of(part.getLong("offset")));
                    if(pos.distSqr(player.blockPosition())>100||!player.level().hasChunkAt(pos)||!player.level().isEmptyBlock(pos))continue;
                    boolean ready=part.getString("item").equals(held);
                    net.minecraft.client.renderer.LevelRenderer.renderLineBox(matrices,buffer,new net.minecraft.world.phys.AABB(pos).deflate(.015),ready?.22f:1,ready?1:.62f,ready?.94f:.28f,.74f);
                }
            }
            if(line){
                var end=net.minecraft.core.BlockPos.of(data.getLong("anchor")).getCenter();
                var start=player.getEyePosition().add(player.getLookAngle().scale(.5)).add(0,-.25,0);
                var direction=end.subtract(start).normalize();
                for(var point:java.util.List.of(start,end)){
                    buffer.addVertex(matrices.last(),(float)point.x,(float)point.y,(float)point.z).setColor(236,177,72,255)
                          .setNormal(matrices.last(),(float)direction.x,(float)direction.y,(float)direction.z);
                }
            }
            if(barrier){
                var base=player.position();
                for(int i=0;i<32;i++){
                    double a=i*Math.PI/16,b=(i+1)*Math.PI/16;
                    for(double angle:new double[]{a,b}){
                        buffer.addVertex(matrices.last(),(float)(base.x+6*Math.cos(angle)),(float)base.y+.14f,(float)(base.z+6*Math.sin(angle)))
                            .setColor(81,199,255,180).setNormal(matrices.last(),(float)-Math.sin(a),0,(float)Math.cos(a));
                    }
                }
            }
            matrices.popPose();source.endBatch(type);
        }
        @SubscribeEvent public static void tick(ClientTickEvent.Post e){
            var mc=Minecraft.getInstance();
            if(mc.player==null||mc.screen!=null||!(Suit.worn(mc.player).getItem() instanceof Suit))return;
            if(DRIVE.consumeClick())send(0);
            if(FLIGHT.consumeClick())send(84);
            if(ROLL.consumeClick())send(85);
            if(WHEEL.consumeClick())mc.setScreen(new Dashboard(true));
            else if(EDITOR.consumeClick())mc.setScreen(new Dashboard(false));
        }
        @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
            var mc=Minecraft.getInstance();var p=mc.player;
            if(p==null||mc.options.hideGui||mc.screen!=null||!(Suit.worn(p).getItem() instanceof Suit a)||!Dashboard.hud||!VISOR.get())return;
            var stack=Suit.worn(p);var n=Suit.read(stack);var f=Suit.active(stack);
            var g=e.getGuiGraphics();float zoom=ZOOM.get().floatValue();g.pose().pushPose();g.pose().scale(zoom,zoom,1);int w=(int)(g.guiWidth()/zoom),h=(int)(g.guiHeight()/zoom);int c=0xff000000|f.color();
            float phase=Mth.clamp((n.getLong("ready")-p.level().getGameTime())/(float)Math.max(1,n.getInt("duration")),0,1);
            if(mc.options.getCameraType().isFirstPerson()){
                int d=4+(LIMITED.get()?0:(int)(phase*h*.48));
                g.fill(0,0,w,d,0xe0111a22);g.fill(0,h-d,w,h,0xe0111a22);
                g.fill(0,d,65,d+1,c);g.fill(w-65,d,w,d+1,c);
                if(RAIN.get()&&!LIMITED.get()&&p.level().isRainingAt(p.blockPosition().above())){
                    int time=p.tickCount%4096;
                    for(int i=0;i<18;i++){
                        int x=3+(i*43)%Math.max(1,w/7);
                        int y=(i*97+time*(1+i%3))%h;
                        if((i&1)==1)x=w-x;
                        g.fill(x,y,x+1,y+4+i%6,0x70b5dfff);
                    }
                }
            }
            g.pose().pushPose();
            g.pose().translate(Math.max(0,w-141)*HUD_X.get()/100,Math.max(0,h-71)*HUD_Y.get()/100,0);
            g.fill(7,10,134,61,(ALPHA.get()*255/100<<24)|0x111b23);g.fill(7,10,9,61,c);
            g.drawString(mc.font,f.id().toUpperCase(Locale.ROOT)+(n.getBoolean("on")?"  /  LIVE":"  /  IDLE"),14,15,c);
            int energy=n.getInt(n.contains("shell")?"reserve":"energy"),cap=n.contains("shell")?f.capacity():Power.capacity(a.form,n);
            g.fill(14,27,126,30,0xff48535c);g.fill(14,27,14+112*energy/cap,30,c);
            g.drawString(mc.font,energy+" FE   "+n.getInt("heat")+" C",14,34,0xfff0f0ee);
            g.drawString(mc.font,"Hull "+n.getInt("integrity")+"%  "+p.getDirection().getName().toUpperCase(Locale.ROOT),14,46,0xffbdd1cf);
            if(f.index()==5||f.index()==17||f.index()==25)
                g.drawString(mc.font,n.getBoolean("auto")?"GUIDANCE":new String[]{"CRUISE","HOVER","GLIDE"}[Math.clamp(n.getInt("flight"),0,2)],14,64,c);
            g.pose().popPose();
            if(n.getBoolean("visor")&&mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK){
                var at=hit.getBlockPos();
                var name=p.level().getBlockState(at).getBlock().getName().getString();
                g.drawCenteredString(mc.font,name+" / "+at.toShortString(),w/2,h-58,0xff8de6e2);
            }
            String pos=p.blockPosition().toShortString()+"  /  "+String.format(Locale.ROOT,"%.1f m/s",20*(p.onGround()?p.getDeltaMovement().horizontalDistance():p.getDeltaMovement().length()));
            g.drawString(mc.font,pos,w-10-mc.font.width(pos),14,0xfff9f1dc);
            if(n.contains("base")&&n.getString("dimension").equals(p.level().dimension().location().toString()))g.drawString(mc.font,"WP "+n.getInt("destination")+"  "+(int)p.position().distanceTo(net.minecraft.core.BlockPos.of(n.getLong("base")).getCenter())+" m",w-95,27,c);
            g.pose().popPose();
        }
    }
}
