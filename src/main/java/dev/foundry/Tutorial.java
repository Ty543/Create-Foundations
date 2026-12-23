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
    private static final java.util.List<String[]> lessons=readLessons();
    private static java.util.List<String[]> readLessons(){
        try(var stream=Tutorial.class.getResourceAsStream("/lessons.tsv")){
            return new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().map(line->line.split("\t")).toList();
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    @Override public String getModId(){return Foundry.ID;}
    @Override public void registerTags(PonderTagRegistrationHelper<ResourceLocation> h){
        h.registerTag("service").title("Field operations").description("Equipment, logistics, training and power").item(Foundry.item("portable_foundry")).addToIndex().register();
        var serviceItems=new java.util.HashSet<String>();
        for(var row:lessons){serviceItems.add(row[2]);serviceItems.add(row[3]);}
        serviceItems.add("cycle_core");
        for(var id:serviceItems)h.addTagToComponent(Foundry.id(id),Foundry.id("service"));
        h.registerTag("frames").title("Foundry").description("Assembly, frames and shells").item(Foundry.GANTRY.get()).addToIndex().register();
        h.addTagToComponent(Foundry.id("gantry"),Foundry.id("frames"));
        for(var f:Catalog.FORMS)h.addTagToComponent(Foundry.id(f.id()),Foundry.id("frames"));
    }
    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper){
        helper.forComponents(Foundry.id("gantry"),Foundry.id("arm"),Foundry.id("frame_post"),Foundry.id("component_bin"),Foundry.id("platform"))
            .addStoryBoard("bay",Tutorial::station);
        for(var form:Catalog.FORMS)helper.forComponents(Foundry.id(form.id()),Foundry.id(form.module())).addStoryBoard("bay",(s,u)->demonstrate(s,u,form));
        for(var row:lessons){
            var items=new java.util.ArrayList<ResourceLocation>();
            items.add(Foundry.id(row[2]));items.add(Foundry.id(row[3]));
            if(row[0].equals("power"))items.add(Foundry.id("cycle_core"));
            helper.forComponents(items.toArray(ResourceLocation[]::new)).addStoryBoard("bay",(s,u)->lesson(s,u,row));
        }
    }
    static void lesson(SceneBuilder s,SceneBuildingUtil u,String[] row){
        String id=row[0];s.title("lesson_"+id,row[1]);s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(8);
        var station=new net.minecraft.core.BlockPos(3,1,2);
        if(id.equals("wireless")||id.equals("service")||id.equals("transport")){
            s.world().showSection(u.select().fromTo(0,1,2,2,1,2),Direction.DOWN);s.idle(15);
        }
        if(row[2].equals("upgrade")){
            s.world().showSection(u.select().layersFrom(1),Direction.DOWN);station=new net.minecraft.core.BlockPos(2,4,3);
        }else{
            s.world().setBlock(station,Foundry.block(row[2]).defaultBlockState(),false);
            s.world().showSection(u.select().position(station),Direction.DOWN);
        }
        s.overlay().showText(95).text(row[5]).pointAt(station.getCenter());s.idle(100);
        var item=s.world().createItemEntity(station.above(2).getCenter(),Vec3.ZERO,new ItemStack(Foundry.item(row[3])));
        s.rotateCameraY(35);
        s.overlay().showText(105).text(row[6]).pointAt(station.above().getCenter()).attachKeyFrame();
        s.idle(110);
        s.world().modifyEntity(item,entity->entity.discard());
        var pilot=s.world().createEntity(level->{
            var stand=new ArmorStand(level,1.5,1,1.15);
            stand.setInvisible(true);stand.setNoGravity(true);stand.setNoBasePlate(true);
            var stack=new ItemStack(Foundry.item(row[4]));var data=Suit.read(stack);
            data.putBoolean("on",true);data.putInt("form",5);Suit.save(stack,data);
            stand.setItemSlot(EquipmentSlot.CHEST,stack);return stand;
        });
        s.idle(18);
        s.world().modifyEntity(pilot,entity->{
            if(entity instanceof ArmorStand a){
                var stack=Suit.worn(a);var data=Suit.read(stack);
                switch(id){
                    case "finish" -> {data.putInt("color1",6);data.putInt("badge1",3);data.putInt("number1",8);}
                    case "nano" -> data.putInt("form",4);
                    case "practice" -> a.setPos(a.position().add(0,1,0));
                    case "shell" -> a.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Foundry.item("omni")));
                    case "storage","transport" -> data.putBoolean("open",true);
                }
                Suit.save(stack,data);
            }
        });
        s.effects().indicateSuccess(station);s.rotateCameraY(-55);
        s.overlay().showText(105).text(row[7]).pointAt(new Vec3(1.5,2,1.15)).attachKeyFrame();s.idle(110);s.markAsFinished();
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
