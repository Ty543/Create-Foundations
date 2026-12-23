package dev.foundry;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class Console extends AbstractContainerMenu {
    final Works works;
    final BlockPos pos;
    Console(int id,Inventory inv,BlockPos pos){
        super(Foundry.CONSOLE.get(),id);
        this.pos=pos;works=(Works)inv.player.level().getBlockEntity(pos);
        if(!inv.player.level().isClientSide)works.action(inv.player,-1);
        for(int i=0;i<9;i++)addSlot(new SlotItemHandler(works.inventory,i,10+i*18,85));
        addSlot(new SlotItemHandler(works.inventory,9,184,85){
            public boolean mayPickup(Player p){var s=getItem();return !(s.getItem() instanceof Suit)||Suit.allowed(s,p);}
            public boolean mayPlace(ItemStack s){return s.getItem() instanceof Suit&&Suit.allowed(s,inv.player);}
        });
        for(int i=0;i<27;i++)addSlot(new Slot(inv,9+i,10+i%9*18,126+i/9*18));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,10+i*18,184));
    }
    @Override public boolean stillValid(Player p){return p.level().getBlockEntity(pos)==works&&p.distanceToSqr(pos.getCenter())<64&&works.claim(p);}
    @Override public boolean clickMenuButton(Player p,int key){
        if(!stillValid(p)||key<0||key>46)return false;
        works.action(p,key);return true;
    }
    @Override public ItemStack quickMoveStack(Player p,int i){
        var slot=getSlot(i);var s=slot.getItem();var old=s.copy();
        if(s.isEmpty()||!(i<10?moveItemStackTo(s,10,46,true):s.getItem() instanceof Suit?moveItemStackTo(s,9,10,false):moveItemStackTo(s,0,9,false)))return ItemStack.EMPTY;
        if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        return old;
    }
}
