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
        float deploy=1-Mth.clamp((n.getLong("ready")-pilot.level().getGameTime()-pt)/Math.max(1,n.getInt("duration")),0,1);
        if(f.shell()&&n.contains("outer")){
            var inner=n.copy();inner.remove("shell");inner.remove("outer");
            draw(pose,buf,light,getParentModel(),Catalog.get(n.getInt("form")),inner,walk,amplitude,age,1,true);
        }
        float scale=f.shell()?1.64f:f.index()==21?1.48f:1;
        pose.pushPose();pose.translate(0,1.5f*(1-scale),0);pose.scale(scale,scale,scale);
        draw(pose,buf,light,getParentModel(),f,n,walk,amplitude,age,Client.LIMITED.get()?1:deploy,Minecraft.getInstance().player!=null&&pilot.distanceToSqr(Minecraft.getInstance().player)>Client.DETAIL.get()*Client.DETAIL.get());
        pose.popPose();
    }
    static final int[] ORDER={7,3,4,4,1,0,5,6};
    static void draw(PoseStack pose,MultiBufferSource buf,int light,HumanoidModel<?> model,Catalog.Form f,CompoundTag n,float walk,float amount,float age,float progress,boolean low){
        boolean active=n.getBoolean("on");
        if(Client.LIMITED.get()){age=0;amount=0;}
        for(int slot=0;slot<8;slot++){
            float phase=Mth.clamp(progress*9-ORDER[slot],0,1);
            if(phase==0)continue;
            var type=Operations.part(n,f,slot);
            var texture=Foundry.id("textures/suit/"+type.id()+".png");
            int paint=n.getInt("color"+slot);
            int tint=paint==0?0xffffffff:0xff000000|Catalog.get(paint-1).color();
            if(n.getInt(Catalog.PARTS.get(slot))>50)tint=0xff984f3a;
            if(f.index()==3&&active&&n.getBoolean("camo"))tint=0xff768b67;
            var buffer=buf.getBuffer(RenderType.entityCutoutNoCull(texture));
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
                float x=b.point[0]/16,y=b.point[1]/16,z=b.point[2]/16;
                pose.translate(x,y,z);
                float rx=b.angles[0],ry=b.angles[1],rz=b.angles[2];
                if(b.name.startsWith("wing"))rz+=side*(active?Mth.sin(age*.19f)*7:67);
                if(b.name.startsWith("hatch")&&n.getBoolean("open"))ry+=105*side;
                if(b.name.startsWith("claw")){
                    if(active)pose.translate(side*.15f,0,b.name.endsWith("-1")?-.23f:.19f);
                    float cycle=walk*.75f+(b.name.endsWith("-1")?3.14f:0);
                    ry+=Mth.sin(cycle)*30*amount*side;
                    rz+=side*(active?Mth.cos(cycle)*18*amount:25);
                }
                if(b.name.startsWith("tool")&&active)rz+=age*18;
                if(slot==0&&n.getBoolean("open"))rx-=30;
                pose.mulPose(Axis.YP.rotationDegrees(ry));pose.mulPose(Axis.XP.rotationDegrees(rx));pose.mulPose(Axis.ZP.rotationDegrees(rz));
                pose.translate(-x,-y,-z);
                b.shell.render(pose,buffer,light,OverlayTexture.NO_OVERLAY,tint);
                if(!low)b.glow.render(pose,buffer,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }
}
