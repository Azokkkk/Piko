package fr.piko.crafting;

import fr.piko.block.PikoEntityBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Etabli d'ingenieur : fait les recettes de l'etabli et les recettes d'ingenieur (blocs de la forge, machines avancees). */
public class EngineeringTableBlock extends PikoEntityBlock {
    public EngineeringTableBlock(Properties properties) {
        super(properties, PikoBlockEntities.ENGINEERING_TABLE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new EngineeringTableMenu(id, inventory, pos),
                    Component.translatable("block.piko.engineering_table")), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
