package fr.pikofarm.machine;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.api.machine.Tierable;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Une machine de PikoFarm qui prend des modules. Sur la face ou sa baie reliee la touche, elle ouvre une prise ({@link #PORT}) : des
 * equerres de cuivre qui saisissent la semelle du module, pour que les deux ne fassent qu'un bloc, a la facon des machines d'Oritech.
 * Une machine n'a qu'une baie, donc une seule prise. La prise suit la liaison ({@link FarmModularBlockEntity}).
 * Elle a les paliers de Piko : le kit la monte d'un palier sans la casser, la bande de son socle montre le palier.
 */
public class FarmModularMachineBlock extends FarmMachineBlock implements Tierable {
    public static final EnumProperty<MachinePort> PORT = EnumProperty.create("port", MachinePort.class);

    public FarmModularMachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
        registerDefaultState(defaultBlockState().setValue(PORT, MachinePort.NONE).setValue(MachineTier.PROPERTY, MachineTier.BASE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PORT, MachineTier.PROPERTY);
    }

    @Override
    public boolean tiered(BlockState state) {
        return true;
    }

    /** L'objet d'une machine cassee au-dessus du palier de base dit son palier : la pose le lui rend. */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        BlockItemStateProperties properties = stack.get(DataComponents.BLOCK_STATE);
        MachineTier tier = properties == null ? null : properties.get(MachineTier.PROPERTY);
        if (tier != null && tier != MachineTier.BASE) {
            tooltip.add(Component.translatable("tooltip.pikofarm.tier", tier.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Vrai si une baie reliee couvre le dessus : la machine cache son dessus et montre son joint (MachineBlock.COVERED de Piko). */
    public static boolean covered(BlockState state) {
        return state.getOptionalValue(PORT).orElse(MachinePort.NONE) == MachinePort.UP;
    }
}
