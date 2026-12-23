package dev.foundry;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import java.util.UUID;

final class MovingDock extends MovingInteractionBehaviour {
    static void register(){REGISTRY.register(Foundry.block("hangar"),new MovingDock());}
    static boolean sableLoaded(){return Integrations.sable();}
    static Vec3 worldPoint(AbstractContraptionEntity vehicle,BlockPos local){
        Vec3 point=vehicle.toGlobalVector(Vec3.atCenterOf(local),1f);
        if(!sableLoaded())return point;
        return sablePoint(vehicle,local,point);
    }
    static Vec3 sablePoint(AbstractContraptionEntity vehicle,BlockPos local,Vec3 fallback){
        try{
            Class<?> type=Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            for(var method:type.getMethods()){
                if(!method.getName().toLowerCase().contains("global")&&!method.getName().toLowerCase().contains("world"))continue;
                if(method.getParameterCount()==2&&method.getParameterTypes()[0].isInstance(vehicle)){
                    Object out=method.invoke(null,vehicle,local);
                    if(out instanceof Vec3 v)return v;
                }
            }
        }catch(Throwable ignored){}
        return fallback;
    }
    static int emptySeat(AbstractContraptionEntity vehicle,BlockPos hangar){
        if(vehicle==null||vehicle.getContraption()==null)return -1;
        var body=vehicle.getContraption();
        var seats=body.getSeats();
        for(int i=0;i<seats.size();i++){
            if(seats.get(i).distManhattan(hangar)==1&&!body.getSeatMapping().containsValue(i))return i;
        }
        return -1;
    }
    static boolean canDock(Player pilot,AbstractContraptionEntity vehicle,BlockPos pos){
        if(pilot==null||vehicle==null||pos==null)return false;
        if(!(Suit.worn(pilot).getItem() instanceof Suit)||!Suit.allowed(Suit.worn(pilot),pilot))return false;
        if(pilot.isSpectator()||!pilot.isAlive())return false;
        if(!Vehicles.contraptionSafe(vehicle,pos))return false;
        if(pilot.distanceToSqr(worldPoint(vehicle,pos))>36)return false;
        UUID owner=hangarOwner(vehicle,pos);
        if(owner!=null&&!owner.equals(pilot.getUUID()))return false;
        return true;
    }
    static UUID hangarOwner(AbstractContraptionEntity vehicle,BlockPos pos){
        if(vehicle==null||vehicle.getContraption()==null)return null;
        try{
            var be=vehicle.getContraption().getBlockEntityClientSide(pos);
            if(be instanceof Depot depot)return depot.owner;
        }catch(Throwable ignored){}
        if(vehicle.level().getBlockEntity(pos) instanceof Depot depot)return depot.owner;
        return null;
    }
    static boolean dock(Player pilot,AbstractContraptionEntity vehicle,BlockPos pos){
        if(!canDock(pilot,vehicle,pos))return false;
        if(pilot.isPassenger()){
            if(pilot instanceof ServerPlayer sp)Vehicles.dismount(sp);
            return true;
        }
        int seat=emptySeat(vehicle,pos);
        if(seat<0){
            Suit.message(pilot,"Install an empty Create seat next to this hangar");
            return false;
        }
        vehicle.addSittingPassenger(pilot,seat);
        var stack=Suit.worn(pilot);
        var n=Suit.read(stack);
        n.putBoolean("docked",true);
        n.putInt("dockVehicle",vehicle.getId());
        n.putLong("dockHangar",pos.asLong());
        Suit.save(stack,n);
        Suit.message(pilot,sableLoaded()?"Docked • Sable transform armed":"Docked on contraption");
        return true;
    }
    @Override public boolean handlePlayerInteraction(Player pilot,InteractionHand hand,BlockPos pos,AbstractContraptionEntity vehicle){
        if(pilot.level().isClientSide)return Suit.worn(pilot).getItem() instanceof Suit;
        if(pilot.isPassenger()&&pilot.getVehicle()==vehicle){
            if(pilot instanceof ServerPlayer sp)return Vehicles.dismount(sp);
        }
        if(!canDock(pilot,vehicle,pos))return false;
        return dock(pilot,vehicle,pos);
    }
}
