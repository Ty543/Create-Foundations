package dev.foundry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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
    void commit(String id){mark(id,"committed");}
    void rollback(String id){mark(id,"rollback");}
    void mark(String id,String state){
        if(id==null||!journal.contains(id))return;
        var tx=journal.getCompound(id);tx.putString("state",state);journal.put(id,tx);setDirty();
        if(!"pending".equals(state))journal.remove(id);
        flush(serverOf(tx));
    }
    void flush(MinecraftServer server){
        try{
            if(server==null)return;
            var level=server.overworld();
            if(level==null)return;
            var storage=level.getDataStorage();
            if(storage!=null)storage.save();
        }catch(Throwable ignored){}
    }
    MinecraftServer serverOf(CompoundTag tx){
        try{
            if(tx==null||!tx.hasUUID("player"))return null;
            var found=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            return found;
        }catch(Throwable ignored){return null;}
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
            if(!"pending".equals(tx.getString("state"))){journal.remove(id);continue;}
            if(!tx.hasUUID("player"))continue;
            var player=server.getPlayerList().getPlayer(tx.getUUID("player"));
            if(player instanceof ServerPlayer sp)apply(sp,tx);
        }
        setDirty();
    }
    void apply(ServerPlayer player,CompoundTag tx){
        String kind=tx.getString("kind");
        var payload=tx.getCompound("payload");
        switch(kind){
            case "recovery_claim" -> restoreRecovery(player,payload);
            case "factory_reserve" -> restoreFactory(player,payload,tx.getString("id"));
            case "piece_detach" -> Pieces.recover(player);
            case "hangar_transfer","locker_swap","suit_transfer","maintenance_swap" -> restoreSuit(player,payload);
            default -> {}
        }
        journal.remove(tx.getString("id"));setDirty();
        flush(player.getServer());
    }
    void restoreRecovery(ServerPlayer player,CompoundTag payload){
        var stack=ItemStack.parseOptional(player.registryAccess(),payload.getCompound("stack"));
        if(stack.isEmpty()||!Suit.read(stack).hasUUID("serial"))return;
        UUID serial=Suit.read(stack).getUUID("serial");
        if(holds(player,serial))return;
        Recovery.get(player).store(player,stack);
    }
    void restoreFactory(ServerPlayer player,CompoundTag payload,String txId){
        if(restoreFactorySlot(player,Suit.worn(player),payload,txId))return;
        for(var stack:player.getInventory().armor)if(restoreFactorySlot(player,stack,payload,txId))return;
        for(var stack:player.getInventory().items)if(restoreFactorySlot(player,stack,payload,txId))return;
        for(var stack:player.getInventory().offhand)if(restoreFactorySlot(player,stack,payload,txId))return;
        // Suit NBT was already cleared after a prior refund. Do not replay the payload.
    }
    boolean restoreFactorySlot(ServerPlayer player,ItemStack stack,CompoundTag payload,String txId){
        if(stack==null||!(stack.getItem() instanceof Suit))return false;
        var n=Suit.read(stack);
        boolean matched=txId!=null&&!txId.isEmpty()&&txId.equals(n.getString("fabTx"));
        boolean legacy=!n.contains("fabTx")&&(n.contains("fabHold")||dev.foundry.Factory.busy(n));
        if(!matched&&!legacy)return false;
        if(!n.contains("fabHold")&&payload.contains("fabHold"))n.put("fabHold",payload.get("fabHold"));
        dev.foundry.Factory.restore(player,n);dev.foundry.Factory.clear(n);Suit.save(stack,n);
        return true;
    }
    void restoreSuit(ServerPlayer player,CompoundTag payload){
        var stack=ItemStack.parseOptional(player.registryAccess(),payload.getCompound("stack"));
        if(stack.isEmpty()||!Suit.read(stack).hasUUID("serial"))return;
        UUID serial=Suit.read(stack).getUUID("serial");
        if(holds(player,serial))return;
        if(player.getInventory().add(stack.copy()))return;
        Recovery.get(player).store(player,stack);
    }
    static boolean holds(ServerPlayer player,UUID serial){
        if(serial.equals(FoundryApi.serial(Suit.worn(player)).orElse(null)))return true;
        for(var stack:player.getInventory().armor)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        for(var stack:player.getInventory().items)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        for(var stack:player.getInventory().offhand)if(serial.equals(FoundryApi.serial(stack).orElse(null)))return true;
        return false;
    }
    static CompoundTag suitPayload(ServerPlayer player,ItemStack stack){
        var payload=new CompoundTag();
        payload.put("stack",stack.save(player.registryAccess()));
        if(Suit.read(stack).hasUUID("serial"))payload.putUUID("serial",Suit.read(stack).getUUID("serial"));
        return payload;
    }
    @SubscribeEvent public static void started(ServerStartedEvent e){get(e.getServer()).reconcileAll(e.getServer());}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){Recovery.get(p).retrieve(p);get(p).reconcile(p);}
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p){Recovery.get(p).retrieve(p);get(p).reconcile(p);}
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(e.getEntity() instanceof ServerPlayer p){Recovery.get(p).retrieve(p);get(p).reconcile(p);}
    }
}
