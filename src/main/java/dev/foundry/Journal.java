package dev.foundry;
import mezz.jei.api.*;
import mezz.jei.api.registration.*;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@JeiPlugin
public final class Journal implements IModPlugin {
    static final RecipeType<Catalog.Form> TYPE=RecipeType.create(Foundry.ID,"gantry",Catalog.Form.class);
    public ResourceLocation getPluginUid(){return Foundry.id("journal");}
    static int scale(){
        try{return Math.max(1,Foundry.COST.get());}
        catch(Throwable ignored){return 1;}
    }
    public void registerCategories(IRecipeCategoryRegistration registry){
        var icon=registry.getJeiHelpers().getGuiHelper().createDrawableItemStack(new ItemStack(Foundry.GANTRY.get()));
        registry.addRecipeCategories(new IRecipeCategory<Catalog.Form>(){
            public RecipeType<Catalog.Form> getRecipeType(){return TYPE;}
            public int getWidth(){return 162;}
            public int getHeight(){return 56;}
            public Component getTitle(){return Component.literal("Foundry Gantry");}
            public IDrawable getIcon(){return icon;}
            public void setRecipe(IRecipeLayoutBuilder b,Catalog.Form f,IFocusGroup focus){
                int i=0;
                for(var e:Works.needs(f.index(),scale()).entrySet())b.addSlot(RecipeIngredientRole.INPUT,i++*18,17).addItemStack(new ItemStack(Foundry.item(e.getKey()),e.getValue()));
                b.addSlot(RecipeIngredientRole.OUTPUT,144,17).addItemStack(new ItemStack(Foundry.item(f.id())));
            }
            public void draw(Catalog.Form f,IRecipeSlotsView slots,GuiGraphics g,double mx,double my){
                g.drawString(Minecraft.getInstance().font,f.shell()?"Upgraded gantry":"Rotational assembly",1,2,0xff49403c,false);
                g.drawString(Minecraft.getInstance().font,"Cost x"+scale()+" / research required",1,41,0xff49403c,false);
            }
        });
    }
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg){
        reg.addRecipeCatalyst(new ItemStack(Foundry.GANTRY.get()),TYPE);
        reg.addRecipeCatalyst(new ItemStack(Foundry.block("upgrade")),TYPE);
        reg.addRecipeCatalyst(new ItemStack(Foundry.item("portable_foundry")),mezz.jei.api.constants.RecipeTypes.CRAFTING);
        reg.addRecipeCatalyst(new ItemStack(Foundry.block("workbench")),mezz.jei.api.constants.RecipeTypes.CRAFTING);
    }
    public void registerRecipes(IRecipeRegistration reg){
        reg.addRecipes(TYPE,Catalog.FORMS);
        for(var f:Catalog.FORMS)reg.addItemStackInfo(new ItemStack(Foundry.item(f.id())),Component.literal(f.hint()));
        for(String key:Catalog.COMPONENTS){
            var item=Foundry.item(key);
            if(item!=Items.AIR)reg.addItemStackInfo(new ItemStack(item),Component.literal("Foundry component. Datapacks may override this recipe."));
        }
        for(String key:new String[]{"gantry","locker","hangar","transmitter","trial_gate","maintenance","workbench"}){
            var item=Foundry.item(key);
            if(item!=Items.AIR)reg.addItemStackInfo(new ItemStack(item),Component.literal("Foundry station. Owner UUID locks apply in multiplayer."));
        }
    }
    public void registerItemSubtypes(ISubtypeRegistration registration){}
    public void onRuntimeAvailable(IJeiRuntime runtime){
        var unfinished=Foundry.item("unfinished_servo");
        if(unfinished!=Items.AIR)runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,java.util.List.of(new ItemStack(unfinished)));
    }
}
