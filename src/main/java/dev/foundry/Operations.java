package dev.foundry;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.*;
import java.util.*;

public final class Operations {
    static boolean place(Player p,ItemStack stack,Vec3 pos,float yaw){
        var level=p.level();
        if(!level.noCollision(p,AABB.ofSize(pos.add(0,.98,0),.7,1.94,.7)))return false;
        Suit.init(stack,p);
        var n=Suit.read(stack);n.putBoolean("open",false);n.putBoolean("on",false);Suit.save(stack,n);
        var stand=new ArmorStand(level,pos.x,pos.y,pos.z);
        stand.setYRot(yaw);stand.setYBodyRot(yaw);stand.setInvisible(true);stand.setNoBasePlate(true);
        stand.setInvulnerable(true);stand.addTag("foundry_stand");
        stand.setItemSlot(EquipmentSlot.CHEST,stack);
        return level.addFreshEntity(stand);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteractSpecific e){
        if(e.getTarget() instanceof ArmorStand a&&a.getTags().contains("foundry_stand")){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=InteractionHand.MAIN_HAND||p.isSpectator())return;
            var stack=Suit.worn(a);
            if(!Consent.tryStand(p,a,stack))return;
            var n=Suit.read(stack);
            if(p.isShiftKeyDown()){
                if(p.getInventory().getFreeSlot()<0)return;
                String tx=Ledger.get(p).begin(p,"suit_transfer",Ledger.suitPayload(p,stack));
                a.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);a.discard();
                if(!p.getInventory().add(stack)){Recovery.get(p).store(p,stack);Ledger.get(p).rollback(tx);return;}
                Ledger.get(p).commit(tx);return;
            }
            n.putBoolean("open",!n.getBoolean("open"));Suit.save(stack,n);
            a.getPersistentData().putUUID("pilot",p.getUUID());a.getPersistentData().putLong("timeout",a.level().getGameTime()+200);
            Suit.message(p,n.getBoolean("open")?"Walk forward into the rear hatch":"Hatch closed");
        }
    }
    @SubscribeEvent public static void protect(PlayerInteractEvent.EntityInteract e){
        if(e.getTarget().getTags().contains("foundry_stand"))e.setCanceled(true);
        if(e.getTarget() instanceof ServerPlayer pilot&&e.getEntity() instanceof ServerPlayer p&&p.isShiftKeyDown()){
            var data=p.getPersistentData();
            Consent.expire(p);
            if(p.getPersistentData().hasUUID("foundry_rescuer")&&pilot.getUUID().equals(p.getPersistentData().getUUID("foundry_rescuer"))){
                Dispatch.rescue(p,false);e.setCanceled(true);
            }
        }
    }
    @SubscribeEvent public static void stand(EntityTickEvent.Post e){
        if(e.getEntity() instanceof Display.ItemDisplay d&&d.level() instanceof ServerLevel world&&d.getTags().contains("foundry_service")){Field.drone(d,world);return;}
        if(e.getEntity() instanceof Display.ItemDisplay piece&&piece.level() instanceof ServerLevel world&&piece.getTags().contains("foundry_piece")){Pieces.tick(piece,world);return;}
        if(!(e.getEntity() instanceof ArmorStand a)||!(a.level() instanceof ServerLevel l)||!a.getTags().contains("foundry_stand"))return;
        var d=a.getPersistentData();if(!d.hasUUID("pilot"))return;
        var s=Suit.worn(a);var n=Suit.read(s);
        if(!n.getBoolean("open")||l.getGameTime()>d.getLong("timeout")){
            n.putBoolean("open",false);Suit.save(s,n);d.remove("pilot");return;
        }
        Player p=l.getPlayerByUUID(d.getUUID("pilot"));
        if(p==null||!p.isAlive()||p.isSpectator()||!Suit.worn(p).isEmpty())return;
        var offset=p.position().subtract(a.position());var front=Vec3.directionFromRotation(0,a.getYRot());
        double forward=offset.dot(front);
        if(forward<-.48&&forward>-2&&offset.horizontalDistanceSqr()<4)d.putLong("rear",l.getGameTime());
        if(d.contains("rear")&&l.getGameTime()-d.getLong("rear")<20&&forward<.1&&offset.lengthSqr()<.22&&p.getLookAngle().dot(front)>.65&&Suit.fit(p,s.copy(),30)){
            a.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);a.discard();
        }
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        for(String s:List.of("foundry_forms","foundry_shells"))e.getEntity().getPersistentData().putInt(s,e.getOriginal().getPersistentData().getInt(s));
    }
    @SubscribeEvent public static void quiet(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity e){
        if(e.getEntity() instanceof Player p&&e.getSound()!=null&&e.getSound().value().getLocation().getPath().endsWith(".step")){
            var s=Suit.worn(p);
            if(s.getItem() instanceof Suit){
                var f=Suit.active(s);
                if(f.index()==3&&Suit.read(s).getBoolean("on"))e.setCanceled(true);
                else {e.setSound(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(Foundry.sound("step")));e.setNewPitch(1.22f-f.mass()*.009f);}
            }
        }
    }
    @SubscribeEvent public static void brace(net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent e){
        var s=Suit.worn(e.getEntity());
        if(s.getItem() instanceof Suit&&Suit.read(s).getBoolean("on")&&Suit.active(s).index()==1)e.setStrength(e.getStrength()*.12f);
        if(s.getItem() instanceof Suit&&Suit.read(s).getBoolean("on")&&Suit.active(s).index()==21)e.setStrength(e.getStrength()*.08f);
    }
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer guarded){
            float left=Forms.absorb(guarded,e.getAmount(),e.getSource());
            if(left<=0){e.setAmount(0);e.setCanceled(true);return;}
            if(left<e.getAmount())e.setAmount(left);
        }
        if(!(e.getEntity() instanceof ServerPlayer p)||!(Suit.worn(p).getItem() instanceof Suit)||e.getSource().is(DamageTypeTags.BYPASSES_ARMOR))return;
        var stack=Suit.worn(p);var n=Suit.read(stack);
        if(n.getInt("integrity")<=0||p.level().getGameTime()<n.getLong("ready")||!Suit.allowed(stack,p))return;
        if(Forms.cloaked(p))Forms.breakCloak(p,"hit");
        var f=Suit.active(stack);int i=p.getRandom().nextInt(8);String part=Catalog.PARTS.get(i);
        var armor=part(n,f,i);
        float reduction=Math.min(.8f,armor.armor()*.04f)*(1-n.getInt(part)/100f);
        int wear=Math.max(1,(int)e.getAmount()/3);
        n.putInt(part,Math.min(100,n.getInt(part)+wear*2));n.putInt("integrity",Math.max(0,n.getInt("integrity")-wear));
        e.setAmount(e.getAmount()*(1-reduction));Suit.save(stack,n);
    }
    static Catalog.Form part(CompoundTag n,Catalog.Form f,int i){
        return n.contains("part"+i)&&!f.shell()?Catalog.get(n.getInt("part"+i)):f;
    }
    static void effect(Player p,Holder<MobEffect> type,int power){p.addEffect(new MobEffectInstance(type,32,power,true,false,false));}
    static void motion(ServerPlayer p,Vec3 v){
        p.setDeltaMovement(v.lengthSqr()>3?v.normalize().scale(1.7):v);p.hurtMarked=true;p.fallDistance=0;
    }
    static void trigger(ServerPlayer p,CompoundTag n,int f){
        if((n.getInt(n.contains("shell")?"reserve":"energy")<100&&!(f==3&&Foundry.FREE_CLOAK.get()))||n.getInt("heat")>=95){n.putBoolean("on",false);return;}
        var l=p.serverLevel();var look=p.getLookAngle();
        if(f==0||f==2)motion(p,look.scale(.85).add(0,1,0));
        if(Forms.barrierForm(f))Forms.deployBarrier(p,n,f,l.getGameTime());
        if(f==12||f==16){
            var hit=p.pick(f==12?32:14,0,false);
            if(hit.getType()==HitResult.Type.MISS){n.putBoolean("on",false);return;}
            if(f==12)n.putLong("anchor",BlockPos.containing(hit.getLocation().add(look.scale(.05))).asLong());
            else{
                var target=hit.getLocation().subtract(look.scale(.65));
                if(l.hasChunkAt(BlockPos.containing(target))&&l.getWorldBorder().isWithinBounds(BlockPos.containing(target))&&l.noCollision(p,p.getBoundingBox().move(target.subtract(p.position())))){
                    p.teleportTo(target.x,target.y,target.z);n.putInt("energy",n.getInt("energy")-100);
                }
                n.putBoolean("on",false);n.putLong("ready",l.getGameTime()+15);
            }
        }
        if(f==27){if(p.isShiftKeyDown())Factory.start(p,n);else Service.craft(p);}
        if(f==28)Field.deploy(p);
        if(f==23||f==24||f==9)n.remove("origin");
        if(f==7||f==24&&!p.getOffhandItem().is(Foundry.item("blueprint")))Service.cargo(p,Suit.worn(p));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator())return;
        Training.tick(p);
        Consent.expire(p);
        var s=Suit.worn(p);
        if(!(s.getItem() instanceof Suit a)||!Suit.allowed(s,p))return;
        var l=p.serverLevel();var n=Suit.read(s);
        long now=l.getGameTime();if(now<n.getLong("ready"))return;
        int f=Suit.active(s).index();
        Pieces.tickOwner(p,n,now);
        if(Factory.busy(n))Factory.tick(p,n,now);
        if(a.form.index()==22&&!n.contains("shell")){
            if(n.getBoolean("adapt")&&p.isInWater()&&f!=4){
                n.putInt("dry",f);n.putInt("form",4);Control.transition(n,now,12);Suit.save(s,n);return;
            }
            if(!p.isInWater()&&n.contains("dry")){n.putInt("form",n.getInt("dry"));n.remove("dry");Control.transition(n,now,12);Suit.save(s,n);return;}
            if(now%80==0&&n.getInt("integrity")<100&&n.getInt("energy")>80){
                n.putInt("integrity",n.getInt("integrity")+1);n.putInt("energy",n.getInt("energy")-80);
                for(String part:Catalog.PARTS)n.putInt(part,Math.max(0,n.getInt(part)-1));
            }
        }
        String key=n.contains("shell")?"reserve":"energy";
        int energy=n.getInt(key),heat=n.getInt("heat");
        if(now%20==0){
            var under=p.blockPosition().below();
            if(l.getBlockState(under).is(Foundry.block("charging_pad"))){
                for(var dir:Direction.Plane.HORIZONTAL){
                    if(l.getBlockEntity(under.relative(dir)) instanceof Works machine&&machine.getSpeed()!=0&&p.getUUID().equals(machine.owner)){
                        energy=Math.min(n.contains("shell")?64000:Power.capacity(a.form,n),energy+Power.recharge(n,(int)Math.abs(machine.getSpeed())*10));n.putInt(key,energy);break;
                    }
                }
            }
        }
        if(now%10==0)heat=Math.max(0,heat-Foundry.COOL.get()*(p.isInWater()?3:1));
        boolean free=f==3&&Foundry.FREE_CLOAK.get();
        if(heat>=98||energy<=0&&!free||n.getInt("integrity")<=0||f==3&&!Foundry.CLOAK.get()){
            n.putBoolean("on",false);
            if(p.getDeltaMovement().y<-.4)effect(p,MobEffects.SLOW_FALLING,0);
        }
        if(!n.getBoolean("on")&&n.getBoolean("barrier"))Forms.clearBarrier(n);
        if(n.getBoolean("on")){
            int mass=0;
            for(int i=0;i<8;i++)mass+=part(n,Catalog.get(f),i).mass();
            if(now%4==0&&!free){
                int draw=2+mass/64;
                if(f==25)draw=Math.max(1,draw/2);
                if((f==5||f==17||f==25)&&n.getInt("flight")==2&&!n.getBoolean("auto"))draw=1;
                int drain=Power.drain(n,draw*Foundry.DRAIN.get());
                energy=Math.max(0,energy-(n.getBoolean("eco")?Math.max(0,drain/2):drain));
                if(energy<600&&now%100==0){Suit.message(p,"Low reserve | Fit a fresh cell");p.playSound(Foundry.sound("alarm"),.6f,1);}
                if((f==5||f==6||f==25)&&now%20==0)heat+=5;
            }
            if(mass>220&&now%20==0)effect(p,MobEffects.MOVEMENT_SLOWDOWN,0);
            if(n.getBoolean("visor")&&now%40==0)p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,300,0,true,false,false));
            n.putInt(key,energy);
            operate(p,n,f,now);
            FoundryApi.run(a,p,now);
            heat=Math.max(heat,n.getInt("heat"));
            energy=n.getInt(key);
        }
        n.putInt("heat",heat);
        n.putInt(key,energy);
        if(!n.equals(Suit.read(s)))Suit.save(s,n);
    }
    static void operate(ServerPlayer p,CompoundTag n,int f,long now){
        var l=p.serverLevel();var v=p.getDeltaMovement();var look=p.getLookAngle();boolean slow=p.isShiftKeyDown();
        boolean pulse=now%10==0;
        switch(f){
            case 0 -> Forms.traverse(p,n,slow);
            case 8 -> {
                boolean roof=!l.getBlockState(p.blockPosition().above(2)).isAir();
                if(!slow&&(roof||p.horizontalCollision||!l.noCollision(p,p.getBoundingBox().inflate(.08,0,.08))))motion(p,new Vec3(v.x,roof?.06:.24,v.z));
            }
            case 1 -> {if(pulse){effect(p,MobEffects.DAMAGE_RESISTANCE,1);}}
            case 21 -> Vehicles.tick(p,n,now);
            case 2 -> {if(pulse){effect(p,MobEffects.MOVEMENT_SPEED,3);effect(p,MobEffects.JUMP,3);}}
            case 3 -> {Forms.tickWraith(p,n,now);if(pulse&&!n.getBoolean("camo"))effect(p,MobEffects.INVISIBILITY,0);}
            case 4,24 -> {
                if(pulse){effect(p,MobEffects.WATER_BREATHING,0);effect(p,MobEffects.CONDUIT_POWER,0);}
                if(p.isInWater()&&!slow)motion(p,look.scale(f==4?.6:.4));
                if(f==24&&pulse){
                    collect(p,9);
                    if(p.isInWater()&&p.getOffhandItem().is(Foundry.item("blueprint")))Field.construct(p,n,now);
                }
            }
            case 5,17,25 -> {
                if(n.getBoolean("auto")&&n.contains("base")&&l.dimension().location().toString().equals(n.getString("dimension"))){
                    var dest=BlockPos.of(n.getLong("base")).getCenter().subtract(p.position());
                    if(dest.length()<2||!l.noCollision(p,p.getBoundingBox().move(dest.normalize()))){n.putBoolean("auto",false);n.putBoolean("on",false);return;}
                    look=dest.normalize();
                }
                Vec3 desired=slow?new Vec3(0,-.15,0):f==17?new Vec3(v.x*.8,p.getXRot()<-25?.22:0,v.z*.8):look.scale(f==25?1.3:p.isSprinting()?1:.55);
                if(!n.getBoolean("auto")&&n.getInt("flight")==1)
                    desired=new Vec3(v.x*.55,slow?-.2:p.isSprinting()?.17:.0,v.z*.55);
                if(!n.getBoolean("auto")&&n.getInt("flight")==2){
                    double descent=Math.clamp(-look.y*.36+.06,.04,.46);
                    double speed=Math.clamp(v.horizontalDistance()*.98+descent*.28,.36,1.4);
                    desired=new Vec3(look.x,0,look.z).normalize().scale(speed).add(0,-descent,0);
                }
                if(n.getLong("roll")>now){
                    var side=p.getLookAngle().cross(new Vec3(0,1,0)).normalize();
                    if(l.noCollision(p,p.getBoundingBox().move(side.scale(.48))))desired=desired.add(side.scale(.48));
                }
                motion(p,v.lerp(desired,n.getBoolean("advanced")?.15:.65));
                if(now%22==0)l.playSound(null,p.blockPosition(),Foundry.sound("thrust"),p.getSoundSource(),.35f,1);
            }
            case 6 -> {if(pulse)Field.prospect(p,now);if(pulse&&Foundry.MINING.get()&&!slow){
                var pos=p.blockPosition().relative(p.getDirection());
                if(l.getBlockState(pos).isAir())pos=pos.above();
                var st=l.getBlockState(pos);
                if(st.is(BlockTags.MINEABLE_WITH_PICKAXE)&&!st.hasBlockEntity()&&st.getDestroySpeed(l,pos)>=0&&st.getDestroySpeed(l,pos)<=5&&l.mayInteract(p,pos))p.gameMode.destroyBlock(pos);
            }}
            case 7 -> {if(pulse)collect(p,4);}
            case 9 -> {if(pulse){
                effect(p,MobEffects.DIG_SPEED,2);
                if(p.getOffhandItem().is(Foundry.item("blueprint")))Field.construct(p,n,now);
            }}
            case 10 -> {if(pulse)effect(p,MobEffects.FIRE_RESISTANCE,0);}
            case 11 -> {p.setTicksFrozen(0);if(pulse&&l.getBlockState(p.blockPosition().below()).is(BlockTags.ICE))effect(p,MobEffects.MOVEMENT_SPEED,4);}
            case 12 -> {
                var pos=BlockPos.of(n.getLong("anchor"));var d=pos.getCenter().subtract(p.position());
                if(d.length()>35||d.length()<2||!l.hasChunkAt(pos)||l.getBlockState(pos).isAir())n.putBoolean("on",false);
                else motion(p,v.scale(.94).add(d.normalize().scale(.21)));
            }
            case 13 -> {var road=l.getBlockState(p.blockPosition().below());if(pulse&&(l.getBlockState(p.blockPosition()).is(BlockTags.RAILS)||road.is(Blocks.DIRT_PATH)||road.is(Blocks.STONE_BRICKS)))effect(p,MobEffects.MOVEMENT_SPEED,5);}
            case 14,19,29 -> {
                if(Forms.barrierForm(f))Forms.tickBarrier(p,n,f,now);
                if(pulse)for(var q:l.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(Forms.barrierForm(f)?Forms.barrierRadius(f):6))){
                if(f!=19)effect(q,MobEffects.DAMAGE_RESISTANCE,f==29?2:1);
                if(q!=p&&f!=14&&Suit.worn(q).getItem() instanceof Suit a){
                    var t=Suit.read(Suit.worn(q));String k=f==29?"reserve":"energy";
                    int sent=Math.min(120,Math.min(n.getInt(k),Power.capacity(a.form,t)-t.getInt("energy")));
                    if(sent>0){t.putInt("energy",t.getInt("energy")+sent);n.putInt(k,n.getInt(k)-sent);Suit.save(Suit.worn(q),t);}
                }
            }}
            case 15 -> {if(pulse){
                for(var pos:BlockPos.betweenClosed(p.blockPosition().offset(-2,0,-2),p.blockPosition().offset(2,0,2))){
                    var state=l.getBlockState(pos);
                    if(state.getBlock() instanceof CropBlock c&&c.isMaxAge(state)&&l.mayInteract(p,pos)){
                        var seed=c.getCloneItemStack(l,pos,state);
                        int slot=p.getInventory().findSlotMatchingItem(seed);
                        if(slot>=0&&p.gameMode.destroyBlock(pos)&&l.isEmptyBlock(pos)){
                            l.setBlockAndUpdate(pos,c.getStateForAge(0));p.getInventory().removeItem(slot,1);
                        }break;
                    }
                }collect(p,4);
            }}
            case 18 -> {if(now%40==0){
                int depth=0;
                for(int i=1;i<=32;i++)if(l.isEmptyBlock(p.blockPosition().below(i))){depth=i;break;}
                Suit.message(p,depth>0?"Void detected "+depth+" m below":"Solid ground to 32 m");
            }}
            case 20 -> {if(pulse)collect(p,12);}
            case 23 -> {if(now%4==0)Field.construct(p,n,now);}
            case 28 -> Forms.tickOverseer(p,n,now);
            case 26 -> {
                n.putBoolean("on",false);
                var target=net.minecraft.resources.ResourceLocation.tryParse(n.getString("dimension"));
                if(target==null||!n.contains("base")){Suit.message(p,"Select a waypoint");return;}
                var dest=l.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,target));
                var pos=BlockPos.of(n.getLong("base"));var d=Vec3.atBottomCenterOf(pos);
                var box=p.getBoundingBox().move(d.subtract(p.position())).inflate(.65,0,.65).expandTowards(0,1.8,0);
                int cost=dest==l?1000:5000;
                if(dest==null||!dest.hasChunkAt(pos)||!dest.hasChunkAt(pos.offset(1,0,1))||!dest.hasChunkAt(pos.offset(-1,0,-1))
                    ||!dest.getWorldBorder().isWithinBounds(pos)||!dest.noCollision(p,box)||dest.getBlockState(pos.below()).isAir()
                    ||!dest.getFluidState(pos).isEmpty()||p.isPassenger()||p.isVehicle()||n.getInt("reserve")<cost){
                    Suit.message(p,"Need a loaded, clear landing with ground and "+cost+" FE");return;
                }
                if(p.teleportTo(dest,d.x,d.y,d.z,Set.of(),p.getYRot(),p.getXRot())){
                    n.putInt("reserve",n.getInt("reserve")-cost);p.fallDistance=0;
                }
            }
        }
    }
    static void collect(ServerPlayer p,int r){
        for(var it:p.level().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(r)))if(!it.hasPickUpDelay()&&p.hasLineOfSight(it)){
            it.setDeltaMovement(p.position().subtract(it.position()).normalize().scale(.6));it.hurtMarked=true;
        }
    }
}
