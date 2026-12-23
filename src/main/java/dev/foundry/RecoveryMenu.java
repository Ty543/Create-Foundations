package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleContainer;

final class RecoveryMenu extends AbstractContainerMenu {
    static final int VAULT=9;
    final BlockPos pos;
    final SimpleContainer vault=new SimpleContainer(VAULT);
    final java.util.List<String> serials=new java.util.ArrayList<>();
    RecoveryMenu(int id,Inventory inv,BlockPos pos){
        super(Foundry.RECOVERY_MENU.get(),id);this.pos=pos;
        if(inv.player instanceof ServerPlayer sp)refresh(sp);
        for(int i=0;i<VAULT;i++)addSlot(new Slot(vault,i,35+i%9*18,32){
            public boolean mayPlace(ItemStack s){return false;}
            public boolean mayPickup(Player p){return false;}
        });
        for(int i=0;i<27;i++)addSlot(new Slot(inv,9+i,35+i%9*18,94+i/9*18));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,35+i*18,152));
    }
    void refresh(ServerPlayer p){
        serials.clear();
        var stacks=Recovery.get(p).pending(p);
        for(int i=0;i<VAULT;i++){
            if(i<stacks.size()){
                var stack=stacks.get(i);vault.setItem(i,stack);
                serials.add(Suit.read(stack).hasUUID("serial")?Suit.read(stack).getUUID("serial").toString():"");
            }else vault.setItem(i,ItemStack.EMPTY);
        }
    }
    public boolean stillValid(Player p){
        return p.level().getBlockState(pos).is(Foundry.block("workbench"))&&p.distanceToSqr(pos.getCenter())<64&&p.isAlive()&&!p.isSpectator();
    }
    public boolean clickMenuButton(Player p,int key){
        if(!(p instanceof ServerPlayer sp)||!stillValid(p))return false;
        var recovery=Recovery.get(sp);
        boolean ok=switch(key){
            case 0 -> recovery.retrieve(sp)>0;
            case 1 -> {
                int found=0;while(recovery.retrieve(sp)>0)found++;
                yield found>0;
            }
            case 2 -> {Service.craft(sp);yield true;}
            default -> key>=10&&key<10+VAULT&&recovery.retrieveSerial(sp,serials.size()>key-10?serials.get(key-10):"");
        };
        refresh(sp);broadcastChanges();
        return ok||key==2;
    }
    public ItemStack quickMoveStack(Player p,int i){
        if(!stillValid(p)||i<0||i>=VAULT)return ItemStack.EMPTY;
        if(p instanceof ServerPlayer sp){clickMenuButton(sp,10+i);return ItemStack.EMPTY;}
        return ItemStack.EMPTY;
    }
}
