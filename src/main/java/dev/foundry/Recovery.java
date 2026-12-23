package dev.foundry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.util.*;

public final class Recovery extends SavedData {
    private final CompoundTag vault;
    private Recovery(){this(new CompoundTag());}
    private Recovery(CompoundTag tag){vault=tag;}
    static Recovery get(ServerPlayer p){
        return p.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Recovery::new,(tag,r)->new Recovery(tag)),"foundry_recovery");
    }
    @Override public CompoundTag save(CompoundTag out,HolderLookup.Provider registry){return out.merge(vault);}
    void store(ServerPlayer p,ItemStack stack){
        var n=Suit.read(stack);
        if(!n.hasUUID("serial"))return;
        var records=vault.getCompound(p.getStringUUID());
        n.putBoolean("on",false);n.remove("next");n.remove("ready");Suit.save(stack,n);
        records.put(n.getUUID("serial").toString(),stack.save(p.registryAccess()));vault.put(p.getStringUUID(),records);setDirty();
    }
    List<ItemStack> pending(ServerPlayer p){
        var records=vault.getCompound(p.getStringUUID());
        var stacks=new ArrayList<ItemStack>();
        for(String id:records.getAllKeys()){
            var stack=ItemStack.parseOptional(p.registryAccess(),records.getCompound(id));
            if(!stack.isEmpty()&&Suit.allowed(stack,p))stacks.add(stack);
        }
        stacks.sort(Comparator.comparing(s->Suit.read(s).hasUUID("serial")?Suit.read(s).getUUID("serial").toString():""));
        return stacks;
    }
    boolean holdsSerial(UUID serial){
        return holdsSerial(serial,registry());
    }
    boolean holdsSerial(UUID serial,HolderLookup.Provider registry){
        if(serial==null)return false;
        String key=serial.toString();
        for(String id:vault.getAllKeys()){
            if(id.endsWith("/refunds"))continue;
            var records=vault.getCompound(id);
            if(records.contains(key))return true;
            if(registry==null)continue;
            for(String record:records.getAllKeys()){
                var stack=ItemStack.parseOptional(registry,records.getCompound(record));
                if(SuitStores.stackHoldsSerial(stack,serial,registry))return true;
            }
        }
        return false;
    }
    boolean holdsSerialOutsideRecord(UUID serial,String exceptKey,HolderLookup.Provider registry){
        if(serial==null)return false;
        for(String id:vault.getAllKeys()){
            if(id.endsWith("/refunds"))continue;
            var records=vault.getCompound(id);
            for(String record:records.getAllKeys()){
                if(exceptKey!=null&&exceptKey.equals(record))continue;
                if(serial.toString().equals(record))return true;
                if(registry==null)continue;
                var stack=ItemStack.parseOptional(registry,records.getCompound(record));
                if(SuitStores.stackHoldsSerial(stack,serial,registry))return true;
            }
        }
        return false;
    }
    static HolderLookup.Provider registry(){
        try{
            var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            return server==null?null:server.registryAccess();
        }catch(Throwable e){
            Foundry.LOG.error("Failed to resolve registry for Foundry recovery serials",e);
            return null;
        }
    }
    int retrieve(ServerPlayer p){
        retrieveRefunds(p);
        var records=vault.getCompound(p.getStringUUID());int found=0;
        var delivered=new HashSet<String>();
        for(String id:List.copyOf(records.getAllKeys())){
            if(!delivered.add(id))continue;
            if(retrieveSerial(p,id))found++;
        }
        if(found>0)Suit.message(p,"Recovered "+found+" frame(s) from the Foundry vault");
        if(!records.isEmpty())Suit.message(p,"Free an inventory slot, then use the Foundry workbench to recover gear");
        return found;
    }
    String refundKey(ServerPlayer p){return p.getStringUUID()+"/refunds";}
    void storeRefunds(ServerPlayer p,List<ItemStack> stacks){
        if(stacks==null||stacks.isEmpty())return;
        var list=vault.getList(refundKey(p),Tag.TAG_COMPOUND);
        for(var stack:stacks){
            if(stack==null||stack.isEmpty())continue;
            list.add(stack.save(p.registryAccess()));
        }
        vault.put(refundKey(p),list);setDirty();
    }
    void retrieveRefunds(ServerPlayer p){
        var list=vault.getList(refundKey(p),Tag.TAG_COMPOUND);
        if(list.isEmpty())return;
        var remain=new ListTag();
        for(int i=0;i<list.size();i++){
            var stack=ItemStack.parseOptional(p.registryAccess(),list.getCompound(i));
            if(stack.isEmpty())continue;
            var give=stack.copy();
            if(!dev.foundry.Factory.give(p,give)){
                if(!give.isEmpty())remain.add(give.save(p.registryAccess()));
            }
        }
        if(remain.isEmpty())vault.remove(refundKey(p));
        else vault.put(refundKey(p),remain);
        setDirty();
    }
    boolean retrieveSerial(ServerPlayer p,String serial){
        if(serial==null||serial.isEmpty())return false;
        var records=vault.getCompound(p.getStringUUID());
        if(!records.contains(serial))return false;
        var stack=ItemStack.parseOptional(p.registryAccess(),records.getCompound(serial));
        if(stack.isEmpty()||!Suit.allowed(stack,p))return false;
        UUID id=Suit.read(stack).hasUUID("serial")?Suit.read(stack).getUUID("serial"):parseSerial(serial);
        if(id!=null&&(serialHeldOutsideVault(p,id)||holdsSerialOutsideRecord(id,serial,p.registryAccess()))){
            records.remove(serial);vault.put(p.getStringUUID(),records);setDirty();
            return false;
        }
        if(p.getInventory().getFreeSlot()<0)return false;
        String tx=Ledger.get(p).begin(p,"recovery_claim",Ledger.suitPayload(p,stack));
        records.remove(serial);vault.put(p.getStringUUID(),records);setDirty();
        if(!p.getInventory().add(stack)){
            records.put(serial,stack.save(p.registryAccess()));vault.put(p.getStringUUID(),records);setDirty();
            Ledger.get(p).rollback(tx);return false;
        }
        Ledger.get(p).commit(tx);
        Suit.message(p,"Recovered 1 frame from the Foundry vault");
        return true;
    }
    boolean claim(ServerPlayer p,String serial){return retrieveSerial(p,serial);}
    static UUID parseSerial(String serial){
        try{return UUID.fromString(serial);}catch(IllegalArgumentException e){return null;}
    }
    static boolean serialHeldOutsideVault(ServerPlayer p,UUID serial){
        if(p==null||serial==null)return false;
        if(SuitStores.holdsAnywhere(p,serial))return true;
        return SuitStores.serialExists(p.getServer(),serial);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDropsEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var refunds=new ArrayList<ItemStack>();
        Pieces.recover(p,refunds);
        Iterator<ItemEntity> iter=e.getDrops().iterator();
        while(iter.hasNext()){
            var drop=iter.next();var s=drop.getItem();
            if(s.getItem() instanceof Suit&&Suit.allowed(s,p)&&Suit.read(s).hasUUID("serial")){
                Pieces.recoverStack(p,s,refunds);
                get(p).store(p,s);iter.remove();
            }
        }
        get(p).storeRefunds(p,refunds);
        Ledger.get(p).reconcile(p);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p){get(p).retrieve(p);Pieces.recover(p);Ledger.get(p).reconcile(p);}}
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p){get(p).retrieve(p);Pieces.recover(p);Ledger.get(p).reconcile(p);}}
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){Pieces.recover(p);Consent.clear(p);Motion.forget(p.getUUID());}}
}
