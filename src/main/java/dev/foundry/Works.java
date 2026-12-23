package dev.foundry;
import java.util.*;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

public class Works extends KineticBlockEntity {
    static final int OUTPUT=9, FINISH=12000;
    UUID owner;
    int selected,job=-1,progress,studied,shells;
    boolean auto,repeat,parallel,quality,internalTransfer;
    final UUID[] slotSerials=new UUID[10];
    final ArrayDeque<Integer> queue=new ArrayDeque<>();
    static final int LIMIT=8;
    boolean exportable(){
        if(!quality)return true;
        var stack=inventory.getStackInSlot(OUTPUT);
        if(!(stack.getItem() instanceof Suit a))return false;
        var n=Suit.read(stack);
        if(!n.hasUUID("serial")||!n.hasUUID("owner")||!n.getUUID("owner").equals(owner)||n.contains("shell")
            ||n.getInt("integrity")!=100||n.getInt("energy")<Power.capacity(a.form,n)||n.getInt("heat")>50)return false;
        for(var part:Catalog.PARTS)if(n.getInt(part)>0)return false;
        return true;
    }
    int boosters(){
        int amount=0;
        for(int x:new int[]{-1,1})if(at(x,3,0,"arm"))amount++;
        return amount;
    }
    boolean dispatchTo(Works lane){
        if(queue.isEmpty()||lane==null||lane.owner==null||!lane.owner.equals(owner)||lane.job>=0||!lane.inventory.getStackInSlot(OUTPUT).isEmpty())return false;
        int index=queue.peekFirst();
        if(!unlocked(index))return false;
        if(lane!=this&&(!parallel||!lane.parallel||lane.getSpeed()==0||!lane.structure(index).isEmpty()
            ||!lane.spend(needs(index,Foundry.COST.get()),true)))return false;
        lane.job=queue.removeFirst();lane.progress=0;lane.setChanged();lane.sendData();setChanged();
        if(lane!=this)sendData();
        return true;
    }
    void schedule(){
        if(queue.isEmpty()||owner==null)return;
        dispatchTo(this);
        if(!parallel||queue.isEmpty())return;
        for(int offset:new int[]{-4,4}){
            var pos=worldPosition.offset(offset,0,0);
            if(level.hasChunkAt(pos)&&level.getBlockEntity(pos) instanceof Works lane)dispatchTo(lane);
        }
    }
    final ItemStackHandler inventory=new ItemStackHandler(10){
        @Override protected void onContentsChanged(int slot){
            setChanged();
            UUID previous=slot>=0&&slot<slotSerials.length?slotSerials[slot]:null;
            rememberSlotSerial(slot);
            if(internalTransfer||previous==null)return;
            UUID current=slotSerials[slot];
            if(current!=null&&current.equals(previous))return;
            cancelSlotSerial(slot,previous);
        }
        @Override public boolean isItemValid(int i,ItemStack s){return i!=OUTPUT||s.getItem() instanceof Suit;}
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
    final IItemHandler automation=new RangedWrapper(inventory,0,10){
        @Override public ItemStack extractItem(int i,int amount,boolean simulate){
            ItemStack extracted=i==OUTPUT && auto && exportable()?super.extractItem(i,amount,simulate):ItemStack.EMPTY;
            if(!simulate)notifyExtractedSuit(i,extracted);
            return extracted;
        }
        @Override public ItemStack insertItem(int i,ItemStack stack,boolean simulate){
            return i==OUTPUT?stack:super.insertItem(i,stack,simulate);
        }
    };
    Works(BlockPos pos,BlockState state){super(Foundry.WORKS.get(),pos,state);}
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
        var stack=inventory.getStackInSlot(slot);
        slotSerials[slot]=stack.getItem() instanceof Suit&&Suit.read(stack).hasUUID("serial")?Suit.read(stack).getUUID("serial"):null;
    }
    void rememberAllSerials(){for(int i=0;i<slotSerials.length;i++)rememberSlotSerial(i);}
    void cancelSlotSerial(int slot,UUID serial){
        if(serial==null||level==null||level.isClientSide||!(level instanceof net.minecraft.server.level.ServerLevel serverLevel))return;
        Ledger.get(serverLevel.getServer()).cancelSourceTransfer(serverLevel,worldPosition,slot,serial);
    }
    boolean claim(Player p){
        if(owner==null){owner=p.getUUID();setChanged();}
        if(p instanceof net.minecraft.server.level.ServerPlayer sp&&Access.heldByOther(this,sp))return false;
        return owner.equals(p.getUUID());
    }
    boolean at(int x,int y,int z,String key){return level.getBlockState(worldPosition.offset(x,y,z)).is(Foundry.block(key));}
    String structure(int index){
        if(!at(0,0,1,"platform"))return "Platform 1 south";
        if(!at(0,0,-1,"component_bin"))return "Bin 1 north";
        for(int x:new int[]{-1,1}){
            for(int y=0;y<=2;y++)if(!at(x,y,1,"frame_post"))return "Post "+x+", "+y+", +1";
            if(!at(x,3,1,"arm"))return "Arm "+x+", 3, +1";
        }
        if(index>22&&!at(0,3,1,"upgrade"))return "Upgrade above platform";
        return "";
    }
    static Map<String,Integer> needs(int i,int scale){
        var f=Catalog.get(i);var m=new LinkedHashMap<String,Integer>();
        int tier=f.shell()?4:i==22?2:1;
        m.put("frame",tier*scale);m.put("core",tier*scale);m.put("servo",tier*2*scale);
        m.put("reinforced_plate",Math.max(2,(f.mass()+7)/8)*scale);m.put(f.module(),f.modules()*scale);
        m.put("cooling",tier*scale);if(i>=22)m.put("nano_alloy",tier*2*scale);
        return m;
    }
    int count(String key){
        int sum=0;
        for(int i=0;i<OUTPUT;i++){var s=inventory.getStackInSlot(i);if(s.is(Foundry.item(key)))sum+=s.getCount();}
        return sum;
    }
    boolean spend(Map<String,Integer> bill,boolean check){
        for(var e:bill.entrySet())if(count(e.getKey())<e.getValue())return false;
        if(!check)bill.forEach((id,total)->{
            int left=total;
            for(int i=0;i<OUTPUT&&left>0;i++)if(inventory.getStackInSlot(i).is(Foundry.item(id)))left-=inventory.extractItem(i,left,false).getCount();
        });return true;
    }
    boolean unlocked(int i){return i<22?(studied&(1<<i))!=0:i==22?studied==Catalog.ALL:(shells&(1<<(i-23)))!=0;}
    void start(){if(job<0&&unlocked(selected)&&inventory.getStackInSlot(OUTPUT).isEmpty()){job=selected;progress=0;sendData();}}
    void action(Player p,int key){
        if(!claim(p))return;
        if(p instanceof net.minecraft.server.level.ServerPlayer sp&&!Access.begin(this,sp))return;
        try{perform(p,key);}
        finally{if(p instanceof net.minecraft.server.level.ServerPlayer)Access.end(this);}
    }
    void perform(Player p,int key){
        var data=p.getPersistentData();
        studied=data.getInt("foundry_forms");shells=data.getInt("foundry_shells");
        if(p.isCreative()){studied=Catalog.ALL;shells=127;}
        if(key>=12&&key<42)selected=key-12;
        if(key==0||key==1)selected=Math.floorMod(selected+(key==0?-1:1),Catalog.FORMS.size());
        var f=Catalog.get(selected);
        var output=inventory.getStackInSlot(OUTPUT);
        if(key==2&&!unlocked(selected)){
            if(selected>=22&&studied!=Catalog.ALL){Suit.message(p,"Research all regular frames first");return;}
            if(!spend(Map.of("circuit",f.shell()?4:1,f.module(),1),false)){Suit.message(p,"Research needs circuits and "+f.module());return;}
            if(f.shell())shells|=1<<(selected-23);else studied|=1<<selected;
            data.putInt("foundry_forms",studied);data.putInt("foundry_shells",shells);
        }
        if(key==3)start();
        if(key==42&&queue.size()<LIMIT&&unlocked(selected))queue.addLast(selected);
        if(key==43&&!queue.isEmpty())queue.removeLast();
        if(key==44)parallel=!parallel;
        if(key==45)quality=!quality;
        if(key==46&&!queue.isEmpty())queue.addLast(queue.removeFirst());
        if(key==4){job=-1;progress=0;repeat=false;}
        if(key==5&&!output.isEmpty()&&p.distanceToSqr(worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+1.5)<1.1
          &&structure(((Suit)output.getItem()).form.index()).isEmpty()&&getSpeed()!=0&&Suit.fit(p,output.copy(),60))inventory.setStackInSlot(OUTPUT,ItemStack.EMPTY);
        if(key==6&&job<0&&output.isEmpty()&&Suit.worn(p).getItem() instanceof Suit &&Suit.allowed(Suit.worn(p),p)&&!Suit.read(Suit.worn(p)).contains("shell")){
            var s=Suit.worn(p);p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,ItemStack.EMPTY);inventory.setStackInSlot(OUTPUT,s);
        }
        if(key==7)auto=!auto;
        if(key==8)repeat=!repeat;
        if(key==9&&p.isCreative()&&output.isEmpty()&&job<0){var s=new ItemStack(Foundry.item(f.id()));Suit.init(s,p);inventory.setStackInSlot(OUTPUT,s);}
        if(key==10&&output.getItem() instanceof Suit a&&Suit.allowed(output,p)&&job<0&&getSpeed()!=0){
            var n=Suit.read(output);
            if(a.extension!=null||n.contains("shell")||n.contains("cargo"))return;
            var bill=needs(a.form.index(),1);
            inventory.setStackInSlot(OUTPUT,ItemStack.EMPTY);
            bill.forEach((k,v)->{if(v>=2)p.getInventory().placeItemBackInInventory(new ItemStack(Foundry.item(k),v/2));});
        }
        if(key==11&&output.getItem() instanceof Suit a&&a.form.shell()&&Suit.allowed(output,p)&&structure(a.form.index()).isEmpty()){
            var core=Suit.worn(p);
            if(core.is(Foundry.item("omni"))&&Suit.allowed(core,p)){
                var n=Suit.read(core);n.putLong("dock"+a.form.index(),worldPosition.asLong());
                n.putString("dim"+a.form.index(),level.dimension().location().toString());Suit.save(core,n);
            }
        }
        setChanged();sendData();
    }
    @Override public void tick(){
        super.tick();if(level==null||level.isClientSide)return;
        if(level.getGameTime()%10==0&&owner!=null){
            schedule();
            if(queue.isEmpty()&&(repeat||level.hasNeighborSignal(worldPosition)))start();
        }
        int rpm=(int)Math.abs(getSpeed());if(rpm==0)return;
        var output=inventory.getStackInSlot(OUTPUT);
        if(output.getItem() instanceof Suit a){
            if(level.getGameTime()%10==0){
                var n=Suit.read(output);int charge=n.getInt("energy");boolean changed=false;
                if(charge<Power.capacity(a.form,n)){n.putInt("energy",Math.min(Power.capacity(a.form,n),charge+Power.recharge(n,rpm*5)));changed=true;}
                if(n.getInt("heat")>0){n.putInt("heat",Math.max(0,n.getInt("heat")-Foundry.COOL.get()));changed=true;}
                if((n.getInt("integrity")<100||Catalog.PARTS.stream().anyMatch(part->n.getInt(part)>0))&&spend(Map.of("plate",1),false)){
                    n.putInt("integrity",Math.min(100,n.getInt("integrity")+15));
                    for(String part:Catalog.PARTS)n.putInt(part,Math.max(0,n.getInt(part)-15));changed=true;
                }
                if(changed){Suit.save(output,n);setChanged();sendData();}
            }
            return;
        }
        if(job<0||level.getGameTime()%4!=0||!structure(job).isEmpty())return;
        var bill=needs(job,Foundry.COST.get());
        if(!spend(bill,true))return;
        int prev=progress;
        progress+=Math.min(256,rpm)*(4+boosters());
        if(progress/2000!=prev/2000)level.playSound(null,worldPosition,Foundry.sound("servo"),SoundSource.BLOCKS,.6f,1);
        if(progress>=FINISH&&spend(bill,false)){
            var stack=new ItemStack(Foundry.item(Catalog.get(job).id()));
            Suit.init(stack,null);var n=Suit.read(stack);n.putUUID("owner",owner);Suit.save(stack,n);
            inventory.setStackInSlot(OUTPUT,stack);job=-1;progress=0;
        }
        setChanged();sendData();
    }
    @Override public void setLevel(net.minecraft.world.level.Level level){super.setLevel(level);SuitStores.track(this);rememberAllSerials();}
    @Override public void onLoad(){super.onLoad();SuitStores.track(this);rememberAllSerials();}
    @Override public void invalidate(){SuitStores.untrack(this);super.invalidate();}
    @Override public void onChunkUnloaded(){SuitStores.untrack(this);super.onChunkUnloaded();}
    @Override public void destroy(){
        if(level!=null&&!level.isClientSide)for(int i=0;i<=OUTPUT;i++){
            var dropped=inventory.getStackInSlot(i).copy();
            var extracted=inventory.extractItem(i,64,false);
            if(extracted.isEmpty())notifyExtractedSuit(i,dropped);
            net.minecraft.world.Containers.dropItemStack(level,worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+.5,extracted);
        }
        super.destroy();
    }
    @Override protected void write(CompoundTag t,HolderLookup.Provider r,boolean sync){
        super.write(t,r,sync);t.put("parts",inventory.serializeNBT(r));if(owner!=null)t.putUUID("owner",owner);
        t.putIntArray("queue",queue.stream().mapToInt(Integer::intValue).toArray());
        t.putBoolean("parallel",parallel);t.putBoolean("quality",quality);
        t.putInt("progress",progress);t.putInt("job",job);t.putInt("selected",selected);t.putInt("studied",studied);t.putInt("shells",shells);t.putBoolean("export",auto);t.putBoolean("repeat",repeat);
    }
    @Override protected void read(CompoundTag t,HolderLookup.Provider r,boolean sync){
        super.read(t,r,sync);
        boolean previous=internalTransfer;internalTransfer=true;
        try{if(t.contains("parts"))inventory.deserializeNBT(r,t.getCompound("parts"));}
        finally{internalTransfer=previous;rememberAllSerials();}
        if(t.hasUUID("owner"))owner=t.getUUID("owner");
        queue.clear();
        for(int entry:t.getIntArray("queue"))if(entry>=0&&entry<Catalog.FORMS.size()&&queue.size()<LIMIT)queue.addLast(entry);
        quality=t.getBoolean("quality");parallel=t.getBoolean("parallel");
        progress=t.getInt("progress");job=t.contains("job")?t.getInt("job"):-1;selected=t.getInt("selected");studied=t.getInt("studied");shells=t.getInt("shells");auto=t.getBoolean("export");repeat=t.getBoolean("repeat");
    }
}
