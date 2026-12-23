package dev.foundry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

final class Tooling {
    static final String[] HANDOFF={"joint","servo","frame","reinforced_plate","cooling","core"};
    static void render(Works w,Catalog.Form form,float fraction,PoseStack pose,MultiBufferSource buf,int light,int overlay){
        int phase=Math.min(5,(int)(fraction*6));
        double wave=fraction*6-phase;
        double reach=Client.LIMITED.get()?.65:Math.sin(wave*Math.PI);
        double height=new double[]{1.08,1.34,1.66,1.85,1.92,2.26}[phase];
        for(int side:new int[]{-1,1}){
            var mounting=new Vec3(.5+side*.76,3.36,1.44);
            var claw=new Vec3(.5+side*(.75-.4*reach),2.77+(height-2.77)*reach,1.22+reach*.24);
            var elbow=new Vec3(.5+side*.67,(mounting.y+claw.y)*.5,1.05-.31*reach);
            strut("arm",mounting,elbow,.17f,pose,buf,light,overlay);
            strut("frame_post",elbow,claw,.13f,pose,buf,light,overlay);
            strut("upgrade",elbow.add(0,-.115,0),elbow.add(0,.115,0),.24f,pose,buf,light,overlay);
            var grip=claw.add(-side*.12,0,0);
            for(int jaw:new int[]{-1,1}){
                strut("arm",claw.add(0,0,.09*jaw),grip.add(-side*.06,0,jaw*(.15-reach*.08)),.08f,pose,buf,light,overlay);
            }
            if(wave<.53&&!Client.LIMITED.get()){
                var stack=new ItemStack(Foundry.item(side<0||phase!=4?HANDOFF[phase]:form.module()));
                pose.pushPose();pose.translate(grip.x,grip.y,grip.z);
                pose.scale(.22f,.22f,.22f);
                Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,light,overlay,pose,buf,w.getLevel(),phase);
                pose.popPose();
            }
        }
    }
    static void strut(String material,Vec3 start,Vec3 end,float width,PoseStack pose,MultiBufferSource buf,int light,int overlay){
        var delta=end.subtract(start);var d=delta.normalize();
        pose.pushPose();pose.translate(start.x,start.y,start.z);
        pose.mulPose(new Quaternionf().rotationTo(0,1,0,(float)d.x,(float)d.y,(float)d.z));
        pose.scale(width,(float)delta.length(),width);pose.translate(-.5,0,-.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Foundry.block(material).defaultBlockState(),pose,buf,light,overlay);
        pose.popPose();
    }
}
