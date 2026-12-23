package dev.foundry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

final class Service extends Item {
    final String mode;
    Service(String key){super(new Properties().stacksTo(1));mode=key;}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> lines,TooltipFlag flags){
        var data=Suit.read(stack);
        lines.add(Component.literal(switch(mode){
            case "suitcase" -> data.contains("packed")?"Use on clear ground to unfold":"Use while worn to stow a physical frame";
            case "portable_foundry" -> "Use to craft • Sneak to repair with a plate";
            case "blueprint" -> "Sneak to scan paint • Use to restore";
            default -> "Sneak to save controls • Use to load";
        }).withColor(0xe3b777));
        if(data.contains("design"))lines.add(Component.literal(data.getString("design")).withColor(0x7fe2cf));
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        var p=ctx.getPlayer();if(p==null)return InteractionResult.PASS;
        var s=ctx.getItemInHand();var t=Suit.read(s);
        if(mode.equals("suitcase")&&p.isShiftKeyDown()&&p.level().getBlockEntity(ctx.getClickedPos()) instanceof Works w){
            if(p instanceof ServerPlayer sp)Dispatch.link(sp,s,w);
            return InteractionResult.sidedSuccess(p.level().isClientSide);
        }
        if(mode.equals("blueprint")&&p.isShiftKeyDown()){
            if(p instanceof ServerPlayer sp)Field.scan(sp,s,ctx.getClickedPos());
            return InteractionResult.sidedSuccess(p.level().isClientSide);
        }
        if(mode.equals("suitcase")&&t.contains("packed")){
            if(!ctx.getLevel().isClientSide){
                var suit=ItemStack.parseOptional(p.registryAccess(),t.getCompound("packed"));
                if(suit.getItem() instanceof Suit&&Suit.allowed(suit,p)&&Operations.place(p,suit,Vec3.atBottomCenterOf(ctx.getClickedPos().relative(ctx.getClickedFace())),p.getYRot())){
                    t.remove("packed");t.remove("design");Suit.save(s,t);
                }else Suit.message(p,"Frame locked or space blocked");
            }
            return InteractionResult.sidedSuccess(p.level().isClientSide);
        }
        return InteractionResult.PASS;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
        var s=p.getItemInHand(hand);
        if(!l.isClientSide)operate(p,s);
        return InteractionResultHolder.sidedSuccess(s,l.isClientSide);
    }
    void operate(Player p,ItemStack tool){
        var stack=Suit.worn(p);var t=Suit.read(tool);var n=Suit.read(stack);
        if(mode.equals("suitcase")&&t.contains("station")&&p instanceof ServerPlayer sp){Dispatch.remote(sp,tool);return;}
        if(mode.equals("portable_foundry")&&!p.isShiftKeyDown()){craft(p);return;}
        if(!(stack.getItem() instanceof Suit a)||!Suit.allowed(stack,p)){Suit.message(p,"Equip your frame first");return;}
        switch(mode){
          case "portable_foundry"->{
            int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Foundry.item("plate")));
            if(slot<0||n.getInt("integrity")>=100){Suit.message(p,"Requires a damaged frame and a plate");return;}
            p.getInventory().removeItem(slot,1);n.putInt("integrity",Math.min(100,n.getInt("integrity")+10));
            for(var id:Catalog.PARTS)n.putInt(id,Math.max(0,n.getInt(id)-10));
            Suit.save(stack,n);Suit.message(p,"Field repair complete");
          }
          case "suitcase"->{
            if(a.form.index()>=22||t.contains("packed")||p.containerMenu!=p.inventoryMenu)return;
            n.putBoolean("on",false);Suit.save(stack,n);t.put("packed",stack.save(p.registryAccess()));t.putString("design",a.form.id());
            Suit.save(tool,t);p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
          }
          default->{
            boolean record=p.isShiftKeyDown();
            if(!record&&!t.contains("design")){Suit.message(p,"Sneak and use to record");return;}
            var src=record?n:t;var dst=record?t:n;
            if(mode.equals("blueprint")){
                for(int i=0;i<8;i++)dst.putInt("color"+i,src.getInt("color"+i));
            }else for(String key:new String[]{"eco","advanced","adapt","visor","camo"})dst.putBoolean(key,src.getBoolean(key));
            if(record)t.putString("design",Suit.active(stack).id());
            Suit.save(record?tool:stack,dst);Suit.message(p,record?"Configuration recorded":"Configuration applied");
          }
        }
    }
    static void craft(Player p){
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new CraftingMenu(id,inv,ContainerLevelAccess.create(user.level(),user.blockPosition())){
            @Override public boolean stillValid(Player user){return user.isAlive();}
        },Component.literal("Portable Foundry")));
    }
    static void cargo(Player p,ItemStack suit){
        if(p.containerMenu!=p.inventoryMenu)return;
        var bag=new SimpleContainer(27){
            @Override public boolean canPlaceItem(int i,ItemStack s){return !(s.getItem() instanceof Suit)&&!s.is(Foundry.item("suitcase"))&&s.getItem().canFitInsideContainerItems();}
            @Override public boolean stillValid(Player player){return player.isAlive()&&Suit.worn(player)==suit;}
        };
        ContainerHelper.loadAllItems(Suit.read(suit).getCompound("cargo"),bag.getItems(),p.registryAccess());
        bag.addListener(container->{
            var n=Suit.read(suit);
            if(bag.isEmpty())n.remove("cargo");
            else n.put("cargo",ContainerHelper.saveAllItems(new CompoundTag(),bag.getItems(),p.registryAccess()));
            Suit.save(suit,n);
        });
        p.openMenu(new SimpleMenuProvider((id,inv,user)->ChestMenu.threeRows(id,inv,bag),Component.literal("Foundry | Cargo rack")));
    }

    static class Station extends Block {
        final String role;
        Station(String role){super(Properties.of().strength(3).sound(SoundType.METAL).noOcclusion());this.role=role;}
        @Override protected InteractionResult useWithoutItem(BlockState state,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(p instanceof ServerPlayer sp){
                switch(role){
                    case "beacon" -> {
                        if(Suit.worn(p).getItem() instanceof Suit){Control.apply(sp,56);Suit.message(p,"Home set at "+p.blockPosition().toShortString());}
                        else Suit.message(p,"Wear a navigation helmet");
                    }
                    case "charging_pad" -> Control.apply(sp,57);
                    case "workbench" -> {Recovery.get(sp).retrieve(sp);craft(p);}
                    case "hangar" -> {
                        var s=Suit.worn(p);
                        if(s.getItem() instanceof Suit a&&a.form.index()<22&&Suit.allowed(s,p)&&Operations.place(p,s.copy(),Vec3.atBottomCenterOf(pos.above()),p.getYRot())){
                            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
                        }else Suit.message(p,"Requires a worn physical frame and overhead space");
                    }
                }
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
    }
}
