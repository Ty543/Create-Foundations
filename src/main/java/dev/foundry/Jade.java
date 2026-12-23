package dev.foundry;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@WailaPlugin
public final class Jade implements IWailaPlugin,IBlockComponentProvider {
    public void registerClient(IWailaClientRegistration reg){
        reg.registerBlockComponent(this,Gantry.class);
        reg.registerBlockComponent(STATION,Depot.Unit.class);
    }
    public ResourceLocation getUid(){return Foundry.id("production");}
    public void appendTooltip(ITooltip tip,BlockAccessor a,IPluginConfig cfg){
        if(a.getBlockEntity() instanceof Works w){
            String fault=w.structure(w.job>=0?w.job:w.selected);
            tip.add(Component.literal(Math.round(Math.abs(w.getSpeed()))+" RPM  /  "+(fault.isEmpty()?"Assembled":fault)));
            if(w.job>=0)tip.add(Component.literal(Catalog.get(w.job).id()+"  "+100*w.progress/Works.FINISH+"%"));
            var stack=w.inventory.getStackInSlot(9);
            if(!stack.isEmpty())tip.add(Component.literal(Suit.read(stack).getInt("energy")+" FE  /  Hull "+Suit.read(stack).getInt("integrity")+"%"));
            if(w.owner!=null)tip.add(Component.literal("Owner locked"));
        }
    }
    static final IBlockComponentProvider STATION=new IBlockComponentProvider(){
        public ResourceLocation getUid(){return Foundry.id("station");}
        public void appendTooltip(ITooltip tip,BlockAccessor a,IPluginConfig cfg){
            if(a.getBlockEntity() instanceof Depot d){
                tip.add(Component.literal(Depot.TYPES.get(d.kind)+(d.owner==null?"  /  unclaimed":"  /  owner locked")));
                if(d.kind==1)tip.add(Component.literal((d.enabled?"Online":"Offline")+"  "+d.range+" m  "+(d.shared?"shared":"owner only")));
                if(d.kind==3)tip.add(Component.literal(d.display()==null?"Display vacant":"Frame docked"));
            }
        }
    };
}
