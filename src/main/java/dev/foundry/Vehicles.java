package dev.foundry;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-authoritative Titan walker physics and contraption seating helpers. */
final class Vehicles {
    static final int TITAN=21;
    static boolean titan(int f){return f==TITAN;}
    static int stanceContacts(Player p){
        var level=p.level();var pos=p.position();int n=0;
        double[][] feet={{.42,0,.42},{.42,0,-.42},{-.42,0,.42},{-.42,0,-.42}};
        for(var foot:feet){
            var ground=BlockPos.containing(pos.x+foot[0],pos.y-.12,pos.z+foot[2]);
            if(Forms.solid(level,ground)||Forms.solid(level,ground.below()))n++;
        }
        return n;
    }
    static boolean stable(Player p){
        return p.onGround()||stanceContacts(p)>=2||p.isPassenger();
    }
    static boolean canStep(Level level,ServerPlayer p,Direction dir){
        var ahead=p.blockPosition().relative(dir);
        if(!level.hasChunkAt(ahead)||!level.hasChunkAt(ahead.above())||!level.hasChunkAt(ahead.above(2)))return false;
        if(!Forms.solid(level,ahead))return false;
        if(Forms.solid(level,ahead.above())||Forms.solid(level,ahead.above(2)))return false;
        var raised=p.getBoundingBox().move(dir.getStepX()*.55,1.02,dir.getStepZ()*.55);
        return level.noCollision(p,raised);
    }
    static Direction walkDir(ServerPlayer p){
        var look=p.getLookAngle();
        if(Math.abs(look.x)>Math.abs(look.z))return look.x>0?Direction.EAST:Direction.WEST;
        return look.z>0?Direction.SOUTH:Direction.NORTH;
    }
    static void tick(ServerPlayer p,CompoundTag n,long now){
        if(!n.getBoolean("on"))return;
        String key=n.contains("shell")?"reserve":"energy";
        boolean sneak=p.isShiftKeyDown();
        int feet=stanceContacts(p);
        n.putInt("titanFeet",feet);
        if(p.getVehicle() instanceof AbstractContraptionEntity vehicle){
            followContraption(p,n,vehicle,now);
            return;
        }
        if(!stable(p)){
            var v=p.getDeltaMovement();
            Operations.motion(p,new Vec3(v.x*.35,Math.max(v.y,-.18),v.z*.35));
            if(now%10==0)n.putInt("heat",Math.min(100,n.getInt("heat")+1));
            return;
        }
        var dir=walkDir(p);
        boolean blocked=p.horizontalCollision||Forms.solid(p.level(),p.blockPosition().relative(dir));
        if(blocked&&!sneak){
            if(canStep(p.level(),p,dir)&&n.getInt(key)>=12){
                var dest=p.position().add(dir.getStepX()*.55,1.02,dir.getStepZ()*.55);
                if(p.level().noCollision(p,p.getBoundingBox().move(dest.subtract(p.position())))){
                    p.teleportTo(dest.x,dest.y,dest.z);
                    p.moveTo(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());
                    n.putInt(key,n.getInt(key)-12);
                    n.putInt("heat",Math.min(100,n.getInt("heat")+3));
                    n.putLong("stepReady",now+8);
                    p.fallDistance=0;
                }
            }
        }
        if(!sneak&&(p.zza!=0||p.xxa!=0||p.getDeltaMovement().horizontalDistanceSqr()>1e-4)){
            var v=p.getDeltaMovement();
            double boost=feet>=3?.22:.14;
            var next=new Vec3(v.x+p.getLookAngle().x*boost,v.y,v.z+p.getLookAngle().z*boost);
            if(next.horizontalDistance()> .42){
                var flat=new Vec3(next.x,0,next.z).normalize().scale(.42);
                next=new Vec3(flat.x,next.y,flat.z);
            }
            var moved=p.getBoundingBox().move(next.x-v.x,0,next.z-v.z);
            if(p.level().noCollision(p,moved))Operations.motion(p,next);
            if(now%8==0){
                if(n.getInt(key)<4){n.putBoolean("on",false);return;}
                n.putInt(key,n.getInt(key)-4);
                n.putInt("heat",Math.min(100,n.getInt("heat")+2));
            }
        }
        if(now%10==0){
            Operations.effect(p,MobEffects.DAMAGE_RESISTANCE,2);
            Operations.effect(p,MobEffects.DAMAGE_BOOST,2);
            if(feet>=3)Operations.effect(p,MobEffects.MOVEMENT_SLOWDOWN,0);
        }
        if(p.fallDistance>2)p.fallDistance*=.35f;
    }
    static void followContraption(ServerPlayer p,CompoundTag n,AbstractContraptionEntity vehicle,long now){
        if(!vehicle.isAlive()||!p.level().hasChunkAt(vehicle.blockPosition())){
            dismount(p);
            return;
        }
        n.putBoolean("docked",true);
        n.putInt("dockVehicle",vehicle.getId());
        if(now%20==0){
            String key=n.contains("shell")?"reserve":"energy";
            if(n.getInt(key)<2){dismount(p);n.putBoolean("on",false);return;}
            n.putInt(key,n.getInt(key)-2);
            n.putInt("heat",Math.min(100,n.getInt("heat")+1));
        }
        p.fallDistance=0;
    }
    static boolean dismount(ServerPlayer p){
        if(!p.isPassenger())return false;
        var ride=p.getVehicle();
        Vec3 land=p.position();
        if(ride instanceof AbstractContraptionEntity vehicle)land=safeLanding(vehicle,p);
        p.stopRiding();
        if(p.level().noCollision(p,AABB.ofSize(land.add(0,.9,0),.7,1.8,.7)))p.teleportTo(land.x,land.y,land.z);
        var stack=Suit.worn(p);
        if(stack.getItem() instanceof Suit){
            var n=Suit.read(stack);n.remove("docked");n.remove("dockVehicle");Suit.save(stack,n);
        }
        Suit.message(p,"Dismounted");
        return true;
    }
    static Vec3 safeLanding(AbstractContraptionEntity vehicle,Player p){
        Vec3 origin=MovingDock.worldPoint(vehicle,vehicle.blockPosition());
        for(var dir:Direction.Plane.HORIZONTAL){
            var guess=origin.add(dir.getStepX()*1.4,0,dir.getStepZ()*1.4);
            var pos=BlockPos.containing(guess);
            if(!p.level().hasChunkAt(pos))continue;
            if(p.level().noCollision(p,AABB.ofSize(guess.add(0,.9,0),.7,1.8,.7))
                &&(Forms.solid(p.level(),pos.below())||Forms.solid(p.level(),pos)))
                return new Vec3(pos.getX()+.5,Math.max(guess.y,pos.getY()),pos.getZ()+.5);
        }
        return vehicle.position().add(0,1.1,0);
    }
    static boolean contraptionSafe(AbstractContraptionEntity vehicle,BlockPos local){
        if(vehicle==null||!vehicle.isAlive()||vehicle.getContraption()==null)return false;
        if(!vehicle.level().hasChunkAt(vehicle.blockPosition()))return false;
        return vehicle.getContraption().getBlocks().containsKey(local)||local.equals(BlockPos.ZERO);
    }
}
