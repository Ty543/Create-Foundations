package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

final class Dispatch {
    static void link(ServerPlayer p,ItemStack remote,Works w){
        if(!w.claim(p))return;
        var t=Suit.read(remote);
        if(t.contains("packed")){Suit.message(p,"Empty case before linking");return;}
        if(t.contains("station")){t.remove("station");t.remove("level");Suit.message(p,"Remote link removed");}
        else{
            t.putLong("station",w.getBlockPos().asLong());
            t.putString("level",p.level().dimension().location().toString());Suit.message(p,"Linked to controller");
        }
        Suit.save(remote,t);
    }
    static void remote(ServerPlayer p,ItemStack remote){
        var t=Suit.read(remote);var pos=BlockPos.of(t.getLong("station"));var l=p.serverLevel();
        if(!l.dimension().location().toString().equals(t.getString("level"))||!l.hasChunkAt(pos)||!(l.getBlockEntity(pos) instanceof Works w)||!w.claim(p)||w.job>=0||w.getSpeed()==0||!w.structure(0).isEmpty()){
            Suit.message(p,"Linked gantry must be assembled, loaded, powered and idle");return;
        }
        var dock=w.inventory.getStackInSlot(9);var worn=Suit.worn(p);
        if(dock.getItem() instanceof Suit)Suit.init(dock,p);
        if(worn.getItem() instanceof Suit)Suit.init(worn,p);
        if(worn.isEmpty()&&dock.getItem() instanceof Suit a&&!a.form.shell()&&Suit.allowed(dock,p)){
            String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,dock,l.dimension().location().toString(),pos,9));
            if(!Suit.fit(p,dock.copy(),45)){Ledger.get(p).rollback(tx);Suit.message(p,"One endpoint must be empty. Return outer shells first.");return;}
            w.beginInternalTransfer();
            try{w.inventory.setStackInSlot(9,ItemStack.EMPTY);}
            finally{w.endInternalTransfer();}
            Ledger.get(p).commit(tx);
            Ledger.get(p).flush(p.getServer());
        }else if(dock.isEmpty()&&worn.getItem() instanceof Suit&&Suit.allowed(worn,p)&&!Suit.read(worn).contains("shell")&&p.containerMenu==p.inventoryMenu){
            String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,worn,l.dimension().location().toString(),pos,9));
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            w.beginInternalTransfer();
            try{w.inventory.setStackInSlot(9,worn);}
            finally{w.endInternalTransfer();}
            Ledger.get(p).commit(tx);
            Ledger.get(p).flush(p.getServer());
        }else{Suit.message(p,"One endpoint must be empty. Return outer shells first.");return;}
        w.setChanged();w.sendData();
    }
    static void rescue(ServerPlayer p,boolean request){
        if(request)Consent.offerRescue(p);
        else Consent.acceptRide(p);
    }
}
