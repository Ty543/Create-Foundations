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
    private static void ready(ItemStack s){var n=Suit.read(s);n.remove("ready");n.remove("next");Suit.save(s,n);}
}
