package dev.foundry;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class Training {
    static final String[] MODES={"Flight","Climb","Underwater","Obstacle"};
    static final String KEY="foundry_course";
    static boolean start(ServerPlayer p,Depot gate){
        if(!(Suit.worn(p).getItem() instanceof Suit)||!Suit.allowed(Suit.worn(p),p)){
            Suit.message(p,"Equip a frame for training");return false;
        }
        CompoundTag run=new CompoundTag();
        run.putLong("start",p.level().getGameTime());run.putLong("gate",gate.getBlockPos().asLong());
        run.putString("dimension",p.level().dimension().location().toString());
        run.putInt("mode",gate.course);run.putInt("count",gate.stages);run.putInt("gap",gate.spacing);
        run.putInt("direction",p.getDirection().get2DDataValue());
        for(int i=0;i<gate.stages;i++){
            var pos=checkpoint(run,i);
            if(p.level().isOutsideBuildHeight(pos)||!p.level().getWorldBorder().isWithinBounds(pos)){
                Suit.message(p,"Course outside world limits");return false;
            }
        }
        p.getPersistentData().put(KEY,run);return true;
    }
    static BlockPos checkpoint(CompoundTag t,int index){
        var pos=BlockPos.of(t.getLong("gate"));var dir=Direction.from2DDataValue(t.getInt("direction"));
        int gap=t.getInt("gap"),side=index%2==0?1:-1;
        var step=pos.relative(dir,(index+1)*gap);
        return switch(t.getInt("mode")){
            case 0 -> step.above(3+index%3*2).relative(dir.getClockWise(),side*2);
            case 1 -> pos.relative(dir).above((index+1)*gap);
            case 2 -> step.below(1+index%2).relative(dir.getClockWise(),side);
            default -> step.above(1+index%2).relative(dir.getClockWise(),side*2);
        };
    }
    static void tick(ServerPlayer p){
        var data=p.getPersistentData();if(!data.contains(KEY))return;
        var run=data.getCompound(KEY);var l=p.serverLevel();long ticks=l.getGameTime()-run.getLong("start");
        var gate=BlockPos.of(run.getLong("gate"));
        if(!l.dimension().location().toString().equals(run.getString("dimension"))||ticks>3600||!l.hasChunkAt(gate)
            ||!l.getBlockState(gate).is(Foundry.block("trial_gate"))||!(Suit.worn(p).getItem() instanceof Suit)){
            data.remove(KEY);Suit.message(p,"Training cancelled");return;
        }
        int i=run.getInt("index"),mode=run.getInt("mode"),count=run.getInt("count");
        var target=checkpoint(run,i).getCenter();
        boolean valid=switch(mode){case 0->!p.onGround()&&!p.isInWater();case 1->p.horizontalCollision;case 2->p.isUnderWater();default->true;};
        if(p.position().distanceToSqr(target)<2.25&&valid){
            run.putInt("index",++i);p.playSound(Foundry.sound("click"),.7f,1.5f);
            if(i==count){
                data.remove(KEY);Suit.message(p,MODES[mode]+" complete in "+ticks/20.0+" s");
            }
            return;
        }
        if(ticks%10!=0)return;
        Suit.message(p,MODES[mode]+" "+(i+1)+"/"+count+" • "+BlockPos.containing(target).toShortString()+" • "+ticks/20+" s");
        var dir=Direction.from2DDataValue(run.getInt("direction")).getClockWise();
        var lateral=Vec3.atLowerCornerOf(dir.getNormal());
        for(int k=0;k<12;k++){
            double a=k*Math.PI/6;
            var point=target.add(lateral.scale(Math.cos(a))).add(0,Math.sin(a),0);
            l.sendParticles(p,ParticleTypes.ELECTRIC_SPARK,false,point.x,point.y,point.z,1,0,0,0,0);
        }
    }
}
