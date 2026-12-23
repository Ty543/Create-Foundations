package dev.foundry;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;

public class Gantry extends KineticBlock implements IBE<Works> {
    Gantry(){super(Properties.of().strength(4).sound(SoundType.NETHERITE_BLOCK).noOcclusion());}
    public Direction.Axis getRotationAxis(BlockState state){return Direction.Axis.X;}
    public boolean hasShaftTowards(LevelReader world,BlockPos pos,BlockState state,Direction side){return side.getAxis()==Direction.Axis.X;}
    public Class<Works> getBlockEntityClass(){return Works.class;}
    public BlockEntityType<Works> getBlockEntityType(){return Foundry.WORKS.get();}
    @Override protected InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player p,BlockHitResult hit){
        if(!world.isClientSide && world.getBlockEntity(pos) instanceof Works w){
            if(w.claim(p))p.openMenu(new SimpleMenuProvider((i,inv,user)->new Console(i,inv,pos),Component.literal("Foundry")),pos);
            else Suit.message(p,"Locked to another pilot");
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
}
