package dev.foundry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;

public record Control(int action) implements CustomPacketPayload {
    public static final Type<Control> TYPE=new Type<>(Foundry.id("control"));
    public static final StreamCodec<RegistryFriendlyByteBuf,Control> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Control::action,Control::new);
    public Type<Control> type(){return TYPE;}
    static void handle(Control c,IPayloadContext ctx){
        ctx.enqueueWork(()->{if(ctx.player() instanceof ServerPlayer p&&p.isAlive()&&!p.isSpectator())apply(p,c.action);});
    }
    static void apply(ServerPlayer p,int k){
        if(k==191||k==192||k==193){Consent.respond(p,k);return;}
        var stack=Suit.worn(p);
        var level=p.serverLevel();var now=level.getGameTime();
        if(!(stack.getItem() instanceof Suit a)||!Suit.allowed(stack,p))return;
        if(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)return;
        var n=Suit.read(stack);
        if(now<n.getLong("ready")||now<n.getLong("next"))return;
        boolean omni=a.form.index()==22;
        int f=Suit.active(stack).index();
        if(k==82){
            if(now<n.getLong("offer"))return;
            Dispatch.rescue(p,true);n.putLong("offer",now+100);
        }else if(k==0){
            if(f==3&&!Foundry.CLOAK.get()){Suit.message(p,"Cloaking disabled");return;}
            if(f==3&&!n.getBoolean("on")&&!Forms.cloakReady(n,now)){Suit.message(p,"Cloak recharging");return;}
            n.putBoolean("on",!n.getBoolean("on"));
            if(!n.getBoolean("on")&&n.getBoolean("barrier"))Forms.clearBarrier(n);
            if(n.getBoolean("on"))Operations.trigger(p,n,f);
        }else if(k==1){
            if(n.contains("shell")){
                int slot=p.getInventory().getFreeSlot();
                if(slot<0){Suit.message(p,"Free one inventory slot for the shell");return;}
                var shell=eject(p,n);
                if(shell.isEmpty())return;
                transition(n,now,30);Suit.save(stack,n);
                p.getInventory().setItem(slot,shell);
                Suit.message(p,"Emergency release. Shell recovered into inventory");
                return;
            }
            if(omni){
                if(p.getInventory().getFreeSlot()<0){Suit.message(p,"Free one inventory slot");return;}
                p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);p.getInventory().add(stack);
            }else {
                if(!Operations.place(p,stack.copy(),p.position(),p.getYRot())){Suit.message(p,"Exit obstructed");return;}
                p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
                Vec3 back=p.position().subtract(p.getLookAngle().multiply(1,0,1).normalize());
                if(level.noCollision(p,p.getBoundingBox().move(back.subtract(p.position()))))p.teleportTo(back.x,back.y,back.z);
            }
            return;
        }else if(k>=10&&k<32&&omni&&!n.contains("shell")){
            if(!p.isCreative()&&(p.getPersistentData().getInt("foundry_forms")&(1<<(k-10)))==0)return;
            if(n.getInt("energy")<100)return;
            n.putInt("energy",n.getInt("energy")-100);
            n.putInt("form",k-10);transition(n,now,20);
        }else if(k>=40&&k<=47&&omni){
            boolean returning=k==47;
            if(returning!=n.contains("shell"))return;
            int id=returning?n.getInt("shell"):k-40+23;
            var dock=BlockPos.of(n.getLong("dock"+id));
            if(!level.dimension().location().toString().equals(n.getString("dim"+id))||!level.hasChunkAt(dock)||!(level.getBlockEntity(dock) instanceof Works w)||!w.claim(p)){
                Suit.message(p,"Link to a loaded hangar in this dimension");return;
            }
            var slot=w.inventory.getStackInSlot(9);
            if(returning){
                if(!slot.isEmpty()||w.job>=0){Suit.message(p,"Clear the hangar output");return;}
                var shell=eject(p,n);
                if(shell.isEmpty())return;
                w.inventory.setStackInSlot(9,shell);
            }else{
                if(!p.isCreative()&&(p.getPersistentData().getInt("foundry_shells")&(1<<(id-23)))==0){Suit.message(p,"Research this shell first");return;}
                if(!slot.is(Foundry.item(Catalog.get(id).id()))||!Suit.allowed(slot,p)||!w.structure(id).isEmpty()){Suit.message(p,"Shell unavailable");return;}
                if(!level.noCollision(p,p.getBoundingBox().inflate(.8,0,.8).expandTowards(0,1.8,0))){Suit.message(p,"Clear 3 x 4 x 3 deployment area");return;}
                Suit.init(slot,p);
                var inner=new CompoundTag();
                moveHull(n,inner);n.put("inner",inner);moveHull(Suit.read(slot),n);
                n.put("outer",slot.save(level.registryAccess()));n.putInt("shell",id);n.putInt("reserve",Suit.read(slot).getInt("energy"));
                w.inventory.setStackInSlot(9,ItemStack.EMPTY);
            }
            w.sendData();transition(n,now,60);
        }else if(k>=50&&k<=55){
            String key=new String[]{"adapt","eco","camo","visor","auto","advanced"}[k-50];
            if(k==54&&!n.getBoolean("auto")&&(!n.contains("base")||!level.dimension().location().toString().equals(n.getString("dimension")))){
                Suit.message(p,"Select a destination in this dimension");return;
            }
            n.putBoolean(key,!n.getBoolean(key));
        }else if(k==56||k>=90&&k<=97){
            int index=k==56?0:k-90;
            var point=p.blockPosition();
            String dimension=level.dimension().location().toString();
            n.putLong("waypoint"+index,point.asLong());n.putString("world"+index,dimension);
            n.putInt("destination",index);n.putLong("base",point.asLong());n.putString("dimension",dimension);
            n.putBoolean("auto",false);Suit.message(p,"Navigation "+index+" saved at "+point.toShortString());
        }else if(k>=100&&k<=107){
            int index=k-100;
            if(!n.contains("waypoint"+index)){Suit.message(p,"Record this waypoint first");return;}
            n.putInt("destination",index);n.putLong("base",n.getLong("waypoint"+index));
            n.putString("dimension",n.getString("world"+index));n.putBoolean("auto",false);
        }else if(k>=110&&k<=117){
            int index=k-110;
            n.remove("waypoint"+index);n.remove("world"+index);
            if(n.getInt("destination")==index){n.remove("base");n.remove("dimension");n.putBoolean("auto",false);}
        }else if(k>=120&&k<152){
            int part=(k-120)%8;
            int mode=(k-120)/8;
            if(mode==0)n.putInt("badge"+part,(n.getInt("badge"+part)+1)%5);
            if(mode==1)n.putInt("number"+part,(n.getInt("number"+part)+1)%11);
            if(mode==2){
                var label=p.getOffhandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
                if(label==null||!p.getOffhandItem().is(Items.NAME_TAG)){Suit.message(p,"Hold a named tag in your offhand");return;}
                String name=net.minecraft.util.StringUtil.stripColor(label.getString()).replaceAll("[^a-zA-Z0-9 ._-]","");
                n.putString("title"+part,name.substring(0,Math.min(16,name.length())));
            }
            if(mode==3){for(String prefix:new String[]{"number","badge","title","color"})n.remove(prefix+part);}
        }else if(k>=152&&k<171&&f==28){
            if(k==170){
                for(int wing=0;wing<3;wing++)n.putInt("drone"+wing,5);
                n.putBoolean("on",false);
            }else{
                int wing=(k-152)/6,task=(k-152)%6;
                n.putInt("drone"+wing,task);if(task==3)n.remove("origin");
                if(n.getBoolean("on")&&task!=5)Field.deploy(p);
            }
        }else if(k==84||k==85){
            if(f!=5&&f!=17&&f!=25){Suit.message(p,"Requires a flight frame");return;}
            if(k==84){
                int mode=(n.getInt("flight")+1)%3;
                n.putInt("flight",mode);n.putBoolean("auto",false);
                Suit.message(p,new String[]{"Cruise","Hover","Glide"}[mode]);
            }else{
                String key=n.contains("shell")?"reserve":"energy";
                long rolled=n.getLong("roll");
                if(!n.getBoolean("on")||n.getInt(key)<180||p.onGround()||p.isInWater()||(rolled>0&&rolled>now-25)){
                    Suit.message(p,"Roll requires active airborne drive and 180 FE");return;
                }
                var side=p.getLookAngle().cross(new Vec3(0,1,0)).normalize();
                if(!level.noCollision(p,p.getBoundingBox().move(side))){Suit.message(p,"Roll obstructed");return;}
                n.putInt(key,n.getInt(key)-180);n.putLong("roll",now+14);
            }
        }else if(k==83){
            if(!Power.swap(p,n,a.form))return;
        }else if(k==57){
            var cell=p.getInventory().findSlotMatchingItem(new ItemStack(Foundry.item("cell")));
            if(cell<0){Suit.message(p,"Power cell missing");return;}
            if(n.getInt("energy")>=Power.capacity(a.form,n))return;
            p.getInventory().removeItem(cell,1);n.putInt("energy",Math.min(Power.capacity(a.form,n),n.getInt("energy")+Power.recharge(n,6000)));
        }else if(k>=60&&k<68){
            String key="color"+(k-60);n.putInt(key,(n.getInt(key)+1)%23);
        }else if(k>=70&&k<78){
            int slot=k-70;
            var ref=p.getOffhandItem();
            if(!(ref.getItem() instanceof Suit b)||b.form.index()>=22||!Suit.allowed(ref,p)){Suit.message(p,"Hold a donor frame in your offhand");return;}
            var other=Suit.read(ref);String key="part"+slot;
            int old=n.contains(key)?n.getInt(key):f;
            if(old>=22)return;
            n.putInt(key,other.contains(key)?other.getInt(key):b.form.index());other.putInt(key,old);
            Suit.save(ref,other);
        }else if(k==80||k==81){
            String key="preset"+f;
            if(k==80){
                CompoundTag preset=new CompoundTag();
                for(String name:new String[]{"eco","advanced","visor","camo"})preset.putBoolean(name,n.getBoolean(name));
                for(int i=0;i<8;i++){
                    for(String prefix:new String[]{"color","number","badge"})preset.putInt(prefix+i,n.getInt(prefix+i));
                    preset.putString("title"+i,n.getString("title"+i));
                }
                preset.putInt("flight",n.getInt("flight"));n.put(key,preset);
            }else n.merge(n.getCompound(key));
        }else if(k>=171&&k<=178){
            if(!Pieces.detach(p,n,k-171))return;
        }else if(k>=179&&k<=186){
            if(!Pieces.recall(p,n,k-179))return;
        }else if(k==187){
            Pieces.recallAll(p,n);
        }else if(k==188){
            if(!Factory.start(p,n))return;
        }else if(k==189){
            Factory.cancel(p,n);
        }else if(k==190){
            if(!Vehicles.dismount(p)){Suit.message(p,"Not seated on a contraption");return;}
            return;
        }else return;
        n.putLong("next",now+3);
        Suit.save(stack,n);level.playSound(null,p.blockPosition(),Foundry.sound("click"),p.getSoundSource(),.5f,1f);
    }
    // The active hull occupies the top-level fields used by damage, paint and repair.
    static void moveHull(CompoundTag from,CompoundTag to){
        move(from,to,"integrity");
        for(int i=0;i<8;i++){
            move(from,to,Catalog.PARTS.get(i));for(String key:new String[]{"color","badge","title","number"})move(from,to,key+i);
        }
    }
    static void move(CompoundTag from,CompoundTag to,String key){
        var value=from.get(key);if(value==null)to.remove(key);else to.put(key,value.copy());
        from.remove(key);
    }
    static ItemStack eject(ServerPlayer p,CompoundTag n){
        var shell=ItemStack.parseOptional(p.registryAccess(),n.getCompound("outer"));
        if(!(shell.getItem() instanceof Suit item)||!item.form.shell()||item.form.index()!=n.getInt("shell")||!Suit.allowed(shell,p)){
            Suit.message(p,"Shell record invalid. Preserve the core for recovery");return ItemStack.EMPTY;
        }
        var state=Suit.read(shell);state.putInt("energy",n.getInt("reserve"));
        if(n.contains("inner")){
            moveHull(n,state);moveHull(n.getCompound("inner"),n);n.remove("inner");
        }
        Suit.save(shell,state);
        n.remove("shell");n.remove("outer");n.remove("reserve");
        return shell;
    }
    static void transition(CompoundTag n,long now,int duration){
        n.putLong("ready",now+duration);n.putInt("duration",duration);n.putBoolean("on",false);
    }
}
