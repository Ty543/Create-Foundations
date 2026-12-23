package dev.foundry;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.*;
import java.util.UUID;
import net.neoforged.neoforge.common.Tags;

final class Field {
    static void scan(ServerPlayer p,ItemStack plan,BlockPos origin){
        var l=p.serverLevel();var tag=Suit.read(plan);var blocks=new ListTag();
        for(int y=0;y<3;y++)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var pos=origin.offset(x,y,z);
            if(!l.hasChunkAt(pos))continue;
            var state=l.getBlockState(pos);
            if(state.hasBlockEntity()||!state.isCollisionShapeFullBlock(l,pos)||!(state.getBlock().asItem() instanceof BlockItem b))continue;
            var cell=new CompoundTag();cell.putString("item",BuiltInRegistries.ITEM.getKey(b).toString());
            cell.putLong("offset",new BlockPos(x,y,z).asLong());blocks.add(cell);
        }
        tag.put("pattern",blocks);Suit.save(plan,tag);Suit.message(p,"Scanned "+blocks.size()+" structural blocks");
    }
    static void construct(ServerPlayer p,CompoundTag n,long time){
        var l=p.serverLevel();var plan=p.getOffhandItem();
        if(!plan.is(Foundry.item("blueprint"))){Suit.message(p,"Hold a scanned blueprint in your offhand");return;}
        if(!n.contains("origin")){
            var hit=p.pick(5,0,false);
            if(!(hit instanceof BlockHitResult b)||b.getType()!=HitResult.Type.BLOCK)return;
            n.putLong("origin",b.getBlockPos().relative(b.getDirection()).asLong());
        }
        var base=BlockPos.of(n.getLong("origin"));var pattern=Suit.read(plan).getList("pattern",Tag.TAG_COMPOUND);
        if(base.distSqr(p.blockPosition())>64){n.remove("origin");return;}
        String fuel=n.contains("shell")?"reserve":"energy";
        boolean placed=false;int left=0;
        for(int i=0;i<Math.min(27,pattern.size());i++){
            var cell=pattern.getCompound(i);var pos=base.offset(BlockPos.of(cell.getLong("offset")));
            if(!l.hasChunkAt(pos)||!l.isEmptyBlock(pos)||!l.mayInteract(p,pos)||!p.canInteractWithBlock(pos,0))continue;
            var name=ResourceLocation.tryParse(cell.getString("item"));
            if(name==null||!(BuiltInRegistries.ITEM.get(name) instanceof BlockItem b))continue;
            left++;
            l.sendParticles(p,ParticleTypes.END_ROD,false,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,1,.1,.1,.1,0);
            if(!placed&&p.isShiftKeyDown()&&p.getMainHandItem().is(b)&&n.getInt(fuel)>=30){
                var impact=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
                var ctx=new BlockPlaceContext(p,InteractionHand.MAIN_HAND,p.getMainHandItem(),impact);
                if(ctx.getClickedPos().equals(pos)&&p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem())&&p.getMainHandItem().useOn(ctx).consumesAction()){
                    n.putInt(fuel,n.getInt(fuel)-30);placed=true;
                }
            }
        }
        if(time%20==0)Suit.message(p,left+" sites • Hold material and crouch to place");
    }
    static void prospect(ServerPlayer p,long now){
        var level=p.serverLevel();
        for(int j=0;j<32;j++){
            int index=(int)((now/10*32+j)%343);
            var pos=p.blockPosition().offset(index%7-3,index/49-3,index/7%7-3);
            if(level.hasChunkAt(pos)&&level.getBlockState(pos).is(Tags.Blocks.ORES)){
                Suit.message(p,"Ore signal • "+pos.toShortString());break;
            }
        }
    }
    static final String[] JOBS={"Retrieve","Repair","Mine","Build","Deliver","Recall"};
    static void deploy(ServerPlayer p){
        var level=p.serverLevel();
        for(int i=0;i<3;i++){
            int wing=i;
            if(!level.getEntitiesOfClass(Display.ItemDisplay.class,p.getBoundingBox().inflate(21),d->d.getTags().contains("foundry_service")
                &&d.getPersistentData().getInt("wing")==wing&&d.getPersistentData().hasUUID("pilot")&&d.getPersistentData().getUUID("pilot").equals(p.getUUID())).isEmpty())continue;
            var drone=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,level);
            drone.setPos(p.getEyePosition());drone.getSlot(0).set(new ItemStack(Foundry.item("uplink")));
            var t=drone.getPersistentData();t.putUUID("pilot",p.getUUID());t.putInt("wing",i);
            drone.addTag("foundry_service");level.addFreshEntity(drone);
        }
    }
    static void drone(Display.ItemDisplay unit,ServerLevel l){
        var tag=unit.getPersistentData();
        if(!tag.hasUUID("pilot")){unit.discard();return;}
        var p=l.getPlayerByUUID(tag.getUUID("pilot"));
        if(!(p instanceof ServerPlayer user)||!p.isAlive()||p.distanceToSqr(unit)>400){unit.discard();return;}
        var s=Suit.worn(p);var n=Suit.read(s);
        if(!n.getBoolean("on")||n.getInt("shell")!=28||n.getInt("reserve")<10){unit.discard();return;}
        int i=tag.getInt("wing");
        double angle=unit.tickCount*.04+2.094*i;
        var goal=p.getEyePosition().add(Math.cos(angle)*1.6,.6,Math.sin(angle)*1.6);
        int task=n.getInt("drone"+i);
        if(task==5){unit.discard();return;}
        if(task!=0){
            var impact=user.pick(4.25,0,false);
            BlockPos pos=impact instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK?hit.getBlockPos():null;
            if(task!=1&&pos!=null)goal=pos.getCenter().add(0,.75,0);
            if(task==1){
                var back=Vec3.directionFromRotation(0,user.getYRot()).scale(-1.3);
                goal=p.getEyePosition().add(back).add(Math.cos(angle)*.55,.45,Math.sin(angle)*.55);
            }
            unit.setPos(unit.position().lerp(goal,.24));unit.setYRot(unit.tickCount*4);
            if(unit.tickCount%20!=i||unit.distanceToSqr(goal)>2||n.getInt("reserve")<75)return;
            if(task==1&&n.getInt("integrity")<100){
                int slot=user.getInventory().findSlotMatchingItem(new ItemStack(Foundry.item("plate")));
                if(slot<0)return;
                user.getInventory().removeItem(slot,1);n.putInt("integrity",Math.min(100,n.getInt("integrity")+12));
                for(var part:Catalog.PARTS)n.putInt(part,Math.max(0,n.getInt(part)-12));
            }else if(task==3){
                if(!user.getOffhandItem().is(Foundry.item("blueprint")))return;
                construct(user,n,l.getGameTime());Suit.save(s,n);return;
            }else{
                if(pos==null||!user.isShiftKeyDown()||!l.hasChunkAt(pos)||!l.mayInteract(user,pos)||!user.canInteractWithBlock(pos,0))return;
                var hand=user.getMainHandItem();
                if(task==2){
                    var state=l.getBlockState(pos);
                    if(!Foundry.MINING.get()||!state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)||state.hasBlockEntity()
                        ||state.getDestroySpeed(l,pos)<0||state.getDestroySpeed(l,pos)>5||!user.hasCorrectToolForDrops(state)||!user.gameMode.destroyBlock(pos))return;
                }else if(task==4){
                    if(hand.isEmpty()||hand.getItem() instanceof Suit||hand.is(Foundry.item("suitcase"))
                        ||!(l.getBlockEntity(pos) instanceof Works works)||!user.getUUID().equals(works.owner))return;
                    if(!net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(works.automation,hand.copyWithCount(1),false).isEmpty())return;
                    hand.shrink(1);works.sendData();
                }else return;
            }
            n.putInt("reserve",n.getInt("reserve")-75);Suit.save(s,n);return;
        }
        Entity target=tag.hasUUID("target")?l.getEntity(tag.getUUID("target")):null;
        if(target instanceof ItemEntity item&&item.isAlive()&&item.distanceToSqr(p)<144&&p.hasLineOfSight(item)){
            goal=item.position();
            if(goal.distanceToSqr(unit.position())<1){
                item.setDeltaMovement(p.position().subtract(goal).normalize().scale(.8));item.hurtMarked=true;tag.remove("target");
            }
        }else if(unit.tickCount%20==i){
            var items=l.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(10),it->!it.hasPickUpDelay()&&p.hasLineOfSight(it));
            if(!items.isEmpty())tag.putUUID("target",items.get(i%items.size()).getUUID());
        }
        unit.setPos(unit.position().lerp(goal,.19));unit.setYRot(unit.tickCount*4);
    }
}
