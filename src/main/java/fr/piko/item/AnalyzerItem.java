package fr.piko.item;

import fr.piko.block.MachineBlock;
import fr.piko.api.energy.EnergyCable;
import fr.piko.cable.CableNetwork;
import fr.piko.cable.CableNetworkManager;
import fr.piko.energy.EnergyHelper;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.pipe.FluidPipeBlock;
import fr.piko.pipe.FluidPipeNetwork;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Analyseur : clic droit sur un bloc pour lire dans le chat ce qu'il contient et ce qui y passe (energie, liquides et
 * gaz, objets, progression), plus les details des reseaux de cables, de tuyaux, du stockage, du reacteur et de la forge.
 */
public class AnalyzerItem extends Item {
    public AnalyzerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            for (Component line : read(level, context.getClickedPos())) {
                player.sendSystemMessage(line);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Les lignes a afficher pour ce bloc (la premiere est son nom). */
    public static List<Component> read(Level level, BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        BlockState state = level.getBlockState(pos);
        BlockEntity entity = level.getBlockEntity(pos);
        lines.add(Component.literal("» ").withStyle(ChatFormatting.DARK_AQUA).append(state.getBlock().getName().withStyle(ChatFormatting.AQUA)));

        if (state.getBlock() instanceof EnergyCable) {
            CableNetwork network = CableNetworkManager.get(level, pos);
            if (network != null) {
                lines.add(line("analyzer.cables", network.cables().size(), EnergyHelper.format(network.rate())));
            }
        } else if (state.getBlock() instanceof FluidPipeBlock) {
            FluidPipeNetwork network = FluidPipeNetwork.of(level, pos);
            lines.add(line("analyzer.pipes", network.size()));
            FluidStack inside = network.contents(level);
            lines.add(inside.isEmpty() ? line("analyzer.empty")
                    : line("analyzer.fluid", inside.getHoverName(), EnergyHelper.format(inside.getAmount()), EnergyHelper.format(network.capacity(level))));
        }

        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (energy != null && energy.getMaxEnergyStored() > 0 && !(state.getBlock() instanceof EnergyCable)) {
            lines.add(line("analyzer.energy", EnergyHelper.format(energy.getEnergyStored()), EnergyHelper.format(energy.getMaxEnergyStored())));
        }
        if (entity instanceof MachineGuiHost host && !(entity instanceof StorageControllerBlockEntity)) {
            int max = host.guiValue(GuiValue.MAX_PROGRESS);
            if (max > 0) {
                lines.add(line("analyzer.progress", 100 * host.guiValue(GuiValue.PROGRESS) / max));
            }
            int made = host.guiValue(GuiValue.GENERATION);
            if (made > 0) {
                lines.add(line("analyzer.generation", EnergyHelper.format(made)));
            }
        }
        if (state.hasProperty(MachineBlock.LIT)) {
            lines.add(line(state.getValue(MachineBlock.LIT) ? "analyzer.working" : "analyzer.idle"));
        }

        if (!(state.getBlock() instanceof FluidPipeBlock)) {
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (fluids != null) {
                for (int tank = 0; tank < fluids.getTanks(); tank++) {
                    FluidStack stack = fluids.getFluidInTank(tank);
                    int capacity = fluids.getTankCapacity(tank);
                    if (capacity <= 0) {
                        continue;
                    }
                    lines.add(stack.isEmpty() ? line("analyzer.tank_empty", tank + 1, EnergyHelper.format(capacity))
                            : line("analyzer.tank", tank + 1, stack.getHoverName(), EnergyHelper.format(stack.getAmount()), EnergyHelper.format(capacity)));
                }
            }
        }
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (items != null && !(entity instanceof StorageControllerBlockEntity)) {
            int stacks = 0, count = 0;
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    stacks++;
                    count += stack.getCount();
                }
            }
            lines.add(line("analyzer.items", count, stacks, items.getSlots()));
        }

        if (entity instanceof ReactorControllerBlockEntity reactor) {
            lines.add(line(reactor.isFormed() ? "analyzer.reactor_formed" : "analyzer.reactor_incomplete"));
            lines.add(line("analyzer.reactor_burn", reactor.guiValue(GuiValue.BURN) / 20, EnergyHelper.format(reactor.isRunning() ? reactor.rate() : 0)));
        } else if (entity instanceof ForgeControllerBlockEntity forge) {
            lines.add(line("analyzer.forge", forge.temperature(), forge.targetTemperature(),
                    EnergyHelper.format(forge.stored()), EnergyHelper.format(forge.capacity())));
            for (FluidStack layer : forge.fluids()) {
                lines.add(Component.literal("   · ").withStyle(ChatFormatting.DARK_GRAY).append(layer.getHoverName())
                        .append(Component.literal(" " + EnergyHelper.format(layer.getAmount()) + " mB").withStyle(ChatFormatting.GRAY)));
            }
        } else if (entity instanceof StorageControllerBlockEntity) {
            StorageNetwork network = StorageNetworkManager.find(level, pos);
            if (network != null) {
                lines.add(line(network.isActive() ? "analyzer.storage" : "analyzer.storage_offline",
                        EnergyHelper.format(network.used()), EnergyHelper.format(network.capacity()), network.list().size()));
            }
        }
        if (lines.size() == 1) {
            lines.add(line("analyzer.nothing"));
        }
        return lines;
    }

    private static MutableComponent line(String key, Object... args) {
        return Component.literal("   ").append(Component.translatable("message.piko." + key, args).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.piko.analyzer.desc").withStyle(ChatFormatting.GRAY));
    }
}
