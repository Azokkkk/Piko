package fr.piko.item;

import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.Tierable;
import fr.piko.registry.RegistryOrder;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Kit de palier, comme l'installateur de Mekanism ({@code ItemTierInstaller}, MIT) : au clic droit, il fait monter une machine a une entree
 * d'un seul palier, sans la casser (elle garde ses objets, son energie et ses cartes). Il passe avant l'ecran de la machine, que le clic
 * droit ouvrirait sinon ; sur une machine qu'il ne peut pas monter, il le dit et n'ouvre rien. Une machine a energie de Piko sans paliers
 * (generateur, batterie, chargeur...) le dit aussi, avec la liste des machines qui en ont ; sur tout autre bloc, le clic droit suit son cours.
 */
public class MachineTierKitItem extends Item {
    private final MachineTier tier;

    public MachineTierKitItem(MachineTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    /** Le palier que donne ce kit. */
    public MachineTier tier() {
        return tier;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (!(state.getBlock() instanceof Tierable machine) || Tierable.tierOf(state).isEmpty()) {
            if (!(level.getBlockEntity(context.getClickedPos()) instanceof PoweredBlockEntity)) {
                return InteractionResult.PASS;
            }
            // une autre machine a energie : le kit le dit, plutot que d'ouvrir l'ecran sans un mot
            if (!level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(noTiers(), true);
            }
            return level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        if (!machine.tiered(state)) {
            if (player != null) {
                player.displayClientMessage(noTiers(), true);
            }
            return InteractionResult.FAIL;
        }
        MachineTier current = state.getValue(MachineTier.PROPERTY);
        String refusal = current.next() != tier ? (current.ordinal() >= tier.ordinal() ? "message.piko.tier_kit.already" : "message.piko.tier_kit.order")
                : null;
        if (refusal != null) {
            if (player != null) {
                player.displayClientMessage(Component.translatable(refusal, tierName(current), tierName(tier)), true);
            }
            return InteractionResult.FAIL;
        }
        level.setBlock(context.getClickedPos(), state.setValue(MachineTier.PROPERTY, tier), Block.UPDATE_ALL);
        level.playSound(null, context.getClickedPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.piko.tier_kit.done", tierName(tier), tier.processes()), true);
        }
        return InteractionResult.CONSUME;
    }

    /** Le refus d'une machine sans paliers, avec la liste de celles qui en ont. */
    private static Component noTiers() {
        return Component.translatable("message.piko.tier_kit.no_tiers", tieredMachines());
    }

    /**
     * Les machines qui prennent un kit : les blocs {@link Tierable} dont l'etat de base a des paliers, dans l'ordre de leur identifiant
     * numerique (celles de Piko d'abord, puis celles des addons). Les messages et l'infobulle suivent cette seule liste.
     */
    public static Component tieredMachines() {
        return ComponentUtils.formatList(RegistryOrder.entries(BuiltInRegistries.BLOCK).stream().map(java.util.Map.Entry::getValue)
                .filter(block -> block instanceof Tierable tierable && tierable.tiered(block.defaultBlockState()))
                .map(Block::getName).map(name -> (Component) name).toList(), Component.literal(", "));
    }

    /** Le nom d'un palier, pour les messages et les infobulles. */
    public static Component tierName(MachineTier tier) {
        return tier.displayName();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MachineTier from = MachineTier.values()[tier.ordinal() - 1];
        tooltip.add(Component.translatable("item.piko.tier_kit.desc", tierName(from), tierName(tier), tier.processes())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.piko.tier_kit.machines", tieredMachines()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
