package dev.foundry;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import java.util.ArrayList;
import java.util.List;

/** Server-authoritative Fabricator mobile production. */
final class Factory {
    static final int COST=40,HEAT=4,TIME=20;
    static boolean fabricator(int f){return f==27;}
    static ItemStack target(ServerPlayer p){
        if(!p.getOffhandItem().isEmpty())return p.getOffhandItem();
        return p.getMainHandItem();
    }
    static boolean busy(CompoundTag n){return n.contains("fabOut")||n.getInt("fabLeft")>0;}
    static void clear(CompoundTag n){
        n.remove("fabOut");n.remove("fabLeft");n.remove("fabHold");n.remove("fabReady");n.remove("fabTx");
    }
    static boolean start(ServerPlayer p,CompoundTag n){
        if(!fabricator(Suit.active(Suit.worn(p)).index())){Suit.message(p,"Fabricator production needs the mobile factory shell");return false;}
        if(!Suit.allowed(Suit.worn(p),p))return false;
        long now=p.level().getGameTime();
        if(busy(n)){Suit.message(p,"Factory already running");return false;}
        if(now<n.getLong("fabReady")){Suit.message(p,"Factory cooling down");return false;}
        if(n.getInt("heat")>=95){Suit.message(p,"Factory overheated");return false;}
        String key=n.contains("shell")?"reserve":"energy";
        if(n.getInt(key)<COST){Suit.message(p,"Factory needs "+COST+" FE");return false;}
        var want=target(p);
        if(want.isEmpty()||want.getItem() instanceof Suit){Suit.message(p,"Hold the desired result in hand");return false;}
        var match=find(p,want);
        if(match==null){Suit.message(p,"No craftable recipe or missing inputs");return false;}
        if(!canFit(p,match.result)){Suit.message(p,"Need inventory space for the result");return false;}
        if(!consume(p,match.taken)){Suit.message(p,"Inputs changed");return false;}
        n.put("fabOut",match.result.save(p.registryAccess()));
        n.put("fabHold",saveAll(p,match.taken));
        n.putInt("fabLeft",TIME);
        n.putInt(key,n.getInt(key)-COST);
        n.putInt("heat",Math.min(100,n.getInt("heat")+HEAT));
        n.putLong("fabReady",now+TIME+10);
        var payload=new CompoundTag();payload.put("fabHold",n.get("fabHold"));payload.put("fabOut",n.get("fabOut"));
        n.putString("fabTx",Ledger.get(p).begin(p,"factory_reserve",payload));
        Suit.save(Suit.worn(p),n);
        Suit.message(p,"Fabricating "+match.result.getHoverName().getString());
        return true;
    }
    static void tick(ServerPlayer p,CompoundTag n,long now){
        if(!busy(n))return;
        if(!fabricator(Suit.active(Suit.worn(p)).index())||!Suit.allowed(Suit.worn(p),p)){abort(p,n);return;}
        int left=n.getInt("fabLeft")-1;
        n.putInt("fabLeft",Math.max(0,left));
        if(now%10==0)n.putInt("heat",Math.min(100,n.getInt("heat")+1));
        if(left>0)return;
        var result=ItemStack.parseOptional(p.registryAccess(),n.getCompound("fabOut"));
        if(result.isEmpty()){abort(p,n);return;}
        if(!canFit(p,result)){n.putInt("fabLeft",1);return;}
        if(!give(p,result.copy())){n.putInt("fabLeft",1);return;}
        n.remove("fabHold");
        if(n.contains("fabTx")){Ledger.get(p).commit(n.getString("fabTx"));n.remove("fabTx");}
        clear(n);
        Suit.message(p,"Factory cycle complete");
    }
    static void cancel(ServerPlayer p,CompoundTag n){
        if(!busy(n)){Suit.message(p,"No factory job");return;}
        abort(p,n);
        Suit.message(p,"Factory job cancelled");
    }
    static void abort(ServerPlayer p,CompoundTag n){
        restore(p,n);
        if(n.contains("fabTx")){Ledger.get(p).rollback(n.getString("fabTx"));n.remove("fabTx");}
        clear(n);
    }
    static void restore(ServerPlayer p,CompoundTag n){
        if(!n.contains("fabHold"))return;
        for(var stack:loadAll(p,n.getList("fabHold",Tag.TAG_COMPOUND))){
            if(stack.isEmpty())continue;
            if(!give(p,stack.copy()))p.drop(stack.copy(),false);
        }
        n.remove("fabHold");
        n.remove("fabOut");
        n.remove("fabLeft");
        n.remove("fabTx");
    }
    record Match(ItemStack result,List<ItemStack> taken){}
    static Match find(ServerPlayer p,ItemStack want){
        var recipes=p.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        for(RecipeHolder<CraftingRecipe> holder:recipes){
            var recipe=holder.value();
            ItemStack result=recipe.getResultItem(p.registryAccess());
            if(result.isEmpty()||!ItemStack.isSameItem(result,want))continue;
            var taken=take(p,recipe.getIngredients());
            if(taken==null)continue;
            var grid=grid(recipe,taken);
            if(!recipe.matches(grid,p.level()))continue;
            var assembled=recipe.assemble(grid,p.registryAccess());
            if(assembled.isEmpty())continue;
            return new Match(assembled,taken);
        }
        return null;
    }
    static List<ItemStack> take(ServerPlayer p,NonNullList<Ingredient> ingredients){
        int[] used=new int[p.getInventory().items.size()];
        var taken=new ArrayList<ItemStack>();
        for(var ingredient:ingredients){
            if(ingredient.isEmpty()){taken.add(ItemStack.EMPTY);continue;}
            boolean found=false;
            for(int i=0;i<p.getInventory().items.size();i++){
                var stack=p.getInventory().items.get(i);
                if(stack.isEmpty()||used[i]>=stack.getCount())continue;
                if(!ingredient.test(stack))continue;
                used[i]++;
                taken.add(stack.copyWithCount(1));
                found=true;break;
            }
            if(!found)return null;
        }
        return taken.stream().allMatch(ItemStack::isEmpty)?null:taken;
    }
    static boolean consume(ServerPlayer p,List<ItemStack> taken){
        var copy=new ArrayList<ItemStack>();
        for(var need:taken){
            if(need.isEmpty())continue;
            int slot=findMatch(p,need);
            if(slot<0){
                for(var back:copy)p.getInventory().add(back);
                return false;
            }
            p.getInventory().removeItem(slot,1);
            copy.add(need.copyWithCount(1));
        }
        return true;
    }
    static int findMatch(ServerPlayer p,ItemStack need){
        for(int i=0;i<p.getInventory().items.size();i++){
            var stack=p.getInventory().items.get(i);
            if(!stack.isEmpty()&&ItemStack.isSameItemSameComponents(stack,need))return i;
        }
        for(int i=0;i<p.getInventory().items.size();i++){
            var stack=p.getInventory().items.get(i);
            if(!stack.isEmpty()&&ItemStack.isSameItem(stack,need))return i;
        }
        return -1;
    }
    static CraftingInput grid(CraftingRecipe recipe,List<ItemStack> taken){
        int w=3,h=3;
        if(recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped){
            w=Math.max(1,shaped.getWidth());h=Math.max(1,shaped.getHeight());
        }else if(taken.size()<=4){w=2;h=2;}
        else if(taken.size()==1){w=1;h=1;}
        var cells=NonNullList.withSize(w*h,ItemStack.EMPTY);
        for(int i=0;i<Math.min(cells.size(),taken.size());i++)cells.set(i,taken.get(i));
        return CraftingInput.of(w,h,cells);
    }
    static boolean canFit(ServerPlayer p,ItemStack result){
        if(p.getInventory().getFreeSlot()>=0)return true;
        for(var stack:p.getInventory().items){
            if(ItemStack.isSameItemSameComponents(stack,result)&&stack.getCount()+result.getCount()<=stack.getMaxStackSize())return true;
        }
        return false;
    }
    static boolean give(ServerPlayer p,ItemStack result){
        for(int i=0;i<p.getInventory().items.size()&&!result.isEmpty();i++){
            var stack=p.getInventory().items.get(i);
            if(stack.isEmpty()||!ItemStack.isSameItemSameComponents(stack,result))continue;
            int space=stack.getMaxStackSize()-stack.getCount();
            if(space<=0)continue;
            int move=Math.min(space,result.getCount());
            stack.grow(move);result.shrink(move);
        }
        for(int i=0;i<p.getInventory().items.size()&&!result.isEmpty();i++){
            if(!p.getInventory().items.get(i).isEmpty())continue;
            p.getInventory().items.set(i,result.copy());
            result.setCount(0);
        }
        return result.isEmpty();
    }
    static ListTag saveAll(ServerPlayer p,List<ItemStack> stacks){
        var list=new ListTag();
        for(var stack:stacks)list.add(stack.save(p.registryAccess()));
        return list;
    }
    static List<ItemStack> loadAll(ServerPlayer p,ListTag list){
        var out=new ArrayList<ItemStack>();
        for(int i=0;i<list.size();i++)out.add(ItemStack.parseOptional(p.registryAccess(),list.getCompound(i)));
        return out;
    }
}
