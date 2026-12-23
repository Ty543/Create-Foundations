package dev.foundry;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemStackHandler;
import java.util.*;

final class Depot extends BlockEntity {
    static final List<String> TYPES=List.of("locker","transmitter","trial_gate","hangar","maintenance");
    final int kind;
    UUID owner;
    int range=6,course,spacing=4,stages=5,output,rpm,bayPart;
    boolean enabled,shared,internalTransfer;
    final UUID[] slotSerials=new UUID[4];
    final ItemStackHandler rack=new ItemStackHandler(4){
        public boolean isItemValid(int i,ItemStack stack){
            return stack.getItem() instanceof Suit && !Suit.read(stack).contains("shell");
        }
        protected void onContentsChanged(int i){
            setChanged();
            UUID previous=i>=0&&i<slotSerials.length?slotSerials[i]:null;
            rememberSlotSerial(i);
            if(internalTransfer||previous==null)return;
            UUID current=slotSerials[i];
            if(current!=null&&current.equals(previous))return;
            cancelSlotSerial(i,previous);
        }
        @Override public ItemStack extractItem(int slot,int amount,boolean simulate){
            ItemStack extracted=super.extractItem(slot,amount,simulate);
            if(!simulate&&!internalTransfer)notifyExtractedSuit(slot,extracted);
            return extracted;
        }
        @Override public void setStackInSlot(int slot,ItemStack stack){
            ItemStack previous=getStackInSlot(slot).copy();
            super.setStackInSlot(slot,stack);
            if(internalTransfer)return;
            notifyReplacedSuit(slot,previous,stack);
        }
        @Override public void deserializeNBT(HolderLookup.Provider provider,CompoundTag nbt){
            boolean previous=internalTransfer;internalTransfer=true;
            try{super.deserializeNBT(provider,nbt);}
            finally{internalTransfer=previous;rememberAllSerials();}
        }
    };
    void beginInternalTransfer(){internalTransfer=true;}
    void endInternalTransfer(){internalTransfer=false;}
    void notifyExtractedSuit(int slot,ItemStack extracted){
        if(extracted==null||extracted.isEmpty()||!(extracted.getItem() instanceof Suit))return;
        var n=Suit.read(extracted);
        if(!n.hasUUID("serial")||level==null||level.isClientSide||!(level instanceof net.minecraft.server.level.ServerLevel serverLevel))return;
        Ledger.get(serverLevel.getServer()).cancelSourceTransfer(serverLevel,worldPosition,slot,n.getUUID("serial"));
    }
    void notifyReplacedSuit(int slot,ItemStack previous,ItemStack next){
        if(previous==null||previous.isEmpty()||!(previous.getItem() instanceof Suit))return;
        var n=Suit.read(previous);
        if(!n.hasUUID("serial"))return;
        UUID serial=n.getUUID("serial");
        if(next!=null&&next.getItem() instanceof Suit&&serial.equals(FoundryApi.serial(next).orElse(null)))return;
        notifyExtractedSuit(slot,previous);
    }
    void rememberSlotSerial(int slot){
        if(slot<0||slot>=slotSerials.length)return;
        var stack=rack.getStackInSlot(slot);
        slotSerials[slot]=stack.getItem() instanceof Suit&&Suit.read(stack).hasUUID("serial")?Suit.read(stack).getUUID("serial"):null;
    }
    void rememberAllSerials(){for(int i=0;i<slotSerials.length;i++)rememberSlotSerial(i);}
    void cancelSlotSerial(int slot,UUID serial){
        if(serial==null||level==null||level.isClientSide||!(level instanceof net.minecraft.server.level.ServerLevel serverLevel))return;
        Ledger.get(serverLevel.getServer()).cancelSourceTransfer(serverLevel,worldPosition,slot,serial);
    }
    Depot(BlockPos pos,BlockState state){
        super(Foundry.DEPOT.get(),pos,state);kind=TYPES.indexOf(((Unit)state.getBlock()).role);
    }
    boolean authorized(Player player){return !player.isSpectator()&&player.isAlive()&&player.getUUID().equals(owner);}
    CompoundTag sourcePayload(ServerPlayer p,ItemStack stack,int slot){
        if(level==null)return Ledger.suitPayload(p,stack);
        return Ledger.suitPayload(p,stack,level.dimension().location().toString(),worldPosition,slot);
    }
    @Override public void setLevel(Level level){super.setLevel(level);SuitStores.track(this);rememberAllSerials();}
    @Override public void onLoad(){super.onLoad();SuitStores.track(this);rememberAllSerials();}
    @Override public void setRemoved(){SuitStores.untrack(this);super.setRemoved();}
    @Override public void onChunkUnloaded(){SuitStores.untrack(this);super.onChunkUnloaded();}
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);
        if(owner!=null)t.putUUID("owner",owner);
        t.put("rack",rack.serializeNBT(r));t.putBoolean("enabled",enabled);t.putBoolean("shared",shared);
        t.putInt("range",range);t.putInt("course",course);t.putInt("spacing",spacing);t.putInt("stages",stages);
        t.putInt("bayPart",bayPart);
    }
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);
        owner=t.hasUUID("owner")?t.getUUID("owner"):null;
        boolean previous=internalTransfer;internalTransfer=true;
        try{if(t.contains("rack"))rack.deserializeNBT(r,t.getCompound("rack"));}
        finally{internalTransfer=previous;rememberAllSerials();}
        enabled=t.getBoolean("enabled");shared=t.getBoolean("shared");
        range=Math.clamp(t.getInt("range"),2,12);course=Math.clamp(t.getInt("course"),0,3);
        spacing=Math.clamp(t.getInt("spacing"),2,6);stages=Math.clamp(t.getInt("stages"),2,10);
        bayPart=Math.clamp(t.getInt("bayPart"),0,7);
    }
    net.minecraft.world.entity.decoration.ArmorStand display(){
        if(kind!=3||level==null)return null;
        var targets=level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class,new net.minecraft.world.phys.AABB(worldPosition.above()),
            a->a.isAlive()&&a.getTags().contains("foundry_stand")&&Suit.worn(a).getItem() instanceof Suit);
        return targets.isEmpty()?null:targets.getFirst();
    }
    Works adjacentPower(){
        if(owner==null||level==null)return null;
        for(var face:Direction.Plane.HORIZONTAL){
            var link=worldPosition.relative(face);
            if(!level.hasChunkAt(link)||!(level.getBlockEntity(link) instanceof Works w)||!owner.equals(w.owner)||w.getSpeed()==0)continue;
            return w;
        }
        return null;
    }
    boolean serviceWorn(ServerPlayer p,boolean repair,boolean charge,boolean cool){
        var worn=Suit.worn(p);
        if(!(worn.getItem() instanceof Suit suit)||!Suit.allowed(worn,p))return false;
        var n=Suit.read(worn);boolean changed=false;
        var w=adjacentPower();
        rpm=w==null?0:Math.abs((int)w.getSpeed());
        if(charge&&w!=null){
            int cap=Power.capacity(suit.form,n);
            output=Math.min(cap-n.getInt("energy"),Power.recharge(n,rpm*10));
            if(output>0){n.putInt("energy",n.getInt("energy")+output);changed=true;}
        }
        if(cool&&n.getInt("heat")>0){n.putInt("heat",Math.max(0,n.getInt("heat")-Foundry.COOL.get()*4));changed=true;}
        if(repair&&w!=null&&(n.getInt("integrity")<100||Catalog.PARTS.stream().anyMatch(part->n.getInt(part)>0))){
            int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Foundry.item("plate")));
            boolean paid=slot>=0;
            if(paid)p.getInventory().removeItem(slot,1);
            else paid=w.spend(Map.of("plate",1),false);
            if(paid){
                n.putInt("integrity",Math.min(100,n.getInt("integrity")+15));
                for(String part:Catalog.PARTS)n.putInt(part,Math.max(0,n.getInt(part)-15));
                w.sendData();changed=true;
            }
        }
        if(changed)Suit.save(worn,n);
        return changed;
    }
    void maintain(){
        if(owner==null||level==null||level.getGameTime()%20!=0)return;
        if(kind==4){
            rpm=output=0;
            var w=adjacentPower();
            if(w!=null)rpm=Math.abs((int)w.getSpeed());
            return;
        }
        var a=display();rpm=output=0;
        if(a==null)return;
        var s=Suit.worn(a);var n=Suit.read(s);
        if(!n.hasUUID("owner")||!n.getUUID("owner").equals(owner))return;
        if(n.getBoolean("lit"))a.setGlowingTag(true);else if(a.isCurrentlyGlowing())a.setGlowingTag(false);
        for(var face:Direction.Plane.HORIZONTAL){
            var link=worldPosition.relative(face);
            if(!level.hasChunkAt(link)||!(level.getBlockEntity(link) instanceof Works w)||!owner.equals(w.owner)||w.getSpeed()==0)continue;
            rpm=Math.abs((int)w.getSpeed());
            int cap=Power.capacity(((Suit)s.getItem()).form,n);
            output=Math.min(cap-n.getInt("energy"),Power.recharge(n,rpm*10));
            if(output>0)n.putInt("energy",n.getInt("energy")+output);
            if(n.getInt("integrity")<100&&w.spend(Map.of("plate",1),false)){
                n.putInt("integrity",Math.min(100,n.getInt("integrity")+15));
                for(String part:Catalog.PARTS)n.putInt(part,Math.max(0,n.getInt(part)-15));
                w.sendData();
            }
            if(!n.equals(Suit.read(s)))Suit.save(s,n);
            break;
        }
    }
    boolean hangar(ServerPlayer p,int key){
        var a=display();
        if(a==null){
            var s=Suit.worn(p);
            if(key!=0||!(s.getItem() instanceof Suit suit)||suit.form.index()>=22||!Suit.allowed(s,p)
                ||!Operations.place(p,s.copy(),net.minecraft.world.phys.Vec3.atBottomCenterOf(worldPosition.above()),p.getYRot())){
                Suit.message(p,"Requires a worn physical frame and overhead space");return false;
            }
            String tx=Ledger.get(p).begin(p,"hangar_transfer",sourcePayload(p,s,0));
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);Ledger.get(p).commit(tx);return true;
        }
        var s=Suit.worn(a);
        if(!Suit.allowed(s,p)&&!Consent.acceptedSuit(p,s)){Consent.requestSuit(p,s,"suit");return false;}
        var n=Suit.read(s);
        switch(key){
            case 1 -> {
                if(p.getInventory().getFreeSlot()<0)return false;
                String tx=Ledger.get(p).begin(p,"hangar_transfer",sourcePayload(p,s,0));
                a.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);a.discard();
                if(!p.getInventory().add(s)){Recovery.get(p).store(p,s);Ledger.get(p).rollback(tx);return false;}
                Ledger.get(p).commit(tx);return true;
            }
            case 2 -> {
                int style=(n.getInt("pose")+1)%4;n.putInt("pose",style);
                a.setLeftArmPose(new net.minecraft.core.Rotations(new int[]{0,-55,-105,-20}[style],0,new int[]{0,-25,-12,-60}[style]));
                a.setRightArmPose(new net.minecraft.core.Rotations(new int[]{0,-55,-10,-20}[style],0,new int[]{0,25,15,60}[style]));
                a.setHeadPose(new net.minecraft.core.Rotations(new int[]{0,-10,10,0}[style],new int[]{0,0,-25,25}[style],0));
            }
            case 3 -> {n.putBoolean("lit",!n.getBoolean("lit"));a.setGlowingTag(n.getBoolean("lit"));}
            case 4 -> {
                var pilot=a.getPersistentData();pilot.putUUID("pilot",p.getUUID());pilot.putLong("timeout",level.getGameTime()+200);
                n.putBoolean("open",true);p.closeContainer();Suit.message(p,"Enter from behind within ten seconds");
            }
            default -> {return false;}
        }
        Suit.save(s,n);return true;
    }
    void charge(){
        if(!(level instanceof net.minecraft.server.level.ServerLevel world)||kind!=1||world.getGameTime()%10!=0)return;
        rpm=output=0;
        if(owner==null)return;
        for(var face:Direction.values()){
            var link=worldPosition.relative(face);
            if(world.hasChunkAt(link)&&world.getBlockEntity(link) instanceof Works works&&owner.equals(works.owner))
                rpm=Math.max(rpm,Math.abs((int)works.getSpeed()));
        }
        if(!enabled||rpm==0||world.hasNeighborSignal(worldPosition))return;
        int budget=8*Math.min(rpm,256);

        for(var p:world.getEntitiesOfClass(ServerPlayer.class,new net.minecraft.world.phys.AABB(worldPosition).inflate(range))){
            supply(p,budget);
            if(output==budget)break;
        }
    }
    void supply(ServerPlayer p,int budget){
            if(!enabled||rpm<=0||owner==null||!p.isAlive()||p.isSpectator()||(!shared&&!authorized(p))||p.distanceToSqr(worldPosition.getCenter())>range*range)return;
            var stack=Suit.worn(p);
            if(!(stack.getItem() instanceof Suit suit)||!Suit.allowed(stack,p))return;
            var n=Suit.read(stack);String key=n.contains("shell")?"reserve":"energy";
            int cap=n.contains("shell")?64000:Power.capacity(suit.form,n);
            int amount=Math.min(cap-n.getInt(key),Math.min(budget-output,Power.recharge(n,rpm*4)));
            if(amount<=0)return;
            output+=amount;n.putInt(key,n.getInt(key)+amount);Suit.save(stack,n);
    }
    boolean action(ServerPlayer p,int key){
        if(!authorized(p))return false;
        if(!Access.begin(this,p)){Suit.message(p,"Station busy");return false;}
        try{
            beginInternalTransfer();
            try{return commitAction(p,key);}
            finally{endInternalTransfer();}
        }finally{Access.end(this);}
    }
    boolean commitAction(ServerPlayer p,int key){
        if(kind==3)return hangar(p,key);
        if(kind==0){
            if(key<0||key>=4)return false;
            var worn=Suit.worn(p);var stored=rack.getStackInSlot(key);
            if(!worn.isEmpty()&&(!rack.isItemValid(key,worn)||!Suit.allowed(worn,p)))return false;
            if(!stored.isEmpty()&&(!(stored.getItem() instanceof Suit a)||a.form.shell()||!Suit.allowed(stored,p)))return false;
            if(worn.isEmpty()&&stored.isEmpty())return false;
            if(worn.getItem() instanceof Suit)Suit.init(worn,p);
            if(stored.getItem() instanceof Suit)Suit.init(stored,p);
            if(!worn.isEmpty()){
                var n=Suit.read(worn);
                if(n.getLong("ready")>p.level().getGameTime())return false;
                n.putBoolean("on",false);Suit.save(worn,n);
            }
            var payload=sourcePayload(p,worn.isEmpty()?stored:worn,key);
            if(!worn.isEmpty()&&!stored.isEmpty()&&Suit.read(stored).hasUUID("serial"))
                payload.putUUID("secondarySerial",Suit.read(stored).getUUID("serial"));
            String tx=Ledger.get(p).begin(p,"locker_swap",payload);
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            if(!stored.isEmpty()&&!Suit.fit(p,stored,35)){p.setItemSlot(EquipmentSlot.CHEST,worn);Ledger.get(p).rollback(tx);return false;}
            rack.setStackInSlot(key,worn);
            Ledger.get(p).commit(tx);
        }else if(kind==1){
            switch(key){
                case 0 -> enabled=!enabled;
                case 1 -> range=Math.max(2,range-1);
                case 2 -> range=Math.min(12,range+1);
                case 3 -> shared=!shared;
                default -> {return false;}
            }
        }else if(kind==4){
            var worn=Suit.worn(p);
            if(!(worn.getItem() instanceof Suit)||!Suit.allowed(worn,p)){Suit.message(p,"Wear your own frame at the maintenance bay");return false;}
            switch(key){
                case 0 -> {if(!serviceWorn(p,true,false,false)){Suit.message(p,"Need a damaged frame, a plate and adjacent rotation");return false;}}
                case 1 -> {if(!serviceWorn(p,false,true,false)){Suit.message(p,"Need charge capacity and a powered adjacent gantry");return false;}}
                case 2 -> {if(!serviceWorn(p,false,false,true)){Suit.message(p,"Frame is already cool");return false;}}
                case 3 -> {
                    var n=Suit.read(worn);String color="color"+bayPart;
                    n.putInt(color,(n.getInt(color)+1)%23);Suit.save(worn,n);
                }
                case 4 -> bayPart=Math.floorMod(bayPart-1,8);
                case 5 -> bayPart=Math.floorMod(bayPart+1,8);
                case 6 -> {
                    var n=Suit.read(worn);
                    if(n.getBoolean("on")||n.contains("shell")){Suit.message(p,"Power down and release the shell first");return false;}
                    int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Foundry.item("plate")));
                    if(slot<0){Suit.message(p,"Carry a plate to refit the selected section");return false;}
                    String tx=Ledger.get(p).begin(p,"maintenance_swap",sourcePayload(p,worn,bayPart));
                    p.getInventory().removeItem(slot,1);
                    n.putInt(Catalog.PARTS.get(bayPart),0);Suit.save(worn,n);
                    Ledger.get(p).commit(tx);
                }
                default -> {return false;}
            }
        }else if(kind==2){
            switch(key){
                case 0 -> course=(course+1)%4;
                case 1 -> spacing=Math.max(2,spacing-1);
                case 2 -> spacing=Math.min(6,spacing+1);
                case 3 -> stages=Math.max(2,stages-1);
                case 4 -> stages=Math.min(10,stages+1);
                case 5 -> {if(!Training.start(p,this))return false;p.closeContainer();}
                case 6 -> p.getPersistentData().remove("foundry_course");
                default -> {return false;}
            }
        }else return false;
        setChanged();return true;
    }
    static final class Unit extends Block implements EntityBlock {
        final String role;
        Unit(String id){super(Properties.of().strength(4).sound(SoundType.METAL).noOcclusion());role=id;}
        public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Depot(pos,state);}
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
            if(level.isClientSide)return null;
            if(role.equals("hangar")||role.equals("maintenance"))return (l,pos,s,b)->{if(b instanceof Depot d)d.maintain();};
            return role.equals("transmitter")?(l,pos,s,b)->{if(b instanceof Depot d)d.charge();}:null;
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player p,BlockHitResult hit){
            if(p instanceof ServerPlayer sp&&!p.isSpectator()&&level.getBlockEntity(pos) instanceof Depot node){
                if(node.owner==null){node.owner=p.getUUID();node.setChanged();}
                if(node.authorized(p))p.openMenu(new SimpleMenuProvider((i,inv,user)->new DepotMenu(i,inv,node),getName()),pos);
                else Suit.message(sp,"Station belongs to another pilot");
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override protected void onRemove(BlockState old,Level level,BlockPos pos,BlockState next,boolean moving){
            if(!old.is(next.getBlock())&&!level.isClientSide&&level.getBlockEntity(pos) instanceof Depot depot){
                for(int i=0;i<4;i++){
                    depot.notifyExtractedSuit(i,depot.rack.getStackInSlot(i).copy());
                    net.minecraft.world.Containers.dropItemStack(level,pos.getX(),pos.getY(),pos.getZ(),depot.rack.extractItem(i,1,false));
                }
            }
            super.onRemove(old,level,pos,next,moving);
        }
    }
}
