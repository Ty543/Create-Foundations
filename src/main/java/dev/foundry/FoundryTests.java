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
    private static void ready(ItemStack s){var n=Suit.read(s);n.remove("ready");n.remove("next");Suit.save(s,n);}
}
