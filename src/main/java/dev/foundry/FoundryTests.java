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
        var p=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"test_pilot"));p.getPersistentData().putInt("foundry_forms",Catalog.ALL);var pos=h.absolutePos(new BlockPos(2,8,2));p.moveTo(pos,0,0);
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
    private static void ready(ItemStack s){var n=Suit.read(s);n.remove("ready");n.remove("next");Suit.save(s,n);}
}
