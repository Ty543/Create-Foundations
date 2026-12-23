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
    int retrieve(ServerPlayer p){
        var records=vault.getCompound(p.getStringUUID());int found=0;
        for(String id:List.copyOf(records.getAllKeys())){
            if(p.getInventory().getFreeSlot()<0)break;
            var stack=ItemStack.parseOptional(p.registryAccess(),records.getCompound(id));
            if(!stack.isEmpty()&&Suit.allowed(stack,p)&&p.getInventory().add(stack)){records.remove(id);found++;setDirty();}
        }
        if(found>0)Suit.message(p,"Recovered "+found+" frame(s) from the Foundry vault");
        if(!records.isEmpty())Suit.message(p,"Free an inventory slot, then use the Foundry workbench to recover gear");
        return found;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDropsEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        Iterator<ItemEntity> iter=e.getDrops().iterator();
        while(iter.hasNext()){
            var drop=iter.next();var s=drop.getItem();
            if(s.getItem() instanceof Suit&&Suit.allowed(s,p)&&Suit.read(s).hasUUID("serial")){
                get(p).store(p,s);iter.remove();
            }
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)get(p).retrieve(p);}
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)get(p).retrieve(p);}
}
