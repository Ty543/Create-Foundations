package dev.foundry;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import static net.minecraft.commands.Commands.*;

final class DebugCommands {
    static void register(RegisterCommandsEvent e){
        var root=literal("foundry").requires(s->s.hasPermission(2)&&s.isPlayer());
        var spawn=literal("prototype");
        for(var f:Catalog.FORMS)spawn.then(literal(f.id()).executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            if(!p.isCreative()||p.getInventory().getFreeSlot()<0)return 0;
            var s=new ItemStack(Foundry.item(f.id()));Suit.init(s,p);p.getInventory().add(s);return 1;
        }));
        root.then(spawn);
        root.then(literal("research").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();p.getPersistentData().putInt("foundry_forms",Catalog.ALL);p.getPersistentData().putInt("foundry_shells",127);
            Suit.message(p,"Foundry research unlocked");return 1;
        }));
        for(String key:new String[]{"energy","heat","integrity","form"}){
            int max=key.equals("form")?21:key.equals("energy")?64000:100;
            root.then(literal(key).then(argument("value",IntegerArgumentType.integer(0,max)).executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();var s=Suit.worn(p);
                if(!(s.getItem() instanceof Suit a)||!p.isCreative()||!Suit.allowed(s,p))return 0;
                int value=IntegerArgumentType.getInteger(ctx,"value");
                if(key.equals("form")){Control.apply(p,10+value);return Suit.active(s).index()==value?1:0;}
                var n=Suit.read(s);n.putInt(key,key.equals("energy")?Math.min(value,Power.capacity(a.form,n)):value);Suit.save(s,n);
                return 1;
            })));
        }
        e.getDispatcher().register(root);
    }
}
