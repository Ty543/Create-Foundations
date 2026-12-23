package dev.foundry;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import com.simibubi.create.api.stress.BlockStressValues;

@Mod(Foundry.ID)
public final class Foundry {
    public static final String ID="create_foundry";
    public static final Logger LOG=LogUtils.getLogger();
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,ID);
    static final DeferredBlock<Gantry> GANTRY=BLOCKS.register("gantry",Gantry::new);
    static final Supplier<BlockEntityType<Works>> WORKS=TYPES.register("gantry",()->BlockEntityType.Builder.of(Works::new,GANTRY.get()).build(null));
    static final Supplier<MenuType<Console>> CONSOLE=MENUS.register("console",()->IMenuTypeExtension.create((id,inv,buf)->new Console(id,inv,buf.readBlockPos())));
    static final Supplier<BlockEntityType<Depot>> DEPOT=TYPES.register("depot",()->BlockEntityType.Builder.of(Depot::new,Depot.TYPES.stream().map(Foundry::block).toArray(Block[]::new)).build(null));
    static final Supplier<MenuType<DepotMenu>> DEPOT_MENU=MENUS.register("depot",()->IMenuTypeExtension.create((id,inv,buf)->new DepotMenu(id,inv,(Depot)inv.player.level().getBlockEntity(buf.readBlockPos()))));
    static final Supplier<MenuType<RecoveryMenu>> RECOVERY_MENU=MENUS.register("recovery",()->IMenuTypeExtension.create((id,inv,buf)->new RecoveryMenu(id,inv,buf.readBlockPos())));
    static final ModConfigSpec.Builder CFG=new ModConfigSpec.Builder();
    static final ModConfigSpec.IntValue DRAIN=CFG.defineInRange("energyMultiplier",1,0,20);
    static final ModConfigSpec.IntValue COOL=CFG.defineInRange("cooling",2,1,100);
    static final ModConfigSpec.IntValue COST=CFG.defineInRange("componentMultiplier",1,1,8);
    static final ModConfigSpec.BooleanValue FREE_CLOAK=CFG.define("unlimitedCloak",false);
    static final ModConfigSpec.BooleanValue CLOAK=CFG.define("allowCloak",true);
    static final ModConfigSpec.BooleanValue MINING=CFG.define("allowAutomatedMining",true);
    static final ModConfigSpec SPEC=CFG.build();
    static Item item(String path){return BuiltInRegistries.ITEM.get(id(path));}
    static Block block(String path){return BuiltInRegistries.BLOCK.get(id(path));}
    static SoundEvent sound(String path){return BuiltInRegistries.SOUND_EVENT.get(id(path));}
    public Foundry(IEventBus bus,ModContainer mod){
        ITEMS.registerSimpleBlockItem(GANTRY);
        for(var role:Depot.TYPES)ITEMS.registerSimpleBlockItem(BLOCKS.register(role,()->new Depot.Unit(role)));
        for(String key:Catalog.BLOCKS) ITEMS.registerSimpleBlockItem(BLOCKS.register(key,()->Set.of("beacon","workbench","charging_pad").contains(key)?new Service.Station(key):new Block(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion())));
        for(String key:Catalog.COMPONENTS)if(Set.of("blueprint","suitcase","firmware","portable_foundry").contains(key))ITEMS.register(key,()->new Service(key));else ITEMS.registerSimpleItem(key);
        for(var form:Catalog.FORMS){
            ITEMS.registerSimpleItem(form.module());
            ITEMS.register(form.id(),()->new Suit(form));
        }
        for(String s:List.of("seal","thrust","servo","alarm","click","step")) SOUNDS.register(s,()->SoundEvent.createVariableRangeEvent(id(s)));
        TABS.register("works",()->CreativeModeTab.builder().title(Component.translatable("group.create_foundry"))
            .icon(()->new ItemStack(GANTRY.get())).displayItems((params,out)->ITEMS.getEntries().forEach(i->out.accept(i.get()))).build());
        for(var reg:List.of(BLOCKS,ITEMS,TYPES,MENUS,TABS,SOUNDS))reg.register(bus);
        if(Integrations.computercraft())bus.addListener((RegisterCapabilitiesEvent e)->Peripheral.register(e));
        bus.addListener((RegisterCapabilitiesEvent e)->e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,WORKS.get(),(w,face)->w.automation));
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("1").playToServer(Control.TYPE,Control.CODEC,Control::handle));
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e)->e.enqueueWork(()->{BlockStressValues.IMPACTS.register(GANTRY.get(),()->8.);MovingDock.register();}));
        mod.registerConfig(ModConfig.Type.SERVER,SPEC);
        NeoForge.EVENT_BUS.register(Operations.class);
        NeoForge.EVENT_BUS.register(Forms.class);
        NeoForge.EVENT_BUS.register(Recovery.class);
        NeoForge.EVENT_BUS.register(Ledger.class);
        NeoForge.EVENT_BUS.addListener(DebugCommands::register);
        if(net.neoforged.fml.loading.FMLEnvironment.dist.isClient())Client.configure(mod);
    }
}
