package fr.piko.storage;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Encodeur de motifs : ouvre son interface (grille fantome, motif vierge, bouton Encoder). */
public class PatternEncoderBlock extends MachineBlock {
    public PatternEncoderBlock(Properties properties) {
        super(properties, PikoBlockEntities.PATTERN_ENCODER);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PatternEncoderBlockEntity) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PatternEncoderMenu(id, inventory, pos),
                    Component.translatable("block.piko.pattern_encoder")), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
