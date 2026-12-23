package dev.foundry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** UUID ownership helpers and single-writer claims for shared stations. */
final class Access {
    private static final Map<String,Claim> WRITERS=new ConcurrentHashMap<>();
    record Claim(UUID player,long tick){}
    static boolean owner(ItemStack stack,Player player){
        return stack!=null&&player!=null&&Suit.allowed(stack,player);
    }
    static boolean owns(UUID owner,Player player){
        return owner!=null&&player!=null&&owner.equals(player.getUUID());
    }
    static boolean suitOwner(ItemStack stack,Player player){
        if(!(stack.getItem() instanceof Suit)||player==null)return false;
        var n=Suit.read(stack);
        return n.hasUUID("owner")&&n.getUUID("owner").equals(player.getUUID());
    }
    static String key(BlockEntity be){
        return be.getLevel()==null?"unloaded:"+be.getBlockPos().asLong():be.getLevel().dimension().location()+"@"+be.getBlockPos().asLong();
    }
    static boolean begin(BlockEntity be,ServerPlayer player){
        if(be==null||player==null)return false;
        if(be.getLevel()==null)return true;
        String id=key(be);long now=be.getLevel().getGameTime();
        Claim current=WRITERS.get(id);
        if(current!=null&&current.tick==now&&!current.player.equals(player.getUUID()))return false;
        WRITERS.put(id,new Claim(player.getUUID(),now));
        return true;
    }
    static void end(BlockEntity be){
        if(be!=null)WRITERS.remove(key(be));
    }
    static boolean heldByOther(BlockEntity be,ServerPlayer player){
        if(be==null||player==null||be.getLevel()==null)return false;
        Claim current=WRITERS.get(key(be));
        return current!=null&&current.tick==be.getLevel().getGameTime()&&!current.player.equals(player.getUUID());
    }
    static void clear(){WRITERS.clear();}
}
