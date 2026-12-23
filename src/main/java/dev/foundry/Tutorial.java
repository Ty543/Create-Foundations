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
        serviceItems.add("maintenance");
        for(var id:serviceItems)h.addTagToComponent(Foundry.id(id),Foundry.id("service"));
        h.registerTag("frames").title("Foundry").description("Assembly, frames and shells").item(Foundry.GANTRY.get()).addToIndex().register();
        h.addTagToComponent(Foundry.id("gantry"),Foundry.id("frames"));
        for(var f:Catalog.FORMS)h.addTagToComponent(Foundry.id(f.id()),Foundry.id("frames"));
    }
    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper){
        helper.forComponents(Foundry.id("gantry"),Foundry.id("arm"),Foundry.id("frame_post"),Foundry.id("component_bin"),Foundry.id("platform"))
            .addStoryBoard("bay",Tutorial::station);
        helper.forComponents(Foundry.id("gantry"),Foundry.id("platform")).addStoryBoard("bay",Tutorial::gantryEquip);
        helper.forComponents(Foundry.id("gantry")).addStoryBoard("bay",Tutorial::docking);
        helper.forComponents(Foundry.id("hangar"),Foundry.id("platform")).addStoryBoard("bay",Tutorial::contraptions);
        helper.forComponents(Foundry.id("maintenance")).addStoryBoard("bay",Tutorial::maintenance);
        for(var form:Catalog.FORMS){
            helper.forComponents(Foundry.id(form.id()),Foundry.id(form.module())).addStoryBoard("bay",(s,u)->demonstrate(s,u,form));
            helper.forComponents(Foundry.id(form.module())).addStoryBoard("bay",(s,u)->modules(s,u,form));
        }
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
    static void gantryEquip(SceneBuilder s,SceneBuildingUtil u){
        s.title("lesson_gantry_equip","Equipping from the gantry");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(8);
        s.world().showSection(u.select().layersFrom(1),Direction.DOWN);s.idle(12);
        var platform=new Vec3(2.5,1.8,3.5);
        s.overlay().showText(90).text("Finish a frame so it occupies the controller output. Keep rotation connected.").pointAt(new Vec3(2.5,2,2.5));
        s.idle(95);
        var stand=s.world().createEntity(level->{
            var a=new ArmorStand(level,2.5,1,3.5);
            a.setInvisible(true);a.setNoGravity(true);a.setNoBasePlate(true);
            var stack=new ItemStack(Foundry.item("falcon"));var n=Suit.read(stack);n.putBoolean("on",true);Suit.save(stack,n);
            a.setItemSlot(EquipmentSlot.CHEST,stack);return a;
        });
        s.rotateCameraY(30);
        s.overlay().showText(95).text("Stand on the platform with an empty chest slot, then choose Equip.").pointAt(platform).attachKeyFrame();
        s.idle(100);
        s.world().modifyEntity(stand,entity->{if(entity instanceof ArmorStand a)a.setPos(2.5,1,3.2);});
        s.effects().indicateSuccess(u.grid().at(2,1,3));
        s.overlay().showText(90).text("The gantry fits the output onto the pilot. Shells cannot be worn this way.").pointAt(platform).attachKeyFrame();
        s.idle(95);s.markAsFinished();
    }
    static void modules(SceneBuilder s,SceneBuildingUtil u,Catalog.Form form){
        s.title("lesson_modules_"+form.id(),form.module().replace('_',' ').toUpperCase(java.util.Locale.ROOT)+" modules");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(6);
        s.world().showSection(u.select().position(2,1,2),Direction.DOWN);s.idle(10);
        var gantry=new Vec3(2.5,2,2.5);
        s.world().createItemEntity(new Vec3(2.5,3,2.5),Vec3.ZERO,new ItemStack(Foundry.item(form.module()),form.modules()));
        s.overlay().showText(90).text("Research consumes one "+form.module().replace('_',' ')+" and "+(form.shell()?4:1)+" circuit"+(form.shell()?"s":"")+".").pointAt(gantry);
        s.idle(95);
        s.rotateCameraY(25);
        s.overlay().showText(95).text("Assembly then spends "+form.modules()+" specialty module"+(form.modules()==1?"":"s")+" with the shared frame bill.").pointAt(gantry).attachKeyFrame();
        s.idle(100);
        s.overlay().showText(90).text("Keep the matching modules in the nine controller inputs before Build.").pointAt(gantry).attachKeyFrame();
        s.idle(95);s.markAsFinished();
    }
    static void docking(SceneBuilder s,SceneBuildingUtil u){
        s.title("lesson_docking","Docking a worn frame");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(8);
        s.world().showSection(u.select().layersFrom(1),Direction.DOWN);s.idle(12);
        var stand=s.world().createEntity(level->{
            var a=new ArmorStand(level,2.5,1,3.5);
            a.setInvisible(true);a.setNoGravity(true);a.setNoBasePlate(true);
            var stack=new ItemStack(Foundry.item("manta"));var n=Suit.read(stack);n.putBoolean("on",false);Suit.save(stack,n);
            a.setItemSlot(EquipmentSlot.CHEST,stack);return a;
        });
        s.overlay().showText(90).text("Wear the frame and open the gantry with an empty output and no active job.").pointAt(new Vec3(2.5,2,2.5));
        s.idle(95);
        s.world().modifyEntity(stand,entity->{if(entity instanceof ArmorStand a)a.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);});
        s.rotateCameraY(-25);
        s.overlay().showText(95).text("Choose Dock. The worn suit moves into the controller output.").pointAt(new Vec3(2.5,2.2,2.5)).attachKeyFrame();
        s.idle(100);
        s.effects().indicateSuccess(u.grid().at(2,1,2));
        s.overlay().showText(90).text("Rotation charges the docked frame and consumes spare plates for repairs.").pointAt(new Vec3(2.5,2,2.5)).attachKeyFrame();
        s.idle(95);s.markAsFinished();
    }
    static void contraptions(SceneBuilder s,SceneBuildingUtil u){
        s.title("lesson_contraptions","Docking on a moving hangar");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(8);
        var hangar=new net.minecraft.core.BlockPos(3,1,2);
        s.world().setBlock(hangar,Foundry.block("hangar").defaultBlockState(),false);
        s.world().showSection(u.select().position(hangar),Direction.DOWN);s.idle(12);
        s.overlay().showText(90).text("Place a Create seat beside the hangar before assembling the contraption.").pointAt(hangar.getCenter());
        s.idle(95);
        var rider=s.world().createEntity(level->{
            var a=new ArmorStand(level,3.5,1,2.5);
            a.setInvisible(true);a.setNoGravity(true);a.setNoBasePlate(true);
            var stack=new ItemStack(Foundry.item("falcon"));var n=Suit.read(stack);n.putBoolean("on",true);Suit.save(stack,n);
            a.setItemSlot(EquipmentSlot.CHEST,stack);return a;
        });
        s.rotateCameraY(40);
        s.overlay().showText(95).text("Wear a suit and use the moving hangar. An empty adjacent seat takes the pilot.").pointAt(hangar.above().getCenter()).attachKeyFrame();
        s.idle(100);
        s.world().modifyEntity(rider,entity->{if(entity instanceof ArmorStand a)a.setPos(3.5,1.4,2.5);});
        s.effects().indicateSuccess(hangar);
        s.overlay().showText(90).text("The hangar does not steer the vehicle. Keep a free seat and a loaded contraption.").pointAt(hangar.getCenter()).attachKeyFrame();
        s.idle(95);s.markAsFinished();
    }
    static void maintenance(SceneBuilder s,SceneBuildingUtil u){
        s.title("lesson_maintenance","Servicing a frame at the maintenance bay");
        s.configureBasePlate(0,0,5);s.showBasePlate();s.idle(8);
        var bay=new net.minecraft.core.BlockPos(3,1,2);
        s.world().showSection(u.select().fromTo(0,1,2,2,1,2),Direction.DOWN);s.idle(12);
        s.world().setBlock(bay,Foundry.block("maintenance").defaultBlockState(),false);
        s.world().showSection(u.select().position(bay),Direction.DOWN);s.idle(12);
        s.overlay().showText(90).text("Place the bay beside your owned gantry and keep rotation connected.").pointAt(bay.getCenter());
        s.idle(95);
        var stand=s.world().createEntity(level->{
            var a=new ArmorStand(level,3.5,1,2.5);
            a.setInvisible(true);a.setNoGravity(true);a.setNoBasePlate(true);
            var stack=new ItemStack(Foundry.item("gecko"));var n=Suit.read(stack);n.putBoolean("on",true);n.putInt("integrity",60);Suit.save(stack,n);
            a.setItemSlot(EquipmentSlot.CHEST,stack);return a;
        });
        s.rotateCameraY(30);
        s.overlay().showText(95).text("Wear your own frame. Repair, Charge, Clean, Paint or Refit from the bay screen.").pointAt(bay.above().getCenter()).attachKeyFrame();
        s.idle(100);
        s.world().modifyEntity(stand,entity->{
            if(entity instanceof ArmorStand a){
                var stack=Suit.worn(a);var n=Suit.read(stack);n.putInt("integrity",100);n.putInt("color1",1);Suit.save(stack,n);
            }
        });
        s.effects().indicateSuccess(bay);
        s.overlay().showText(90).text("Repairs consume plates. Only the bay owner may service a worn suit.").pointAt(new Vec3(3.5,2,2.5)).attachKeyFrame();
        s.idle(95);s.markAsFinished();
    }
}
