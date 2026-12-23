package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Loaded suit-storing block entities used to prevent duplicate restores. */
final class SuitStores {
    enum SourceState { FOUND, ABSENT, UNLOADED }
    static final Set<Works> WORKS=ConcurrentHashMap.newKeySet();
    static final Set<Depot> DEPOTS=ConcurrentHashMap.newKeySet();
    static void track(Works works){
        if(works==null||works.getLevel()==null||works.getLevel().isClientSide)return;
        WORKS.add(works);
    }
    static void track(Depot depot){
        if(depot==null||depot.getLevel()==null||depot.getLevel().isClientSide)return;
        DEPOTS.add(depot);
    }
    static void untrack(Works works){if(works!=null)WORKS.remove(works);}
    static void untrack(Depot depot){if(depot!=null)DEPOTS.remove(depot);}
    static boolean serialExists(MinecraftServer server,UUID serial){
        if(server==null||serial==null)return false;
        var seen=new HashSet<UUID>();
        var registry=server.registryAccess();
        for(var player:server.getPlayerList().getPlayers()){
            seen.add(player.getUUID());
            if(holdsAnywhere(player,serial))return true;
        }
        for(var level:server.getAllLevels()){
            for(var player:level.players()){
                if(player instanceof ServerPlayer sp&&seen.add(sp.getUUID())&&holdsAnywhere(sp,serial))return true;
                if(nearbyStandHolds(level,player.getBoundingBox().inflate(48),serial))return true;
            }
        }
        WORKS.removeIf(works->works==null||works.isRemoved()||works.getLevel()==null);
        DEPOTS.removeIf(depot->depot==null||depot.isRemoved()||depot.getLevel()==null);
        for(var works:WORKS){
            if(works.getLevel().isClientSide)continue;
            if(handlerHolds(works.inventory,serial,registryOf(works.getLevel(),registry)))return true;
        }
        for(var depot:DEPOTS){
            if(depot.getLevel().isClientSide)continue;
            var depotRegistry=registryOf(depot.getLevel(),registry);
            if(handlerHolds(depot.rack,serial,depotRegistry))return true;
            var stand=depot.display();
            if(stand!=null&&serial.equals(FoundryApi.serial(Suit.worn(stand)).orElse(null)))return true;
        }
        return false;
    }
    static boolean sourceHolds(MinecraftServer server,String dim,long pos,int slot,UUID serial){
        return sourceState(server,dim,pos,slot,serial)==SourceState.FOUND;
    }
    static SourceState sourceState(MinecraftServer server,String dim,long pos,int slot,UUID serial){
        if(server==null||serial==null||dim==null||dim.isEmpty())return SourceState.ABSENT;
        ResourceLocation id=ResourceLocation.tryParse(dim);
        if(id==null)return SourceState.ABSENT;
        ServerLevel level=server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,id));
        BlockPos block=BlockPos.of(pos);
        if(level==null||!level.hasChunkAt(block))return SourceState.UNLOADED;
        BlockEntity be=level.getBlockEntity(block);
        var registry=level.registryAccess();
        if(be instanceof Works works){
            if(slot>=0&&slot<works.inventory.getSlots())
                return serial.equals(FoundryApi.serial(works.inventory.getStackInSlot(slot)).orElse(null))?SourceState.FOUND:SourceState.ABSENT;
            return handlerHolds(works.inventory,serial,registry)?SourceState.FOUND:SourceState.ABSENT;
        }
        if(be instanceof Depot depot){
            if(slot>=0&&slot<depot.rack.getSlots()&&serial.equals(FoundryApi.serial(depot.rack.getStackInSlot(slot)).orElse(null)))return SourceState.FOUND;
            var stand=depot.display();
            if(stand!=null&&serial.equals(FoundryApi.serial(Suit.worn(stand)).orElse(null)))return SourceState.FOUND;
            return SourceState.ABSENT;
        }
        return nearbyStandHolds(level,new AABB(block).inflate(2),serial)?SourceState.FOUND:SourceState.ABSENT;
    }
    static boolean nearbyStandHolds(ServerLevel level,AABB bounds,UUID serial){
        if(level==null||bounds==null)return false;
        for(var stand:level.getEntitiesOfClass(ArmorStand.class,bounds,a->a.isAlive()&&a.getTags().contains("foundry_stand")))
            if(serial.equals(FoundryApi.serial(Suit.worn(stand)).orElse(null)))return true;
        return false;
    }
    static boolean nearbyStandHasTx(ServerLevel level,AABB bounds,String txId){
        if(level==null||bounds==null)return false;
        for(var stand:level.getEntitiesOfClass(ArmorStand.class,bounds,a->a.isAlive()&&a.getTags().contains("foundry_stand")))
            if(stackHasTx(Suit.worn(stand),txId,level.registryAccess()))return true;
        return false;
    }
    static boolean busyTxExists(MinecraftServer server,String txId){return txExists(server,txId);}
    static boolean txExists(MinecraftServer server,String txId){
        if(server==null||txId==null||txId.isEmpty())return false;
        var seen=new HashSet<UUID>();
        var registry=server.registryAccess();
        for(var player:server.getPlayerList().getPlayers()){
            seen.add(player.getUUID());
            if(playerHasTx(player,txId))return true;
        }
        for(var level:server.getAllLevels()){
            for(var player:level.players()){
                if(player instanceof ServerPlayer sp&&seen.add(sp.getUUID())&&playerHasTx(sp,txId))return true;
                if(nearbyStandHasTx(level,player.getBoundingBox().inflate(48),txId))return true;
            }
        }
        WORKS.removeIf(works->works==null||works.isRemoved()||works.getLevel()==null);
        DEPOTS.removeIf(depot->depot==null||depot.isRemoved()||depot.getLevel()==null);
        for(var works:WORKS){
            if(handlerHasTx(works.inventory,txId,registryOf(works.getLevel(),registry)))return true;
        }
        for(var depot:DEPOTS){
            var depotRegistry=registryOf(depot.getLevel(),registry);
            if(handlerHasTx(depot.rack,txId,depotRegistry))return true;
            var stand=depot.display();
            if(stand!=null&&stackHasTx(Suit.worn(stand),txId,depotRegistry))return true;
        }
        return false;
    }
    static boolean holdsAnywhere(ServerPlayer player,UUID serial){
        if(player==null||serial==null)return false;
        var registry=player.registryAccess();
        if(Ledger.holds(player,serial))return true;
        if(stackHoldsSerial(Suit.worn(player),serial,registry))return true;
        for(var stack:player.getInventory().armor)if(nestedHoldsSerial(stack,serial,registry))return true;
        for(var stack:player.getInventory().items)if(nestedHoldsSerial(stack,serial,registry))return true;
        for(var stack:player.getInventory().offhand)if(nestedHoldsSerial(stack,serial,registry))return true;
        var ender=player.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)if(nestedHoldsSerial(ender.getItem(i),serial,registry))return true;
        return false;
    }
    static boolean playerHasTx(ServerPlayer player,String txId){
        if(player==null)return false;
        var registry=player.registryAccess();
        if(stackHasTx(Suit.worn(player),txId,registry))return true;
        for(var stack:player.getInventory().armor)if(stackHasTx(stack,txId,registry))return true;
        for(var stack:player.getInventory().items)if(stackHasTx(stack,txId,registry))return true;
        for(var stack:player.getInventory().offhand)if(stackHasTx(stack,txId,registry))return true;
        var ender=player.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)if(stackHasTx(ender.getItem(i),txId,registry))return true;
        return false;
    }
    static boolean stackHoldsSerial(ItemStack stack,UUID serial){
        return stackHoldsSerial(stack,serial,null);
    }
    static boolean stackHoldsSerial(ItemStack stack,UUID serial,HolderLookup.Provider registry){
        if(stack==null||stack.isEmpty()||serial==null)return false;
        if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        return nestedHoldsSerial(stack,serial,registry);
    }
    static boolean nestedHoldsSerial(ItemStack stack,UUID serial){
        return nestedHoldsSerial(stack,serial,null);
    }
    static boolean nestedHoldsSerial(ItemStack stack,UUID serial,HolderLookup.Provider registry){
        if(stack==null||stack.isEmpty()||serial==null)return false;
        ItemContainerContents container=stack.get(DataComponents.CONTAINER);
        if(container!=null){
            for(var inner:container.nonEmptyItems())if(stackHoldsSerial(inner,serial,registry))return true;
        }
        BundleContents bundle=stack.get(DataComponents.BUNDLE_CONTENTS);
        if(bundle!=null){
            for(var inner:bundle.items())if(stackHoldsSerial(inner,serial,registry))return true;
        }
        var packed=packedSuit(stack,registry);
        if(!packed.isEmpty()&&stackHoldsSerial(packed,serial,registry))return true;
        var outer=omniOuter(stack,registry);
        return !outer.isEmpty()&&stackHoldsSerial(outer,serial,registry);
    }
    static boolean stackHasTx(ItemStack stack,String txId){
        return stackHasTx(stack,txId,null);
    }
    static boolean stackHasTx(ItemStack stack,String txId,HolderLookup.Provider registry){
        if(stack==null||stack.isEmpty()||txId==null||txId.isEmpty())return false;
        if(stack.getItem() instanceof Suit){
            var n=Suit.read(stack);
            if((Factory.busy(n)||n.contains("fabHold")||n.contains("fabTx"))&&txId.equals(n.getString("fabTx")))return true;
        }
        ItemContainerContents container=stack.get(DataComponents.CONTAINER);
        if(container!=null){
            for(var inner:container.nonEmptyItems())if(stackHasTx(inner,txId,registry))return true;
        }
        BundleContents bundle=stack.get(DataComponents.BUNDLE_CONTENTS);
        if(bundle!=null){
            for(var inner:bundle.items())if(stackHasTx(inner,txId,registry))return true;
        }
        var packed=packedSuit(stack,registry);
        if(!packed.isEmpty()&&stackHasTx(packed,txId,registry))return true;
        var outer=omniOuter(stack,registry);
        return !outer.isEmpty()&&stackHasTx(outer,txId,registry);
    }
    static ItemStack packedSuit(ItemStack stack,HolderLookup.Provider registry){
        if(stack==null||stack.isEmpty()||registry==null)return ItemStack.EMPTY;
        if(!stack.is(Foundry.item("suitcase")))return ItemStack.EMPTY;
        var packed=Suit.read(stack).getCompound("packed");
        if(packed.isEmpty())return ItemStack.EMPTY;
        var decoded=ItemStack.parseOptional(registry,packed);
        if(decoded.isEmpty()||!(decoded.getItem() instanceof Suit))return ItemStack.EMPTY;
        return decoded;
    }
    static ItemStack omniOuter(ItemStack stack,HolderLookup.Provider registry){
        if(stack==null||stack.isEmpty()||registry==null)return ItemStack.EMPTY;
        if(!stack.is(Foundry.item("omni")))return ItemStack.EMPTY;
        var outer=Suit.read(stack).getCompound("outer");
        if(outer.isEmpty())return ItemStack.EMPTY;
        var decoded=ItemStack.parseOptional(registry,outer);
        if(decoded.isEmpty()||!(decoded.getItem() instanceof Suit))return ItemStack.EMPTY;
        return decoded;
    }
    static boolean handlerHolds(net.neoforged.neoforge.items.ItemStackHandler handler,UUID serial){
        return handlerHolds(handler,serial,null);
    }
    static boolean handlerHolds(net.neoforged.neoforge.items.ItemStackHandler handler,UUID serial,HolderLookup.Provider registry){
        if(handler==null)return false;
        for(int i=0;i<handler.getSlots();i++)if(stackHoldsSerial(handler.getStackInSlot(i),serial,registry))return true;
        return false;
    }
    static boolean handlerHasTx(net.neoforged.neoforge.items.ItemStackHandler handler,String txId){
        return handlerHasTx(handler,txId,null);
    }
    static boolean handlerHasTx(net.neoforged.neoforge.items.ItemStackHandler handler,String txId,HolderLookup.Provider registry){
        if(handler==null)return false;
        for(int i=0;i<handler.getSlots();i++)if(stackHasTx(handler.getStackInSlot(i),txId,registry))return true;
        return false;
    }
    static HolderLookup.Provider registryOf(net.minecraft.world.level.Level level,HolderLookup.Provider fallback){
        return level==null?fallback:level.registryAccess();
    }
}
