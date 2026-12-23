package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Server-side M2A form mechanics: barriers, stealth, foot contact. */
final class Forms {
    static boolean barrierForm(int f){return f==14||f==29;}
    static int barrierRadius(int f){return f==29?8:6;}
    static int barrierMaxHp(int f){return f==29?96:48;}
    static int barrierLife(int f){return f==29?400:240;}
    static void clearBarrier(CompoundTag n){
        n.remove("barrier");n.remove("barrierHp");n.remove("barrierRadius");n.remove("barrierUntil");
    }
    static boolean barrierLive(CompoundTag n,long now){
        return n.getBoolean("barrier")&&n.getInt("barrierHp")>0&&now<=n.getLong("barrierUntil");
    }
    static void deployBarrier(ServerPlayer p,CompoundTag n,int f,long now){
        if(!barrierForm(f))return;
        String key=n.contains("shell")?"reserve":"energy";
        if(n.getInt(key)<80){Suit.message(p,"Barrier needs 80 FE");return;}
        n.putInt(key,n.getInt(key)-80);
        n.putBoolean("barrier",true);
        n.putInt("barrierHp",barrierMaxHp(f));
        n.putInt("barrierRadius",barrierRadius(f));
        n.putLong("barrierUntil",now+barrierLife(f));
        Suit.message(p,(f==29?"Aegis":"Sentinel")+" barrier online • "+barrierRadius(f)+" m");
    }
    static void tickBarrier(ServerPlayer p,CompoundTag n,int f,long now){
        if(!barrierForm(f)||!n.getBoolean("on")){clearBarrier(n);Suit.save(Suit.worn(p),n);return;}
        if(!barrierLive(n,now)){
            if(n.getBoolean("barrier")){clearBarrier(n);Suit.save(Suit.worn(p),n);Suit.message(p,"Barrier collapsed");}
            return;
        }
        String key=n.contains("shell")?"reserve":"energy";
        if(now%10==0){
            int drain=f==29?6:4;
            if(n.getInt(key)<drain){clearBarrier(n);n.putBoolean("on",false);return;}
            n.putInt(key,n.getInt(key)-drain);
            n.putInt("heat",Math.min(100,n.getInt("heat")+(f==29?2:1)));
        }
        intercept(p,n);
    }
    static boolean covered(ServerPlayer owner,CompoundTag n,LivingEntity victim,long now){
        if(!barrierLive(n,now)||!n.getBoolean("on"))return false;
        double r=Math.max(1,n.getInt("barrierRadius"));
        return owner.distanceToSqr(victim)<=r*r;
    }
    static float absorb(ServerPlayer victim,float amount,DamageSource source){
        if(amount<=0||!(victim.level() instanceof ServerLevel level))return amount;
        long now=level.getGameTime();
        float left=amount;
        for(var owner:level.getEntitiesOfClass(ServerPlayer.class,victim.getBoundingBox().inflate(10))){
            var stack=Suit.worn(owner);
            if(!(stack.getItem() instanceof Suit)||!Suit.allowed(stack,owner))continue;
            var n=Suit.read(stack);int f=Suit.active(stack).index();
            if(!barrierForm(f)||!covered(owner,n,victim,now))continue;
            if(source.getEntity()==owner||source.getDirectEntity()==owner)continue;
            int hp=n.getInt("barrierHp");
            float blocked=Math.min(left,Math.max(1,hp/8f));
            int cost=Math.max(1,(int)Math.ceil(blocked*2));
            n.putInt("barrierHp",Math.max(0,hp-cost));
            String key=n.contains("shell")?"reserve":"energy";
            n.putInt(key,Math.max(0,n.getInt(key)-cost*3));
            Suit.save(stack,n);
            left=Math.max(0,left-blocked);
            if(n.getInt("barrierHp")<=0){clearBarrier(n);Suit.save(stack,n);Suit.message(owner,"Barrier shattered");}
            if(left<=0)break;
        }
        return left;
    }
    static void intercept(ServerPlayer owner,CompoundTag n){
        if(!(owner.level() instanceof ServerLevel level)||!barrierLive(n,level.getGameTime()))return;
        double r=Math.max(1,n.getInt("barrierRadius"));
        var box=owner.getBoundingBox().inflate(r+1);
        for(var shot:level.getEntitiesOfClass(Projectile.class,box)){
            if(!shot.isAlive()||shot.getOwner()==owner)continue;
            if(owner.distanceToSqr(shot)>r*r)continue;
            shot.discard();
            n.putInt("barrierHp",Math.max(0,n.getInt("barrierHp")-4));
            String key=n.contains("shell")?"reserve":"energy";
            n.putInt(key,Math.max(0,n.getInt(key)-12));
            Suit.save(Suit.worn(owner),n);
            if(n.getInt("barrierHp")<=0){clearBarrier(n);Suit.save(Suit.worn(owner),n);break;}
        }
    }
    static boolean cloaked(Player p){
        var stack=Suit.worn(p);
        if(!(stack.getItem() instanceof Suit)||!Suit.allowed(stack,p))return false;
        var n=Suit.read(stack);
        return Suit.active(stack).index()==3&&n.getBoolean("on")&&!n.getBoolean("camo")&&n.getInt("heat")<95&&n.getInt("integrity")>0;
    }
    static boolean camouflaged(Player p){
        var stack=Suit.worn(p);
        if(!(stack.getItem() instanceof Suit)||!Suit.allowed(stack,p))return false;
        var n=Suit.read(stack);
        return Suit.active(stack).index()==3&&n.getBoolean("on")&&n.getBoolean("camo")&&n.getInt("heat")<95;
    }
    static void breakCloak(ServerPlayer p,String reason){
        var stack=Suit.worn(p);
        if(!(stack.getItem() instanceof Suit)||Suit.active(stack).index()!=3)return;
        var n=Suit.read(stack);
        if(!n.getBoolean("on"))return;
        n.putBoolean("on",false);
        n.putLong("cloakReady",p.level().getGameTime()+40);
        n.putInt("heat",Math.min(100,n.getInt("heat")+8));
        Suit.save(stack,n);
        Suit.message(p,"Cloak dropped • "+reason);
    }
    static boolean cloakReady(CompoundTag n,long now){return now>=n.getLong("cloakReady");}
    static void tickWraith(ServerPlayer p,CompoundTag n,long now){
        if(!n.getBoolean("on"))return;
        String key=n.contains("shell")?"reserve":"energy";
        if(now%8==0&&!(Foundry.FREE_CLOAK.get()&&!n.getBoolean("camo"))){
            int extra=n.getBoolean("camo")?2:5;
            if(n.getInt(key)<extra){n.putBoolean("on",false);return;}
            n.putInt(key,n.getInt(key)-extra);
        }
        if(now%10==0)n.putInt("heat",Math.min(100,n.getInt("heat")+(n.getBoolean("camo")?1:3)));
        if(p.isSprinting()&&!n.getBoolean("camo")&&now%20==0)n.putInt("heat",Math.min(100,n.getInt("heat")+2));
        if(p.fallDistance>2)p.fallDistance*=.45f;
    }
    static void tickOverseer(ServerPlayer p,CompoundTag n,long now){
        if(!n.getBoolean("on"))return;
        if(now%10==0)Operations.effect(p,net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,1);
        int jobs=0;
        for(int i=0;i<3;i++)if(n.getInt("drone"+i)>0&&n.getInt("drone"+i)<5)jobs++;
        if(jobs>0&&now%20==0){
            n.putInt("heat",Math.min(100,n.getInt("heat")+jobs));
            if(n.getInt("reserve")<jobs*8){n.putBoolean("on",false);return;}
            n.putInt("reserve",n.getInt("reserve")-jobs*8);
        }
    }
    static boolean solid(Level level,BlockPos pos){
        if(!level.hasChunkAt(pos))return false;
        BlockState state=level.getBlockState(pos);
        return !state.isAir()&&state.isCollisionShapeFullBlock(level,pos);
    }
    static int footContacts(Player p){
        var level=p.level();var pos=p.position();int n=0;
        double[][] feet={{.34,0,.34},{.34,0,-.34},{-.34,0,.34},{-.34,0,-.34}};
        for(var foot:feet){
            var ground=BlockPos.containing(pos.x+foot[0],pos.y-.08,pos.z+foot[2]);
            boolean hit=solid(level,ground);
            if(!hit)for(var dir:Direction.Plane.HORIZONTAL){
                var wall=BlockPos.containing(pos.x+foot[0]+dir.getStepX()*.42,pos.y+.35,pos.z+foot[2]+dir.getStepZ()*.42);
                if(solid(level,wall)){hit=true;break;}
            }
            if(hit)n++;
        }
        return n;
    }
    static Vec3 wallNormal(Player p){
        var level=p.level();var pos=p.position();
        Vec3 n=Vec3.ZERO;
        for(var dir:Direction.Plane.HORIZONTAL){
            var wall=BlockPos.containing(pos.x+dir.getStepX()*.55,pos.y+.4,pos.z+dir.getStepZ()*.55);
            if(solid(level,wall))n=n.add(-dir.getStepX(),0,-dir.getStepZ());
        }
        return n.lengthSqr()<1e-4?Vec3.ZERO:n.normalize();
    }
    static void traverse(ServerPlayer p,CompoundTag n,boolean sneak){
        if(sneak)return;
        int feet=footContacts(p);
        var wall=wallNormal(p);
        boolean climbing=feet>=2&&(p.horizontalCollision||wall.lengthSqr()>0||!p.onGround());
        var v=p.getDeltaMovement();
        if(climbing){
            double lift=p.getXRot()<-20?.28:.22;
            var next=new Vec3(v.x*.55+wall.x*.04,Math.max(v.y,lift),v.z*.55+wall.z*.04);
            if(next.length()>1.15)next=next.normalize().scale(1.15);
            var moved=p.getBoundingBox().move(next);
            if(p.level().noCollision(p,moved)||p.level().noCollision(p,p.getBoundingBox().move(0,next.y,0)))
                Operations.motion(p,next);
            n.putInt("heat",Math.min(100,n.getInt("heat")+1));
        }else if(feet>=3&&!p.onGround()&&v.y<0){
            Operations.motion(p,new Vec3(v.x,Math.max(v.y,-.08),v.z));
        }
    }
    @SubscribeEvent public static void target(LivingChangeTargetEvent e){
        if(e.getNewAboutToBeSetTarget() instanceof Player p){
            if(cloaked(p))e.setNewAboutToBeSetTarget(null);
            else if(camouflaged(p)&&e.getEntity().distanceTo(p)>7)e.setNewAboutToBeSetTarget(null);
        }
    }
    @SubscribeEvent public static void visibility(LivingEvent.LivingVisibilityEvent e){
        if(e.getEntity() instanceof Player p){
            if(cloaked(p))e.modifyVisibility(0);
            else if(camouflaged(p))e.modifyVisibility(.4);
        }
    }
    @SubscribeEvent public static void attack(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&cloaked(p))breakCloak(p,"attack");
    }
}
