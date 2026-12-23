package dev.foundry;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import java.util.*;

final class Rig<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T,M>{
    record Bone(String name,int slot,String socket,float[] point,float[] angles,ModelPart shell,ModelPart glow){}
    static final Map<Integer,List<Bone>> parts=new HashMap<>();
    static final Set<Direction> ALL=EnumSet.allOf(Direction.class);
    static float[] floats(JsonElement e){var a=e.getAsJsonArray();return new float[]{a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat()};}
    static List<Bone> load(int index){
        var f=Catalog.get(index);var list=new ArrayList<Bone>();
        try(var reader=Minecraft.getInstance().getResourceManager().openAsReader(Foundry.id("rigs/"+f.id()+".json"))){
            for(var entry:JsonParser.parseReader(reader).getAsJsonArray()){
                var a=entry.getAsJsonArray();var shell=new ArrayList<ModelPart.Cube>();var lights=new ArrayList<ModelPart.Cube>();
                for(var elem:a.get(5).getAsJsonArray()){
                    var c=elem.getAsJsonArray();int mat=c.get(0).getAsInt();
                    (mat==4?lights:shell).add(new ModelPart.Cube(mat%2*64,mat/2*40,c.get(1).getAsFloat(),c.get(2).getAsFloat(),c.get(3).getAsFloat(),c.get(4).getAsFloat(),c.get(5).getAsFloat(),c.get(6).getAsFloat(),0,0,0,false,128,128,ALL));
                }
                list.add(new Bone(a.get(0).getAsString(),a.get(1).getAsInt(),a.get(2).getAsString(),floats(a.get(3)),floats(a.get(4)),new ModelPart(shell,Map.of()),new ModelPart(lights,Map.of())));
            }
        }catch(Exception e){throw new IllegalArgumentException("Invalid Foundry model "+f.id(),e);}
        return list;
    }
    Rig(RenderLayerParent<T,M> parent){super(parent);}
    @Override public void render(PoseStack pose,MultiBufferSource buf,int light,T pilot,float walk,float amplitude,float pt,float age,float yaw,float pitch){
        var stack=Suit.worn(pilot);
        if(!(stack.getItem() instanceof Suit))return;
        var f=Suit.active(stack);var n=Suit.read(stack);
        if(n.getBoolean("lit")&&pilot instanceof net.minecraft.world.entity.decoration.ArmorStand)light=LightTexture.FULL_BRIGHT;
        float deploy=1-Mth.clamp((n.getLong("ready")-pilot.level().getGameTime()-pt)/Math.max(1,n.getInt("duration")),0,1);
        if(f.shell()&&n.contains("outer")){
            var inner=n.copy();inner.remove("shell");inner.remove("outer");
            draw(pose,buf,light,getParentModel(),Catalog.get(n.getInt("form")),inner,walk,amplitude,age,1,true);
        }
        float scale=f.shell()?1.64f:f.index()==21?1.48f:1;
        var cue=Motion.observe(pilot,f,n,walk,amplitude,age,pt,Client.LIMITED.get());
        pose.pushPose();
        long rolling=n.getLong("roll")-pilot.level().getGameTime();
        if(!Client.LIMITED.get()&&rolling>0&&rolling<=14&&n.getBoolean("on")){
            pose.translate(0,.6,0);pose.mulPose(Axis.ZP.rotationDegrees(360*(14-rolling+pt)/14));pose.translate(0,-.6,0);
        }
        pose.translate(0,1.5f*(1-scale)+cue.bodyY(),0);
        if(cue.bodyPitch()!=0)pose.mulPose(Axis.XP.rotationDegrees(cue.bodyPitch()));
        pose.scale(scale,scale*cue.squash(),scale);
        draw(pose,buf,light,getParentModel(),f,n,walk,amplitude,age,Client.LIMITED.get()?1:deploy,Minecraft.getInstance().player!=null&&pilot.distanceToSqr(Minecraft.getInstance().player)>Client.DETAIL.get()*Client.DETAIL.get(),cue);
        pose.popPose();
    }
    static final String[] MARKS={"","101010010000000","010111010101000","100010001010100","001001010100100",
        "111101101101111","010110010010111","111001111100111","111001111001111","101101111001001","111100111001111","111100111101111","111001001001001","111101111101111","111101111001111"};
    static final ModelPart[] INSIGNIA=new ModelPart[MARKS.length];
    static ModelPart insignia(int id){
        if(INSIGNIA[id]!=null)return INSIGNIA[id];
        List<ModelPart.Cube> cubes=new ArrayList<>();
        for(int i=0;i<15;i++)if(MARKS[id].charAt(i)=='1')
            cubes.add(new ModelPart.Cube(67,84,(i%3-1.5f)*.4f,(i/3-2.5f)*.4f,0,.405f,.405f,.12f,0,0,0,false,128,128,ALL));
        return INSIGNIA[id]=new ModelPart(cubes,Map.of());
    }
    static final String[] FACES={"helmet","breast","piston_left","piston_right","thigh_left","boot_right","hatch_left","pauldron_right"};
    static final float[][] STAMP={{0,-7,-5.22f},{0,8,-3.6f},{1,7,-3.65f},{-1,7,-3.65f},{0,5,-3.3f},{0,10,-4.32f},{2,6,4.5f},{-1,0,-3.65f}};
    static final int[] ORDER={7,3,4,4,1,0,5,6};
    static void draw(PoseStack pose,MultiBufferSource buf,int light,HumanoidModel<?> model,Catalog.Form f,CompoundTag n,float walk,float amount,float age,float progress,boolean low){
        draw(pose,buf,light,model,f,n,walk,amount,age,progress,low,Motion.NONE);
    }
    static void draw(PoseStack pose,MultiBufferSource buf,int light,HumanoidModel<?> model,Catalog.Form f,CompoundTag n,float walk,float amount,float age,float progress,boolean low,Motion.Cue cue){
        boolean active=n.getBoolean("on");
        if(Client.LIMITED.get()){age=0;amount=0;}
        float deploy=progress;
        if(cue.retract()>0)deploy=1-cue.retract();
        if(cue.eject()>0)deploy=1-cue.eject()*.85f;
        if(cue.packed()>0)deploy=1-cue.packed()*.7f;
        for(int slot=0;slot<8;slot++){
            float phase=Mth.clamp(deploy*9-ORDER[slot],0,1);
            if(phase==0)continue;
            var type=Operations.part(n,f,slot);
            var texture=Foundry.id("textures/suit/"+type.id()+".png");
            int paint=n.getInt("color"+slot);
            int tint=paint==0?0xffffffff:0xff000000|Catalog.get(paint-1).color();
            if(n.getInt(Catalog.PARTS.get(slot))>50)tint=0xff984f3a;
            if(f.index()==3&&active&&n.getBoolean("camo"))tint=0xff768b67;
            tint=Motion.tint(tint,cue,age);
            var buffer=buf.getBuffer(cue.alpha()<0.98f?RenderType.entityTranslucent(texture):RenderType.entityCutoutNoCull(texture));
            for(var b:parts.computeIfAbsent(type.index(),Rig::load)){
                if(b.slot!=slot||low&&slot==6)continue;
                pose.pushPose();
                if(model!=null){
                    ModelPart parent=switch(b.socket){
                        case "head"->model.head;case "left_arm"->model.leftArm;case "right_arm"->model.rightArm;
                        case "left_leg"->model.leftLeg;case "right_leg"->model.rightLeg;default->model.body;};
                    parent.translateAndRotate(pose);
                }else switch(b.socket){
                    case "left_arm"->pose.translate(5/16f,2/16f,0);case "right_arm"->pose.translate(-5/16f,2/16f,0);
                    case "left_leg"->pose.translate(1.9f/16,.75f,0);case "right_leg"->pose.translate(-1.9f/16,.75f,0);
                }
                float side=b.name.contains("left")?1:-1;
                float open=1-phase;
                if(open>0)pose.translate(slot==0?0:side*open*.55f,-open*.45f,open*.4f);
                if(cue.eject()>0)pose.translate(side*cue.eject()*.42f,cue.eject()*.18f,-cue.eject()*.28f);
                if(cue.refit()>0)pose.translate(side*cue.refit()*.08f,cue.refit()*.05f,0);
                if(cue.repair()>0||cue.reform()>0)pose.translate(0,(cue.repair()+cue.reform())*.02f*Mth.sin(age*.4f+slot),0);
                if(cue.idle()>0&&(b.socket.equals("body")||b.socket.equals("head")))pose.translate(0,Mth.sin(age*.09f)*.008f,0);
                if(cue.jump()>0&&b.socket.contains("leg"))pose.translate(0,cue.jump()*.04f,0);
                if(cue.fall()>0&&b.socket.contains("arm"))pose.translate(side*cue.fall()*.05f,0,0);
                if(cue.land()>0&&b.socket.contains("leg"))pose.translate(0,-cue.land()*.03f,0);
                if(cue.hover()>0)pose.translate(0,Mth.sin(age*.16f)*.01f,0);
                if(cue.flight()>0&&b.socket.equals("body"))pose.translate(0,0,-.03f);
                if(cue.climb()>0&&(b.socket.contains("arm")||b.name.startsWith("claw")))pose.translate(0,cue.climb()*.04f,-cue.climb()*.05f);
                if(cue.exit()>0&&b.name.startsWith("hatch"))pose.translate(0,0,cue.exit()*.08f);
                if(cue.dock()>0)pose.translate(0,-cue.dock()*.03f,cue.dock()*.02f);
                float x=b.point[0]/16,y=b.point[1]/16,z=b.point[2]/16;
                pose.translate(x,y,z);
                float rx=b.angles[0],ry=b.angles[1],rz=b.angles[2];
                if(b.name.startsWith("wing")){
                    if(cue.fins()>0){ry+=side*(18+Mth.sin(age*.28f)*22*cue.fins());rx+=Mth.cos(age*.22f)*10*cue.fins();}
                    else rz+=side*(active?Mth.sin(age*.19f)*7:67);
                    if(cue.flight()>0)rz+=side*(cue.flight()*12+Mth.sin(age*.31f)*9);
                    if(cue.hover()>0)rz+=side*(8+Mth.sin(age*.2f)*5);
                }
                if(b.name.startsWith("hatch")&&(n.getBoolean("open")||cue.exit()>0||cue.dock()>0))ry+=105*side*(n.getBoolean("open")?1:Math.max(cue.exit(),cue.dock()));
                if(b.name.startsWith("claw")){
                    if(active)pose.translate(side*.15f,0,b.name.endsWith("-1")?-.23f:.19f);
                    float cycle=walk*.75f+(b.name.endsWith("-1")?3.14f:0);
                    ry+=Mth.sin(cycle)*30*amount*side;
                    rz+=side*(active?Mth.cos(cycle)*18*amount:25);
                    if(cue.climb()>0)rx-=cue.climb()*16;
                }
                if(b.name.startsWith("tool")){
                    pose.translate(0,0,active?-.10f:.18f);
                    if(active)rz+=age*18;
                }
                if(b.name.startsWith("tank")){
                    pose.translate(side*(active?.07f:0),active?-.06f:0,active?.10f:0);
                    if(cue.cargo()>0)pose.translate(side*cue.cargo()*.08f,0,cue.cargo()*.06f);
                    if(cue.heat()>0)pose.translate(0,Mth.sin(age*.25f)*cue.heat()*.02f,0);
                }
                if(b.name.startsWith("belt")&&cue.cargo()>0)pose.translate(side*cue.cargo()*.05f,-cue.cargo()*.03f,0);
                if(b.name.startsWith("vane")){
                    rz+=active?side*(20+Mth.sin(age*.12f)*4):0;
                    if(cue.rollers()>0)rx+=age*(8+12*cue.rollers());
                    if(cue.charge()>0)rz+=side*Mth.sin(age*.4f)*8*cue.charge();
                }
                if(b.name.startsWith("boot")&&cue.rollers()>0)rx+=age*(10+14*cue.rollers());
                if(b.name.startsWith("boot")&&cue.land()>0)rx+=cue.land()*12;
                if(slot==0&&(n.getBoolean("open")||cue.exit()>0))rx-=30*(n.getBoolean("open")?1:cue.exit());
                if(cue.cloak()>0&&b.socket.equals("head"))ry+=Mth.sin(age*.18f)*4*cue.cloak();
                pose.mulPose(Axis.YP.rotationDegrees(ry));pose.mulPose(Axis.XP.rotationDegrees(rx));pose.mulPose(Axis.ZP.rotationDegrees(rz));
                pose.translate(-x,-y,-z);
                b.shell.render(pose,buffer,light,OverlayTexture.NO_OVERLAY,tint);
                if(!low)b.glow.render(pose,buffer,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,tint);
                if(!low&&b.name.equals(FACES[slot])){
                    float[] at=STAMP[slot];int emblem=n.getInt("badge"+slot),digit=n.getInt("number"+slot);
                    pose.translate(at[0]/16,at[1]/16,at[2]/16);
                    if(slot==6)pose.mulPose(Axis.YP.rotationDegrees(180));
                    if(emblem>=1&&emblem<=4){
                        pose.translate(-.047f,0,0);insignia(emblem).render(pose,buffer,light,OverlayTexture.NO_OVERLAY,Motion.tint(0xffe8ad46,cue,age));pose.translate(.047f,0,0);
                    }
                    if(digit>0&&digit<=10){
                        pose.translate(.047f,0,0);insignia(4+digit).render(pose,buffer,light,OverlayTexture.NO_OVERLAY,tint);
                    }
                }
                pose.popPose();
            }
        }
    }
}
