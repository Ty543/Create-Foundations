package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import java.util.Comparator;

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
        if(worn.isEmpty()&&dock.getItem() instanceof Suit a&&!a.form.shell()&&Suit.fit(p,dock.copy(),45)){
            w.inventory.setStackInSlot(9,ItemStack.EMPTY);
        }else if(dock.isEmpty()&&worn.getItem() instanceof Suit&&Suit.allowed(worn,p)&&!Suit.read(worn).contains("shell")&&p.containerMenu==p.inventoryMenu){
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);w.inventory.setStackInSlot(9,worn);
        }else{Suit.message(p,"One endpoint must be empty. Return outer shells first.");return;}
        w.setChanged();w.sendData();
    }
    static void rescue(ServerPlayer p,boolean request){
        var world=p.serverLevel();var data=p.getPersistentData();
        if(p.isPassenger()){p.stopRiding();return;}
        if(request){
            var target=world.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(5),q->q!=p&&!q.isSpectator()&&q.isAlive()&&p.hasLineOfSight(q))
              .stream().min(Comparator.comparingDouble(q->q.distanceToSqr(p))).orElse(null);
            if(target==null){Suit.message(p,"No nearby pilot");return;}
            var invite=target.getPersistentData();invite.putUUID("foundry_rescuer",p.getUUID());invite.putLong("foundry_until",world.getGameTime()+300);
            target.sendSystemMessage(Component.literal(p.getScoreboardName()+" offers transport. Sneak and interact with this pilot within 15 seconds to accept."));
            Suit.message(p,"Transport offered to "+target.getScoreboardName());
        }else if(data.hasUUID("foundry_rescuer")&&world.getGameTime()<=data.getLong("foundry_until")){
            var pilot=world.getPlayerByUUID(data.getUUID("foundry_rescuer"));
            if(pilot!=null&&pilot!=p&&pilot.distanceToSqr(p)<36&&pilot.isAlive()&&Suit.worn(pilot).getItem() instanceof Suit&&pilot.getPassengers().isEmpty()&&!pilot.isPassenger()&&p.hasLineOfSight(pilot)){
                data.remove("foundry_rescuer");p.startRiding(pilot,true);
            }
        }
    }
}
