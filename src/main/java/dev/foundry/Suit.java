package dev.foundry;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

public final class Suit extends Item {
    final Catalog.Form form;
    final FoundryApi.Frame extension;
    Suit(Catalog.Form form){this(form,null);}
    Suit(Catalog.Form form,FoundryApi.Frame ext){super(new Properties().stacksTo(1).rarity(form.shell()?Rarity.EPIC:Rarity.RARE).fireResistant());this.form=form;this.extension=ext;}
    static CompoundTag read(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    static void save(ItemStack s,CompoundTag t){s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));}
    static boolean allowed(ItemStack s,Player p){var n=read(s);return !n.hasUUID("owner")||p.getUUID().equals(n.getUUID("owner"));}
    static ItemStack worn(LivingEntity p){return p.getItemBySlot(EquipmentSlot.CHEST);}
    static Catalog.Form active(ItemStack s){
        if(!(s.getItem() instanceof Suit a))return Catalog.get(0);
        CompoundTag n=read(s);
        return a.form.index()==22?Catalog.get(n.contains("shell")?n.getInt("shell"):n.getInt("form")):a.form;
    }
    static void init(ItemStack s,Player p){
        var n=read(s);
        if(!n.hasUUID("serial")){
            n.putUUID("serial",UUID.randomUUID());
            n.putInt("energy",((Suit)s.getItem()).form.capacity());
            n.putInt("integrity",100);
        }
        if(p!=null&&!n.hasUUID("owner"))n.putUUID("owner",p.getUUID());
        save(s,n);
    }
    static void message(Player p,String text){p.displayClientMessage(Component.literal(text),true);}
    static boolean fit(Player p,ItemStack s,int delay){
        if(!worn(p).isEmpty()||!allowed(s,p)||((Suit)s.getItem()).form.shell())return false;
        init(s,p);
        var t=read(s);
        t.putLong("ready",p.level().getGameTime()+delay);
        t.putInt("duration",delay);
        t.putBoolean("on",false);
        save(s,t);
        p.setItemSlot(EquipmentSlot.CHEST,s);
        p.level().playSound(null,p.blockPosition(),Foundry.sound("seal"),p.getSoundSource(),1,1);
        return true;
    }
    @Override public boolean canEquip(ItemStack s,EquipmentSlot slot,LivingEntity entity){return false;}
    @Override public InteractionResult useOn(UseOnContext c){
        Player p=c.getPlayer(); if(p==null||form.shell()||form.index()==22)return InteractionResult.PASS;
        if(!c.getLevel().isClientSide){
            var s=c.getItemInHand();
            var pos=Vec3.atBottomCenterOf(c.getClickedPos().relative(c.getClickedFace()));
            if(!allowed(s,p)||!Operations.place(p,s.copy(),pos,p.getYRot()))return InteractionResult.FAIL;
            p.setItemInHand(c.getHand(),ItemStack.EMPTY);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        var s=p.getItemInHand(hand);
        if(!level.isClientSide){
            if(form.index()==22 && fit(p,s.copy(),18)){
                p.setItemInHand(hand,ItemStack.EMPTY);
                return InteractionResultHolder.sidedSuccess(ItemStack.EMPTY,false);
            }
            else message(p,form.shell()?"Dock shell in an upgraded gantry":form.index()==22?"Check owner and chest slot":"Place on clear ground, then enter from behind");
        }
        return InteractionResultHolder.sidedSuccess(s,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        var t=read(stack);
        lines.add(Component.literal(form.hint()).withColor(form.color()));
        lines.add(Component.literal(form.mass()+" kg  /  "+form.armor()+" DEF  /  "+t.getInt("energy")+" of "+Power.capacity(form,t)+" FE").withColor(0xb9baab));
        if(t.hasUUID("serial"))lines.add(Component.literal("Serial  "+t.getUUID("serial").toString().substring(0,8)).withColor(0xcd9155));
    }
}
