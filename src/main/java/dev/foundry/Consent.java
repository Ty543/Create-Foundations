package dev.foundry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import java.util.Comparator;
import java.util.UUID;

/** Server-authoritative rescue and suit-relocation consent. */
final class Consent {
    static final int WINDOW=300;
    static final String PENDING_KIND="foundry_pending_kind";
    static final String PENDING_ACTOR="foundry_pending_actor";
    static final String PENDING_SUIT="foundry_pending_suit";
    static final String PENDING_UNTIL="foundry_pending_until";
    static final String APPROVED_RELOCATOR="foundry_approved_relocator";
    static final String APPROVED_SUIT="foundry_approved_suit";
    static final String APPROVED_UNTIL="foundry_approved_until";
    static final String APPROVED_RESCUER="foundry_approved_rescuer";
    static final String APPROVED_RESCUE_UNTIL="foundry_approved_rescue_until";
    /** Legacy aliases retained so in-flight worlds and existing tests keep working. */
    static final String RESCUER="foundry_rescuer";
    static final String UNTIL=PENDING_UNTIL;
    static final String KIND="foundry_consent";
    static final String SUIT="foundry_suit_serial";
    static void offerRescue(ServerPlayer rescuer){
        var world=rescuer.serverLevel();
        if(rescuer.isPassenger()){rescuer.stopRiding();Suit.message(rescuer,"Dismounted");return;}
        var target=world.getEntitiesOfClass(ServerPlayer.class,rescuer.getBoundingBox().inflate(5),q->q!=rescuer&&!q.isSpectator()&&q.isAlive()&&rescuer.hasLineOfSight(q))
            .stream().min(Comparator.comparingDouble(q->q.distanceToSqr(rescuer))).orElse(null);
        if(target==null){Suit.message(rescuer,"No nearby pilot");return;}
        if(target.isPassenger()||rescuer.isVehicle()){Suit.message(rescuer,"Finish the current ride first");return;}
        expire(target);
        if(identicalPending(target,rescuer.getUUID(),"rescue",null)){
            Suit.message(rescuer,"Transport offered to "+target.getScoreboardName());
            return;
        }
        if(blockedByPending(target,rescuer.getUUID(),"rescue",null)){
            Suit.message(rescuer,"That pilot already has a pending request");
            return;
        }
        writePending(target,rescuer.getUUID(),"rescue",null,world.getGameTime()+WINDOW);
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
        expire(target);
        UUID serial=n.hasUUID("serial")?n.getUUID("serial"):null;
        if(identicalPending(target,actor.getUUID(),kind,serial)){
            Suit.message(actor,"Waiting for "+target.getScoreboardName()+" to consent");
            return false;
        }
        if(blockedByPending(target,actor.getUUID(),kind,serial)){
            Suit.message(actor,target.getScoreboardName()+" already has a pending request");
            return false;
        }
        writePending(target,actor.getUUID(),kind,serial,actor.serverLevel().getGameTime()+WINDOW);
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
        expire(target);
        var data=target.getPersistentData();
        UUID approved=approvedRelocator(data);
        UUID suit=approvedSuit(data);
        return approved!=null&&approved.equals(actor.getUUID())
            &&suit!=null&&suit.equals(n.getUUID("serial"))
            &&actor.serverLevel().getGameTime()<=approvedUntil(data);
    }
    static boolean acceptedRescue(ServerPlayer rider,ServerPlayer rescuer){
        if(rider==null||rescuer==null)return false;
        expire(rider);
        var data=rider.getPersistentData();
        if(pending(rider)&&"rescue".equals(pendingKind(data))){
            UUID pending=pendingActor(data);
            return pending!=null&&pending.equals(rescuer.getUUID());
        }
        UUID approved=approvedRescuer(data);
        return approved!=null&&approved.equals(rescuer.getUUID())
            &&rider.serverLevel().getGameTime()<=approvedRescueUntil(data);
    }
    static void respond(ServerPlayer player,int action){
        expire(player);
        if(action==193){override(player);return;}
        var data=player.getPersistentData();
        if(!pending(player)){Suit.message(player,"No pending consent request");return;}
        UUID from=pendingActor(data);
        var other=lookup(player,from);
        String kind=pendingKind(data);
        if(action==192){
            clearPending(player);
            Suit.message(player,"Request denied");
            if(other!=null)Suit.message(other,player.getScoreboardName()+" denied the request");
            return;
        }
        if(action!=191)return;
        if("rescue".equals(kind)){
            if(!(other instanceof ServerPlayer rescuer)||!rescuer.isAlive()||rescuer.distanceToSqr(player)>=36
                ||!(Suit.worn(rescuer).getItem() instanceof Suit)||!rescuer.getPassengers().isEmpty()||rescuer.isPassenger()
                ||from==null||!from.equals(rescuer.getUUID())){
                clearPending(player);Suit.message(player,"Rescue offer expired or blocked");return;
            }
            data.putUUID(APPROVED_RESCUER,from);
            data.putLong(APPROVED_RESCUE_UNTIL,player.serverLevel().getGameTime()+WINDOW);
            clearPending(player);
            if(!player.startRiding(rescuer,true)||player.getVehicle()!=rescuer){
                player.moveTo(rescuer.getX(),rescuer.getY(),rescuer.getZ(),player.getYRot(),player.getXRot());
            }
            Suit.message(player,"Rescue accepted");
            Suit.message(rescuer,player.getScoreboardName()+" accepted transport");
            return;
        }
        if(kind.startsWith("suit")){
            if(from==null){clearPending(player);Suit.message(player,"Relocation request expired or blocked");return;}
            data.putUUID(APPROVED_RELOCATOR,from);
            data.putUUID("foundry_relocator",from);
            if(data.hasUUID(PENDING_SUIT))data.putUUID(APPROVED_SUIT,data.getUUID(PENDING_SUIT));
            else data.remove(APPROVED_SUIT);
            long until=player.serverLevel().getGameTime()+WINDOW;
            data.putLong(APPROVED_UNTIL,until);
            data.putLong("foundry_relocate_until",until);
            Suit.message(player,"Relocation approved for 15 seconds");
            if(other!=null)Suit.message(other,player.getScoreboardName()+" approved frame relocation");
            clearPending(player);
        }
    }
    static void acceptRide(ServerPlayer player){
        expire(player);
        var data=player.getPersistentData();
        if(!pending(player)||!"rescue".equals(pendingKind(data)))return;
        UUID from=pendingActor(data);
        var other=lookup(player,from);
        if(other instanceof ServerPlayer rescuer&&acceptedRescue(player,rescuer))respond(player,191);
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
        var data=owner.getPersistentData();
        if(pending(owner)||approvedRelocator(data)!=null||approvedRescuer(data)!=null){
            clear(owner);
            Suit.message(owner,"Consent override cleared");
            return;
        }
        Suit.message(owner,"Nothing to override");
    }
    static void expire(ServerPlayer player){
        var data=player.getPersistentData();
        long now=player.serverLevel().getGameTime();
        if(pendingUntil(data)>0&&now>pendingUntil(data)){
            boolean had=pending(player);
            clearPending(player);
            if(had)Suit.message(player,"Consent request expired");
        }
        if(approvedUntil(data)>0&&now>approvedUntil(data)){
            data.remove(APPROVED_RELOCATOR);data.remove(APPROVED_SUIT);data.remove(APPROVED_UNTIL);
            data.remove("foundry_relocator");data.remove("foundry_relocate_until");
            if(!pending(player))data.remove(SUIT);
        }
        if(data.hasUUID(APPROVED_RESCUER)&&(approvedRescueUntil(data)<=0||now>approvedRescueUntil(data))){
            data.remove(APPROVED_RESCUER);data.remove(APPROVED_RESCUE_UNTIL);
        }
    }
    static boolean pending(ServerPlayer player){
        var data=player.getPersistentData();
        return pendingActor(data)!=null&&player.serverLevel().getGameTime()<=pendingUntil(data);
    }
    static boolean tryStand(ServerPlayer actor,ArmorStand stand,ItemStack stack){
        if(Suit.allowed(stack,actor)||acceptedSuit(actor,stack))return true;
        requestSuit(actor,stack,"suit");
        return false;
    }
    static boolean blockedByPending(ServerPlayer owner,UUID actor,String kind,UUID serial){
        if(owner==null||!pending(owner))return false;
        var data=owner.getPersistentData();
        UUID current=pendingActor(data);
        String pending=pendingKind(data);
        UUID pendingSuit=data.hasUUID(PENDING_SUIT)?data.getUUID(PENDING_SUIT):null;
        if(current==null)return false;
        if(identicalPending(owner,actor,kind,serial))return false;
        return true;
    }
    static boolean identicalPending(ServerPlayer owner,UUID actor,String kind,UUID serial){
        if(owner==null||!pending(owner))return false;
        var data=owner.getPersistentData();
        UUID current=pendingActor(data);
        String pending=pendingKind(data);
        UUID pendingSuit=data.hasUUID(PENDING_SUIT)?data.getUUID(PENDING_SUIT):null;
        return actor!=null&&current!=null&&current.equals(actor)&&pending!=null&&pending.equals(kind)
            &&((serial==null&&pendingSuit==null)||(serial!=null&&serial.equals(pendingSuit)));
    }
    static void writePending(ServerPlayer target,UUID from,String kind,UUID serial,long until){
        var data=target.getPersistentData();
        data.putUUID(PENDING_ACTOR,from);
        data.putLong(PENDING_UNTIL,until);
        data.putString(PENDING_KIND,kind);
        if(serial!=null)data.putUUID(PENDING_SUIT,serial);else data.remove(PENDING_SUIT);
        if("rescue".equals(kind))data.putUUID(RESCUER,from);
        else data.putUUID("foundry_relocator",from);
        data.putLong("foundry_until",until);
        data.putString(KIND,kind);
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
        clearPending(player);
        var data=player.getPersistentData();
        data.remove(SUIT);
        data.remove(APPROVED_RELOCATOR);data.remove(APPROVED_SUIT);data.remove(APPROVED_UNTIL);
        data.remove(APPROVED_RESCUER);data.remove(APPROVED_RESCUE_UNTIL);
        data.remove("foundry_relocator");data.remove("foundry_relocate_until");
    }
    static void clearPending(ServerPlayer player){
        var data=player.getPersistentData();
        data.remove(PENDING_KIND);data.remove(PENDING_ACTOR);data.remove(PENDING_SUIT);data.remove(PENDING_UNTIL);
        data.remove(RESCUER);data.remove("foundry_until");data.remove(KIND);
        if(approvedRelocator(data)==null)data.remove("foundry_relocator");
    }
    static String pendingKind(CompoundTag data){
        if(data.contains(PENDING_KIND))return data.getString(PENDING_KIND);
        return data.getString(KIND);
    }
    static UUID pendingActor(CompoundTag data){
        if(data.hasUUID(PENDING_ACTOR))return data.getUUID(PENDING_ACTOR);
        if("rescue".equals(data.getString(KIND))&&data.hasUUID(RESCUER))return data.getUUID(RESCUER);
        if(data.getString(KIND).startsWith("suit")&&data.hasUUID("foundry_relocator")&&!data.contains(APPROVED_UNTIL)&&!data.contains("foundry_relocate_until"))
            return data.getUUID("foundry_relocator");
        return null;
    }
    static long pendingUntil(CompoundTag data){
        if(data.contains(PENDING_UNTIL))return data.getLong(PENDING_UNTIL);
        if(data.contains("foundry_until"))return data.getLong("foundry_until");
        return 0;
    }
    static UUID approvedRelocator(CompoundTag data){
        if(data.hasUUID(APPROVED_RELOCATOR))return data.getUUID(APPROVED_RELOCATOR);
        if(data.hasUUID("foundry_relocator")&&data.contains("foundry_relocate_until")&&!data.contains(KIND)&&!data.contains(PENDING_KIND))
            return data.getUUID("foundry_relocator");
        return null;
    }
    static UUID approvedSuit(CompoundTag data){
        if(data.hasUUID(APPROVED_SUIT))return data.getUUID(APPROVED_SUIT);
        if(data.hasUUID(SUIT)&&approvedRelocator(data)!=null)return data.getUUID(SUIT);
        return null;
    }
    static long approvedUntil(CompoundTag data){
        if(data.contains(APPROVED_UNTIL))return data.getLong(APPROVED_UNTIL);
        if(data.contains("foundry_relocate_until"))return data.getLong("foundry_relocate_until");
        return 0;
    }
    static UUID approvedRescuer(CompoundTag data){
        if(data.hasUUID(APPROVED_RESCUER))return data.getUUID(APPROVED_RESCUER);
        return null;
    }
    static long approvedRescueUntil(CompoundTag data){
        if(!data.contains(APPROVED_RESCUE_UNTIL))return 0;
        long until=data.getLong(APPROVED_RESCUE_UNTIL);
        return until>0?until:0;
    }
}
