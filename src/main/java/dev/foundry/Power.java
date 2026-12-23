package dev.foundry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.List;

final class Power {
    record Rating(String item,String label,int capacity,int use,int charge){}
    static final List<Rating> TYPES=List.of(
        new Rating("core","Standard",100,100,100),
        new Rating("flux_core","Flux",150,120,65),
        new Rating("cycle_core","Cycle",80,70,140));
    static Rating type(CompoundTag n){return TYPES.get(Math.clamp(n.getInt("reactor"),0,TYPES.size()-1));}
    static int capacity(Catalog.Form base,CompoundTag n){return base.shell()?base.capacity():base.capacity()*type(n).capacity()/100;}
    static int recharge(CompoundTag n,int input){return n.contains("shell")?input:input*type(n).charge()/100;}
    static int drain(CompoundTag n,int raw){
        if(n.contains("shell"))return raw;
        int total=raw*type(n).use()+n.getInt("drainRemainder");
        n.putInt("drainRemainder",total%100);
        return total/100;
    }
    static boolean swap(ServerPlayer player,CompoundTag n,Catalog.Form base){
        if(n.getBoolean("on")||n.contains("shell")){Suit.message(player,"Power down and release the shell first");return false;}
        var held=player.getOffhandItem();
        for(int index=0;index<TYPES.size();index++){
            var incoming=TYPES.get(index);
            if(!held.is(Foundry.item(incoming.item())))continue;
            var outgoing=type(n);
            if(incoming==outgoing){Suit.message(player,"That core is already installed");return false;}
            int limit=base.capacity()*incoming.capacity()/100;
            if(n.getInt("energy")>limit){Suit.message(player,"Discharge to "+limit+" FE before swapping");return false;}
            if(held.getCount()!=1||!held.getComponentsPatch().isEmpty()){Suit.message(player,"Hold one unmodified core in your offhand");return false;}
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Foundry.item(outgoing.item())));
            n.putInt("reactor",index);return true;
        }
        Suit.message(player,"Hold a replacement core in your offhand");return false;
    }
}
