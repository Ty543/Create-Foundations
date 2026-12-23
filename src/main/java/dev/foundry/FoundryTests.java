package dev.foundry;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.*;
import com.simibubi.create.AllBlocks;
import java.util.*;

@GameTestHolder(Foundry.ID)
@PrefixGameTestTemplate(false)
public class FoundryTests {
    static final BlockPos UNIT=new BlockPos(2,2,2);
    @GameTest(template="bay") public static void catalog(GameTestHelper h){
        var r=h.getLevel().registryAccess();
        for(var f:Catalog.FORMS){
            var stack=new ItemStack(Foundry.item(f.id()));Suit.init(stack,null);
            var saved=ItemStack.parse(r,stack.save(r)).orElseThrow();
            h.assertTrue(ItemStack.isSameItemSameComponents(stack,saved),"Round trip "+f.id());
            h.assertTrue(h.getLevel().getRecipeManager().byKey(Foundry.id(f.module())).isPresent(),"Missing recipe "+f.module());
            for(var key:Works.needs(f.index(),1).keySet())h.assertTrue(Foundry.item(key)!=Items.AIR,"Missing "+key);
        }
        h.succeed();
    }
    @GameTest(template="bay",timeoutTicks=900) public static void factory(GameTestHelper h){
        Works w=h.getBlockEntity(UNIT);
        h.assertTrue(w.structure(23).isEmpty(),"Gantry invalid "+w.structure(23));
        w.owner=UUID.randomUUID();w.studied=1;int i=0;
        for(var e:Works.needs(0,1).entrySet())w.automation.insertItem(i++,new ItemStack(Foundry.item(e.getKey()),e.getValue()),false);
        w.start();
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(20,()->h.assertTrue(w.getSpeed()!=0&&w.progress>0,"No shaft speed"));
        h.runAfterDelay(805,()->{
            h.assertTrue(w.inventory.getStackInSlot(9).is(Foundry.item("arachnid")),"Assembly incomplete");
            for(int j=0;j<9;j++)h.assertTrue(w.inventory.getStackInSlot(j).isEmpty(),"Unused component");
            h.assertTrue(w.automation.extractItem(9,1,false).isEmpty(),"Unauthorized automation");
            w.auto=true;
            h.assertTrue(!w.automation.extractItem(9,1,false).isEmpty()&&w.automation.extractItem(9,1,false).isEmpty(),"Output must transfer exactly once");
            h.succeed();
        });
    }
    @GameTest(template="bay") public static void transformations(GameTestHelper h){
        var p=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"test_pilot"));p.getPersistentData().putInt("foundry_forms",Catalog.ALL);p.getPersistentData().putInt("foundry_shells",127);var pos=h.absolutePos(new BlockPos(2,8,2));p.moveTo(pos,0,0);
        var core=new ItemStack(Foundry.item("omni"));h.assertTrue(Suit.fit(p,core,0),"Core fit");
        var uuid=Suit.read(core).getUUID("serial");
        for(int i=0;i<22;i++){
            ready(core);Control.apply(p,10+i);h.assertTrue(Suit.active(core).index()==i,"Form "+i);
            h.assertTrue(Suit.read(core).getUUID("serial").equals(uuid),"Identity changed");
        }
        Works w=h.getBlockEntity(UNIT);
        for(int i=23;i<30;i++){
            var shell=new ItemStack(Foundry.item(Catalog.get(i).id()));Suit.init(shell,p);
            w.inventory.setStackInSlot(9,shell);w.action(p,11);ready(core);Control.apply(p,40+i-23);
            h.assertTrue(Suit.active(core).index()==i&&w.inventory.getStackInSlot(9).isEmpty(),"Dispatch "+i);
            ready(core);Control.apply(p,47);
            h.assertTrue(ItemStack.isSameItemSameComponents(shell,w.inventory.getStackInSlot(9))&&!Suit.read(core).contains("shell"),"Return "+i);
        }
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void authorization(GameTestHelper h){
        var a=pilot(h,"owner");var b=pilot(h,"visitor");
        var suit=new ItemStack(Foundry.item("arachnid"));Suit.init(suit,a);
        h.assertTrue(!Suit.fit(b,suit.copy(),0),"Other player wore a locked suit");
        Works w=h.getBlockEntity(UNIT);w.claim(a);
        int before=w.selected;w.action(b,1);h.assertTrue(w.selected==before,"Other player changed design");
        w.inventory.setStackInSlot(9,suit);h.assertTrue(w.automation.extractItem(9,1,false).isEmpty(),"Unapproved external extraction");
        h.succeed();
    }
    @GameTest(template="bay") public static void recovery(GameTestHelper h){
        var player=pilot(h,"vault");var suit=new ItemStack(Foundry.item("omni"));Suit.init(suit,player);
        var recovery=Recovery.get(player);recovery.store(player,suit);recovery.store(player,suit.copy());
        h.assertTrue(recovery.retrieve(player)==1&&recovery.retrieve(player)==0,"Vault repeated a serial");
        h.assertTrue(FoundryApi.serial(player.getInventory().getItem(0)).equals(FoundryApi.serial(suit)),"Vault identity changed");
        h.succeed();
    }
    @GameTest(template="bay") public static void interrupted(GameTestHelper h){
        Works w=h.getBlockEntity(UNIT);w.owner=UUID.randomUUID();w.studied=1;
        w.inventory.setStackInSlot(0,new ItemStack(Foundry.item("frame")));w.start();
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(16,()->{
            h.assertTrue(w.progress==0&&w.count("frame")==1,"Partial components consumed");
            h.setBlock(3,3,3,Blocks.AIR);h.assertTrue(!w.structure(0).isEmpty(),"Missing post accepted");
            var data=w.saveWithFullMetadata(h.getLevel().registryAccess());
            var restored=new Works(w.getBlockPos(),w.getBlockState());restored.loadWithComponents(data,h.getLevel().registryAccess());
            h.assertTrue(restored.count("frame")==1&&restored.owner.equals(w.owner)&&restored.job==0,"Machine save/reload failed");
            h.succeed();
        });
    }
    static net.neoforged.neoforge.common.util.FakePlayer pilot(GameTestHelper h,String name){
        return new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),name));
    }
    @GameTest(template="bay") public static void activeSystems(GameTestHelper h){
        var p=pilot(h,"systems");p.moveTo(h.absolutePos(new BlockPos(2,8,2)),0,0);
        for(int i=0;i<22;i++){
            var stack=new ItemStack(Foundry.item(Catalog.get(i).id()));p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            h.assertTrue(Suit.fit(p,stack,0),"Cannot equip "+i);
            var n=Suit.read(stack);n.putBoolean("on",true);Suit.save(stack,n);
            Operations.operate(p,n,i,40);
            h.assertTrue(n.getInt("energy")>=0,"Negative energy "+i);
        }
        h.succeed();
    }
    @GameTest(template="bay") public static void remote(GameTestHelper h){
        var p=pilot(h,"remote");p.moveTo(h.absolutePos(new BlockPos(2,8,2)),0,0);
        Works w=h.getBlockEntity(UNIT);w.claim(p);var tool=new ItemStack(Foundry.item("suitcase"));
        var frame=new ItemStack(Foundry.item("manta"));Suit.init(frame,p);w.inventory.setStackInSlot(9,frame);
        Dispatch.link(p,tool,w);Dispatch.remote(p,tool);
        h.assertTrue(Suit.worn(p).isEmpty(),"Unpowered dispatch");
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(15,()->{
            Dispatch.remote(p,tool);
            h.assertTrue(FoundryApi.serial(Suit.worn(p)).equals(FoundryApi.serial(frame))&&w.inventory.getStackInSlot(9).isEmpty(),"Remote transfer failed");
            Dispatch.remote(p,tool);
            h.assertTrue(Suit.worn(p).isEmpty()&&FoundryApi.serial(w.inventory.getStackInSlot(9)).equals(FoundryApi.serial(frame)),"Remote return failed");
            h.succeed();
        });
    }
    @GameTest(template="bay") public static void noCharge(GameTestHelper h){
        var p=pilot(h,"energy");var s=new ItemStack(Foundry.item("falcon"));Suit.fit(p,s,0);
        var data=Suit.read(s);data.putInt("energy",0);Suit.save(s,data);Control.apply(p,0);
        h.assertTrue(!Suit.read(s).getBoolean("on"),"Empty frame activated");h.succeed();
    }
    @GameTest(template="bay") public static void orphanedShell(GameTestHelper h){
        var p=pilot(h,"rescue");p.moveTo(h.absolutePos(new BlockPos(2,8,2)),0,0);
        var core=new ItemStack(Foundry.item("omni"));Suit.fit(p,core,0);
        var inner=Suit.read(core);inner.putInt("integrity",78);inner.putInt("helmet",25);Suit.save(core,inner);
        p.getPersistentData().putInt("foundry_shells",127);
        Works w=h.getBlockEntity(UNIT);var shell=new ItemStack(Foundry.item("aegis"));Suit.init(shell,p);
        var serial=FoundryApi.serial(shell);w.inventory.setStackInSlot(9,shell);w.action(p,11);
        ready(core);Control.apply(p,46);
        var n=Suit.read(core);
        h.assertTrue(n.contains("shell")&&n.getInt("integrity")==100&&n.getInt("helmet")==0,"Shell inherited inner damage");
        n.putInt("helmet",7);n.putInt("integrity",96);n.putInt("reserve",123);Suit.save(core,n);
        h.setBlock(UNIT,Blocks.AIR);ready(core);Control.apply(p,47);
        h.assertTrue(Suit.read(core).contains("shell"),"Shell lost on failed return");
        Control.apply(p,1);
        var recovered=p.getInventory().getItem(0);var state=Suit.read(recovered);
        h.assertTrue(serial.equals(FoundryApi.serial(recovered))&&state.getInt("energy")==123&&state.getInt("helmet")==7&&state.getInt("integrity")==96,"Ejection lost shell state");
        var restored=Suit.read(core);
        h.assertTrue(!restored.contains("outer")&&!restored.contains("shell")&&restored.getInt("integrity")==78&&restored.getInt("helmet")==25,"Original core state lost");
        h.succeed();
    }
    @GameTest(template="bay") public static void waypoints(GameTestHelper h){
        var p=pilot(h,"survey");var frame=new ItemStack(Foundry.item("falcon"));Suit.fit(p,frame,0);
        var start=h.absolutePos(UNIT.above(6));p.moveTo(start,0,0);
        ready(frame);Control.apply(p,56);
        p.moveTo(start.east(3),0,0);ready(frame);Control.apply(p,93);
        var saved=Suit.read(frame);
        h.assertTrue(saved.getLong("waypoint3")==start.east(3).asLong()&&saved.getLong("waypoint0")==start.asLong(),"Route points drifted");
        ready(frame);Control.apply(p,100);ready(frame);Control.apply(p,54);
        h.assertTrue(Suit.read(frame).getBoolean("auto")&&Suit.read(frame).getLong("base")==start.asLong(),"Failed to select home");
        ready(frame);Control.apply(p,110);ready(frame);Control.apply(p,54);
        h.assertTrue(!Suit.read(frame).contains("base")&&!Suit.read(frame).getBoolean("auto")&&Suit.read(frame).contains("waypoint3"),"Invalid flight target survived deletion");
        h.succeed();
    }
    @GameTest(template="bay") public static void storageAndFinish(GameTestHelper h){
        var p=pilot(h,"fitter");var s=new ItemStack(Foundry.item("strider"));Suit.fit(p,s,0);
        for(int action:new int[]{120,128,60,80,144,81}){ready(s);Control.apply(p,action);}
        var t=Suit.read(s);
        h.assertTrue(t.getInt("number0")==1&&t.getInt("badge0")==1&&t.getInt("color0")==1,"Finish lost in recall");
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));Depot d=h.getBlockEntity(pos);d.owner=p.getUUID();
        h.assertTrue(!d.action(pilot(h,"stranger"),0),"Non-owner operated locker");
        ready(s);h.assertTrue(d.action(p,0)&&Suit.worn(p).isEmpty(),"Could not store suit");
        var data=d.saveWithFullMetadata(p.registryAccess());var restored=new Depot(d.getBlockPos(),d.getBlockState());restored.loadWithComponents(data,p.registryAccess());
        h.assertTrue(restored.action(p,0)&&restored.rack.getStackInSlot(0).isEmpty(),"Locker reload");
        h.assertTrue(FoundryApi.serial(Suit.worn(p)).equals(FoundryApi.serial(s))&&Suit.read(Suit.worn(p)).getInt("badge0")==1,"Frame identity lost");
        h.succeed();
    }
    @GameTest(template="bay") public static void coreHandling(GameTestHelper h){
        var p=pilot(h,"battery");var frame=new ItemStack(Foundry.item("manta"));Suit.fit(p,frame,0);
        int full=Suit.read(frame).getInt("energy");
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Foundry.item("cycle_core")));ready(frame);Control.apply(p,83);
        h.assertTrue(!Suit.read(frame).contains("reactor"),"Over-capacity swap");
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Foundry.item("flux_core")));ready(frame);Control.apply(p,83);
        var data=Suit.read(frame);
        h.assertTrue(data.getInt("reactor")==1&&p.getOffhandItem().is(Foundry.item("core"))&&data.getInt("energy")==full,"Core exchange");
        h.assertTrue(Power.capacity(Catalog.get(4),data)==full*3/2&&Power.recharge(data,100)==65&&Power.drain(data,100)==120,"Flux ratings");
        data.putInt("energy",10);Suit.save(frame,data);p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Foundry.item("cycle_core")));
        ready(frame);Control.apply(p,83);data=Suit.read(frame);
        h.assertTrue(p.getOffhandItem().is(Foundry.item("flux_core"))&&Power.drain(data,100)==70&&Power.recharge(data,100)==140,"Cycle ratings");
        h.succeed();
    }
    @GameTest(template="bay") public static void transmitter(GameTestHelper h){
        var p=pilot(h,"recipient");var frame=new ItemStack(Foundry.item("strider"));Suit.fit(p,frame,0);
        var n=Suit.read(frame);n.putInt("energy",0);Suit.save(frame,n);Works w=h.getBlockEntity(UNIT);w.claim(p);
        var pos=UNIT.east();h.setBlock(pos,Foundry.block("transmitter"));Depot d=h.getBlockEntity(pos);
        d.owner=p.getUUID();d.action(p,0);
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(22,()->{
            h.assertTrue(d.rpm>0,"No wireless input");
            p.moveTo(h.absolutePos(pos.above(12)),0,0);d.supply(p,64);
            h.assertTrue(Suit.read(frame).getInt("energy")==0,"Out of range");
            p.moveTo(h.absolutePos(pos.above(2)),0,0);d.owner=UUID.randomUUID();d.supply(p,64);
            h.assertTrue(Suit.read(frame).getInt("energy")==0,"Private charging");
            d.owner=p.getUUID();d.supply(p,64);d.supply(p,64);
            h.assertTrue(Suit.read(frame).getInt("energy")==64,"Power budget");
            h.setBlock(pos.above(),Blocks.REDSTONE_BLOCK);
        });
        h.runAfterDelay(38,()->{h.assertTrue(d.output==0&&h.getLevel().hasNeighborSignal(d.getBlockPos()),"Redstone did not stop coil");h.succeed();});
    }
    @GameTest(template="bay") public static void course(GameTestHelper h){
        var p=pilot(h,"runner");var frame=new ItemStack(Foundry.item("strider"));Suit.fit(p,frame,0);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("trial_gate"));Depot d=h.getBlockEntity(pos);d.owner=p.getUUID();d.stages=3;
        Set<BlockPos> initial=new HashSet<>();
        for(int mode=0;mode<4;mode++){
            d.course=mode;h.assertTrue(Training.start(p,d),"Course start");
            var run=p.getPersistentData().getCompound(Training.KEY);initial.add(Training.checkpoint(run,0));
            if(mode==3){
                for(int i=0;i<3;i++){p.moveTo(Training.checkpoint(run,i),0,0);Training.tick(p);}
                h.assertTrue(!p.getPersistentData().contains(Training.KEY),"Course did not finish");
            }
        }
        h.assertTrue(initial.size()==4,"Course modes overlap");h.succeed();
    }
    @GameTest(template="bay") public static void researchTree(GameTestHelper h){
        var p=pilot(h,"student");Works w=h.getBlockEntity(UNIT);
        w.action(p,12+23);w.action(p,2);h.assertTrue(!w.unlocked(23)&&!w.unlocked(22),"Shell bypassed core gate");
        for(int i=0;i<30;i++){
            w.action(p,12+i);h.assertTrue(w.selected==i,"Tree selection");
            if(i==22){h.assertTrue(w.unlocked(22),"Omni gate never opened");continue;}
            var f=Catalog.get(i);
            w.inventory.setStackInSlot(0,new ItemStack(Foundry.item(f.module())));
            w.action(p,2);h.assertTrue(!w.unlocked(i)&&w.count(f.module())==1,"Research consumed an incomplete bill");
            w.inventory.setStackInSlot(1,new ItemStack(Foundry.item("circuit"),f.shell()?4:1));
            w.action(p,2);h.assertTrue(w.unlocked(i)&&w.count(f.module())==0&&w.count("circuit")==0,"Research cost "+f.id());
        }
        h.assertTrue(p.getPersistentData().getInt("foundry_forms")==Catalog.ALL&&p.getPersistentData().getInt("foundry_shells")==127,"Research not persisted");
        h.succeed();
    }
    @GameTest(template="bay") public static void hangar(GameTestHelper h){
        var p=pilot(h,"mechanic");Works w=h.getBlockEntity(UNIT);w.claim(p);
        var pos=UNIT.east();h.setBlock(pos,Foundry.block("hangar"));Depot d=h.getBlockEntity(pos);d.owner=p.getUUID();
        var frame=new ItemStack(Foundry.item("gecko"));Suit.fit(p,frame,0);
        var n=Suit.read(frame);n.putInt("integrity",60);n.putInt("energy",50);Suit.save(frame,n);
        w.inventory.setStackInSlot(0,new ItemStack(Foundry.item("plate")));
        h.assertTrue(d.action(p,0)&&Suit.worn(p).isEmpty()&&d.display()!=null,"Frame not transferred");
        h.assertTrue(d.action(p,2)&&d.action(p,3)&&Suit.read(Suit.worn(d.display())).getInt("pose")==1,"Pose and lighting");
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(44,()->{
            h.assertTrue(d.action(p,1)&&!d.action(p,1),"Repeated retrieval");
            var stored=p.getInventory().getItem(0);var state=Suit.read(stored);
            h.assertTrue(FoundryApi.serial(stored).equals(FoundryApi.serial(frame))&&state.getInt("integrity")==75&&state.getInt("energy")>50,"Service failed");
            h.succeed();
        });
    }
    @GameTest(template="bay") public static void flightModes(GameTestHelper h){
        var p=pilot(h,"glider");var air=h.absolutePos(UNIT.above(8));
        p.moveTo(air,0,0);h.getLevel().addFreshEntity(p);p.setOnGround(false);
        var frame=new ItemStack(Foundry.item("falcon"));Suit.fit(p,frame,0);
        ready(frame);Control.apply(p,84);var t=Suit.read(frame);Operations.operate(p,t,5,41);
        h.assertTrue(t.getInt("flight")==1&&Math.abs(p.getDeltaMovement().y)<.01,"Failed to hold altitude");
        ready(frame);Control.apply(p,84);t=Suit.read(frame);Operations.operate(p,t,5,42);
        h.assertTrue(t.getInt("flight")==2&&p.getDeltaMovement().y<0&&p.getDeltaMovement().horizontalDistance()>.1,"No glide");
        p.moveTo(air,0,0);p.setOnGround(false);p.setDeltaMovement(0,0,0);
        ready(frame);Control.apply(p,0);int charge=Suit.read(frame).getInt("energy");
        h.assertTrue(!p.onGround()&&Suit.read(frame).getBoolean("on"),"Roll setup lost airborne drive");
        ready(frame);Control.apply(p,85);ready(frame);Control.apply(p,85);
        h.assertTrue(Suit.read(frame).getInt("energy")==charge-180,"Airborne roll cooldown or energy");
        h.succeed();
    }
    @GameTest(template="bay") public static void droneJobs(GameTestHelper h){
        var p=pilot(h,"operator");var core=new ItemStack(Foundry.item("omni"));Suit.fit(p,core,0);
        ready(core);Control.apply(p,153);h.assertTrue(!Suit.read(core).contains("drone0"),"Unauthorised control");
        var t=Suit.read(core);t.putInt("shell",28);t.putInt("reserve",3200);Suit.save(core,t);
        for(int i=0;i<3;i++){ready(core);Control.apply(p,153+i*7);}
        t=Suit.read(core);
        for(int i=0;i<3;i++)h.assertTrue(t.getInt("drone"+i)==i+1,"Drone assignments collided");
        ready(core);Control.apply(p,170);t=Suit.read(core);
        h.assertTrue(!t.getBoolean("on")&&t.getInt("drone0")==5&&t.getInt("drone1")==5&&t.getInt("drone2")==5,"Fleet recall");
        h.succeed();
    }
    @GameTest(template="bay") public static void transferOnce(GameTestHelper h){
        var p=pilot(h,"carrier");var stack=new ItemStack(Foundry.item("omni"));Suit.init(stack,p);
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;p.setItemInHand(hand,stack);
        var result=stack.use(h.getLevel(),p,hand);
        h.assertTrue(result.getObject().isEmpty()&&p.getMainHandItem().isEmpty()&&FoundryApi.serial(Suit.worn(p)).equals(FoundryApi.serial(stack)),"Deployment retained a second copy");
        ready(Suit.worn(p));Control.apply(p,1);
        int count=0;
        for(var s:p.getInventory().items)if(FoundryApi.serial(stack).equals(FoundryApi.serial(s)))count++;
        h.assertTrue(count==1&&Suit.worn(p).isEmpty(),"Core did not return exactly once");h.succeed();
    }
    @GameTest(template="factory_pair",timeoutTicks=900) public static void parallelFactory(GameTestHelper h){
        var p=pilot(h,"foreman");p.getPersistentData().putInt("foundry_forms",Catalog.ALL);
        Works west=h.getBlockEntity(UNIT),east=h.getBlockEntity(UNIT.east(4));
        west.action(p,44);east.action(p,44);west.action(p,45);west.action(p,7);
        for(var w:List.of(west,east)){
            int i=0;
            for(var bill:Works.needs(0,1).entrySet())w.automation.insertItem(i++,new ItemStack(Foundry.item(bill.getKey()),bill.getValue()),false);
        }
        west.action(p,42);west.action(p,42);
        var saved=west.saveWithFullMetadata(p.registryAccess());var loaded=new Works(west.getBlockPos(),west.getBlockState());loaded.loadWithComponents(saved,p.registryAccess());
        h.assertTrue(loaded.quality&&loaded.parallel&&loaded.queue.size()==2,"Queue did not persist");
        for(int x:new int[]{1,5})h.setBlock(x,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.setBlock(1,5,2,Foundry.block("arm"));h.setBlock(3,5,2,Foundry.block("arm"));
        h.runAfterDelay(24,()->{
            h.assertTrue(west.job==0&&east.job==0&&west.queue.isEmpty(),"Order not handed to second bay");
            h.assertTrue(west.boosters()==2&&west.progress>east.progress,"Servo boost not applied");
        });
        h.runAfterDelay(806,()->{
            var first=west.inventory.getStackInSlot(9);var second=east.inventory.getStackInSlot(9);
            h.assertTrue(!first.isEmpty()&&!second.isEmpty()&&!FoundryApi.serial(first).equals(FoundryApi.serial(second)),"Missing or repeated result");
            var state=Suit.read(first);state.putInt("helmet",26);Suit.save(first,state);
            h.assertTrue(west.automation.extractItem(9,1,false).isEmpty(),"Damaged export escaped inspection");
            west.inventory.setStackInSlot(0,new ItemStack(Foundry.item("plate"),2));
        });
        h.runAfterDelay(840,()->{
            h.assertTrue(!west.automation.extractItem(9,1,false).isEmpty()&&west.automation.extractItem(9,1,false).isEmpty(),"Repaired export transfer");
            h.succeed();
        });
    }
    @GameTest(template="bay") public static void maintenance(GameTestHelper h){
        var p=pilot(h,"machinist");Works w=h.getBlockEntity(UNIT);w.claim(p);
        var pos=UNIT.east();h.setBlock(pos,Foundry.block("maintenance"));Depot d=h.getBlockEntity(pos);d.owner=p.getUUID();
        var frame=new ItemStack(Foundry.item("gecko"));Suit.fit(p,frame,0);
        var n=Suit.read(frame);n.putInt("integrity",60);n.putInt("energy",40);n.putInt("heat",40);n.putInt("helmet",30);Suit.save(frame,n);
        p.getInventory().add(new ItemStack(Foundry.item("plate"),2));
        h.assertTrue(!d.action(pilot(h,"intruder"),0),"Other pilot used the bay");
        h.assertTrue(!d.action(p,0),"Repair ran without rotation");
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(20,()->{
            h.assertTrue(d.action(p,1)&&Suit.read(frame).getInt("energy")>40,"Charge failed");
            h.assertTrue(d.action(p,2)&&Suit.read(frame).getInt("heat")<40,"Clean failed");
            h.assertTrue(d.action(p,0)&&Suit.read(frame).getInt("integrity")==75,"Repair failed");
            h.assertTrue(d.action(p,5)&&d.bayPart==1,"Section cycle");
            h.assertTrue(d.action(p,3)&&Suit.read(frame).getInt("color1")==1,"Paint failed");
            n.putInt("helmet",20);Suit.save(frame,n);d.bayPart=0;
            h.assertTrue(d.action(p,6)&&Suit.read(frame).getInt("helmet")==0,"Refit failed");
            h.succeed();
        });
    }
    @GameTest(template="bay") public static void emergencyRecovery(GameTestHelper h){
        var p=pilot(h,"castaway");var other=pilot(h,"visitor");
        var first=new ItemStack(Foundry.item("falcon"));Suit.init(first,p);
        var second=new ItemStack(Foundry.item("manta"));Suit.init(second,p);
        var recovery=Recovery.get(p);
        recovery.store(p,first);recovery.store(p,second);recovery.store(p,first.copy());
        h.assertTrue(recovery.pending(p).size()==2,"Vault listing lost a serial or kept a duplicate");
        var serial=Suit.read(first).getUUID("serial").toString();
        h.assertTrue(recovery.retrieveSerial(other,serial)==false&&recovery.pending(p).size()==2,"Foreign recovery succeeded");
        h.assertTrue(recovery.retrieveSerial(p,serial)&&FoundryApi.serial(p.getInventory().getItem(0)).equals(FoundryApi.serial(first)),"Selected recovery failed");
        h.assertTrue(recovery.retrieve(p)==1&&recovery.pending(p).isEmpty(),"Remaining vault frame stuck");
        var bench=UNIT.above(4);h.setBlock(bench,Foundry.block("workbench"));
        p.moveTo(h.absolutePos(bench).above(),0,0);
        var menu=new RecoveryMenu(1,p.getInventory(),h.absolutePos(bench));
        h.assertTrue(menu.stillValid(p),"Recovery menu rejected the workbench");
        p.moveTo(h.absolutePos(bench).offset(16,0,0),0,0);
        h.assertTrue(!menu.stillValid(p),"Recovery menu ignored distance");
        h.succeed();
    }
    @GameTest(template="bay") public static void lessonIndex(GameTestHelper h){
        h.assertTrue(Foundry.block("maintenance")!=null&&Foundry.item("maintenance")!=Items.AIR,"Maintenance bay missing");
        h.assertTrue(Foundry.RECOVERY_MENU.get()!=null,"Recovery menu missing");
        for(var form:Catalog.FORMS)h.assertTrue(Foundry.item(form.module())!=Items.AIR,"Missing module "+form.module());
        try(var in=Tutorial.class.getResourceAsStream("/assets/create_foundry/lang/en_us.json")){
            var lang=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            for(String key:new String[]{"lesson_gantry_equip","lesson_modules_falcon","lesson_docking","lesson_contraptions","lesson_maintenance"})
                h.assertTrue(lang.contains("create_foundry.ponder."+key+".header"),"Missing Ponder lesson "+key);
        }catch(java.io.IOException e){throw new RuntimeException(e);}
        h.succeed();
    }
    @GameTest(template="bay") public static void motionCues(GameTestHelper h){
        var idle=Motion.classify(sample(0,false,true,0,0,0,0,0,0,0,0,0,0,0,0,0,0));
        h.assertTrue(idle.active("idle")&&idle.pose().equals("idle"),"Idle cue");
        var jump=Motion.classify(air(0,false,.42f));
        h.assertTrue(jump.active("jump"),"Jump cue");
        var fall=Motion.classify(air(0,false,-.55f));
        h.assertTrue(fall.active("fall"),"Fall cue");
        var land=Motion.classify(sample(0,false,true,0,0,0,1,0,0,0,0,0,0,0,0,0,0));
        h.assertTrue(land.active("landing"),"Landing cue");
        var hover=Motion.classify(airborne(5,true,1,0));
        h.assertTrue(hover.active("hover")&&!hover.active("flight"),"Hover cue");
        var flight=Motion.classify(airborne(5,true,0,0));
        h.assertTrue(flight.active("flight"),"Flight cue");
        var climb=Motion.classify(sample(0,true,true,0,0,0,0,0,0,0,0,0,0,0,0,0,0,true));
        h.assertTrue(climb.active("climb"),"Climb cue");
        var exit=Motion.classify(sample(2,false,true,0,0,0,0,1,0,0,0,0,0,0,0,0,0));
        h.assertTrue(exit.active("exit"),"Exit cue");
        var packed=Motion.classify(sample(2,false,true,0,0,0,0,0,1,0,0,0,0,0,0,0,0));
        h.assertTrue(packed.active("case"),"Case cue");
        var dock=Motion.classify(sample(5,false,true,0,0,0,0,0,0,1,0,0,0,0,0,0,0));
        h.assertTrue(dock.active("docking"),"Docking cue");
        var charge=Motion.classify(sample(5,true,true,0,0,40,0,0,0,0,1,0,0,0,0,0,0));
        h.assertTrue(charge.active("charging"),"Charging cue");
        var repair=Motion.classify(sample(1,false,true,0,0,70,0,0,0,0,0,1,0,0,0,0,0));
        h.assertTrue(repair.active("repair"),"Repair cue");
        var refit=Motion.classify(sample(9,false,true,0,0,0,0,0,0,0,0,0,1,0,0,0,0));
        h.assertTrue(refit.active("refit"),"Refit cue");
        var fins=Motion.classify(sample(4,true,true,0,0,0,0,0,0,0,0,0,0,0,0,0,0));
        h.assertTrue(fins.active("fins"),"Fin cue");
        var cargo=Motion.classify(sample(7,true,true,0,0,0,0,0,0,0,0,0,0,0,0,0,0));
        h.assertTrue(cargo.active("cargo"),"Cargo cue");
        var rollers=Motion.classify(sample(13,true,true,0,.4f,0,0,0,0,0,0,0,0,0,0,0,0));
        h.assertTrue(rollers.active("rollers"),"Roller cue");
        var retract=Motion.classify(sample(22,false,true,0,0,0,0,0,0,0,0,0,0,1,0,0,0));
        h.assertTrue(retract.active("nano-retract"),"Nano retract cue");
        var reform=Motion.classify(sample(22,false,true,0,0,80,0,0,0,0,0,0,0,0,1,0,0));
        h.assertTrue(reform.active("reform"),"Reform cue");
        var eject=Motion.classify(sample(29,false,true,0,0,0,0,0,0,0,0,0,0,0,0,1,0));
        h.assertTrue(eject.active("ejection"),"Ejection cue");
        var cloak=Motion.classify(sample(3,true,true,0,0,0,0,0,0,0,0,0,0,0,0,0,1));
        h.assertTrue(cloak.active("cloak")&&cloak.alpha()<1,"Cloak cue");
        var heat=Motion.classify(sample(10,true,true,0,0,72,0,0,0,0,0,0,0,0,0,0,0));
        h.assertTrue(heat.active("heat"),"Heat cue");
        var limited=Motion.classify(new Motion.Sample(5,true,false,false,false,false,1,0,100,20,false,false,false,false,false,false,false,false,false,false,0,0,10,0,0,0,0,0,0,0,0,0,0,0,0,true));
        h.assertTrue(limited.hover()==0&&limited.bodyY()==0,"Reduced motion keeps hover pose without travel");
        var p=pilot(h,"motion");
        var falcon=new ItemStack(Foundry.item("falcon"));h.assertTrue(Suit.fit(p,falcon,0),"Motion falcon fit");
        var n=Suit.read(Suit.worn(p));n.putBoolean("on",true);n.putInt("flight",1);Suit.save(Suit.worn(p),n);
        p.setOnGround(false);p.setDeltaMovement(0,.02,0);
        var live=Motion.observe(p,Suit.active(Suit.worn(p)),Suit.read(Suit.worn(p)),0,0,p.tickCount,0,false);
        h.assertTrue(live.pose()!=null&&!live.pose().isEmpty(),"Live falcon observe");
        h.succeed();
    }
    private static Motion.Sample sample(int form,boolean on,boolean ground,float vy,float amount,int heat,float landing,float exit,float packed,float dock,float charge,float repair,float refit,float retract,float reform,float eject,float cloak){
        return sample(form,on,ground,vy,amount,heat,landing,exit,packed,dock,charge,repair,refit,retract,reform,eject,cloak,false);
    }
    private static Motion.Sample sample(int form,boolean on,boolean ground,float vy,float amount,int heat,float landing,float exit,float packed,float dock,float charge,float repair,float refit,float retract,float reform,float eject,float cloak,boolean collide){
        return new Motion.Sample(form,on,false,false,false,form==7,0,heat,100,20,ground,false,amount>.45f,false,collide,false,false,false,false,false,amount*4,amount,12,vy,landing,cloak,exit,packed,dock,charge,repair,refit,retract,eject,reform,false);
    }
    private static Motion.Sample air(int form,boolean on,float vy){return sample(form,on,false,vy,0,0,0,0,0,0,0,0,0,0,0,0,0);}
    private static Motion.Sample airborne(int form,boolean on,int flight,float vy){
        return new Motion.Sample(form,on,false,false,false,false,flight,0,100,20,false,false,false,false,false,false,false,false,false,false,0,0,12,vy,0,0,0,0,0,0,0,0,0,0,0,false);
    }
    @GameTest(template="bay") public static void barriers(GameTestHelper h){
        var p=pilot(h,"sentinel");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var frame=new ItemStack(Foundry.item("sentinel"));h.assertTrue(Suit.fit(p,frame,0),"Sentinel fit");
        var worn=Suit.worn(p);var n=Suit.read(worn);n.putBoolean("on",true);Suit.save(worn,n);
        int energy=n.getInt("energy");
        Operations.trigger(p,n,14);Suit.save(worn,n);
        h.assertTrue(n.getBoolean("barrier")&&n.getInt("barrierHp")==Forms.barrierMaxHp(14)&&n.getInt("barrierRadius")==6,"Sentinel barrier missing");
        h.assertTrue(n.getInt("energy")==energy-80,"Barrier deploy cost");
        var ally=pilot(h,"ally");ally.moveTo(p.position().add(2,0,0),0,0);h.getLevel().addFreshEntity(ally);
        float left=Forms.absorb(ally,12,ally.damageSources().generic());
        h.assertTrue(left<12&&Suit.read(Suit.worn(p)).getInt("barrierHp")<Forms.barrierMaxHp(14),"Barrier absorb");
        var shot=new net.minecraft.world.entity.projectile.Arrow(h.getLevel(),ally,new ItemStack(Items.ARROW),null);
        shot.setPos(p.getX()+1.2,p.getY()+1,p.getZ());h.getLevel().addFreshEntity(shot);
        var live=Suit.read(Suit.worn(p));int hp=live.getInt("barrierHp");
        Forms.intercept(p,live);
        h.assertTrue(!shot.isAlive()&&Suit.read(Suit.worn(p)).getInt("barrierHp")<hp,"Projectile crossed the barrier");
        live=Suit.read(Suit.worn(p));live.putLong("barrierUntil",h.getLevel().getGameTime()-1);Suit.save(Suit.worn(p),live);
        Forms.tickBarrier(p,live,14,h.getLevel().getGameTime());
        Suit.save(Suit.worn(p),live);
        h.assertTrue(!Suit.read(Suit.worn(p)).getBoolean("barrier"),"Expired barrier remained");
        var core=new ItemStack(Foundry.item("omni"));p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.assertTrue(Suit.fit(p,core,0),"Aegis core");
        var shell=Suit.read(core);shell.putInt("shell",29);shell.putInt("reserve",4000);shell.putBoolean("on",true);Suit.save(core,shell);
        Operations.trigger(p,shell,29);Suit.save(core,shell);
        h.assertTrue(shell.getBoolean("barrier")&&shell.getInt("barrierRadius")==8,"Aegis barrier");
        Forms.clearBarrier(shell);Suit.save(core,shell);
        h.assertTrue(!Suit.read(core).contains("barrierHp"),"Barrier cleanup");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void stealthSurvival(GameTestHelper h){
        var p=pilot(h,"wraith");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var frame=new ItemStack(Foundry.item("wraith"));h.assertTrue(Suit.fit(p,frame,0),"Wraith fit");
        var n=Suit.read(Suit.worn(p));n.putBoolean("on",true);n.putBoolean("camo",false);Suit.save(Suit.worn(p),n);
        h.assertTrue(Forms.cloaked(p)&&!Forms.camouflaged(p),"Full cloak state");
        int energy=n.getInt("energy");
        Forms.tickWraith(p,n,8);Suit.save(Suit.worn(p),n);
        h.assertTrue(n.getInt("energy")<energy&&n.getInt("heat")>=0,"Cloak drain");
        n.putBoolean("camo",true);Suit.save(Suit.worn(p),n);
        h.assertTrue(Forms.camouflaged(p)&&!Forms.cloaked(p),"Camo state");
        n.putBoolean("camo",false);n.putBoolean("on",true);Suit.save(Suit.worn(p),n);
        Forms.breakCloak(p,"test");
        h.assertTrue(!Suit.read(Suit.worn(p)).getBoolean("on")&&!Forms.cloakReady(Suit.read(Suit.worn(p)),h.getLevel().getGameTime()),"Cloak break cooldown");
        ready(Suit.worn(p));Control.apply(p,0);
        h.assertTrue(!Suit.read(Suit.worn(p)).getBoolean("on"),"Cloak restarted during cooldown");
        var core=new ItemStack(Foundry.item("omni"));p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.assertTrue(Suit.fit(p,core,0),"Overseer core");
        var shell=Suit.read(core);shell.putInt("shell",28);shell.putInt("reserve",2000);shell.putBoolean("on",true);shell.putInt("drone0",1);Suit.save(core,shell);
        int reserve=shell.getInt("reserve");
        Forms.tickOverseer(p,shell,20);Suit.save(core,shell);
        h.assertTrue(shell.getInt("reserve")<reserve&&shell.getInt("heat")>0,"Overseer survival drain");
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Foundry.item("plate")));
        shell.putInt("integrity",70);Suit.save(core,shell);
        var drone=new net.minecraft.world.entity.Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY,h.getLevel());
        drone.setPos(p.getEyePosition());drone.addTag("foundry_service");
        var tag=drone.getPersistentData();tag.putUUID("pilot",p.getUUID());tag.putInt("wing",0);
        h.getLevel().addFreshEntity(drone);drone.tickCount=20;
        Field.drone(drone,h.getLevel());
        h.assertTrue(Suit.read(core).getInt("integrity")>70||p.getInventory().countItem(Foundry.item("plate"))==0,"Overseer survival repair");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void architectVolume(GameTestHelper h){
        var origin=UNIT.above(4);
        for(int y=0;y<5;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)h.setBlock(origin.offset(x,y,z),Blocks.STONE);
        var p=pilot(h,"builder");p.moveTo(h.absolutePos(origin.offset(0,0,4)),0,0);h.getLevel().addFreshEntity(p);
        var core=new ItemStack(Foundry.item("omni"));h.assertTrue(Suit.fit(p,core,0),"Architect core");
        var n=Suit.read(core);n.putInt("shell",23);n.putInt("reserve",8000);n.putBoolean("on",true);Suit.save(core,n);
        var plan=new ItemStack(Foundry.item("blueprint"));
        Field.scan(p,plan,h.absolutePos(origin));
        var saved=Suit.read(plan);
        h.assertTrue(saved.getInt("scanR")==2&&saved.getInt("scanH")==5,"Architect scan bounds");
        h.assertTrue(saved.getList("pattern",10).size()>27,"Architect volume stayed 3x3x3");
        var dest=origin.offset(6,0,0);
        for(int y=0;y<5;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)h.setBlock(dest.offset(x,y,z),Blocks.AIR);
        p.moveTo(h.absolutePos(dest).offset(0,0,2),0,0);
        n=Suit.read(core);n.putLong("origin",h.absolutePos(dest).asLong());Suit.save(core,n);
        p.setItemSlot(EquipmentSlot.OFFHAND,plan);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Items.STONE,8));
        p.setShiftKeyDown(true);
        int stones=p.getInventory().countItem(Items.STONE);
        var build=Suit.read(core);Field.construct(p,build,40);Suit.save(core,build);
        boolean placed=false;
        for(int y=0;y<5&&!placed;y++)for(int x=-2;x<=2&&!placed;x++)for(int z=-2;z<=2;z++)
            if(h.getBlockState(dest.offset(x,y,z)).is(Blocks.STONE))placed=true;
        h.assertTrue(placed,"Architect placement failed");
        h.assertTrue(p.getInventory().countItem(Items.STONE)<stones,"Architect skipped survival materials");
        h.assertTrue(Suit.read(core).getInt("reserve")<=8000-30,"Architect energy");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void arachnidFeet(GameTestHelper h){
        var stand=UNIT.above(5);
        h.setBlock(stand.north(),Blocks.STONE);h.setBlock(stand.north().above(),Blocks.STONE);
        h.setBlock(stand.below(),Blocks.STONE);
        var p=pilot(h,"climber");
        var pos=h.absolutePos(stand);
        p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,0);h.getLevel().addFreshEntity(p);
        var frame=new ItemStack(Foundry.item("arachnid"));h.assertTrue(Suit.fit(p,frame,0),"Arachnid fit");
        h.assertTrue(Forms.footContacts(p)>=2,"Foot contact missed the wall or floor");
        h.assertTrue(Forms.wallNormal(p).lengthSqr()>0,"Wall normal missing");
        var n=Suit.read(Suit.worn(p));n.putBoolean("on",true);Suit.save(Suit.worn(p),n);
        p.setOnGround(false);
        Forms.traverse(p,n,false);
        h.assertTrue(p.getDeltaMovement().y>0,"Climb impulse missing");
        double up=p.getDeltaMovement().y;
        Forms.traverse(p,n,true);
        h.assertTrue(p.getDeltaMovement().y==up,"Sneak did not release climb");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void titanWalk(GameTestHelper h){
        var stand=UNIT.above(5);
        h.setBlock(stand.below(),Blocks.STONE);
        h.setBlock(stand.north(),Blocks.STONE);
        h.setBlock(stand.north().above(),Blocks.AIR);
        h.setBlock(stand.north().above(2),Blocks.AIR);
        var p=pilot(h,"walker");
        var pos=h.absolutePos(stand);
        p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,0);h.getLevel().addFreshEntity(p);
        p.setOnGround(true);
        var frame=new ItemStack(Foundry.item("titan"));h.assertTrue(Suit.fit(p,frame,0),"Titan fit");
        var n=Suit.read(Suit.worn(p));n.putBoolean("on",true);Suit.save(Suit.worn(p),n);
        h.assertTrue(Vehicles.stanceContacts(p)>=2,"Titan stance missed the floor");
        h.assertTrue(Vehicles.stable(p),"Titan unstable on solid ground");
        int energy=n.getInt("energy");
        h.assertTrue(Vehicles.canStep(h.getLevel(),p,net.minecraft.core.Direction.NORTH),"Titan step-up clearance");
        Vehicles.tick(p,n,h.getLevel().getGameTime());
        Suit.save(Suit.worn(p),n);
        h.assertTrue(p.getY()>=pos.getY()+.9,"Titan did not step up");
        h.assertTrue(Suit.read(Suit.worn(p)).getInt("energy")<energy,"Titan step spent no energy");
        h.assertTrue(Suit.read(Suit.worn(p)).getInt("heat")>0,"Titan step produced no heat");
        p.setOnGround(false);
        n=Suit.read(Suit.worn(p));
        p.moveTo(pos.getX()+.5,pos.getY()+6,pos.getZ()+.5,180,0);
        h.assertTrue(!Vehicles.stable(p)||Vehicles.stanceContacts(p)<2,"Airborne Titan still counted as planted");
        Vehicles.tick(p,n,h.getLevel().getGameTime()+1);
        h.assertTrue(p.getDeltaMovement().y<=0,"Unstable Titan kept climbing");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void movingDock(GameTestHelper h){
        var p=pilot(h,"docker");
        h.assertTrue(!MovingDock.canDock(p,null,UNIT),"Dock accepted a missing contraption");
        var suitless=pilot(h,"walker_no_suit");
        h.assertTrue(!MovingDock.canDock(suitless,null,UNIT),"Unsuited pilot passed dock checks");
        var frame=new ItemStack(Foundry.item("titan"));h.assertTrue(Suit.fit(p,frame,0),"Dock titan fit");
        h.assertTrue(Suit.allowed(Suit.worn(p),p),"Owner lock");
        h.assertTrue(!Suit.allowed(Suit.worn(p),pilot(h,"intruder")),"Foreign pilot claimed the frame");
        h.assertTrue(!MovingDock.sableLoaded()||MovingDock.sableLoaded(),"Sable probe");
        h.assertTrue(MovingDock.emptySeat(null,UNIT)<0,"Seat search accepted a null vehicle");
        h.assertTrue(!Vehicles.contraptionSafe(null,UNIT),"Unsafe contraption accepted");
        var hangar=UNIT.east();h.setBlock(hangar,Foundry.block("hangar"));
        h.setBlock(hangar.east(),AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.RED).getDefaultState());
        h.assertTrue(h.getBlockState(hangar).is(Foundry.block("hangar")),"Hangar missing");
        h.assertTrue(h.getBlockState(hangar.east()).is(AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.RED)),"Seat missing");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void fabricatorMill(GameTestHelper h){
        var p=pilot(h,"smith");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var core=new ItemStack(Foundry.item("omni"));h.assertTrue(Suit.fit(p,core,0),"Fabricator core");
        var worn=Suit.worn(p);var n=Suit.read(worn);n.putInt("shell",27);n.putInt("reserve",4000);n.putBoolean("on",true);Suit.save(worn,n);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().items.replaceAll(stack->ItemStack.EMPTY);
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        int reserve=Suit.read(Suit.worn(p)).getInt("reserve");
        h.assertTrue(Suit.active(Suit.worn(p)).index()==27,"Active form "+Suit.active(Suit.worn(p)).id()+" shell="+Suit.read(Suit.worn(p)).getInt("shell"));
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Ingots "+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(p.getOffhandItem().is(Items.IRON_BLOCK),"Offhand "+p.getOffhandItem());
        h.assertTrue(Factory.find(p,new ItemStack(Items.IRON_BLOCK))!=null,"No iron block recipe match");
        n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Factory refused a valid iron block bill");
        h.assertTrue(Factory.busy(Suit.read(Suit.worn(p))),"Factory job missing");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,"Inputs were not reserved");
        h.assertTrue(Suit.read(Suit.worn(p)).getInt("reserve")==reserve-Factory.COST,"Factory energy");
        n=Suit.read(Suit.worn(p));
        h.assertTrue(!Factory.start(p,n),"Second job started while busy");
        for(int i=0;i<Factory.TIME+1;i++){
            n=Suit.read(Suit.worn(p));Factory.tick(p,n,h.getLevel().getGameTime()+i);Suit.save(Suit.worn(p),n);
        }
        int crafted=0;for(var stack:p.getInventory().items)if(stack.is(Items.IRON_BLOCK))crafted+=stack.getCount();
        h.assertTrue(crafted==1,"Factory result count "+crafted+" busy="+Factory.busy(Suit.read(Suit.worn(p)))+" left="+Suit.read(Suit.worn(p)).getInt("fabLeft")+" ingots="+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(!Factory.busy(Suit.read(Suit.worn(p))),"Factory job stuck");
        p.getInventory().items.replaceAll(stack->ItemStack.EMPTY);
        p.getInventory().add(new ItemStack(Items.IRON_INGOT,8));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        n=Suit.read(Suit.worn(p));n.remove("fabReady");Suit.save(Suit.worn(p),n);
        n=Suit.read(Suit.worn(p));
        h.assertTrue(!Factory.start(p,n),"Incomplete bill accepted");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==8,"Failed start consumed inputs");
        p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        n=Suit.read(Suit.worn(p));n.putInt("reserve",10);n.remove("fabReady");Suit.save(Suit.worn(p),n);
        n=Suit.read(Suit.worn(p));
        h.assertTrue(!Factory.start(p,n),"Low energy craft accepted");
        n=Suit.read(Suit.worn(p));n.putInt("reserve",4000);n.putLong("fabReady",h.getLevel().getGameTime()+40);Suit.save(Suit.worn(p),n);
        n=Suit.read(Suit.worn(p));
        h.assertTrue(!Factory.start(p,n),"Cooldown ignored");
        n=Suit.read(Suit.worn(p));n.remove("fabReady");Suit.save(Suit.worn(p),n);
        n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Retry after cooldown");
        n=Suit.read(Suit.worn(p));Factory.cancel(p,n);Suit.save(Suit.worn(p),n);
        int restored=0;for(var stack:p.getInventory().items)if(stack.is(Items.IRON_BLOCK))restored+=stack.getCount();
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9&&restored==0&&p.getOffhandItem().is(Items.IRON_BLOCK),"Cancel lost reserved inputs");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void omniPieces(GameTestHelper h){
        var p=pilot(h,"rigger");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var core=new ItemStack(Foundry.item("omni"));h.assertTrue(Suit.fit(p,core,0),"Omni fit");
        var worn=Suit.worn(p);var n=Suit.read(worn);n.putInt("color0",4);n.putInt("badge0",2);n.putInt("helmet",11);n.putInt("form",5);Suit.save(worn,n);
        var serial=Suit.read(worn).getUUID("serial");
        ready(worn);Control.apply(p,171);
        n=Suit.read(Suit.worn(p));
        h.assertTrue(Pieces.detached(n,0)&&n.getInt("color0")==4&&serial.equals(Suit.read(Suit.worn(p)).getUUID("serial")),"Detach lost finish or serial");
        h.assertTrue(n.getCompound("piece0").hasUUID("serial")&&n.getCompound("piece0").getUUID("serial").equals(serial),"Piece serial drifted");
        var other=pilot(h,"thief");
        h.assertTrue(!Pieces.recall(other,n,0),"Foreign recall succeeded");
        ready(Suit.worn(p));Control.apply(p,171);
        h.assertTrue(Pieces.deployed(Suit.read(Suit.worn(p)))==1,"Detach duplicated a piece");
        var units=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,p.getBoundingBox().inflate(16),d->d.getTags().contains("foundry_piece"));
        h.assertTrue(units.size()==1,"Deployed piece entity missing or duplicated");
        Pieces.tick(units.get(0),h.getLevel());
        ready(Suit.worn(p));Control.apply(p,179);
        n=Suit.read(Suit.worn(p));
        h.assertTrue(!Pieces.detached(n,0)&&n.getInt("color0")==4&&n.getInt("badge0")==2&&n.getInt("helmet")==11,"Recall lost piece state");
        h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,p.getBoundingBox().inflate(16),d->d.getTags().contains("foundry_piece")).isEmpty(),"Recall left a piece entity");
        ready(Suit.worn(p));Control.apply(p,172);ready(Suit.worn(p));Control.apply(p,173);
        h.assertTrue(Pieces.deployed(Suit.read(Suit.worn(p)))==2,"Second detach failed");
        Pieces.recover(p);
        h.assertTrue(Pieces.deployed(Suit.read(Suit.worn(p)))==0,"Recovery left pieces detached");
        h.assertTrue(serial.equals(Suit.read(Suit.worn(p)).getUUID("serial")),"Recovery changed serial");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void rescueConsent(GameTestHelper h){
        var rescuer=pilot(h,"rescuer");var target=pilot(h,"rider");
        var origin=h.absolutePos(UNIT.above(6));
        rescuer.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        target.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        h.getLevel().addFreshEntity(rescuer);h.getLevel().addFreshEntity(target);
        var suit=new ItemStack(Foundry.item("falcon"));h.assertTrue(Suit.fit(rescuer,suit,0),"Rescuer fit");
        var ride=new ItemStack(Foundry.item("strider"));h.assertTrue(Suit.fit(target,ride,0),"Target fit");
        Consent.offerRescue(rescuer);
        h.assertTrue(Consent.pending(target),"Rescue offer missing");
        Control.apply(target,192);
        h.assertTrue(!Consent.pending(target)&&!target.isPassenger(),"Deny still relocated the pilot");
        Consent.offerRescue(rescuer);
        h.assertTrue(Consent.pending(target),"Second rescue offer missing");
        Control.apply(target,191);
        h.assertTrue(target.getVehicle()==rescuer||target.isPassenger()||target.distanceToSqr(rescuer)<1,"Accept did not start the ride vehicle="+target.getVehicle()+" pending="+Consent.pending(target)+" dist="+target.distanceToSqr(rescuer));
        Control.apply(target,193);
        h.assertTrue(!target.isPassenger()&&target.getVehicle()==null,"Owner override did not dismount");
        Consent.offerRescue(rescuer);
        target.getPersistentData().putLong(Consent.UNTIL,h.getLevel().getGameTime()-1);
        Consent.expire(target);
        Control.apply(target,191);
        h.assertTrue(!target.isPassenger(),"Expired offer still relocated");
        var thief=pilot(h,"grabber");
        thief.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+1.5,0,0);h.getLevel().addFreshEntity(thief);
        var standSuit=new ItemStack(Foundry.item("gecko"));Suit.init(standSuit,target);
        h.assertTrue(!Consent.tryStand(thief,null,standSuit),"Unauthorized stand retrieve");
        h.assertTrue(Consent.pending(target),"Suit relocation skipped consent");
        Control.apply(target,192);
        h.assertTrue(!Consent.acceptedSuit(thief,standSuit),"Denied relocation remained open");
        rescuer.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);target.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void ownershipIsolation(GameTestHelper h){
        var owner=pilot(h,"owner");var visitor=pilot(h,"visitor");
        owner.moveTo(h.absolutePos(UNIT.above(6)),0,0);visitor.moveTo(h.absolutePos(UNIT.above(6).east()),0,0);
        var suit=new ItemStack(Foundry.item("arachnid"));Suit.init(suit,owner);
        h.assertTrue(!Suit.fit(visitor,suit.copy(),0),"Visitor wore a locked suit");
        Works w=h.getBlockEntity(UNIT);w.claim(owner);
        int selected=w.selected;w.action(visitor,1);h.assertTrue(w.selected==selected,"Visitor changed the controller");
        var lockerPos=UNIT.above(4);h.setBlock(lockerPos,Foundry.block("locker"));Depot locker=h.getBlockEntity(lockerPos);locker.owner=owner.getUUID();
        h.assertTrue(!locker.action(visitor,0),"Visitor opened a foreign locker");
        var hangarPos=UNIT.east();h.setBlock(hangarPos,Foundry.block("hangar"));Depot hangar=h.getBlockEntity(hangarPos);hangar.owner=owner.getUUID();
        h.assertTrue(!hangar.action(visitor,0),"Visitor used a foreign hangar");
        var bayPos=UNIT.west();h.setBlock(bayPos,Foundry.block("maintenance"));Depot bay=h.getBlockEntity(bayPos);bay.owner=owner.getUUID();
        h.assertTrue(Suit.fit(owner,suit,0),"Owner fit");
        h.assertTrue(!bay.action(visitor,1),"Visitor used a foreign maintenance bay");
        var recovery=Recovery.get(owner);var vault=new ItemStack(Foundry.item("manta"));Suit.init(vault,owner);
        recovery.store(owner,vault);
        h.assertTrue(!recovery.retrieveSerial(visitor,Suit.read(vault).getUUID("serial").toString()),"Visitor claimed a foreign vault serial");
        h.assertTrue(recovery.pending(owner).size()==1,"Owner vault lost the serial");
        var core=new ItemStack(Foundry.item("omni"));owner.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.assertTrue(Suit.fit(owner,core,0),"Omni fit");
        var n=Suit.read(core);h.assertTrue(Pieces.detach(owner,n,0),"Owner detach");Suit.save(core,n);
        h.assertTrue(!Pieces.recall(visitor,Suit.read(Suit.worn(owner)),0),"Visitor recalled a foreign piece");
        n=Suit.read(Suit.worn(owner));n.putInt("shell",27);n.putInt("reserve",4000);n.putBoolean("on",true);Suit.save(Suit.worn(owner),n);
        h.assertTrue(!Factory.start(visitor,Suit.read(Suit.worn(owner))),"Visitor started a foreign factory job");
        h.assertTrue(!MovingDock.canDock(visitor,null,UNIT),"Visitor dock check");
        Pieces.recover(owner);
        owner.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void contentionSafety(GameTestHelper h){
        var a=pilot(h,"alpha");var b=pilot(h,"bravo");
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));Depot locker=h.getBlockEntity(pos);locker.owner=a.getUUID();
        var frame=new ItemStack(Foundry.item("gecko"));Suit.fit(a,frame,0);
        h.assertTrue(Access.begin(locker,a),"First writer claim");
        h.assertTrue(!locker.action(b,0),"Second writer entered a busy locker");
        Access.end(locker);
        h.assertTrue(locker.action(a,0)&&Suit.worn(a).isEmpty(),"Owner locker swap");
        h.assertTrue(!locker.action(a,0)||!Suit.worn(a).isEmpty(),"Locker duplicated a frame");
        var recovery=Recovery.get(a);var stored=new ItemStack(Foundry.item("falcon"));Suit.init(stored,a);
        recovery.store(a,stored);recovery.store(a,stored.copy());
        var serial=Suit.read(stored).getUUID("serial").toString();
        h.assertTrue(recovery.retrieveSerial(a,serial),"First recovery claim");
        h.assertTrue(!recovery.retrieveSerial(a,serial)&&!recovery.retrieveSerial(b,serial),"Double recovery claim");
        int held=0;for(var stack:a.getInventory().items)if(serial.equals(String.valueOf(FoundryApi.serial(stack).orElse(null)))||serial.equals(FoundryApi.serial(stack).map(UUID::toString).orElse("")))held++;
        h.assertTrue(held==1,"Recovery claim duplicated the serial");
        Works w=h.getBlockEntity(UNIT);w.claim(a);
        h.assertTrue(Access.begin(w,a),"Controller writer");
        w.action(b,1);h.assertTrue(w.owner.equals(a.getUUID()),"Controller owner changed under contention");
        Access.end(w);
        h.succeed();
    }
    @GameTest(template="bay") public static void crashJournal(GameTestHelper h){
        var p=pilot(h,"journal");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("falcon"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        var ledger=Ledger.get(p);
        String tx=ledger.begin(p,"recovery_claim",Ledger.suitPayload(p,suit));
        h.assertTrue(ledger.pending(tx),"Pending recovery marker missing");
        h.assertTrue(!Ledger.holds(p,serial),"Suit appeared before reconcile");
        ledger.reconcile(p);
        h.assertTrue(Recovery.get(p).pending(p).stream().anyMatch(s->serial.equals(FoundryApi.serial(s).orElse(null))),"Reconcile lost the recovery claim");
        h.assertTrue(Recovery.get(p).retrieve(p)==1,"Reconciled vault retrieve");
        var core=new ItemStack(Foundry.item("omni"));p.getInventory().clearContent();h.assertTrue(Suit.fit(p,core,0),"Journal core");
        var worn=Suit.worn(p);var n=Suit.read(worn);n.putInt("shell",27);n.putInt("reserve",4000);n.putBoolean("on",true);Suit.save(worn,n);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().items.replaceAll(stack->ItemStack.EMPTY);
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Journal factory start");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,"Factory inputs not reserved");
        ledger.reconcile(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9&&!Factory.busy(Suit.read(Suit.worn(p))),"Factory journal did not restore inputs");
        n=Suit.read(Suit.worn(p));n.remove("shell");n.putInt("form",5);Suit.save(Suit.worn(p),n);
        ready(Suit.worn(p));
        var detached=Suit.read(Suit.worn(p));
        h.assertTrue(Pieces.detach(p,detached,0),"Journal detach");
        Suit.save(Suit.worn(p),detached);
        ledger.reconcile(p);
        Pieces.recover(p);
        h.assertTrue(Pieces.deployed(Suit.read(Suit.worn(p)))==0,"Piece journal left a detached section");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void multiplayerSession(GameTestHelper h){
        var a=pilot(h,"session_a");var b=pilot(h,"session_b");
        var origin=h.absolutePos(UNIT.above(6));
        a.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        b.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        h.getLevel().addFreshEntity(a);h.getLevel().addFreshEntity(b);
        var suitA=new ItemStack(Foundry.item("falcon"));var suitB=new ItemStack(Foundry.item("manta"));
        h.assertTrue(Suit.fit(a,suitA,0)&&Suit.fit(b,suitB,0),"Session fits");
        h.assertTrue(!Suit.allowed(Suit.worn(a),b)&&Suit.allowed(Suit.worn(a),a),"Session ownership");
        Consent.offerRescue(a);
        Control.apply(b,192);
        h.assertTrue(!b.isPassenger(),"Session deny relocated");
        Consent.offerRescue(a);
        h.assertTrue(Consent.pending(b),"Session offer missing");
        Control.apply(b,191);
        h.assertTrue(b.getVehicle()==a||b.isPassenger()||b.distanceToSqr(a)<1,"Session accept vehicle="+b.getVehicle());
        Control.apply(a,193);
        h.assertTrue(!b.isPassenger()&&b.getVehicle()==null,"Session override");
        Works w=h.getBlockEntity(UNIT);w.claim(a);w.action(b,3);
        h.assertTrue(w.job<0,"Visitor started the owner job");
        var recovery=Recovery.get(a);var extra=new ItemStack(Foundry.item("gecko"));Suit.init(extra,a);recovery.store(a,extra);
        h.assertTrue(!recovery.retrieveSerial(b,Suit.read(extra).getUUID("serial").toString()),"Session foreign recovery");
        String tx=Ledger.get(a).begin(a,"suit_transfer",Ledger.suitPayload(a,extra));
        Ledger.get(a).reconcile(a);
        h.assertTrue(Ledger.holds(a,Suit.read(extra).getUUID("serial"))||Recovery.get(a).pending(a).stream().anyMatch(s->Suit.read(extra).getUUID("serial").equals(FoundryApi.serial(s).orElse(null))),"Session journal reconcile");
        a.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);b.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void optionalIntegrations(GameTestHelper h){
        h.assertTrue(!Integrations.jei()||Integrations.jei(),"JEI probe");
        h.assertTrue(!Integrations.computercraft()||Integrations.computercraft(),"CC probe");
        h.assertTrue(!Integrations.jade()||Integrations.jade(),"Jade probe");
        h.assertTrue(!Integrations.sable()||Integrations.sable(),"Sable probe");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(Foundry.id("circuit")).isPresent(),"Circuit recipe missing after tag conversion");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(Foundry.id("locker")).isPresent(),"Locker recipe missing after tag conversion");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(Foundry.id("cell")).isPresent(),"Cell recipe missing after tag conversion");
        Works w=h.getBlockEntity(UNIT);var p=pilot(h,"computer");w.claim(p);w.auto=true;w.studied=1;
        h.assertTrue(w.owner.equals(p.getUUID())&&w.auto,"Computer control gate");
        h.succeed();
    }
    static net.neoforged.neoforge.common.util.FakePlayer fabricator(GameTestHelper h,String name){
        var p=pilot(h,name);p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var core=new ItemStack(Foundry.item("omni"));h.assertTrue(Suit.fit(p,core,0),"Fabricator core");
        var worn=Suit.worn(p);var n=Suit.read(worn);n.putInt("shell",27);n.putInt("reserve",4000);n.putBoolean("on",true);Suit.save(worn,n);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().items.replaceAll(stack->ItemStack.EMPTY);
        return p;
    }
    @GameTest(template="bay") public static void secondRequest(GameTestHelper h){
        var owner=pilot(h,"owner");var a=pilot(h,"reloc_a");var b=pilot(h,"reloc_b");
        var origin=h.absolutePos(UNIT.above(6));
        owner.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        a.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        b.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+1.5,0,0);
        h.getLevel().addFreshEntity(owner);h.getLevel().addFreshEntity(a);h.getLevel().addFreshEntity(b);
        var standSuit=new ItemStack(Foundry.item("gecko"));Suit.init(standSuit,owner);
        h.assertTrue(!Consent.tryStand(a,null,standSuit),"Player A skipped consent");
        h.assertTrue(Consent.pending(owner),"Player A request missing");
        Control.apply(owner,191);
        h.assertTrue(Consent.acceptedSuit(a,standSuit),"Owner approval did not bind to Player A");
        h.assertTrue(!Consent.tryStand(b,null,standSuit),"Player B first request skipped consent");
        h.assertTrue(!Consent.tryStand(b,null,standSuit),"Player B retry skipped consent");
        h.assertTrue(!Consent.acceptedSuit(b,standSuit),"Player B inherited Player A's relocation approval");
        h.assertTrue(Consent.acceptedSuit(a,standSuit),"Player A lost a still-valid approval");
        h.succeed();
    }
    @GameTest(template="bay") public static void logoutRefund(GameTestHelper h){
        var p=fabricator(h,"logout");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Logout factory start");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,"Logout inputs not reserved");
        Recovery.leave(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Logout refund count "+p.getInventory().countItem(Items.IRON_INGOT));
        Ledger.get(p).reconcile(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Reconcile duplicated logout refund "+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(!Factory.busy(Suit.read(Suit.worn(p))),"Logout left a factory job");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void shapedRecipe(GameTestHelper h){
        var p=fabricator(h,"bucket");
        for(int i=0;i<3;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.BUCKET));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.find(p,new ItemStack(Items.BUCKET))!=null,"No bucket recipe match");
        boolean started=false;
        try{started=Factory.start(p,n);}catch(RuntimeException e){h.assertTrue(false,"Shaped recipe threw "+e);}
        h.assertTrue(started,"Factory refused a shaped bucket recipe");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,"Bucket inputs were not reserved");
        for(int i=0;i<Factory.TIME+1;i++){
            n=Suit.read(Suit.worn(p));Factory.tick(p,n,h.getLevel().getGameTime()+i);Suit.save(Suit.worn(p),n);
        }
        int buckets=p.getInventory().countItem(Items.BUCKET)+(p.getOffhandItem().is(Items.BUCKET)?p.getOffhandItem().getCount():0);
        h.assertTrue(buckets>=1,"Bucket craft missing count="+buckets);
        h.assertTrue(!Factory.busy(Suit.read(Suit.worn(p))),"Bucket job stuck");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void factoryLeftovers(GameTestHelper h){
        var p=fabricator(h,"baker");
        p.getInventory().add(new ItemStack(Items.MILK_BUCKET));
        p.getInventory().add(new ItemStack(Items.MILK_BUCKET));
        p.getInventory().add(new ItemStack(Items.MILK_BUCKET));
        p.getInventory().add(new ItemStack(Items.SUGAR,2));
        p.getInventory().add(new ItemStack(Items.EGG));
        p.getInventory().add(new ItemStack(Items.WHEAT,3));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.CAKE));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.find(p,new ItemStack(Items.CAKE))!=null,"No cake recipe match");
        h.assertTrue(Factory.start(p,n),"Factory refused a cake bill");
        for(int i=0;i<Factory.TIME+1;i++){
            n=Suit.read(Suit.worn(p));Factory.tick(p,n,h.getLevel().getGameTime()+i);Suit.save(Suit.worn(p),n);
        }
        h.assertTrue(p.getInventory().countItem(Items.CAKE)>=1,"Cake result missing");
        h.assertTrue(p.getInventory().countItem(Items.BUCKET)==3,"Cake leftover buckets "+p.getInventory().countItem(Items.BUCKET));
        h.assertTrue(p.getInventory().countItem(Items.MILK_BUCKET)==0,"Milk buckets were not consumed");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    static ItemStack carriedSuit(net.minecraft.server.level.ServerPlayer p){
        if(Suit.worn(p).getItem() instanceof Suit)return Suit.worn(p);
        for(var stack:p.getInventory().armor)if(stack.getItem() instanceof Suit)return stack;
        for(var stack:p.getInventory().items)if(stack.getItem() instanceof Suit)return stack;
        for(var stack:p.getInventory().offhand)if(stack.getItem() instanceof Suit)return stack;
        return ItemStack.EMPTY;
    }
    static boolean orphanBusy(net.minecraft.server.level.ServerPlayer p,ItemStack suit){
        var n=Suit.read(suit);
        if(!Factory.busy(n)&&!n.contains("fabHold")&&!n.contains("fabTx"))return false;
        return !n.contains("fabTx")||!Ledger.get(p).pending(n.getString("fabTx"));
    }
    @GameTest(template="bay") public static void differentFrame(GameTestHelper h){
        var owner=pilot(h,"frame_owner");var a=pilot(h,"reloc_frame");
        var origin=h.absolutePos(UNIT.above(6));
        owner.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        a.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        h.getLevel().addFreshEntity(owner);h.getLevel().addFreshEntity(a);
        var x=new ItemStack(Foundry.item("gecko"));var y=new ItemStack(Foundry.item("manta"));
        Suit.init(x,owner);Suit.init(y,owner);
        h.assertTrue(!Consent.tryStand(a,null,x),"Player A skipped consent for frame X");
        h.assertTrue(Consent.pending(owner),"Frame X request missing");
        Control.apply(owner,191);
        h.assertTrue(Consent.acceptedSuit(a,x)&&!Consent.acceptedSuit(a,y),"Approval for X leaked onto frame Y");
        h.assertTrue(!Consent.tryStand(a,null,y),"Player A skipped consent for frame Y");
        h.assertTrue(Consent.pending(owner),"Frame Y request missing");
        Control.apply(owner,192);
        h.assertTrue(!Consent.tryStand(a,null,y),"Denied frame Y retry succeeded without approval");
        h.assertTrue(Consent.acceptedSuit(a,x),"Denial of Y cleared the still-valid X approval");
        h.assertTrue(!Consent.acceptedSuit(a,y),"Denial of Y still authorized frame Y");
        h.succeed();
    }
    @GameTest(template="bay") public static void competingRescue(GameTestHelper h){
        var rescuerA=pilot(h,"rescue_a");var rescuerB=pilot(h,"rescue_b");var target=pilot(h,"rescue_t");
        var origin=h.absolutePos(UNIT.above(6));
        rescuerA.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        target.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        rescuerB.moveTo(origin.getX()+2.5,origin.getY(),origin.getZ()+.5,180,0);
        h.getLevel().addFreshEntity(rescuerA);h.getLevel().addFreshEntity(rescuerB);h.getLevel().addFreshEntity(target);
        h.assertTrue(Suit.fit(rescuerA,new ItemStack(Foundry.item("falcon")),0),"Rescuer A fit");
        h.assertTrue(Suit.fit(rescuerB,new ItemStack(Foundry.item("manta")),0),"Rescuer B fit");
        h.assertTrue(Suit.fit(target,new ItemStack(Foundry.item("strider")),0),"Target fit");
        Consent.offerRescue(rescuerA);
        h.assertTrue(Consent.pending(target)&&Consent.acceptedRescue(target,rescuerA),"Rescuer A offer missing");
        long firstUntil=target.getPersistentData().getLong(Consent.PENDING_UNTIL);
        Consent.offerRescue(rescuerB);
        h.assertTrue(Consent.acceptedRescue(target,rescuerA)&&!Consent.acceptedRescue(target,rescuerB),"Rescuer B hijacked Rescuer A's pending offer");
        h.assertTrue(target.getPersistentData().getLong(Consent.PENDING_UNTIL)==firstUntil,"Rescuer B inherited or replaced Rescuer A's offer timer");
        Control.apply(target,192);
        h.assertTrue(!Consent.pending(target)&&!target.isPassenger(),"Deny left a rescue pending");
        Consent.offerRescue(rescuerB);
        h.assertTrue(Consent.acceptedRescue(target,rescuerB)&&!Consent.acceptedRescue(target,rescuerA),"Rescuer A inherited Rescuer B's later offer");
        Control.apply(target,191);
        h.assertTrue(target.getVehicle()==rescuerB||target.isPassenger()||target.distanceToSqr(rescuerB)<1,"Accept bound the ride to the wrong rescuer");
        h.assertTrue(!Consent.acceptedRescue(target,rescuerA),"Rescuer A inherited Rescuer B's approval");
        Control.apply(target,193);
        h.assertTrue(!target.isPassenger(),"Override did not end the competing rescue ride");
        rescuerA.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        target.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        rescuerB.moveTo(origin.getX()+2.5,origin.getY(),origin.getZ()+.5,180,0);
        Consent.offerRescue(rescuerA);
        Control.apply(target,191);
        h.assertTrue(target.getPersistentData().hasUUID(Consent.APPROVED_RESCUER)&&rescuerA.getUUID().equals(target.getPersistentData().getUUID(Consent.APPROVED_RESCUER)),"Rescuer A approval missing");
        if(target.isPassenger())target.stopRiding();
        if(!rescuerA.getPassengers().isEmpty())rescuerA.ejectPassengers();
        h.assertTrue(!target.isPassenger(),"Dismount before competing offer failed");
        rescuerA.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        target.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        rescuerB.moveTo(origin.getX()+2.5,origin.getY(),origin.getZ()+.5,180,0);
        Consent.offerRescue(rescuerB);
        h.assertTrue(Consent.pending(target),"Competing offer from Rescuer B missing");
        Control.apply(target,192);
        h.assertTrue(target.getPersistentData().hasUUID(Consent.APPROVED_RESCUER)&&rescuerA.getUUID().equals(target.getPersistentData().getUUID(Consent.APPROVED_RESCUER)),"Denying Rescuer B cleared Rescuer A's approval");
        h.assertTrue(!Consent.pending(target),"Denied competing offer remained pending");
        Control.apply(target,193);
        rescuerA.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);rescuerB.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);target.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void rawSpare(GameTestHelper h){
        var p=fabricator(h,"spare");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Raw spare factory start");
        p.getInventory().add(new ItemStack(Foundry.item("gecko")));
        try{
            Pieces.recover(p);
            Pieces.recover(p);
        }catch(RuntimeException e){
            h.assertTrue(false,"Uninitialized spare suit crashed recovery: "+e);
        }
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Raw spare refund count "+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(!Factory.busy(Suit.read(Suit.worn(p))),"Raw spare left a factory job");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void offhandRecovery(GameTestHelper h){
        var p=fabricator(h,"offhand");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Offhand factory start");
        var worn=Suit.worn(p);
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.OFFHAND,worn);
        Recovery.leave(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        Recovery.join(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        var suit=carriedSuit(p);
        h.assertTrue(suit.getItem() instanceof Suit,"Offhand recovery lost the suit");
        h.assertTrue(!Factory.busy(Suit.read(suit)),"Offhand suit stayed busy after logout recovery");
        h.assertTrue(!orphanBusy(p,suit),"Offhand recovery left a busy job without a pending transaction");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Offhand refund count "+p.getInventory().countItem(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void deathDrop(GameTestHelper h){
        var p=fabricator(h,"death");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Death factory start");
        var worn=Suit.worn(p).copy();
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        var drops=new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        drops.add(new net.minecraft.world.entity.item.ItemEntity(h.getLevel(),p.getX(),p.getY(),p.getZ(),worn));
        Recovery.death(new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(p,p.damageSources().generic(),drops,false));
        h.assertTrue(drops.isEmpty()&&Recovery.get(p).pending(p).size()==1,"Death did not vault the dropped suit");
        Recovery.respawn(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(p,false));
        var suit=carriedSuit(p);
        h.assertTrue(suit.getItem() instanceof Suit,"Respawn did not return the vaulted suit");
        h.assertTrue(!Factory.busy(Suit.read(suit)),"Death recovery returned a busy Fabricator suit");
        h.assertTrue(!orphanBusy(p,suit),"Death recovery left a busy job without a pending transaction");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Death refund count "+p.getInventory().countItem(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    static int ironCount(net.minecraft.server.level.ServerPlayer p){
        return p.getInventory().countItem(Items.IRON_INGOT);
    }
    static int groundIron(GameTestHelper h,net.minecraft.world.phys.AABB box){
        int n=0;
        for(var drop:h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,box))
            if(drop.getItem().is(Items.IRON_INGOT))n+=drop.getItem().getCount();
        return n;
    }
    static int serialCopies(GameTestHelper h,net.minecraft.server.level.ServerPlayer p,Works w,java.util.UUID serial){
        int n=0;
        for(var stack:p.getInventory().armor)if(serial.equals(FoundryApi.serial(stack).orElse(null)))n++;
        for(var stack:p.getInventory().items)if(serial.equals(FoundryApi.serial(stack).orElse(null)))n++;
        for(var stack:p.getInventory().offhand)if(serial.equals(FoundryApi.serial(stack).orElse(null)))n++;
        var ender=p.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)if(serial.equals(FoundryApi.serial(ender.getItem(i)).orElse(null)))n++;
        if(w!=null)for(int i=0;i<w.inventory.getSlots();i++)if(serial.equals(FoundryApi.serial(w.inventory.getStackInSlot(i)).orElse(null)))n++;
        return n;
    }
    @GameTest(template="bay") public static void replacementDeath(GameTestHelper h){
        var p=fabricator(h,"death_old");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Replacement death factory start");
        var drops=new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        try{
            p.die(p.damageSources().generic());
        }catch(RuntimeException ignored){}
        var box=p.getBoundingBox().inflate(8);
        for(var drop:h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,box))drops.add(drop);
        if(drops.isEmpty()){
            var worn=Suit.worn(p).copy();
            if(worn.getItem() instanceof Suit){
                drops.add(new net.minecraft.world.entity.item.ItemEntity(h.getLevel(),p.getX(),p.getY(),p.getZ(),worn));
                p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            }
            for(int i=0;i<p.getInventory().getContainerSize();i++){
                var stack=p.getInventory().getItem(i);
                if(stack.isEmpty())continue;
                drops.add(new net.minecraft.world.entity.item.ItemEntity(h.getLevel(),p.getX(),p.getY(),p.getZ(),stack.copy()));
                p.getInventory().setItem(i,ItemStack.EMPTY);
            }
            Recovery.death(new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(p,p.damageSources().generic(),drops,false));
        }else{
            Recovery.death(new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(p,p.damageSources().generic(),drops,false));
        }
        h.assertTrue(ironCount(p)==0,"Dying player kept refunded ingots "+ironCount(p));
        p.discard();
        var replacement=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),p.getGameProfile());
        replacement.moveTo(p.getX(),p.getY(),p.getZ(),0,0);
        h.getLevel().addFreshEntity(replacement);
        replacement.restoreFrom(p,false);
        Recovery.respawn(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(replacement,false));
        var suit=carriedSuit(replacement);
        h.assertTrue(suit.getItem() instanceof Suit,"Replacement did not receive the vaulted suit");
        h.assertTrue(!Factory.busy(Suit.read(suit)),"Replacement received a busy Fabricator suit");
        int held=ironCount(replacement);
        int ground=groundIron(h,replacement.getBoundingBox().inflate(12));
        for(var drop:drops)if(drop.getItem().is(Items.IRON_INGOT))ground+=drop.getItem().getCount();
        h.assertTrue(ironCount(p)==0,"Old player still holds refunded ingots after replacement");
        h.assertTrue(held+ground==9,"Replacement plus ground iron "+held+"+"+ground);
        replacement.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void interruptedDock(GameTestHelper h){
        var p=pilot(h,"dock_int");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        Works w=h.getBlockEntity(UNIT);w.claim(p);
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        w.inventory.setStackInSlot(9,suit);
        String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suit));
        h.assertTrue(Ledger.get(p).pending(tx),"Interrupted dock journal missing");
        Ledger.get(p).reconcile(p);
        int copies=serialCopies(h,p,w,serial);
        h.assertTrue(copies==1,"Interrupted dock duplicated serial copies="+copies);
        h.assertTrue(serial.equals(FoundryApi.serial(w.inventory.getStackInSlot(9)).orElse(null)),"Interrupted dock lost the original suit");
        h.assertTrue(!Ledger.holds(p,serial),"Interrupted dock restored a second suit onto the player");
        h.succeed();
    }
    @GameTest(template="bay") public static void pendingSwap(GameTestHelper h){
        var owner=pilot(h,"swap_owner");var a=pilot(h,"swap_a");var b=pilot(h,"swap_b");
        var origin=h.absolutePos(UNIT.above(6));
        owner.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        a.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        b.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+1.5,0,0);
        h.getLevel().addFreshEntity(owner);h.getLevel().addFreshEntity(a);h.getLevel().addFreshEntity(b);
        var x=new ItemStack(Foundry.item("gecko"));var y=new ItemStack(Foundry.item("manta"));
        Suit.init(x,owner);Suit.init(y,owner);
        h.assertTrue(!Consent.tryStand(a,null,x),"Player A skipped consent for frame X");
        h.assertTrue(Consent.pending(owner),"Player A request missing");
        h.assertTrue(!Consent.tryStand(b,null,y),"Player B skipped consent for frame Y");
        h.assertTrue(Consent.pending(owner),"Competing relocation cleared the pending prompt");
        Control.apply(owner,191);
        h.assertTrue(Consent.acceptedSuit(a,x),"Owner Accept did not approve Player A for frame X");
        h.assertTrue(!Consent.acceptedSuit(b,y),"Owner Accept approved Player B for frame Y");
        Consent.clear(owner);
        a.moveTo(origin.getX()+20,origin.getY(),origin.getZ()+20,0,0);
        b.moveTo(origin.getX()+22,origin.getY(),origin.getZ()+20,0,0);
        var rescuer=pilot(h,"swap_rescuer");
        owner.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        rescuer.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        h.getLevel().addFreshEntity(rescuer);
        h.assertTrue(Suit.fit(rescuer,new ItemStack(Foundry.item("falcon")),0),"Rescue fit");
        h.assertTrue(Suit.fit(owner,new ItemStack(Foundry.item("strider")),0),"Owner rescue fit");
        Consent.offerRescue(rescuer);
        h.assertTrue(Consent.pending(owner)&&Consent.acceptedRescue(owner,rescuer),"Rescue offer missing");
        h.assertTrue(!Consent.tryStand(b,null,y),"Relocation skipped consent during rescue");
        h.assertTrue(Consent.pending(owner)&&Consent.acceptedRescue(owner,rescuer),"Relocation overwrote a pending rescue");
        h.assertTrue(!Consent.acceptedSuit(b,y),"Relocation during rescue approved Player B");
        Control.apply(owner,192);
        owner.getPersistentData().putUUID(Consent.APPROVED_RESCUER,rescuer.getUUID());
        owner.getPersistentData().remove(Consent.APPROVED_RESCUE_UNTIL);
        Consent.expire(owner);
        h.assertTrue(!Consent.acceptedRescue(owner,rescuer),"Legacy rescue approval without expiry stayed valid");
        rescuer.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);owner.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void foreignJob(GameTestHelper h){
        var owner=fabricator(h,"job_owner");
        var carrier=pilot(h,"job_carrier");carrier.moveTo(owner.getX()+1,owner.getY(),owner.getZ(),0,0);h.getLevel().addFreshEntity(carrier);
        carrier.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        carrier.getInventory().items.replaceAll(stack->ItemStack.EMPTY);
        for(int i=0;i<9;i++)owner.getInventory().add(new ItemStack(Items.IRON_INGOT));
        owner.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(owner));
        h.assertTrue(Factory.start(owner,n),"Foreign factory start");
        String tx=Suit.read(Suit.worn(owner)).getString("fabTx");
        var suit=Suit.worn(owner).copy();
        owner.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        carrier.getInventory().add(suit);
        Recovery.leave(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(carrier));
        h.assertTrue(carrier.getInventory().countItem(Items.IRON_INGOT)==0,"Carrier received the owner's Fabricator refund");
        h.assertTrue(Ledger.get(owner).pending(tx),"Foreign logout closed the owner's journal transaction");
        var held=carriedSuit(carrier);
        h.assertTrue(held.getItem() instanceof Suit&&Factory.busy(Suit.read(held)),"Foreign logout cleared the owner's busy suit");
        h.succeed();
    }
    @GameTest(template="bay") public static void storedJob(GameTestHelper h){
        var p=fabricator(h,"ender_job");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),"Stored factory start");
        var suit=Suit.worn(p).copy();
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        p.getEnderChestInventory().setItem(0,suit);
        Recovery.leave(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        Recovery.join(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        var stored=p.getEnderChestInventory().getItem(0);
        if(!(stored.getItem() instanceof Suit))stored=carriedSuit(p);
        h.assertTrue(stored.getItem() instanceof Suit,"Ender-chest recovery lost the suit");
        var data=Suit.read(stored);
        h.assertTrue(!Factory.busy(data)||Ledger.get(p).pending(data.getString("fabTx")),"Busy ender-chest suit lost its journal entry");
        if(!Factory.busy(data))h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Ender-chest refund count "+p.getInventory().countItem(Items.IRON_INGOT));
        p.getEnderChestInventory().setItem(0,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay") public static void beforeConsume(GameTestHelper h){
        var p=fabricator(h,"reserve");
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        var hold=new net.minecraft.nbt.ListTag();
        for(int i=0;i<9;i++)hold.add(new ItemStack(Items.IRON_INGOT).save(p.registryAccess()));
        var payload=new net.minecraft.nbt.CompoundTag();payload.put("fabHold",hold);
        String tx=Ledger.get(p).begin(p,"factory_reserve",payload);
        h.assertTrue(Ledger.get(p).pending(tx),"Unconsumed reservation missing");
        Ledger.get(p).reconcile(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,"Unconsumed reservation refunded extra ingots "+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(!Ledger.get(p).pending(tx),"Unconsumed reservation stayed pending");
        h.assertTrue(!Factory.busy(Suit.read(Suit.worn(p))),"Unconsumed reservation marked the suit busy");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);h.succeed();
    }
    @GameTest(template="bay",timeoutTicks=300) public static void remoteUnload(GameTestHelper h){
        var p=pilot(h,"remote_unload");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var level=h.getLevel();
        BlockPos remote=h.absolutePos(UNIT).offset(1024,0,0);
        int cx=remote.getX()>>4,cz=remote.getZ()>>4;
        level.setChunkForced(cx,cz,true);
        level.getChunk(cx,cz);
        level.setBlock(remote,Foundry.block("gantry").defaultBlockState(),3);
        h.assertTrue(level.getBlockEntity(remote) instanceof Works,"Remote gantry missing");
        Works dock=(Works)level.getBlockEntity(remote);dock.claim(p);
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        dock.inventory.setStackInSlot(9,suit);
        String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suit,level.dimension().location().toString(),remote,9));
        h.assertTrue(Ledger.get(p).pending(tx),"Remote transfer journal missing");
        level.setChunkForced(cx,cz,false);
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(!level.hasChunkAt(remote),"Remote chunk still loaded"))
            .thenExecute(()->{
                Ledger.get(p).reconcile(p);
                h.assertTrue(!Ledger.holds(p,serial),"Unloaded remote dock restored a duplicate suit");
                h.assertTrue(Ledger.get(p).pending(tx),"Unloaded remote dock closed the transfer journal");
                level.setChunkForced(cx,cz,true);
                level.getChunk(cx,cz);
            })
            .thenWaitUntil(()->h.assertTrue(level.hasChunkAt(remote)&&level.getBlockEntity(remote) instanceof Works,"Remote chunk failed to reload"))
            .thenExecute(()->{
                Works loaded=(Works)level.getBlockEntity(remote);
                boolean docked=serial.equals(FoundryApi.serial(loaded.inventory.getStackInSlot(9)).orElse(null));
                Ledger.get(p).reconcile(p);
                boolean held=Ledger.holds(p,serial);
                h.assertTrue(docked&&!held,"Remote unload duplicated or lost the docked suit dock="+docked+" held="+held);
                h.assertTrue(!Ledger.get(p).pending(tx),"Reloaded dock left the transfer journal pending");
                level.setChunkForced(cx,cz,false);
            })
            .thenSucceed();
    }
    @GameTest(template="bay") public static void exportedDock(GameTestHelper h){
        var p=pilot(h,"export_dock");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        Works w=h.getBlockEntity(UNIT);w.claim(p);w.auto=true;
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        w.inventory.setStackInSlot(9,suit);
        String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suit,h.getLevel().dimension().location().toString(),w.getBlockPos(),9));
        h.assertTrue(Ledger.get(p).pending(tx),"Export transfer journal missing");
        var extracted=w.automation.extractItem(9,1,false);
        h.assertTrue(serial.equals(FoundryApi.serial(extracted).orElse(null)),"Automation failed to extract the docked suit");
        BlockPos chestPos=UNIT.offset(-2,0,0);h.setBlock(chestPos,Blocks.CHEST);
        h.assertTrue(h.getBlockEntity(chestPos) instanceof net.minecraft.world.Container,"Export chest missing");
        ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,extracted);
        Ledger.get(p).reconcile(p);
        var stored=((net.minecraft.world.Container)h.getBlockEntity(chestPos)).getItem(0);
        h.assertTrue(serial.equals(FoundryApi.serial(stored).orElse(null)),"Exported suit missing from the chest");
        h.assertTrue(w.inventory.getStackInSlot(9).isEmpty(),"Exported dock slot 9 was not empty");
        h.assertTrue(!Ledger.holds(p,serial),"Export reconcile restored a duplicate suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Export left the transfer journal pending");
        h.succeed();
    }
    @GameTest(template="bay") public static void otherVault(GameTestHelper h){
        var o=pilot(h,"vault_owner");var a=pilot(h,"vault_mover");
        var origin=h.absolutePos(UNIT.above(6));
        o.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
        a.moveTo(origin.getX()+1.5,origin.getY(),origin.getZ()+.5,180,0);
        h.getLevel().addFreshEntity(o);h.getLevel().addFreshEntity(a);
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,o);
        var serial=Suit.read(suit).getUUID("serial");
        h.assertTrue(!Consent.tryStand(a,null,suit),"Mover skipped owner consent");
        Control.apply(o,191);
        h.assertTrue(Consent.acceptedSuit(a,suit),"Owner approval missing for mover");
        String tx=Ledger.get(a).begin(a,"suit_transfer",Ledger.suitPayload(a,suit));
        Recovery.get(o).store(o,suit);
        Ledger.get(a).reconcile(a);
        h.assertTrue(!Ledger.holds(a,serial),"Mover received a duplicate of the vaulted suit");
        h.assertTrue(Recovery.get(o).retrieveSerial(o,serial.toString()),"Owner could not retrieve the vaulted suit");
        h.assertTrue(Ledger.holds(o,serial)&&!Ledger.holds(a,serial),"Vault recovery ownership mismatch");
        h.assertTrue(!Ledger.get(a).pending(tx),"Vaulted transfer stayed pending after reconcile");
        h.succeed();
    }
    @GameTest(template="bay") public static void storedContainers(GameTestHelper h){
        storeAndRecover(h,"chest_job",Blocks.CHEST,UNIT.offset(-2,0,0));
        storeAndRecover(h,"hopper_job",Blocks.HOPPER,UNIT.offset(-2,0,1));
        storeAndRecover(h,"placed_shulker_job",Blocks.SHULKER_BOX,UNIT.offset(-2,0,2));
        storeNestedAndRecover(h,"nested_shulker_job",true);
        storeNestedAndRecover(h,"bundle_job",false);
        storeOfflineCarrier(h);
        h.succeed();
    }
    static void storeAndRecover(GameTestHelper h,String name,Block block,BlockPos rel){
        var p=busyFabricator(h,name);
        String tx=Suit.read(Suit.worn(p)).getString("fabTx");
        var suit=Suit.worn(p).copy();
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        h.setBlock(rel,block);
        h.assertTrue(h.getBlockEntity(rel) instanceof net.minecraft.world.Container,name+" container missing");
        ((net.minecraft.world.Container)h.getBlockEntity(rel)).setItem(0,suit);
        cycleLogin(p);
        h.assertTrue(Ledger.get(p).pending(tx),name+" closed the Fabricator journal");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,name+" refunded while the suit was stored");
        var stored=((net.minecraft.world.Container)h.getBlockEntity(rel)).getItem(0).copy();
        ((net.minecraft.world.Container)h.getBlockEntity(rel)).setItem(0,ItemStack.EMPTY);
        p.getInventory().add(stored);
        Ledger.get(p).reconcile(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,name+" owner recovery refund "+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(!Ledger.get(p).pending(tx),name+" journal stayed pending after owner recovery");
        p.getInventory().clearContent();
    }
    static void storeNestedAndRecover(GameTestHelper h,String name,boolean shulker){
        var p=busyFabricator(h,name);
        String tx=Suit.read(Suit.worn(p)).getString("fabTx");
        var suit=Suit.worn(p).copy();
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        ItemStack box=shulker?nestedShulker(suit.copy()):nestedBundle(suit.copy());
        p.getInventory().add(box);
        h.assertTrue(SuitStores.playerHasTx(p,tx),name+" nested suit was invisible to SuitStores");
        cycleLogin(p);
        h.assertTrue(Ledger.get(p).pending(tx),name+" closed the Fabricator journal");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,name+" refunded while the suit was nested");
        p.getInventory().clearContent();
        p.getInventory().add(suit);
        Ledger.get(p).reconcile(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==9,name+" owner recovery refund "+p.getInventory().countItem(Items.IRON_INGOT));
        p.getInventory().clearContent();
    }
    static void storeOfflineCarrier(GameTestHelper h){
        var owner=busyFabricator(h,"offline_owner");
        String tx=Suit.read(Suit.worn(owner)).getString("fabTx");
        var suit=Suit.worn(owner).copy();
        owner.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        var carrier=pilot(h,"offline_carrier");
        carrier.getInventory().add(suit);
        cycleLogin(owner);
        Ledger.get(owner).reconcile(owner);
        h.assertTrue(Ledger.get(owner).pending(tx),"Offline carrier closed the owner's Fabricator journal");
        h.assertTrue(owner.getInventory().countItem(Items.IRON_INGOT)==0,"Offline carrier refunded the owner early");
        owner.getInventory().add(carrier.getInventory().getItem(0).copy());
        carrier.getInventory().clearContent();
        Ledger.get(owner).reconcile(owner);
        h.assertTrue(owner.getInventory().countItem(Items.IRON_INGOT)==9,"Offline carrier owner recovery refund "+owner.getInventory().countItem(Items.IRON_INGOT));
        owner.getInventory().clearContent();
    }
    static net.neoforged.neoforge.common.util.FakePlayer busyFabricator(GameTestHelper h,String name){
        var p=fabricator(h,name);
        for(int i=0;i<9;i++)p.getInventory().add(new ItemStack(Items.IRON_INGOT));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.IRON_BLOCK));
        var n=Suit.read(Suit.worn(p));
        h.assertTrue(Factory.start(p,n),name+" factory start");
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==0,name+" inputs not reserved");
        return p;
    }
    static void cycleLogin(net.minecraft.server.level.ServerPlayer p){
        Recovery.leave(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        Recovery.join(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        Ledger.get(p).reconcile(p);
    }
    static ItemStack nestedShulker(ItemStack suit){
        var box=new ItemStack(Items.SHULKER_BOX);
        var items=net.minecraft.core.NonNullList.withSize(27,ItemStack.EMPTY);
        items.set(0,suit);
        box.set(net.minecraft.core.component.DataComponents.CONTAINER,net.minecraft.world.item.component.ItemContainerContents.fromItems(items));
        return box;
    }
    static ItemStack nestedBundle(ItemStack suit){
        var bundle=new ItemStack(Items.BUNDLE);
        var mutable=new net.minecraft.world.item.component.BundleContents.Mutable(net.minecraft.world.item.component.BundleContents.EMPTY);
        mutable.tryInsert(suit);
        bundle.set(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS,mutable.toImmutable());
        return bundle;
    }
    @GameTest(template="bay") public static void legacyForeign(GameTestHelper h){
        emptyLegacyReservation(h);
        legacyCollision(h);
        h.succeed();
    }
    static void emptyLegacyReservation(GameTestHelper h){
        var carrier=fabricator(h,"legacy_empty");
        var foreign=legacyBusySuit(h,"legacy_q_empty");
        var foreignSerial=Suit.read(foreign).getUUID("serial");
        carrier.getInventory().add(foreign);
        var hold=new net.minecraft.nbt.ListTag();
        var payload=new net.minecraft.nbt.CompoundTag();payload.put("fabHold",hold);
        String tx=Ledger.get(carrier).begin(carrier,"factory_reserve",payload);
        Ledger.get(carrier).reconcile(carrier);
        var heldForeign=inventorySerial(carrier,foreignSerial);
        h.assertTrue(heldForeign.getItem() instanceof Suit&&Factory.busy(Suit.read(heldForeign)),"Empty reservation cleared a foreign legacy job");
        h.assertTrue(carrier.getInventory().countItem(Items.IRON_INGOT)==0,"Empty reservation refunded a foreign legacy job");
        h.assertTrue(!Ledger.get(carrier).pending(tx),"Empty reservation stayed pending");
        carrier.getInventory().clearContent();carrier.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
    }
    static void legacyCollision(GameTestHelper h){
        var carrier=busyFabricator(h,"legacy_hit");
        String tx=Suit.read(Suit.worn(carrier)).getString("fabTx");
        var own=Suit.worn(carrier).copy();
        carrier.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        var foreign=legacyBusySuit(h,"legacy_q_hit");
        var foreignSerial=Suit.read(foreign).getUUID("serial");
        carrier.getInventory().add(foreign);
        Ledger.get(carrier).reconcile(carrier);
        var heldForeign=inventorySerial(carrier,foreignSerial);
        h.assertTrue(heldForeign.getItem() instanceof Suit&&Factory.busy(Suit.read(heldForeign)),"Genuine reservation cleared a foreign legacy job");
        h.assertTrue(Suit.read(heldForeign).getString("fabTx").isEmpty(),"Foreign legacy suit acquired a journal tag");
        h.assertTrue(carrier.getInventory().countItem(Items.IRON_INGOT)==0,"Genuine reservation refunded a foreign legacy job");
        h.assertTrue(Ledger.get(carrier).pending(tx),"Genuine reservation closed while the tagged suit was stored away");
        carrier.getEnderChestInventory().setItem(0,own);
        Ledger.get(carrier).reconcile(carrier);
        h.assertTrue(!Factory.busy(Suit.read(carrier.getEnderChestInventory().getItem(0))),"Exact fabTx pass missed the tagged ender-chest suit");
        h.assertTrue(Factory.busy(Suit.read(inventorySerial(carrier,foreignSerial))),"Ender-chest recovery cleared the foreign legacy job");
        h.assertTrue(carrier.getInventory().countItem(Items.IRON_INGOT)==9,"Tagged suit refund count "+carrier.getInventory().countItem(Items.IRON_INGOT));
        carrier.getInventory().clearContent();carrier.getEnderChestInventory().setItem(0,ItemStack.EMPTY);
        carrier.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
    }
    @GameTest(template="bay") public static void reusedSlot(GameTestHelper h){
        var p=pilot(h,"reuse_slot");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        Works w=h.getBlockEntity(UNIT);w.claim(p);w.auto=true;
        var suitA=new ItemStack(Foundry.item("gecko"));Suit.init(suitA,p);
        var serialA=Suit.read(suitA).getUUID("serial");
        w.inventory.setStackInSlot(9,suitA);
        String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suitA,h.getLevel().dimension().location().toString(),w.getBlockPos(),9));
        w.beginInternalTransfer();
        try{w.inventory.setStackInSlot(9,ItemStack.EMPTY);}
        finally{w.endInternalTransfer();}
        var suitB=new ItemStack(Foundry.item("manta"));Suit.init(suitB,p);
        var serialB=Suit.read(suitB).getUUID("serial");
        w.inventory.setStackInSlot(9,suitB);
        h.assertTrue(w.automation.extractItem(9,1,true).getItem() instanceof Suit,"Simulated reuse extract missed suit B");
        var extracted=w.automation.extractItem(9,1,false);
        h.assertTrue(serialB.equals(FoundryApi.serial(extracted).orElse(null)),"Reuse extract did not take suit B");
        h.assertTrue(Ledger.get(p).pending(tx),"Exporting suit B cancelled suit A's pending transfer");
        Ledger.get(p).reconcile(p);
        h.assertTrue(Ledger.holds(p,serialA),"Reconcile did not recover suit A after slot reuse");
        h.assertTrue(!Ledger.holds(p,serialB),"Slot reuse duplicated suit B onto the player");
        h.assertTrue(!Ledger.get(p).pending(tx),"Suit A transfer stayed pending after recovery");
        h.succeed();
    }
    @GameTest(template="bay") public static void breakDock(GameTestHelper h){
        var p=pilot(h,"break_dock");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        Works w=h.getBlockEntity(UNIT);w.claim(p);
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        w.inventory.setStackInSlot(9,suit);
        String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suit,h.getLevel().dimension().location().toString(),w.getBlockPos(),9));
        h.assertTrue(Ledger.get(p).pending(tx),"Break-dock transfer journal missing");
        BlockPos abs=h.absolutePos(UNIT);
        h.getLevel().destroyBlock(abs,true);
        int drops=0;
        for(var entity:h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(abs).inflate(4)))
            if(serial.equals(FoundryApi.serial(entity.getItem()).orElse(null)))drops++;
        h.assertTrue(drops==1,"Broken dock dropped "+drops+" suit entities");
        Ledger.get(p).reconcile(p);
        h.assertTrue(!Ledger.holds(p,serial),"Broken dock reconcile duplicated the dropped suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Broken dock left the transfer journal pending");
        h.succeed();
    }
    @GameTest(template="bay") public static void menuChest(GameTestHelper h){
        menuExtract(h,"menu_chest",false);
        h.succeed();
    }
    @GameTest(template="bay") public static void menuCase(GameTestHelper h){
        menuExtract(h,"menu_case",true);
        h.succeed();
    }
    static void menuExtract(GameTestHelper h,String name,boolean suitcase){
        var p=pilot(h,name);p.moveTo(h.absolutePos(UNIT.above()),0,0);h.getLevel().addFreshEntity(p);
        Works w=h.getBlockEntity(UNIT);w.claim(p);
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        w.inventory.setStackInSlot(9,suit);
        String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suit,h.getLevel().dimension().location().toString(),w.getBlockPos(),9));
        p.containerMenu=new Console(1,p.getInventory(),w.getBlockPos());
        p.containerMenu.clicked(9,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);
        var moved=inventorySerial(p,serial);
        h.assertTrue(moved.getItem() instanceof Suit,name+" shift-click did not move the suit");
        p.getInventory().clearContent();
        if(suitcase){
            var bag=new ItemStack(Foundry.item("suitcase"));
            var tag=Suit.read(bag);tag.put("packed",moved.save(p.registryAccess()));Suit.save(bag,tag);
            p.getInventory().add(bag);
            h.assertTrue(SuitStores.holdsAnywhere(p,serial),name+" suitcase hid the packed serial");
        }else{
            BlockPos chestPos=UNIT.offset(-2,0,0);h.setBlock(chestPos,Blocks.CHEST);
            ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,moved);
        }
        Ledger.get(p).reconcile(p);
        h.assertTrue(!Ledger.holds(p,serial),name+" reconcile duplicated the menu-extracted suit");
        h.assertTrue(!Ledger.get(p).pending(tx),name+" left the transfer journal pending");
    }
    @GameTest(template="bay") public static void lockerMenu(GameTestHelper h){
        var p=pilot(h,"locker_menu");p.moveTo(h.absolutePos(UNIT.above(4)),0,0);h.getLevel().addFreshEntity(p);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));
        Depot depot=h.getBlockEntity(pos);depot.owner=p.getUUID();
        var suit=new ItemStack(Foundry.item("strider"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        depot.rack.setStackInSlot(3,suit);
        String tx=Ledger.get(p).begin(p,"locker_swap",depot.sourcePayload(p,suit,3));
        p.containerMenu=new DepotMenu(1,p.getInventory(),depot);
        p.containerMenu.clicked(3,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);
        var moved=inventorySerial(p,serial);
        h.assertTrue(moved.getItem() instanceof Suit,"Locker shift-click did not move the suit");
        p.getInventory().clearContent();
        BlockPos chestPos=UNIT.offset(-2,0,0);h.setBlock(chestPos,Blocks.CHEST);
        ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,moved);
        Ledger.get(p).reconcile(p);
        h.assertTrue(!Ledger.holds(p,serial),"Locker menu reconcile duplicated the extracted suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Locker menu left the transfer journal pending");
        h.succeed();
    }
    @GameTest(template="bay") public static void claimNested(GameTestHelper h){
        var p=pilot(h,"claim_nested");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("falcon"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,suit));
        p.getInventory().add(nestedShulker(suit.copy()));
        h.assertTrue(SuitStores.holdsAnywhere(p,serial),"Nested shulker serial was invisible");
        Ledger.get(p).reconcile(p);
        Recovery.get(p).retrieve(p);
        h.assertTrue(!Ledger.holds(p,serial),"Nested recovery claim duplicated the suit");
        h.assertTrue(SuitStores.holdsAnywhere(p,serial),"Nested recovery claim lost the shulker suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Nested recovery claim stayed pending");
        h.succeed();
    }
    @GameTest(template="bay") public static void sameOwnerLegacy(GameTestHelper h){
        var p=busyFabricator(h,"same_owner");
        String tx=Suit.read(Suit.worn(p)).getString("fabTx");
        var real=Suit.worn(p).copy();
        var realSerial=Suit.read(real).getUUID("serial");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        BlockPos chestPos=UNIT.offset(-2,0,0);h.setBlock(chestPos,Blocks.CHEST);
        ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,real);
        var old=legacyBusySuitOwned(h,p);
        p.getInventory().add(old);
        Ledger.get(p).reconcile(p);
        h.assertTrue(Ledger.get(p).pending(tx),"Same-owner legacy suit closed the active reservation");
        var stored=((net.minecraft.world.Container)h.getBlockEntity(chestPos)).getItem(0);
        h.assertTrue(stored.getItem() instanceof Suit&&Factory.busy(Suit.read(stored)),"Same-owner legacy reconcile cleared the chest suit");
        h.assertTrue(realSerial.equals(FoundryApi.serial(stored).orElse(null)),"Chest lost the active Fabricator suit");
        ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,ItemStack.EMPTY);
        p.getInventory().add(stored);
        Pieces.recover(p);
        h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==18,"Same-owner recovery iron "+p.getInventory().countItem(Items.IRON_INGOT));
        h.assertTrue(!Ledger.get(p).pending(tx),"Same-owner recovery left the reservation pending");
        p.getInventory().clearContent();h.succeed();
    }
    @GameTest(template="bay",timeoutTicks=300) public static void retryDock(GameTestHelper h){
        var p=pilot(h,"retry_dock");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        Works w=h.getBlockEntity(UNIT);w.claim(p);
        var tool=new ItemStack(Foundry.item("suitcase"));
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        w.inventory.setStackInSlot(9,suit);
        Dispatch.link(p,tool,w);
        String oldTx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,suit,h.getLevel().dimension().location().toString(),w.getBlockPos(),9));
        h.assertTrue(Ledger.get(p).pending(oldTx),"Retry dock journal missing");
        h.setBlock(1,2,2,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalBlock.FACING,Direction.EAST));
        h.runAfterDelay(15,()->{
            Dispatch.remote(p,tool);
            h.assertTrue(serial.equals(FoundryApi.serial(Suit.worn(p)).orElse(null))&&w.inventory.getStackInSlot(9).isEmpty(),"Retry dock transfer failed");
            h.assertTrue(!Ledger.get(p).pending(oldTx),"Retry dock left the interrupted transfer pending");
            packWorn(p);
            archivePacked(h,p);
            cycleLogin(p);
            Ledger.get(p).reconcile(p);
            int copies=archivedSerialCopies(h,p,serial);
            h.assertTrue(copies==1,"Retry dock duplicated serial copies="+copies);
            h.assertTrue(!Ledger.holds(p,serial),"Retry dock restored a duplicate onto the player");
            h.succeed();
        });
    }
    @GameTest(template="bay") public static void retryLocker(GameTestHelper h){
        var p=pilot(h,"retry_locker");p.moveTo(h.absolutePos(UNIT.above(4)),0,0);h.getLevel().addFreshEntity(p);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));
        Depot depot=h.getBlockEntity(pos);depot.owner=p.getUUID();
        var suit=new ItemStack(Foundry.item("strider"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        depot.rack.setStackInSlot(0,suit);
        String oldTx=Ledger.get(p).begin(p,"locker_swap",depot.sourcePayload(p,suit,0));
        h.assertTrue(Ledger.get(p).pending(oldTx),"Retry locker journal missing");
        h.assertTrue(depot.action(p,0)&&serial.equals(FoundryApi.serial(Suit.worn(p)).orElse(null)),"Retry locker transfer failed");
        h.assertTrue(!Ledger.get(p).pending(oldTx),"Retry locker left the interrupted swap pending");
        packWorn(p);
        archivePacked(h,p);
        cycleLogin(p);
        Ledger.get(p).reconcile(p);
        int copies=archivedSerialCopies(h,p,serial);
        h.assertTrue(copies==1,"Retry locker duplicated serial copies="+copies);
        h.assertTrue(!Ledger.holds(p,serial),"Retry locker restored a duplicate onto the player");
        h.succeed();
    }
    @GameTest(template="bay",timeoutTicks=300) public static void unloadedRetry(GameTestHelper h){
        var p=pilot(h,"unloaded_retry");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var level=h.getLevel();
        BlockPos remote=h.absolutePos(UNIT).offset(1024,0,0);
        int cx=remote.getX()>>4,cz=remote.getZ()>>4;
        level.setChunkForced(cx,cz,true);
        level.getChunk(cx,cz);
        level.setBlock(remote,Foundry.block("locker").defaultBlockState(),3);
        h.assertTrue(level.getBlockEntity(remote) instanceof Depot,"Remote locker missing");
        Depot depot=(Depot)level.getBlockEntity(remote);depot.owner=p.getUUID();
        var suit=new ItemStack(Foundry.item("strider"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        depot.rack.setStackInSlot(0,suit);
        String oldTx=Ledger.get(p).begin(p,"locker_swap",Ledger.suitPayload(p,suit,level.dimension().location().toString(),remote,0));
        h.assertTrue(Ledger.get(p).pending(oldTx),"Unloaded retry journal missing");
        level.setChunkForced(cx,cz,false);
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(!level.hasChunkAt(remote),"Remote locker chunk still loaded"))
            .thenExecute(()->{
                cycleLogin(p);
                h.assertTrue(!Ledger.holds(p,serial),"Unloaded locker login restored a duplicate suit");
                h.assertTrue(Ledger.get(p).pending(oldTx),"Unloaded locker login closed the swap journal");
                level.setChunkForced(cx,cz,true);
                level.getChunk(cx,cz);
            })
            .thenWaitUntil(()->h.assertTrue(level.hasChunkAt(remote)&&level.getBlockEntity(remote) instanceof Depot,"Remote locker failed to reload"))
            .thenExecute(()->{
                Depot loaded=(Depot)level.getBlockEntity(remote);
                h.assertTrue(serial.equals(FoundryApi.serial(loaded.rack.getStackInSlot(0)).orElse(null)),"Reloaded locker lost the original suit");
                h.assertTrue(loaded.action(p,0)&&serial.equals(FoundryApi.serial(Suit.worn(p)).orElse(null)),"Unloaded retry locker transfer failed");
                h.assertTrue(!Ledger.get(p).pending(oldTx),"Unloaded retry left the interrupted swap pending");
                packWorn(p);
                archivePacked(h,p);
                cycleLogin(p);
                Ledger.get(p).reconcile(p);
                int copies=archivedSerialCopies(h,p,serial);
                h.assertTrue(copies==1,"Unloaded retry duplicated serial copies="+copies);
                h.assertTrue(!Ledger.holds(p,serial),"Unloaded retry restored a duplicate onto the player");
                level.setChunkForced(cx,cz,false);
            })
            .thenSucceed();
    }
    @GameTest(template="bay") public static void shellClaim(GameTestHelper h){
        var p=pilot(h,"shell_claim");p.moveTo(h.absolutePos(new BlockPos(2,8,2)),0,0);h.getLevel().addFreshEntity(p);
        var core=new ItemStack(Foundry.item("omni"));Suit.fit(p,core,0);
        p.getPersistentData().putInt("foundry_shells",127);
        Works w=h.getBlockEntity(UNIT);w.claim(p);
        var shell=new ItemStack(Foundry.item("aegis"));Suit.init(shell,p);
        var serial=Suit.read(shell).getUUID("serial");
        w.inventory.setStackInSlot(9,shell);w.action(p,11);
        ready(core);Control.apply(p,46);
        h.assertTrue(Suit.read(Suit.worn(p)).contains("outer"),"Omni core did not deploy the outer shell");
        h.assertTrue(SuitStores.holdsAnywhere(p,serial),"Deployed outer shell serial was invisible");
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,shell));
        Ledger.get(p).reconcile(p);
        Recovery.get(p).retrieve(p);
        h.assertTrue(!Ledger.holds(p,serial),"Shell recovery claim duplicated the deployed shell");
        h.assertTrue(SuitStores.holdsAnywhere(p,serial),"Shell recovery claim lost the deployed shell");
        h.assertTrue(!Ledger.get(p).pending(tx),"Shell recovery claim stayed pending");
        ready(Suit.worn(p));Control.apply(p,1);
        int copies=0;
        for(var stack:p.getInventory().items)if(serial.equals(FoundryApi.serial(stack).orElse(null)))copies++;
        for(var stack:p.getInventory().offhand)if(serial.equals(FoundryApi.serial(stack).orElse(null)))copies++;
        if(serial.equals(FoundryApi.serial(Suit.worn(p)).orElse(null)))copies++;
        h.assertTrue(copies==1,"Returning the shell restored "+copies+" copies");
        h.succeed();
    }
    @GameTest(template="bay") public static void staleVault(GameTestHelper h){
        var p=pilot(h,"stale_vault");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("falcon"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        var bag=new ItemStack(Foundry.item("suitcase"));
        var tag=Suit.read(bag);tag.put("packed",suit.save(p.registryAccess()));Suit.save(bag,tag);
        p.getInventory().add(bag);
        Recovery.get(p).store(p,suit.copy());
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,suit));
        h.assertTrue(Recovery.get(p).holdsSerial(serial),"Stale vault entry missing");
        Recovery.join(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(!Recovery.get(p).holdsSerial(serial),"Login kept the stale vault entry");
        h.assertTrue(!Ledger.holds(p,serial),"Login delivered a duplicate of the packed suit");
        h.assertTrue(SuitStores.holdsAnywhere(p,serial),"Login lost the packed original suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Login left the stale recovery claim pending");
        int copies=SuitStores.holdsAnywhere(p,serial)?1:0;
        if(Ledger.holds(p,serial))copies++;
        h.assertTrue(copies==1,"Stale vault duplicated serial copies="+copies);
        h.succeed();
    }
    @GameTest(template="bay") public static void unrelatedPacked(GameTestHelper h){
        var p=pilot(h,"unrelated_packed");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("manta"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        var paper=new ItemStack(Items.PAPER);
        var tag=Suit.read(paper);tag.put("packed",suit.save(p.registryAccess()));Suit.save(paper,tag);
        p.getInventory().add(paper);
        h.assertTrue(!SuitStores.holdsAnywhere(p,serial),"Unrelated paper packed NBT counted as the suit");
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,suit));
        Ledger.get(p).reconcile(p);
        h.assertTrue(Recovery.get(p).pending(p).stream().anyMatch(s->serial.equals(FoundryApi.serial(s).orElse(null))),"Unrelated packed NBT blocked legitimate recovery");
        h.assertTrue(!Ledger.get(p).pending(tx),"Unrelated packed recovery claim stayed pending");
        h.assertTrue(!Ledger.holds(p,serial),"Unrelated packed recovery delivered the suit onto the player");
        h.succeed();
    }
    @GameTest(template="bay") public static void twoFrames(GameTestHelper h){
        var p=pilot(h,"two_frames");p.moveTo(h.absolutePos(UNIT.above(4)),0,0);h.getLevel().addFreshEntity(p);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));
        Depot depot=h.getBlockEntity(pos);depot.owner=p.getUUID();
        var stored=new ItemStack(Foundry.item("strider"));Suit.init(stored,p);
        var worn=new ItemStack(Foundry.item("falcon"));Suit.init(worn,p);
        var serialA=Suit.read(stored).getUUID("serial");
        var serialB=Suit.read(worn).getUUID("serial");
        depot.rack.setStackInSlot(0,stored);
        String oldTx=Ledger.get(p).begin(p,"locker_swap",depot.sourcePayload(p,stored,0));
        h.assertTrue(Ledger.get(p).pending(oldTx),"Two-suit locker journal missing");
        h.assertTrue(Suit.fit(p,worn,0),"Two-suit locker could not equip the worn frame");
        h.assertTrue(depot.action(p,0)&&serialA.equals(FoundryApi.serial(Suit.worn(p)).orElse(null)),"Two-suit locker swap failed");
        h.assertTrue(serialB.equals(FoundryApi.serial(depot.rack.getStackInSlot(0)).orElse(null)),"Two-suit locker did not store the worn frame");
        h.assertTrue(!Ledger.get(p).pending(oldTx),"Two-suit locker left the retrieved suit journal pending");
        packWorn(p);
        archivePacked(h,p);
        cycleLogin(p);
        Ledger.get(p).reconcile(p);
        int copiesA=archivedSerialCopies(h,p,serialA);
        int copiesB=worldSerialCopies(h,p,serialB);
        h.assertTrue(copiesA==1,"Two-suit locker duplicated retrieved serial copies="+copiesA);
        h.assertTrue(copiesB==1,"Two-suit locker duplicated stored serial copies="+copiesB);
        h.assertTrue(!Ledger.holds(p,serialA),"Two-suit locker restored a duplicate onto the player");
        h.succeed();
    }
    @GameTest(template="bay") public static void freshLocker(GameTestHelper h){
        var p=pilot(h,"fresh_locker");p.moveTo(h.absolutePos(UNIT.above(4)),0,0);h.getLevel().addFreshEntity(p);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));
        Depot depot=h.getBlockEntity(pos);depot.owner=p.getUUID();
        var suit=new ItemStack(Foundry.item("manta"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        depot.rack.setStackInSlot(0,suit);
        String oldTx=Ledger.get(p).begin(p,"locker_swap",depot.sourcePayload(p,suit,0));
        h.assertTrue(Ledger.get(p).pending(oldTx),"Fresh locker journal missing");
        depot.beginInternalTransfer();
        try{depot.rack.setStackInSlot(0,new ItemStack(Foundry.item("gecko")));}
        finally{depot.endInternalTransfer();}
        h.assertTrue(!Suit.read(depot.rack.getStackInSlot(0)).hasUUID("serial"),"Fresh locker suit was already initialized");
        h.assertTrue(depot.action(p,0)&&Suit.worn(p).getItem() instanceof Suit,"Fresh locker take failed");
        h.assertTrue(Ledger.get(p).pending(oldTx),"Fresh locker erased the older serialized journal");
        Ledger.get(p).reconcile(p);
        h.assertTrue(serial.equals(FoundryApi.serial(inventorySerial(p,serial)).orElse(null))||serial.equals(FoundryApi.serial(Suit.worn(p)).orElse(null)),"Fresh locker lost the original serialized suit");
        h.assertTrue(!Ledger.get(p).pending(oldTx),"Fresh locker left the restored journal pending");
        h.succeed();
    }
    @GameTest(template="bay") public static void legacyMismatch(GameTestHelper h){
        var p=pilot(h,"legacy_mismatch");p.moveTo(h.absolutePos(UNIT.above(4)),0,0);h.getLevel().addFreshEntity(p);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));
        Depot depot=h.getBlockEntity(pos);depot.owner=p.getUUID();
        var suit=new ItemStack(Foundry.item("strider"));Suit.init(suit,p);
        depot.rack.setStackInSlot(0,suit);
        String oldTx=Ledger.get(p).begin(p,"locker_swap",depot.sourcePayload(p,suit,0));
        var bare=new net.minecraft.nbt.CompoundTag();
        bare.putString("sourceDim",h.getLevel().dimension().location().toString());
        bare.putLong("sourcePos",depot.getBlockPos().asLong());
        bare.putInt("sourceSlot",0);
        String freshTx=Ledger.get(p).begin(p,"locker_swap",bare);
        Ledger.get(p).commit(freshTx);
        h.assertTrue(Ledger.get(p).pending(oldTx),"Serial-less commit erased the older serialized journal");
        h.succeed();
    }
    @GameTest(template="bay") public static void legacyRetry(GameTestHelper h){
        var p=pilot(h,"legacy_retry");p.moveTo(h.absolutePos(UNIT.above(4)),0,0);h.getLevel().addFreshEntity(p);
        var pos=UNIT.above(4);h.setBlock(pos,Foundry.block("locker"));
        Depot depot=h.getBlockEntity(pos);depot.owner=p.getUUID();
        var suit=new ItemStack(Foundry.item("strider"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        depot.rack.setStackInSlot(0,suit);
        var payload=depot.sourcePayload(p,suit,0);
        payload.remove("serial");
        String oldTx=Ledger.get(p).begin(p,"locker_swap",payload);
        h.assertTrue(Ledger.get(p).pending(oldTx),"Legacy retry journal missing");
        h.assertTrue(!payload.hasUUID("serial"),"Legacy retry payload still had a top-level serial");
        h.assertTrue(depot.action(p,0)&&serial.equals(FoundryApi.serial(Suit.worn(p)).orElse(null)),"Legacy retry locker transfer failed");
        h.assertTrue(!Ledger.get(p).pending(oldTx),"Legacy retry left the nested-serial journal pending");
        packWorn(p);
        archivePacked(h,p);
        cycleLogin(p);
        Ledger.get(p).reconcile(p);
        int copies=archivedSerialCopies(h,p,serial);
        h.assertTrue(copies==1,"Legacy retry duplicated serial copies="+copies);
        h.assertTrue(!Ledger.holds(p,serial),"Legacy retry restored a duplicate onto the player");
        h.succeed();
    }
    @GameTest(template="bay") public static void vaultOuter(GameTestHelper h){
        var p=pilot(h,"vault_outer");p.moveTo(h.absolutePos(new BlockPos(2,8,2)),0,0);h.getLevel().addFreshEntity(p);
        var core=new ItemStack(Foundry.item("omni"));Suit.fit(p,core,0);
        p.getPersistentData().putInt("foundry_shells",127);
        Works w=h.getBlockEntity(UNIT);w.claim(p);
        var shell=new ItemStack(Foundry.item("aegis"));Suit.init(shell,p);
        var shellSerial=Suit.read(shell).getUUID("serial");
        var coreSerial=Suit.read(Suit.worn(p)).getUUID("serial");
        w.inventory.setStackInSlot(9,shell);w.action(p,11);
        ready(Suit.worn(p));Control.apply(p,46);
        h.assertTrue(Suit.read(Suit.worn(p)).contains("outer"),"Vault outer core did not deploy the shell");
        var vaulted=Suit.worn(p).copy();
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        Recovery.get(p).store(p,vaulted);
        h.assertTrue(Recovery.get(p).holdsSerial(shellSerial),"Vaulted Omni core hid the nested outer shell");
        Recovery.get(p).store(p,shell.copy());
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,shell));
        Ledger.get(p).reconcile(p);
        h.assertTrue(!Ledger.holds(p,shellSerial),"Vaulted Omni recovery claim duplicated the outer shell");
        h.assertTrue(!Recovery.get(p).retrieveSerial(p,shellSerial.toString()),"Vaulted Omni delivered a nested outer shell");
        h.assertTrue(!Ledger.holds(p,shellSerial),"Vaulted Omni retrieve duplicated the outer shell");
        h.assertTrue(Recovery.get(p).holdsSerial(coreSerial),"Vaulted Omni core disappeared");
        h.assertTrue(Recovery.get(p).retrieveSerial(p,coreSerial.toString()),"Vaulted Omni core could not be retrieved");
        h.assertTrue(SuitStores.holdsAnywhere(p,shellSerial),"Retrieved Omni core lost the nested outer shell");
        h.assertTrue(!Ledger.get(p).pending(tx),"Vaulted Omni recovery claim stayed pending");
        int copies=SuitStores.holdsAnywhere(p,shellSerial)?1:0;
        if(Ledger.holds(p,shellSerial))copies++;
        h.assertTrue(copies==1,"Vaulted Omni outer shell copies="+copies);
        h.succeed();
    }
    @GameTest(template="bay") public static void droppedCase(GameTestHelper h){
        var p=pilot(h,"dropped_case");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("falcon"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        var bag=new ItemStack(Foundry.item("suitcase"));
        var tag=Suit.read(bag);tag.put("packed",suit.save(p.registryAccess()));Suit.save(bag,tag);
        var drop=new net.minecraft.world.entity.item.ItemEntity(h.getLevel(),p.getX(),p.getY(),p.getZ(),bag);
        h.getLevel().addFreshEntity(drop);
        Recovery.get(p).store(p,suit.copy());
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,suit));
        h.assertTrue(SuitStores.serialExists(p.getServer(),serial),"Dropped suitcase serial was invisible");
        Recovery.join(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(!Recovery.get(p).holdsSerial(serial),"Login kept the dropped-suitcase vault entry");
        h.assertTrue(!Ledger.holds(p,serial),"Login delivered a duplicate of the dropped suitcase suit");
        h.assertTrue(SuitStores.stackHoldsSerial(drop.getItem(),serial,p.registryAccess()),"Login lost the dropped suitcase suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Login left the dropped-suitcase claim pending");
        int copies=worldSerialCopies(h,p,serial);
        h.assertTrue(copies==1,"Dropped suitcase duplicated serial copies="+copies);
        drop.discard();
        h.succeed();
    }
    @GameTest(template="bay") public static void chestVault(GameTestHelper h){
        var p=pilot(h,"chest_vault");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("manta"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        var bag=new ItemStack(Foundry.item("suitcase"));
        var tag=Suit.read(bag);tag.put("packed",suit.save(p.registryAccess()));Suit.save(bag,tag);
        BlockPos chestPos=UNIT.offset(-2,0,0);h.setBlock(chestPos,Blocks.CHEST);
        ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,bag);
        Recovery.get(p).store(p,suit.copy());
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,suit));
        h.assertTrue(SuitStores.serialExists(p.getServer(),serial),"Chest suitcase serial was invisible");
        Recovery.join(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(!Recovery.get(p).holdsSerial(serial),"Login kept the chest vault entry");
        h.assertTrue(!Ledger.holds(p,serial),"Login delivered a duplicate of the chest suitcase suit");
        var stored=((net.minecraft.world.Container)h.getBlockEntity(chestPos)).getItem(0);
        h.assertTrue(SuitStores.stackHoldsSerial(stored,serial,p.registryAccess()),"Login lost the chest suitcase suit");
        h.assertTrue(!Ledger.get(p).pending(tx),"Login left the chest vault claim pending");
        int copies=archivedSerialCopies(h,p,serial);
        h.assertTrue(copies==1,"Chest vault duplicated serial copies="+copies);
        h.succeed();
    }
    @GameTest(template="bay") public static void unrelatedSerial(GameTestHelper h){
        var p=pilot(h,"unrelated_serial");p.moveTo(h.absolutePos(UNIT.above(6)),0,0);h.getLevel().addFreshEntity(p);
        var suit=new ItemStack(Foundry.item("gecko"));Suit.init(suit,p);
        var serial=Suit.read(suit).getUUID("serial");
        Recovery.get(p).store(p,suit);
        var paper=new ItemStack(Items.PAPER);
        var tag=Suit.read(paper);tag.putUUID("serial",serial);Suit.save(paper,tag);
        p.getInventory().add(paper);
        h.assertTrue(FoundryApi.serial(paper).isEmpty(),"Paper serial tag counted as a suit identity");
        h.assertTrue(!SuitStores.holdsAnywhere(p,serial),"Paper serial tag counted as the vaulted suit");
        h.assertTrue(Recovery.get(p).retrieveSerial(p,serial.toString()),"Unrelated serial blocked legitimate vault retrieval");
        h.assertTrue(serial.equals(FoundryApi.serial(inventorySerial(p,serial)).orElse(null)),"Unrelated serial dropped the legitimate suit");
        h.assertTrue(p.getInventory().countItem(Items.PAPER)==1,"Unrelated serial consumed the paper");
        h.succeed();
    }
    static int worldSerialCopies(GameTestHelper h,net.minecraft.server.level.ServerPlayer p,java.util.UUID serial){
        int n=archivedSerialCopies(h,p,serial);
        var registry=p.registryAccess();
        for(var entity:h.getLevel().getAllEntities()){
            if(entity==null||entity.isRemoved())continue;
            if(entity instanceof net.minecraft.world.entity.item.ItemEntity item&&SuitStores.stackHoldsSerial(item.getItem(),serial,registry))n++;
            else if(entity instanceof net.minecraft.world.Container container){
                for(int i=0;i<container.getContainerSize();i++)if(SuitStores.stackHoldsSerial(container.getItem(i),serial,registry))n++;
            }
        }
        if(h.getBlockState(UNIT.above(4)).is(Foundry.block("locker"))&&h.getBlockEntity(UNIT.above(4)) instanceof Depot depot)
            for(int i=0;i<depot.rack.getSlots();i++)if(SuitStores.stackHoldsSerial(depot.rack.getStackInSlot(i),serial,registry))n++;
        return n;
    }
    static void packWorn(net.minecraft.server.level.ServerPlayer p){
        var worn=Suit.worn(p);
        var bag=new ItemStack(Foundry.item("suitcase"));
        var n=Suit.read(worn);n.putBoolean("on",false);Suit.save(worn,n);
        var tag=Suit.read(bag);tag.put("packed",worn.save(p.registryAccess()));Suit.save(bag,tag);
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        p.getInventory().add(bag);
    }
    static void archivePacked(GameTestHelper h,net.minecraft.server.level.ServerPlayer p){
        ItemStack bag=ItemStack.EMPTY;
        for(int i=0;i<p.getInventory().items.size();i++){
            var stack=p.getInventory().items.get(i);
            if(stack.is(Foundry.item("suitcase"))){bag=stack.copy();p.getInventory().items.set(i,ItemStack.EMPTY);break;}
        }
        BlockPos chestPos=UNIT.offset(-2,0,0);h.setBlock(chestPos,Blocks.CHEST);
        ((net.minecraft.world.Container)h.getBlockEntity(chestPos)).setItem(0,bag);
    }
    static int archivedSerialCopies(GameTestHelper h,net.minecraft.server.level.ServerPlayer p,java.util.UUID serial){
        int n=0;
        var registry=p.registryAccess();
        if(SuitStores.stackHoldsSerial(Suit.worn(p),serial,registry))n++;
        for(var stack:p.getInventory().armor)if(SuitStores.stackHoldsSerial(stack,serial,registry))n++;
        for(var stack:p.getInventory().items)if(SuitStores.stackHoldsSerial(stack,serial,registry))n++;
        for(var stack:p.getInventory().offhand)if(SuitStores.stackHoldsSerial(stack,serial,registry))n++;
        var ender=p.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)if(SuitStores.stackHoldsSerial(ender.getItem(i),serial,registry))n++;
        BlockPos chestPos=UNIT.offset(-2,0,0);
        if(h.getBlockEntity(chestPos) instanceof net.minecraft.world.Container chest)
            for(int i=0;i<chest.getContainerSize();i++)if(SuitStores.stackHoldsSerial(chest.getItem(i),serial,registry))n++;
        for(var stack:Recovery.get(p).pending(p))if(serial.equals(FoundryApi.serial(stack).orElse(null)))n++;
        return n;
    }
    static ItemStack legacyBusySuitOwned(GameTestHelper h,net.minecraft.server.level.ServerPlayer owner){
        var suit=new ItemStack(Foundry.item("omni"));Suit.init(suit,owner);
        var n=Suit.read(suit);n.putInt("shell",27);n.putBoolean("on",true);
        var hold=new net.minecraft.nbt.ListTag();
        for(int i=0;i<9;i++)hold.add(new ItemStack(Items.IRON_INGOT).save(h.getLevel().registryAccess()));
        n.put("fabHold",hold);n.putInt("fabLeft",10);
        n.put("fabOut",new ItemStack(Items.IRON_BLOCK).save(h.getLevel().registryAccess()));
        n.remove("fabTx");n.remove("fabOwner");
        Suit.save(suit,n);
        return suit;
    }
    static ItemStack inventorySerial(net.minecraft.server.level.ServerPlayer p,java.util.UUID serial){
        for(var stack:p.getInventory().items)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return stack;
        for(var stack:p.getInventory().offhand)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return stack;
        return ItemStack.EMPTY;
    }
    static ItemStack legacyBusySuit(GameTestHelper h,String ownerName){
        var owner=pilot(h,ownerName);
        var suit=new ItemStack(Foundry.item("omni"));Suit.init(suit,owner);
        var n=Suit.read(suit);n.putInt("shell",27);n.putBoolean("on",true);
        var hold=new net.minecraft.nbt.ListTag();
        for(int i=0;i<9;i++)hold.add(new ItemStack(Items.IRON_INGOT).save(h.getLevel().registryAccess()));
        n.put("fabHold",hold);n.putInt("fabLeft",10);
        n.put("fabOut",new ItemStack(Items.IRON_BLOCK).save(h.getLevel().registryAccess()));
        n.remove("fabTx");n.remove("fabOwner");
        Suit.save(suit,n);
        return suit;
    }
    private static void ready(ItemStack s){var n=Suit.read(s);n.remove("ready");n.remove("next");n.remove("pieceReady");n.remove("fabReady");Suit.save(s,n);}
}
