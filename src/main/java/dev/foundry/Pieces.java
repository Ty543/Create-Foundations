package dev.foundry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.UUID;

/** Server-authoritative Omni detachable piece dispatch, stationing and recall. */
final class Pieces {
    static boolean omniReady(ItemStack stack){
        return stack.is(Foundry.item("omni"))&&!Suit.read(stack).contains("shell");
    }
    static boolean detached(CompoundTag n,int part){return part>=0&&part<8&&n.getBoolean("detach"+part);}
    static int deployed(CompoundTag n){
        int c=0;for(int i=0;i<8;i++)if(detached(n,i))c++;
        return c;
    }
    static CompoundTag snapshot(CompoundTag n,int part){
        var piece=new CompoundTag();
        piece.putInt("form",n.contains("part"+part)?n.getInt("part"+part):n.getInt("form"));
        piece.putInt("wear",n.getInt(Catalog.PARTS.get(part)));
        for(String key:new String[]{"color","badge","number"})piece.putInt(key,n.getInt(key+part));
        piece.putString("title",n.getString("title"+part));
        piece.putInt("energy",Math.min(400,n.getInt("energy")/8));
        piece.putInt("integrity",n.getInt("integrity"));
        if(n.hasUUID("serial"))piece.putUUID("serial",n.getUUID("serial"));
        if(n.hasUUID("owner"))piece.putUUID("owner",n.getUUID("owner"));
        return piece;
    }
    static boolean detach(ServerPlayer p,CompoundTag n,int part){
        var stack=Suit.worn(p);
        if(!omniReady(stack)||!Suit.allowed(stack,p)){Suit.message(p,"Detach pieces from a worn Omni core");return false;}
        if(part<0||part>7)return false;
        if(detached(n,part)){Suit.message(p,"That piece is already deployed");return false;}
        if(n.getInt("energy")<80){Suit.message(p,"Detach needs 80 FE");return false;}
        if(n.getInt("heat")>=95){Suit.message(p,"Core overheated");return false;}
        if(p.level().getGameTime()<n.getLong("pieceReady")){Suit.message(p,"Piece actuators cooling");return false;}
        var piece=snapshot(n,part);
        var unit=spawn(p,part,piece);
        if(unit==null){Suit.message(p,"Could not deploy piece");return false;}
        n.putBoolean("detach"+part,true);
        n.put("piece"+part,piece);
        n.putUUID("pieceId"+part,unit.getUUID());
        n.putInt("energy",n.getInt("energy")-80);
        n.putInt("heat",Math.min(100,n.getInt("heat")+3));
        n.putLong("pieceReady",p.level().getGameTime()+12);
        var payload=new CompoundTag();payload.putInt("part",part);payload.put("piece",piece);
        n.putString("pieceTx"+part,Ledger.get(p).begin(p,"piece_detach",payload));
        Suit.message(p,Catalog.PARTS.get(part)+" deployed");
        return true;
    }
    static Display.ItemDisplay spawn(ServerPlayer p,int part,CompoundTag piece){
        var level=p.serverLevel();
        var unit=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,level);
        int form=Math.clamp(piece.getInt("form"),0,21);
        unit.getSlot(0).set(new ItemStack(Foundry.item(Catalog.get(form).id())));
        var at=p.position().add(p.getLookAngle().scale(1.4)).add(0,.4,0);
        if(!level.noCollision(unit,unit.getBoundingBox().move(at.subtract(unit.position()))))at=p.position().add(0,1.2,0);
        unit.setPos(at);
        var tag=unit.getPersistentData();
        tag.putUUID("pilot",p.getUUID());
        tag.putInt("part",part);
        tag.put("piece",piece.copy());
        if(piece.hasUUID("serial"))tag.putUUID("serial",piece.getUUID("serial"));
        unit.addTag("foundry_piece");
        return level.addFreshEntity(unit)?unit:null;
    }
    static boolean recall(ServerPlayer p,CompoundTag n,int part){
        var stack=Suit.worn(p);
        if(!omniReady(stack)||!Suit.allowed(stack,p))return false;
        if(!detached(n,part)){Suit.message(p,"Piece is already attached");return false;}
        var piece=n.getCompound("piece"+part);
        if(piece.hasUUID("owner")&&!piece.getUUID("owner").equals(p.getUUID())){Suit.message(p,"Piece owner mismatch");return false;}
        if(piece.hasUUID("serial")&&n.hasUUID("serial")&&!piece.getUUID("serial").equals(n.getUUID("serial"))){
            Suit.message(p,"Piece serial mismatch");return false;
        }
        discard(p,n,part);
        restore(n,part,piece);
        if(n.contains("pieceTx"+part)){Ledger.get(p).commit(n.getString("pieceTx"+part));}
        clear(n,part);
        Suit.message(p,Catalog.PARTS.get(part)+" reattached");
        return true;
    }
    static void recallAll(ServerPlayer p,CompoundTag n){
        for(int i=0;i<8;i++)if(detached(n,i))recall(p,n,i);
        purge(p);
    }
    static void restore(CompoundTag n,int part,CompoundTag piece){
        if(piece.contains("form"))n.putInt("part"+part,piece.getInt("form"));
        n.putInt(Catalog.PARTS.get(part),piece.getInt("wear"));
        for(String key:new String[]{"color","badge","number"})if(piece.contains(key))n.putInt(key+part,piece.getInt(key));
        if(piece.contains("title"))n.putString("title"+part,piece.getString("title"));
        if(piece.contains("integrity"))n.putInt("integrity",Math.min(n.getInt("integrity"),piece.getInt("integrity")));
    }
    static void clear(CompoundTag n,int part){
        n.remove("detach"+part);n.remove("piece"+part);n.remove("pieceId"+part);n.remove("pieceTx"+part);
    }
    static void discard(ServerPlayer p,CompoundTag n,int part){
        if(!(p.level() instanceof ServerLevel level))return;
        UUID id=n.hasUUID("pieceId"+part)?n.getUUID("pieceId"+part):null;
        if(id!=null&&level.getEntity(id) instanceof Display.ItemDisplay unit)unit.discard();
        for(var unit:level.getEntitiesOfClass(Display.ItemDisplay.class,p.getBoundingBox().inflate(48),d->d.getTags().contains("foundry_piece")
            &&d.getPersistentData().getInt("part")==part&&d.getPersistentData().hasUUID("pilot")&&d.getPersistentData().getUUID("pilot").equals(p.getUUID())))
            unit.discard();
    }
    static void purge(ServerPlayer p){
        if(!(p.level() instanceof ServerLevel level))return;
        for(var unit:level.getEntitiesOfClass(Display.ItemDisplay.class,p.getBoundingBox().inflate(64),d->d.getTags().contains("foundry_piece")
            &&d.getPersistentData().hasUUID("pilot")&&d.getPersistentData().getUUID("pilot").equals(p.getUUID())))
            unit.discard();
    }
    static void tickOwner(ServerPlayer p,CompoundTag n,long now){
        if(!omniReady(Suit.worn(p))){
            if(deployed(n)>0)recallAll(p,n);
            return;
        }
        for(int i=0;i<8;i++){
            if(!detached(n,i))continue;
            var piece=n.getCompound("piece"+i);
            if(now%20==0){
                int energy=piece.getInt("energy");
                if(energy<=0){recall(p,n,i);continue;}
                piece.putInt("energy",energy-2);
                n.put("piece"+i,piece);
            }
            ensure(p,n,i);
        }
    }
    static void ensure(ServerPlayer p,CompoundTag n,int part){
        if(!(p.level() instanceof ServerLevel level))return;
        UUID id=n.hasUUID("pieceId"+part)?n.getUUID("pieceId"+part):null;
        if(id!=null&&level.getEntity(id) instanceof Display.ItemDisplay unit&&unit.isAlive())return;
        var found=level.getEntitiesOfClass(Display.ItemDisplay.class,p.getBoundingBox().inflate(48),d->d.getTags().contains("foundry_piece")
            &&d.getPersistentData().getInt("part")==part&&d.getPersistentData().hasUUID("pilot")&&d.getPersistentData().getUUID("pilot").equals(p.getUUID()));
        if(!found.isEmpty()){
            n.putUUID("pieceId"+part,found.get(0).getUUID());
            for(int i=1;i<found.size();i++)found.get(i).discard();
            return;
        }
        var unit=spawn(p,part,n.getCompound("piece"+part));
        if(unit!=null)n.putUUID("pieceId"+part,unit.getUUID());
    }
    static void tick(Display.ItemDisplay unit,ServerLevel level){
        var tag=unit.getPersistentData();
        if(!tag.hasUUID("pilot")){unit.discard();return;}
        var player=tag.hasUUID("pilot")?level.getPlayerByUUID(tag.getUUID("pilot")):null;
        if(!(player instanceof ServerPlayer p)||!p.isAlive()){unit.discard();return;}
        var stack=Suit.worn(p);
        if(!omniReady(stack)||!Suit.allowed(stack,p)){unit.discard();return;}
        var n=Suit.read(stack);int part=tag.getInt("part");
        if(!detached(n,part)){unit.discard();return;}
        if(n.hasUUID("serial")&&tag.hasUUID("serial")&&!n.getUUID("serial").equals(tag.getUUID("serial"))){unit.discard();return;}
        Vec3 goal=station(p,part,unit.tickCount);
        if(part==2||part==3){
            var items=level.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(8),it->!it.hasPickUpDelay()&&p.hasLineOfSight(it));
            if(!items.isEmpty()){
                var item=items.get(part%items.size());
                goal=item.position();
                if(unit.distanceToSqr(item)<1.2){
                    item.setDeltaMovement(p.position().subtract(item.position()).normalize().scale(.7));
                    item.hurtMarked=true;
                }
            }
        }
        unit.setPos(unit.position().lerp(goal,.22));
        unit.setYRot(unit.tickCount*5);
        if(p.distanceToSqr(unit)>576)unit.setPos(p.position().add(0,1.1,0));
    }
    static Vec3 station(ServerPlayer p,int part,int tick){
        double angle=tick*.05+part*Math.PI/4;
        double radius=part>=6?1.8:1.3;
        return p.position().add(Math.cos(angle)*radius,.35+(part%3)*.25,Math.sin(angle)*radius);
    }
    static void recover(ServerPlayer p){recover(p,null);}
    static void recover(ServerPlayer p,List<ItemStack> sink){
        var worn=Suit.worn(p);
        if(worn.getItem() instanceof Suit)recoverWorn(p,worn,sink);
        else purge(p);
        for(var stack:p.getInventory().armor)if(stack!=worn)recoverStack(p,stack,sink);
        for(var stack:p.getInventory().items)recoverStack(p,stack,sink);
        for(var stack:p.getInventory().offhand)recoverStack(p,stack,sink);
        var ender=p.getEnderChestInventory();
        for(int i=0;i<ender.getContainerSize();i++)recoverStack(p,ender.getItem(i),sink);
    }
    static void recoverWorn(ServerPlayer p,ItemStack stack){recoverWorn(p,stack,null);}
    static void recoverWorn(ServerPlayer p,ItemStack stack,List<ItemStack> sink){
        if(!(stack.getItem() instanceof Suit))return;
        var n=Suit.read(stack);
        if(deployed(n)>0){recallAll(p,n);Suit.save(stack,n);}
        recoverFactory(p,stack,n,sink);
    }
    static void recoverStack(ServerPlayer p,ItemStack stack){recoverStack(p,stack,null);}
    static void recoverStack(ServerPlayer p,ItemStack stack,List<ItemStack> sink){
        if(stack==null||!(stack.getItem() instanceof Suit))return;
        var n=Suit.read(stack);
        boolean changed=false;
        for(int i=0;i<8;i++)if(detached(n,i)){restore(n,i,n.getCompound("piece"+i));clear(n,i);changed=true;}
        if(recoverFactory(p,stack,n,sink))changed=true;
        else if(changed)Suit.save(stack,n);
        if(changed)Suit.save(stack,n);
    }
    static boolean recoverFactory(ServerPlayer p,ItemStack stack,CompoundTag n,List<ItemStack> sink){
        if(!(Factory.busy(n)||n.contains("fabHold")||n.contains("fabTx")))return false;
        if(!Factory.ownsJob(p,n,n.contains("fabTx")?n.getString("fabTx"):null))return false;
        Factory.restore(p,n,sink);Factory.clear(n);Suit.save(stack,n);
        return true;
    }
}
