package dev.foundry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import java.util.Comparator;
import java.util.UUID;

/** Server-authoritative rescue and suit-relocation consent. */
final class Consent {
    static final int WINDOW=300;
    static final String RESCUER="foundry_rescuer";
    static final String UNTIL="foundry_until";
    static final String KIND="foundry_consent";
    static final String SUIT="foundry_suit_serial";
    static void offerRescue(ServerPlayer rescuer){
        var world=rescuer.serverLevel();
        if(rescuer.isPassenger()){rescuer.stopRiding();Suit.message(rescuer,"Dismounted");return;}
        var target=world.getEntitiesOfClass(ServerPlayer.class,rescuer.getBoundingBox().inflate(5),q->q!=rescuer&&!q.isSpectator()&&q.isAlive()&&rescuer.hasLineOfSight(q))
            .stream().min(Comparator.comparingDouble(q->q.distanceToSqr(rescuer))).orElse(null);
        if(target==null){Suit.message(rescuer,"No nearby pilot");return;}
        if(target.isPassenger()||rescuer.isVehicle()){Suit.message(rescuer,"Finish the current ride first");return;}
        write(target,rescuer.getUUID(),"rescue",null,world.getGameTime()+WINDOW);
        target.sendSystemMessage(Component.literal(rescuer.getScoreboardName()+" offers transport. Accept within 15 seconds, or deny."));
        Suit.message(target,"Rescue offer from "+rescuer.getScoreboardName()+" — Accept or Deny");
        Suit.message(rescuer,"Transport offered to "+target.getScoreboardName());
    }
    static boolean requestSuit(ServerPlayer actor,ItemStack stack,String kind){
        if(!(stack.getItem() instanceof Suit)||actor==null)return false;
        if(Suit.allowed(stack,actor))return true;
        var n=Suit.read(stack);
        if(!n.hasUUID("owner"))return false;
        var owner=lookup(actor,n.getUUID("owner"));
        if(!(owner instanceof ServerPlayer target)||!target.isAlive()){
            Suit.message(actor,"Suit owner must consent while online");
            return false;
        }
        write(target,actor.getUUID(),kind,n.hasUUID("serial")?n.getUUID("serial"):null,actor.serverLevel().getGameTime()+WINDOW);
        target.sendSystemMessage(Component.literal(actor.getScoreboardName()+" asks to relocate your frame. Accept within 15 seconds, or deny."));
        Suit.message(target,"Relocation request from "+actor.getScoreboardName()+" — Accept or Deny");
        Suit.message(actor,"Waiting for "+target.getScoreboardName()+" to consent");
        return false;
    }
    static boolean acceptedSuit(ServerPlayer actor,ItemStack stack){
        if(Suit.allowed(stack,actor))return true;
        var n=Suit.read(stack);
        if(!n.hasUUID("owner")||!n.hasUUID("serial"))return false;
        var owner=lookup(actor,n.getUUID("owner"));
        if(!(owner instanceof ServerPlayer target))return false;
        var data=target.getPersistentData();
        return data.hasUUID("foundry_relocator")&&data.getUUID("foundry_relocator").equals(actor.getUUID())
            &&data.hasUUID(SUIT)&&data.getUUID(SUIT).equals(n.getUUID("serial"))
            &&actor.serverLevel().getGameTime()<=data.getLong("foundry_relocate_until");
    }
    static void respond(ServerPlayer player,int action){
        expire(player);
        if(action==193){override(player);return;}
        var data=player.getPersistentData();
        if(!pending(player)){Suit.message(player,"No pending consent request");return;}
        UUID from=data.hasUUID(RESCUER)?data.getUUID(RESCUER):data.getUUID("foundry_relocator");
        var other=lookup(player,from);
        String kind=data.getString(KIND);
        if(action==192){
            clear(player);
            Suit.message(player,"Request denied");
            if(other!=null)Suit.message(other,player.getScoreboardName()+" denied the request");
            return;
        }
        if(action!=191)return;
        if("rescue".equals(kind)){
            if(!(other instanceof ServerPlayer rescuer)||!rescuer.isAlive()||rescuer.distanceToSqr(player)>=36
                ||!(Suit.worn(rescuer).getItem() instanceof Suit)||!rescuer.getPassengers().isEmpty()||rescuer.isPassenger()){
                clear(player);Suit.message(player,"Rescue offer expired or blocked");return;
            }
            clear(player);
            if(!player.startRiding(rescuer,true)||player.getVehicle()!=rescuer){
                player.moveTo(rescuer.getX(),rescuer.getY(),rescuer.getZ(),player.getYRot(),player.getXRot());
            }
            Suit.message(player,"Rescue accepted");
            Suit.message(rescuer,player.getScoreboardName()+" accepted transport");
            return;
        }
        if(kind.startsWith("suit")){
            data.putUUID("foundry_relocator",from);
            data.putLong("foundry_relocate_until",player.serverLevel().getGameTime()+WINDOW);
            Suit.message(player,"Relocation approved for 15 seconds");
            if(other!=null)Suit.message(other,player.getScoreboardName()+" approved frame relocation");
            data.remove(RESCUER);data.remove(UNTIL);data.remove(KIND);
        }
    }
    static void acceptRide(ServerPlayer player){
        expire(player);
        var data=player.getPersistentData();
        if(data.hasUUID(RESCUER)&&"rescue".equals(data.getString(KIND))&&player.serverLevel().getGameTime()<=data.getLong(UNTIL))
            respond(player,191);
    }
    static void override(ServerPlayer owner){
        expire(owner);
        if(owner.isPassenger()){
            owner.stopRiding();
            Suit.message(owner,"Rescue ended");
            return;
        }
        if(!owner.getPassengers().isEmpty()){
            owner.ejectPassengers();
            Suit.message(owner,"Passenger released");
            return;
        }
        if(pending(owner)||owner.getPersistentData().hasUUID("foundry_relocator")){
            clear(owner);
            Suit.message(owner,"Consent override cleared");
            return;
        }
        Suit.message(owner,"Nothing to override");
    }
    static void expire(ServerPlayer player){
        var data=player.getPersistentData();
        long now=player.serverLevel().getGameTime();
        if(data.contains(UNTIL)&&now>data.getLong(UNTIL)){
            boolean had=pending(player);
            data.remove(RESCUER);data.remove(UNTIL);data.remove(KIND);data.remove(SUIT);
            if(had)Suit.message(player,"Consent request expired");
        }
        if(data.contains("foundry_relocate_until")&&now>data.getLong("foundry_relocate_until")){
            data.remove("foundry_relocator");data.remove("foundry_relocate_until");data.remove(SUIT);
        }
    }
    static boolean pending(ServerPlayer player){
        var data=player.getPersistentData();
        return (data.hasUUID(RESCUER)||data.hasUUID("foundry_relocator"))&&player.serverLevel().getGameTime()<=data.getLong(UNTIL);
    }
    static boolean tryStand(ServerPlayer actor,ArmorStand stand,ItemStack stack){
        if(Suit.allowed(stack,actor)||acceptedSuit(actor,stack))return true;
        requestSuit(actor,stack,"suit");
        return false;
    }
    static void write(ServerPlayer target,UUID from,String kind,UUID serial,long until){
        var data=target.getPersistentData();
        data.putUUID("rescue".equals(kind)?RESCUER:"foundry_relocator",from);
        if("rescue".equals(kind))data.putUUID(RESCUER,from);
        data.putLong(UNTIL,until);
        data.putString(KIND,kind);
        if(serial!=null)data.putUUID(SUIT,serial);else data.remove(SUIT);
    }
    static ServerPlayer lookup(ServerPlayer player,java.util.UUID id){
        if(id==null)return null;
        var found=player.serverLevel().getPlayerByUUID(id);
        if(found instanceof ServerPlayer sp)return sp;
        found=player.serverLevel().getServer().getPlayerList().getPlayer(id);
        if(found instanceof ServerPlayer sp)return sp;
        return player.serverLevel().getEntitiesOfClass(ServerPlayer.class,player.getBoundingBox().inflate(64),q->id.equals(q.getUUID()))
            .stream().findFirst().orElse(null);
    }
    static void clear(ServerPlayer player){
        var data=player.getPersistentData();
        data.remove(RESCUER);data.remove(UNTIL);data.remove(KIND);data.remove(SUIT);
        data.remove("foundry_relocator");data.remove("foundry_relocate_until");
    }
}
