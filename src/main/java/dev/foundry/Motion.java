package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;

/** Client-readable motion cues derived from synchronized suit state and local entity pose. */
final class Motion {
    static final Cue NONE=new Cue("assembly",0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,0,0);
    static final class Memory {
        boolean worn,shell,onGround=true;
        int form,integrity=100,energy,heat,reactor,duration;
        final int[] parts=new int[8];
        float cloak,landing,exit,packed,dock,charge,repair,refit,retract,eject,reform;
        long seen;
    }
    record Sample(
        int form,boolean on,boolean camo,boolean open,boolean shell,boolean cargo,
        int flight,int heat,int integrity,int duration,
        boolean onGround,boolean crouch,boolean sprint,boolean water,boolean collide,boolean passenger,boolean stand,
        boolean hangar,boolean pad,boolean docked,
        float walk,float amount,float age,float vy,
        float landing,float cloak,float exit,float packed,float dock,float charge,float repair,float refit,
        float retract,float eject,float reform,boolean limited
    ){}
    record Cue(
        String pose,
        float idle,float jump,float fall,float land,float hover,float flight,float climb,
        float exit,float packed,float dock,float charge,float repair,float refit,
        float fins,float cargo,float rollers,float retract,float reform,float eject,float cloak,float heat,
        float bodyY,float bodyPitch,float squash,float alpha,float visor
    ){
        boolean active(String id){return pose.equals(id)||switch(id){
            case "idle"->idle>0;case "jump"->jump>0;case "fall"->fall>0;case "landing"->land>0;
            case "hover"->hover>0;case "flight"->flight>0;case "climb"->climb>0;case "exit"->exit>0;
            case "case"->packed>0;case "docking"->dock>0;case "charging"->charge>0;case "repair"->repair>0;
            case "refit"->refit>0;case "fins"->fins>0;case "cargo"->cargo>0;case "rollers"->rollers>0;
            case "nano-retract"->retract>0;case "reform"->reform>0;case "ejection"->eject>0;
            case "cloak"->cloak>0;case "heat"->heat>0;default->false;};}
    }
    private static final Map<UUID,Memory> MEMORIES=new java.util.concurrent.ConcurrentHashMap<>();
    static Memory memory(LivingEntity pilot){return MEMORIES.computeIfAbsent(pilot.getUUID(),id->new Memory());}
    static void forget(UUID id){if(id!=null)MEMORIES.remove(id);}
    static void clear(){MEMORIES.clear();}
    static int remembered(){return MEMORIES.size();}
    static Cue observe(LivingEntity pilot,Catalog.Form form,CompoundTag n,float walk,float amount,float age,float pt,boolean limited){
        var mem=memory(pilot);
        long now=pilot.level().getGameTime();
        if(mem.seen!=now){advance(mem,pilot,form,n,now);mem.seen=now;}
        return classify(sample(pilot,form,n,walk,amount,age,pt,limited,mem));
    }
    static Sample sample(LivingEntity pilot,Catalog.Form form,CompoundTag n,float walk,float amount,float age,float pt,boolean limited,Memory mem){
        var level=pilot.level();
        boolean stand=pilot instanceof ArmorStand;
        boolean hangar=stand&&level.getBlockState(pilot.blockPosition().below()).is(Foundry.block("hangar"));
        boolean pad=level.getBlockState(pilot.blockPosition().below()).is(Foundry.block("charging_pad"));
        boolean docked=pilot.isPassenger()||nearDock(level,pilot.blockPosition());
        boolean cargo=n.contains("cargo")||form.index()==7&&pilot instanceof Player p&&p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu;
        return new Sample(form.index(),n.getBoolean("on"),n.getBoolean("camo"),n.getBoolean("open"),n.contains("shell"),cargo,
            n.getInt("flight"),n.getInt("heat"),n.getInt("integrity"),Math.max(1,n.getInt("duration")),
            pilot.onGround(),pilot.isCrouching(),pilot.isSprinting(),pilot.isInWater(),pilot.horizontalCollision||form.index()==8&&!level.getBlockState(pilot.blockPosition().above(2)).isAir(),
            pilot.isPassenger(),stand,hangar,pad,docked,walk,amount,age,(float)pilot.getDeltaMovement().y,
            mem.landing,mem.cloak,mem.exit,mem.packed,mem.dock,mem.charge,mem.repair,mem.refit,mem.retract,mem.eject,mem.reform,limited);
    }
    static Cue classify(Sample s){
        float damp=s.limited?0:1;
        float idle=0,jump=0,fall=0,land=s.landing,hover=0,flight=0,climb=0;
        float fins=0,cargo=s.cargo||s.form==7&&s.on?1:0,rollers=0;
        boolean flying=s.on&&(s.form==5||s.form==17||s.form==25)&&!s.onGround&&!s.water;
        boolean climbing=s.on&&(s.form==0||s.form==8)&&s.collide&&!s.crouch;
        if(flying&&s.flight==1)hover=1;else if(flying)flight=1;
        else if(climbing)climb=1;
        else if(!s.onGround&&!s.water&&s.vy>.08f)jump=Mth.clamp(s.vy,0,1);
        else if(!s.onGround&&!s.water&&s.vy<-.08f)fall=Mth.clamp(-s.vy,0,1);
        else if(s.onGround&&s.amount<.12f&&!s.crouch)idle=1;
        if(s.form==4||s.form==24)fins=s.water||s.on?1:.35f;
        if(s.form==13&&s.onGround&&(s.amount>.08f||s.on))rollers=Mth.clamp(.35f+s.amount,0,1);
        float heat=s.heat>=40?Mth.clamp((s.heat-40)/55f,0,1):0;
        float cloak=s.form==3&&s.on&&!s.camo?Math.max(s.cloak,.15f):s.cloak;
        String pose="idle";
        if(s.eject>0)pose="ejection";
        else if(s.retract>0)pose="nano-retract";
        else if(s.packed>0)pose="case";
        else if(s.exit>0)pose="exit";
        else if(s.dock>0||s.hangar||s.docked&&s.stand)pose="docking";
        else if(hover>0)pose="hover";
        else if(flight>0)pose="flight";
        else if(climb>0)pose="climb";
        else if(jump>0)pose="jump";
        else if(fall>0)pose="fall";
        else if(land>0)pose="landing";
        else if(s.crouch)pose="crouch";
        else if(s.water)pose="swim";
        else if(s.amount>.45f)pose="run";
        else if(s.amount>.12f)pose="walk";
        float bodyY=0,pitch=0,squash=1;
        if(damp>0){
            bodyY+=idle*(float)Math.sin(s.age*.09f)*.012f;
            bodyY+=jump*.08f;pitch-=jump*8;
            bodyY-=fall*.04f;pitch+=fall*10;
            squash-=land*.08f;bodyY-=land*.05f;
            bodyY+=hover*(.04f+(float)Math.sin(s.age*.16f)*.02f);
            pitch+=flight*(s.flight==2?18:10);bodyY+=flight*.02f;
            pitch-=climb*12;bodyY+=climb*.03f;
            bodyY-=s.dock*.06f;squash-=s.packed*.12f;
            bodyY+=s.eject*.05f;
        }
        float alpha=1-cloak*(s.limited?.35f:.92f);
        float visor=Mth.clamp(idle*.15f+jump*.4f+fall*.35f+land*.5f+hover*.45f+flight*.55f+climb*.4f
            +s.exit+s.packed+s.dock+s.charge*.7f+s.repair*.7f+s.refit*.6f+s.retract+s.reform*.6f+s.eject+cloak+heat,0,1);
        return new Cue(pose,idle*damp,jump*damp,fall*damp,land*damp,hover*damp,flight*damp,climb*damp,
            s.exit*damp,s.packed*damp,Math.max(s.dock,s.hangar?1:0)*damp,s.charge,s.repair,s.refit,
            fins*damp,cargo,rollers*damp,s.retract*damp,s.reform,s.eject*damp,cloak,heat,
            bodyY,pitch,squash,alpha,visor);
    }
    static void advance(Memory mem,LivingEntity pilot,Catalog.Form form,CompoundTag n,long now){
        boolean worn=Suit.worn(pilot).getItem() instanceof Suit;
        int energy=n.getInt(n.contains("shell")?"reserve":"energy");
        int integrity=n.getInt("integrity");
        if(mem.worn&&!worn){
            if(mem.form==22||mem.shell)mem.retract=1;else mem.exit=1;
            if(pilot instanceof Player p&&holdingPacked(p))mem.packed=1;
        }
        if(!mem.shell&&n.contains("shell"))mem.dock=1;
        if(mem.shell&&!n.contains("shell")&&worn)mem.eject=1;
        if(n.getInt("duration")==30&&n.getLong("ready")>now&&mem.shell)mem.eject=Math.max(mem.eject,.8f);
        if(integrity>mem.integrity){mem.repair=1;if(form.index()==22||mem.form==22)mem.reform=1;}
        if(energy>mem.energy)mem.charge=1;
        if(n.getInt("reactor")!=mem.reactor)mem.refit=1;
        for(int i=0;i<8;i++){
            int part=n.contains("part"+i)?n.getInt("part"+i):form.index();
            if(mem.parts[i]!=0&&mem.parts[i]!=part)mem.refit=1;
            mem.parts[i]=part;
        }
        if(pilot.level().getBlockState(pilot.blockPosition().below()).is(Foundry.block("charging_pad"))
            ||nearCharge(pilot.level(),pilot.blockPosition()))mem.charge=Math.max(mem.charge,.55f);
        if(pilot instanceof ArmorStand&&pilot.tickCount<18){
            if(pilot.level().getBlockState(pilot.blockPosition().below()).is(Foundry.block("hangar")))mem.dock=1;
            else mem.exit=Math.max(mem.exit,.7f);
        }
        boolean grounded=pilot.onGround();
        if(!mem.onGround&&grounded)mem.landing=1;
        mem.onGround=grounded;
        boolean cloak=form.index()==3&&n.getBoolean("on")&&!n.getBoolean("camo");
        mem.cloak=Mth.clamp(mem.cloak+(cloak?.12f:-.12f),0,1);
        mem.landing=decay(mem.landing,.14f);mem.exit=decay(mem.exit,.08f);mem.packed=decay(mem.packed,.08f);
        mem.dock=decay(mem.dock,.07f);mem.charge=decay(mem.charge,.05f);mem.repair=decay(mem.repair,.06f);
        mem.refit=decay(mem.refit,.08f);mem.retract=decay(mem.retract,.07f);mem.eject=decay(mem.eject,.06f);
        mem.reform=decay(mem.reform,.04f);
        mem.worn=worn;mem.shell=n.contains("shell");mem.form=form.index();
        mem.integrity=integrity;mem.energy=energy;mem.heat=n.getInt("heat");
        mem.reactor=n.getInt("reactor");mem.duration=n.getInt("duration");
    }
    static float decay(float value,float step){return value<=step?0:value-step;}
    static boolean holdingPacked(Player p){
        for(ItemStack stack:List.of(p.getMainHandItem(),p.getOffhandItem()))
            if(stack.is(Foundry.item("suitcase"))&&Suit.read(stack).contains("packed"))return true;
        return false;
    }
    static boolean nearDock(Level level,BlockPos pos){
        for(BlockPos at:BlockPos.betweenClosed(pos.offset(-2,-1,-2),pos.offset(2,2,2))){
            if(!level.hasChunkAt(at))continue;
            if(level.getBlockState(at).is(Foundry.block("hangar"))||level.getBlockState(at).is(Foundry.GANTRY.get()))return true;
        }
        return false;
    }
    static boolean nearCharge(Level level,BlockPos pos){
        for(BlockPos at:BlockPos.betweenClosed(pos.offset(-6,-2,-6),pos.offset(6,3,6))){
            if(!level.hasChunkAt(at))continue;
            BlockEntity be=level.getBlockEntity(at);
            if(be instanceof Depot depot&&depot.kind==1&&depot.enabled)return true;
            if(level.getBlockState(at).is(Foundry.block("charging_pad")))return true;
        }
        return false;
    }
    static int tint(int tint,Cue cue,float age){
        int a=Mth.clamp((int)(cue.alpha*255),24,255);
        int rgb=tint&0xffffff;
        if(cue.heat>0){
            int r=Math.min(255,((rgb>>16)&255)+(int)(cue.heat*70));
            int g=Math.max(0,((rgb>>8)&255)-(int)(cue.heat*20));
            rgb=r<<16|g<<8|(rgb&255);
        }
        if(cue.charge>0){
            int pulse=(int)((.5f+.5f*Mth.sin(age*.35f))*cue.charge*40);
            int b=Math.min(255,(rgb&255)+pulse);int g=Math.min(255,((rgb>>8)&255)+pulse/2);
            rgb=(rgb&0xff0000)|g<<8|b;
        }
        if(cue.repair>0||cue.reform>0){
            int lift=(int)((cue.repair+cue.reform)*28);
            rgb=Math.min(255,((rgb>>16)&255)+lift)<<16|Math.min(255,((rgb>>8)&255)+lift)<<8|Math.min(255,(rgb&255)+lift);
        }
        return a<<24|rgb;
    }
}
