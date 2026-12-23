package dev.foundry;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

final class DepotMenu extends AbstractContainerMenu {
    final Depot depot;
    final ContainerData values;
    DepotMenu(int id,Inventory inv,Depot depot){
        super(Foundry.DEPOT_MENU.get(),id);this.depot=depot;
        values=inv.player.level().isClientSide?new SimpleContainerData(23):new ContainerData(){
            public int get(int index){
                if(index>=14){
                    var worn=Suit.worn(inv.player);
                    if(!(worn.getItem() instanceof Suit suit)||!Suit.allowed(worn,inv.player))return 0;
                    var n=Suit.read(worn);
                    return switch(index){
                        case 14->n.getInt("energy");case 15->Power.capacity(suit.form,n);case 16->n.getInt("integrity");
                        case 17->n.getInt("heat");case 18->inv.player.getInventory().countItem(Foundry.item("plate"));
                        case 19->depot.bayPart;case 20->Suit.active(worn).index()+1;case 21->n.getInt(Catalog.PARTS.get(depot.bayPart));
                        default->n.getBoolean("on")?1:0;
                    };
                }
                if(index>=9){
                    var a=depot.display();if(a==null)return 0;
                    var stack=Suit.worn(a);var n=Suit.read(stack);
                    return switch(index){
                        case 9->Suit.active(stack).index()+1;case 10->n.getInt("energy");
                        case 11->n.getInt("integrity");case 12->n.getInt("pose");default->n.getBoolean("lit")?1:0;
                    };
                }
                return switch(index){
                case 0->depot.range;case 1->depot.enabled?1:0;case 2->depot.shared?1:0;case 3->depot.output;
                case 4->depot.rpm;case 5->depot.course;case 6->depot.spacing;case 7->depot.stages;
                default->inv.player.level().hasNeighborSignal(depot.getBlockPos())?1:0;
            };}
            public void set(int index,int value){throw new UnsupportedOperationException("Read-only station state");}
            public int getCount(){return 23;}
        };
        addDataSlots(values);
        if(depot.kind==0){
            for(int i=0;i<4;i++)addSlot(new SlotItemHandler(depot.rack,i,27+i*54,32){
                public boolean mayPlace(ItemStack s){return depot.rack.isItemValid(0,s)&&Suit.allowed(s,inv.player);}
                public boolean mayPickup(Player p){var s=getItem();return s.isEmpty()||Suit.allowed(s,p);}
            });
            for(int i=0;i<27;i++)addSlot(new Slot(inv,9+i,35+i%9*18,94+i/9*18));
            for(int i=0;i<9;i++)addSlot(new Slot(inv,i,35+i*18,152));
        }
    }
    public boolean stillValid(Player p){
        return p.level().getBlockEntity(depot.getBlockPos())==depot&&p.distanceToSqr(depot.getBlockPos().getCenter())<64&&
            (p.level().isClientSide||depot.authorized(p));
    }
    public boolean clickMenuButton(Player p,int key){
        return p instanceof ServerPlayer sp&&stillValid(p)&&depot.action(sp,key);
    }
    public ItemStack quickMoveStack(Player p,int i){
        if(!stillValid(p)||i<0||i>=slots.size())return ItemStack.EMPTY;
        var slot=getSlot(i);var s=slot.getItem();var old=s.copy();
        if(s.isEmpty()||!(i<4?moveItemStackTo(s,4,40,true):moveItemStackTo(s,0,4,false)))return ItemStack.EMPTY;
        if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();return old;
    }
}
