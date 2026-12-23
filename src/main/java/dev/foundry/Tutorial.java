package dev.foundry;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class Tutorial implements PonderPlugin {
    @Override public String getModId(){return Foundry.ID;}
    @Override public void registerTags(PonderTagRegistrationHelper<ResourceLocation> h){
        h.registerTag("frames").title("Foundry").description("Assembly, frames and shells").item(Foundry.GANTRY.get()).addToIndex().register();
        h.addTagToComponent(Foundry.id("gantry"),Foundry.id("frames"));
        for(var f:Catalog.FORMS)h.addTagToComponent(Foundry.id(f.id()),Foundry.id("frames"));
    }
    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper){
        helper.forComponents(Foundry.id("gantry"),Foundry.id("arm"),Foundry.id("frame_post"),Foundry.id("component_bin"),Foundry.id("platform"))
            .addStoryBoard("bay",Tutorial::station);
        for(var form:Catalog.FORMS)helper.forComponents(Foundry.id(form.id()),Foundry.id(form.module())).addStoryBoard("bay",(s,u)->demonstrate(s,u,form));
    }
    static void station(SceneBuilder s,SceneBuildingUtil u){
        s.title("gantry","Building the Foundry assembly gantry");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(8);
        s.world().showSection(u.select().fromTo(2,1,1,2,1,3),Direction.DOWN);
        s.overlay().showText(75).text("From north to south, place a bin, the controller and a platform.").pointAt(new Vec3(2.5,1.8,2.5));
        s.idle(80);
        for(int y=1;y<=4;y++){
            for(int x:new int[]{1,3})s.world().showSection(u.select().position(x,y,3),Direction.DOWN);
            s.idle(8);
        }
        s.overlay().showText(75).text("Flank the platform with two columns of three posts. Cap both with assembly arms.").pointAt(new Vec3(1.5,4,3.5)).attachKeyFrame();
        s.idle(80);
        s.world().showSection(u.select().fromTo(0,1,2,1,1,2),Direction.EAST);
        s.rotateCameraY(75);
        s.overlay().showText(80).text("Connect rotation on the east or west face. The controller consumes 8 SU per RPM.").pointAt(new Vec3(1,1.5,2.5)).attachKeyFrame();
        s.idle(85);
        s.overlay().showText(90).text("Feed components into the controller. Research a frame, then select Build.").pointAt(new Vec3(2.5,2,2.5));
        s.idle(95);
        s.world().showSection(u.select().position(2,4,3),Direction.DOWN);
        s.overlay().showText(70).text("Install a crown upgrade between the arms to manufacture outer shells.").pointAt(new Vec3(2.5,4.5,3.5));
        s.idle(75);s.markAsFinished();
    }
    static void demonstrate(SceneBuilder s,SceneBuildingUtil u,Catalog.Form form){
        s.title("fit_"+form.id(),form.id().toUpperCase(java.util.Locale.ROOT)+" deployment");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(5);
        s.world().showSection(u.select().layersFrom(1),Direction.DOWN);
        var pos=new Vec3(3.5,1,.65);
        s.world().createItemEntity(new Vec3(2.5,3,2.5),Vec3.ZERO,new ItemStack(Foundry.item(form.module()),form.modules()));
        s.overlay().showText(70).text("Fabricate "+form.modules()+" × "+form.module().replace('_',' ')+" for the gantry.").pointAt(pos);
        s.idle(75);
        var link=s.world().createEntity(level->{
            var stand=new ArmorStand(level,3.5,1,.65);
            stand.setInvisible(true);stand.setNoGravity(true);stand.setNoBasePlate(true);
            var stack=new ItemStack(Foundry.item(form.id()));var n=Suit.read(stack);n.putBoolean("open",true);Suit.save(stack,n);
            stand.setItemSlot(EquipmentSlot.CHEST,stack);return stand;
        });
        s.rotateCameraY(-20);
        s.overlay().showText(85).text(form.shell()?"Link the docked shell while wearing the Omni-Suit. Call it from the Shells tab.":form.index()==22?"Use the core with an empty chest slot. Hold the wheel key to select a form.":"Place the frame. Interact to open its rear hatch, then walk forward into it.").pointAt(pos.add(0,1,0)).attachKeyFrame();
        s.idle(90);
        s.world().modifyEntity(link,entity->{if(entity instanceof ArmorStand a){var stack=Suit.worn(a);var n=Suit.read(stack);n.putBoolean("open",false);n.putBoolean("on",true);Suit.save(stack,n);}});
        s.rotateCameraY(-20);
        s.overlay().showText(90).text(form.hint()).pointAt(pos.add(0,1,0)).attachKeyFrame();
        s.idle(95);s.markAsFinished();
    }
}
