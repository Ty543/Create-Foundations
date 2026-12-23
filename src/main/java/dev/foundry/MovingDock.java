package dev.foundry;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

final class MovingDock extends MovingInteractionBehaviour {
    static void register(){REGISTRY.register(Foundry.block("hangar"),new MovingDock());}
    @Override public boolean handlePlayerInteraction(Player pilot,InteractionHand hand,BlockPos pos,AbstractContraptionEntity vehicle){
        if(!(Suit.worn(pilot).getItem() instanceof Suit)||!Suit.allowed(Suit.worn(pilot),pilot)||pilot.isPassenger())return false;
        if(!pilot.level().isClientSide){
            var body=vehicle.getContraption();var seats=body.getSeats();
            for(int i=0;i<seats.size();i++){
                if(seats.get(i).distManhattan(pos)==1&&!body.getSeatMapping().containsValue(i)){
                    vehicle.addSittingPassenger(pilot,i);return true;
                }
            }
            Suit.message(pilot,"Install an empty Create seat next to this hangar");
        }
        return true;
    }
}
