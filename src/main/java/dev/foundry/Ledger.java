package dev.foundry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Crash-safe SavedData journal for critical suit and item transitions. */
public final class Ledger extends SavedData {
    static final String NAME="foundry_ledger";
    private final CompoundTag journal;
    private Ledger(){this(new CompoundTag());}
    private Ledger(CompoundTag tag){journal=tag.contains("tx")?tag.getCompound("tx"):tag;}
    static Ledger get(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Ledger::new,(tag,r)->new Ledger(tag)),NAME);
    }
    static Ledger get(ServerPlayer player){return get(player.getServer());}
    @Override public CompoundTag save(CompoundTag out,HolderLookup.Provider registry){
        out.put("tx",journal);return out;
    }
    String begin(ServerPlayer player,String kind,CompoundTag payload){
        String id=UUID.randomUUID().toString();
        var tx=new CompoundTag();
        tx.putString("id",id);tx.putString("kind",kind);tx.putString("state","pending");
        tx.putUUID("player",player.getUUID());
        tx.putLong("time",player.serverLevel().getGameTime());
        tx.put("payload",payload==null?new CompoundTag():payload);
        journal.put(id,tx);setDirty();
        flush(player.getServer());
        return id;
    }
    void commit(String id){
        if(id!=null&&journal.contains(id))supersedeTransfers(journal.getCompound(id));
        mark(id,"committed");
    }
    void rollback(String id){mark(id,"rollback");}
    void mark(String id,String state){
        if(id==null||!journal.contains(id))return;
        var tx=journal.getCompound(id);tx.putString("state",state);journal.put(id,tx);setDirty();
        if(!"pending".equals(state))journal.remove(id);
        flush(serverOf(tx));
    }
    static boolean transferKind(String kind){
        return "suit_transfer".equals(kind)||"hangar_transfer".equals(kind)||"locker_swap".equals(kind)||"maintenance_swap".equals(kind);
    }
    void supersedeTransfers(CompoundTag committed){
        if(committed==null||!transferKind(committed.getString("kind")))return;
        var payload=committed.getCompound("payload");
        String committedId=committed.getString("id");
        var registry=registry();
        var committedSerials=payloadSerials(payload,registry);
        boolean changed=false;
        for(String otherId:List.copyOf(journal.getAllKeys())){
            if(otherId.equals(committedId))continue;
            var tx=journal.getCompound(otherId);
            if(!"pending".equals(tx.getString("state"))||!transferKind(tx.getString("kind")))continue;
            var other=tx.getCompound("payload");
            if(!transferMatch(payload,committedSerials,other,payloadSerials(other,registry)))continue;
            journal.remove(otherId);changed=true;
        }
        if(changed)setDirty();
    }
    static boolean transferMatch(CompoundTag incoming,java.util.Set<UUID> incomingSerials,CompoundTag pending,java.util.Set<UUID> pendingSerials){
        if(incomingSerials!=null&&!incomingSerials.isEmpty()){
            if(pendingSerials==null||pendingSerials.isEmpty())return false;
            for(UUID serial:incomingSerials)if(pendingSerials.contains(serial))return true;
            return false;
        }
        if(pendingSerials!=null&&!pendingSerials.isEmpty())return false;
        return incoming!=null&&pending!=null&&incoming.contains("sourceDim")&&incoming.contains("sourcePos")
            &&pending.contains("sourceDim")&&incoming.getString("sourceDim").equals(pending.getString("sourceDim"))
            &&pending.getLong("sourcePos")==incoming.getLong("sourcePos")
            &&(!incoming.contains("sourceSlot")||!pending.contains("sourceSlot")||pending.getInt("sourceSlot")==incoming.getInt("sourceSlot"));
    }
    static java.util.Set<UUID> payloadSerials(CompoundTag payload,HolderLookup.Provider registry){
        var serials=new java.util.LinkedHashSet<UUID>();
        UUID serial=payloadSerial(payload,registry);
        if(serial!=null)serials.add(serial);
        if(payload!=null&&payload.hasUUID("secondarySerial"))serials.add(payload.getUUID("secondarySerial"));
        return serials;
    }
    static UUID payloadSerial(CompoundTag payload,HolderLookup.Provider registry){
        if(payload==null)return null;
        if(payload.hasUUID("serial"))return payload.getUUID("serial");
        if(registry==null)return null;
        UUID nested=serialFromSavedStack(payload,"suit",registry);
        return nested!=null?nested:serialFromSavedStack(payload,"stack",registry);
    }
    static UUID serialFromSavedStack(CompoundTag payload,String key,HolderLookup.Provider registry){
        if(payload==null||registry==null||key==null||!payload.contains(key))return null;
        var stack=ItemStack.parseOptional(registry,payload.getCompound(key));
        return FoundryApi.serial(stack).orElse(null);
    }
    static HolderLookup.Provider registry(){
        try{
            var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            return server==null?null:server.registryAccess();
        }catch(Throwable e){
            Foundry.LOG.error("Failed to resolve registry for Foundry ledger serials",e);
            return null;
        }
    }
    void markActive(String id){
        if(id==null||!journal.contains(id))return;
        var tx=journal.getCompound(id);tx.putBoolean("active",true);journal.put(id,tx);setDirty();
        flush(serverOf(tx));
    }
    void cancelSourceTransfer(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos pos,int slot,UUID serial){
        if(level==null||pos==null)return;
        String dim=level.dimension().location().toString();
        long packed=pos.asLong();
        boolean changed=false;
        for(String id:List.copyOf(journal.getAllKeys())){
            var tx=journal.getCompound(id);
            if(!"pending".equals(tx.getString("state")))continue;
            String kind=tx.getString("kind");
            if(!"suit_transfer".equals(kind)&&!"hangar_transfer".equals(kind)&&!"locker_swap".equals(kind)&&!"maintenance_swap".equals(kind))continue;
            var payload=tx.getCompound("payload");
            var pendingSerials=payloadSerials(payload,level.registryAccess());
            boolean match;
            if(serial!=null)match=pendingSerials.contains(serial);
            else if(!pendingSerials.isEmpty())match=false;
            else match=payload.contains("sourceDim")&&dim.equals(payload.getString("sourceDim"))
                &&payload.contains("sourcePos")&&payload.getLong("sourcePos")==packed
                &&(!payload.contains("sourceSlot")||payload.getInt("sourceSlot")==slot||slot<0);
            if(!match)continue;
            journal.remove(id);changed=true;
        }
        if(changed){setDirty();flush(level.getServer());}
    }
    void flush(MinecraftServer server){
        try{
            if(server==null)return;
            var level=server.overworld();
            if(level==null)return;
            var storage=level.getDataStorage();
            if(storage!=null)storage.save();
        }catch(Throwable e){
            Foundry.LOG.error("Failed to flush Foundry ledger SavedData",e);
        }
    }
    MinecraftServer serverOf(CompoundTag tx){
        try{
            if(tx==null||!tx.hasUUID("player"))return null;
            var found=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            return found;
        }catch(Throwable e){
            Foundry.LOG.error("Failed to resolve server for Foundry ledger flush",e);
            return null;
        }
    }
    boolean pending(String id){return id!=null&&journal.contains(id)&&"pending".equals(journal.getCompound(id).getString("state"));}
    List<CompoundTag> pendingFor(UUID player){
        var out=new ArrayList<CompoundTag>();
        for(String id:List.copyOf(journal.getAllKeys())){
            var tx=journal.getCompound(id);
            if("pending".equals(tx.getString("state"))&&tx.hasUUID("player")&&tx.getUUID("player").equals(player))out.add(tx);
        }
        return out;
    }
    int reconcile(ServerPlayer player){
        int n=0;
        for(var tx:pendingFor(player.getUUID())){apply(player,tx);n++;}
        return n;
    }
    void reconcileAll(MinecraftServer server){
        for(var player:server.getPlayerList().getPlayers())reconcile(player);
        for(String id:List.copyOf(journal.getAllKeys())){
            var tx=journal.getCompound(id);
            if(!"pending".equals(tx.getString("state")))journal.remove(id);
        }
        setDirty();
    }
    void apply(ServerPlayer player,CompoundTag tx){
        String kind=tx.getString("kind");
        var payload=tx.getCompound("payload");
        boolean keep=false;
        switch(kind){
            case "recovery_claim" -> restoreRecovery(player,payload);
            case "factory_reserve" -> keep=!restoreFactory(player,tx.getString("id"),tx);
            case "piece_detach" -> Pieces.recover(player);
            case "hangar_transfer","locker_swap","suit_transfer","maintenance_swap" -> keep=restoreSuit(player,payload);
            default -> {}
        }
        if(keep)return;
        journal.remove(tx.getString("id"));setDirty();
        flush(player.getServer());
    }
    void restoreRecovery(ServerPlayer player,CompoundTag payload){
        var stack=ItemStack.parseOptional(player.registryAccess(),payload.getCompound("stack"));
        if(stack.isEmpty()||!Suit.read(stack).hasUUID("serial"))return;
        UUID serial=Suit.read(stack).getUUID("serial");
        if(serialExists(player,serial,payload))return;
        Recovery.get(player).store(player,stack);
    }
    boolean restoreFactory(ServerPlayer player,String txId,CompoundTag tx){
        var payload=tx==null?new CompoundTag():tx.getCompound("payload");
        boolean active=tx!=null&&tx.getBoolean("active");
        if(restoreFactoryPass(player,payload,txId,false))return true;
        boolean keyed=active||payload.hasUUID("suitSerial");
        if(!keyed&&restoreFactoryPass(player,payload,txId,true))return true;
        // Keep the reservation if a matching busy suit still exists outside this player's inventory.
        if(txId!=null&&!txId.isEmpty()&&SuitStores.txExists(player.getServer(),txId))return false;
        // Active jobs stay pending when the suit is stored outside scanned containers.
        if(active)return false;
        // Suit NBT was already cleared after a prior refund, or the reservation was never consumed.
        return true;
    }
    boolean restoreFactoryPass(ServerPlayer player,CompoundTag payload,String txId,boolean legacy){
        if(restoreFactorySlot(player,Suit.worn(player),payload,txId,legacy))return true;
        for(var stack:player.getInventory().armor)if(restoreFactorySlot(player,stack,payload,txId,legacy))return true;
        for(var stack:player.getInventory().items)if(restoreFactorySlot(player,stack,payload,txId,legacy))return true;
        for(var stack:player.getInventory().offhand)if(restoreFactorySlot(player,stack,payload,txId,legacy))return true;
        var ender=player.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)if(restoreFactorySlot(player,ender.getItem(i),payload,txId,legacy))return true;
        return false;
    }
    boolean restoreFactorySlot(ServerPlayer player,ItemStack stack,CompoundTag payload,String txId){
        return restoreFactorySlot(player,stack,payload,txId,false)||restoreFactorySlot(player,stack,payload,txId,true);
    }
    boolean restoreFactorySlot(ServerPlayer player,ItemStack stack,CompoundTag payload,String txId,boolean legacyPass){
        if(stack==null||!(stack.getItem() instanceof Suit))return false;
        var n=Suit.read(stack);
        String existingTx=n.getString("fabTx");
        if(!existingTx.isEmpty()&&(txId==null||!existingTx.equals(txId)))return false;
        boolean matched=txId!=null&&!txId.isEmpty()&&txId.equals(existingTx);
        boolean legacy=existingTx.isEmpty()&&(n.contains("fabHold")||dev.foundry.Factory.busy(n));
        if(legacyPass){if(!legacy)return false;}
        else if(!matched)return false;
        if(!dev.foundry.Factory.ownsJob(player,n,existingTx.isEmpty()?null:existingTx))return false;
        if(!n.contains("fabHold")&&payload.contains("fabHold"))n.put("fabHold",payload.get("fabHold"));
        dev.foundry.Factory.restore(player,n);dev.foundry.Factory.clear(n);Suit.save(stack,n);
        return true;
    }
    boolean restoreSuit(ServerPlayer player,CompoundTag payload){
        var stack=ItemStack.parseOptional(player.registryAccess(),payload.getCompound("stack"));
        if(stack.isEmpty()||!Suit.read(stack).hasUUID("serial"))return false;
        UUID serial=Suit.read(stack).getUUID("serial");
        if(holds(player,serial))return false;
        if(payload!=null&&payload.contains("sourceDim")&&payload.contains("sourcePos")){
            var source=SuitStores.sourceState(player.getServer(),payload.getString("sourceDim"),payload.getLong("sourcePos"),payload.contains("sourceSlot")?payload.getInt("sourceSlot"):-1,serial);
            if(source==SuitStores.SourceState.UNLOADED)return true;
            if(source==SuitStores.SourceState.FOUND)return false;
        }
        if(serialExists(player,serial,payload))return false;
        if(player.getInventory().add(stack.copy()))return false;
        Recovery.get(player).store(player,stack);
        return false;
    }
    boolean serialExists(ServerPlayer player,UUID serial,CompoundTag payload){
        if(SuitStores.holdsAnywhere(player,serial))return true;
        if(payload!=null&&payload.contains("sourceDim")&&payload.contains("sourcePos")
            &&SuitStores.sourceHolds(player.getServer(),payload.getString("sourceDim"),payload.getLong("sourcePos"),payload.contains("sourceSlot")?payload.getInt("sourceSlot"):-1,serial))
            return true;
        if(SuitStores.serialExists(player.getServer(),serial))return true;
        if(Recovery.get(player).holdsSerial(serial,player.registryAccess()))return true;
        return false;
    }
    static boolean holds(ServerPlayer player,UUID serial){
        if(serial.equals(FoundryApi.serial(Suit.worn(player)).orElse(null)))return true;
        for(var stack:player.getInventory().armor)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        for(var stack:player.getInventory().items)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        for(var stack:player.getInventory().offhand)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        var ender=player.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)if(serial.equals(FoundryApi.serial(ender.getItem(i)).orElse(null)))return true;
        return false;
    }
    static CompoundTag suitPayload(ServerPlayer player,ItemStack stack){
        var payload=new CompoundTag();
        payload.put("stack",stack.save(player.registryAccess()));
        if(Suit.read(stack).hasUUID("serial"))payload.putUUID("serial",Suit.read(stack).getUUID("serial"));
        return payload;
    }
    static CompoundTag suitPayload(ServerPlayer player,ItemStack stack,String dim,net.minecraft.core.BlockPos pos,int slot){
        var payload=suitPayload(player,stack);
        if(dim!=null&&!dim.isEmpty())payload.putString("sourceDim",dim);
        if(pos!=null)payload.putLong("sourcePos",pos.asLong());
        payload.putInt("sourceSlot",slot);
        return payload;
    }
    UUID ownerOf(String txId){
        if(txId==null||!journal.contains(txId))return null;
        var tx=journal.getCompound(txId);
        return tx.hasUUID("player")?tx.getUUID("player"):null;
    }
    @SubscribeEvent public static void started(ServerStartedEvent e){get(e.getServer()).reconcileAll(e.getServer());}
}
