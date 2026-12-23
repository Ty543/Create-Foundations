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
    static int scanRadius(ServerPlayer p){
        var worn=Suit.worn(p);
        return worn.getItem() instanceof Suit&&Suit.active(worn).index()==23?2:1;
    }
    static int scanHeight(int radius){return radius>=2?5:3;}
    static int patternLimit(CompoundTag plan){
        int r=Math.max(1,plan.getInt("scanR"));
        int h=Math.max(3,plan.getInt("scanH"));
        return Math.min(125,(r*2+1)*(r*2+1)*h);
    }
    static boolean inScan(CompoundTag plan,BlockPos offset){
        int r=plan.contains("scanR")?plan.getInt("scanR"):1;
        int h=plan.contains("scanH")?plan.getInt("scanH"):3;
        return Math.abs(offset.getX())<=r&&Math.abs(offset.getZ())<=r&&offset.getY()>=0&&offset.getY()<h;
    }
    static void scan(ServerPlayer p,ItemStack plan,BlockPos origin){
        var l=p.serverLevel();var tag=Suit.read(plan);var blocks=new ListTag();
        if(!l.hasChunkAt(origin)||!l.getWorldBorder().isWithinBounds(origin)||!l.mayInteract(p,origin)){
            Suit.message(p,"Scan origin unavailable");return;
        }
        int radius=scanRadius(p),height=scanHeight(radius);
        int cap=Math.min(125,(radius*2+1)*(radius*2+1)*height);
        for(int y=0;y<height;y++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(blocks.size()>=cap)break;
            var pos=origin.offset(x,y,z);
            if(!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos))continue;
            var state=l.getBlockState(pos);
            if(state.hasBlockEntity()||!state.isCollisionShapeFullBlock(l,pos)||!(state.getBlock().asItem() instanceof BlockItem b))continue;
            var cell=new CompoundTag();cell.putString("item",BuiltInRegistries.ITEM.getKey(b).toString());
            cell.putLong("offset",new BlockPos(x,y,z).asLong());blocks.add(cell);
        }
        tag.put("pattern",blocks);tag.putInt("scanR",radius);tag.putInt("scanH",height);
        Suit.save(plan,tag);Suit.message(p,"Scanned "+blocks.size()+" structural blocks • "+(radius*2+1)+"x"+height+"x"+(radius*2+1));
    }
    static ItemStack material(ServerPlayer p,BlockItem block){
        if(p.getMainHandItem().is(block))return p.getMainHandItem();
        int slot=p.getInventory().findSlotMatchingItem(new ItemStack(block));
        return slot<0?ItemStack.EMPTY:p.getInventory().getItem(slot);
    }
    static boolean safeSite(ServerPlayer p,ServerLevel l,BlockPos pos){
        if(!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos)||!l.mayInteract(p,pos)||!p.canInteractWithBlock(pos,0))return false;
        var state=l.getBlockState(pos);
        if(!state.isAir()&&!state.canBeReplaced())return false;
        if(state.hasBlockEntity())return false;
        return state.getDestroySpeed(l,pos)>=0;
    }
    static void construct(ServerPlayer p,CompoundTag n,long time){
        var l=p.serverLevel();var plan=p.getOffhandItem();
        if(!plan.is(Foundry.item("blueprint"))){Suit.message(p,"Hold a scanned blueprint in your offhand");return;}
        if(time<n.getLong("placeReady"))return;
        if(!n.contains("origin")){
            var hit=p.pick(Suit.active(Suit.worn(p)).index()==23?8:5,0,false);
            if(!(hit instanceof BlockHitResult b)||b.getType()!=HitResult.Type.BLOCK)return;
            n.putLong("origin",b.getBlockPos().relative(b.getDirection()).asLong());
        }
        var base=BlockPos.of(n.getLong("origin"));var saved=Suit.read(plan);var pattern=saved.getList("pattern",Tag.TAG_COMPOUND);
        int reach=Suit.active(Suit.worn(p)).index()==23?144:64;
        if(base.distSqr(p.blockPosition())>reach||!l.hasChunkAt(base)||!l.getWorldBorder().isWithinBounds(base)){n.remove("origin");return;}
        String fuel=n.contains("shell")?"reserve":"energy";
        boolean placed=false;int left=0;int limit=patternLimit(saved);
        for(int i=0;i<Math.min(limit,pattern.size());i++){
            var cell=pattern.getCompound(i);var offset=BlockPos.of(cell.getLong("offset"));
            if(!inScan(saved,offset))continue;
            var pos=base.offset(offset);
            if(!safeSite(p,l,pos))continue;
            var name=ResourceLocation.tryParse(cell.getString("item"));
            if(name==null||!(BuiltInRegistries.ITEM.get(name) instanceof BlockItem b))continue;
            left++;
            l.sendParticles(p,ParticleTypes.END_ROD,false,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,1,.1,.1,.1,0);
            var supply=material(p,b);
            if(!placed&&p.isShiftKeyDown()&&!supply.isEmpty()&&n.getInt(fuel)>=30){
                boolean used=false;
                if(supply==p.getMainHandItem()){
                    var impact=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
                    var ctx=new BlockPlaceContext(p,InteractionHand.MAIN_HAND,p.getMainHandItem(),impact);
                    used=ctx.getClickedPos().equals(pos)&&p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem())&&p.getMainHandItem().useOn(ctx).consumesAction();
                }
                if(!used&&safeSite(p,l,pos)){
                    l.setBlockAndUpdate(pos,b.getBlock().defaultBlockState());
                    if(!p.isCreative())supply.shrink(1);
                    used=l.getBlockState(pos).is(b.getBlock());
                }
                if(used){
                    n.putInt(fuel,n.getInt(fuel)-30);placed=true;
                    n.putLong("placeReady",time+(Suit.active(Suit.worn(p)).index()==23?4:8));
                    n.putInt("heat",Math.min(100,n.getInt("heat")+2));
                }
            }
        }
        if(time%20==0)Suit.message(p,left+" sites • Supply matching blocks and crouch to place");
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
        if(!Suit.allowed(s,p)||!n.getBoolean("on")||n.getInt("shell")!=28||n.getInt("reserve")<10){unit.discard();return;}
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
