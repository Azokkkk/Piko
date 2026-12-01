package fr.piko.filter;

import fr.piko.pipe.ItemPipeBlock;
import fr.piko.pipe.ItemPipeBlockEntity;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Le filtre Piko (identifiant {@code piko:pipe_filter}, l'ancien filtre de tuyau) : clic droit dans le vide pour le regler, clic droit sur un
 * cote de tuyau d'objets pour l'y poser. Il se range aussi dans la case de filtre d'un importeur ou d'un exportateur.
 */
public class PikoFilterItem extends Item {
    public PikoFilterItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static PikoFilter filter(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.PIPE_FILTER.get(), PikoFilter.EMPTY);
    }

    /** Le reglage de la pile si c'est un objet filtre, sinon {@code null}. */
    @Nullable
    public static PikoFilter filterOf(ItemStack stack) {
        return stack.getItem() instanceof PikoFilterItem ? filter(stack) : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof ItemPipeBlock pipe) || !(level.getBlockEntity(pos) instanceof ItemPipeBlockEntity entity)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Direction side = pipe.targetSide(pos, context.getClickLocation(), context.getClickedFace());
            ItemStack stack = context.getItemInHand();
            PikoFilter previous = entity.filter(side);
            entity.setFilter(side, filter(stack));
            Player player = context.getPlayer();
            if (player == null || !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (previous != null && player != null) {
                player.getInventory().placeItemBackInInventory(stackOf(previous));
            }
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.piko.filter.placed",
                        Component.translatable("message.piko.side." + side.getName())), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PikoFilterMenu(id, inventory, hand), stack.getHoverName()),
                    buf -> buf.writeEnum(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** L'objet filtre qui porte ce reglage (pour le rendre au joueur). */
    public static ItemStack stackOf(PikoFilter filter) {
        ItemStack stack = new ItemStack(fr.piko.registry.PikoItems.PIPE_FILTER.get());
        stack.set(PikoDataComponents.PIPE_FILTER.get(), filter);
        return stack;
    }

    /** Ce qu'une case nomme, en une ligne : l'objet, son liquide, ou l'etiquette. */
    public static Component describe(PikoFilter filter, int slot) {
        ItemStack model = filter.get(slot);
        PikoFilter.SlotTag tag = filter.tag(slot);
        if (tag != null) {
            return Component.translatable(tag.fluid() ? "tooltip.piko.filter.fluid_tag" : "tooltip.piko.filter.item_tag", tag.label());
        }
        Optional<FluidStack> fluid = PikoFilter.WORLD.fluidIn(model);
        if (fluid.isPresent()) {
            return Component.translatable("tooltip.piko.filter.fluid", fluid.get().getHoverName());
        }
        return model.getHoverName();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PikoFilter filter = filter(stack);
        int tags = filter.tagCount();
        int fluids = filter.fluidCount(PikoFilter.WORLD);
        tooltip.add(Component.translatable("tooltip.piko.filter.summary",
                Component.translatable(filter.blacklist() ? "gui.piko.filter.blacklist" : "gui.piko.filter.whitelist"),
                filter.count() - tags - fluids, fluids, tags).withStyle(ChatFormatting.AQUA));
        if (filter.exact()) {
            tooltip.add(Component.translatable("tooltip.piko.filter.exact").withStyle(ChatFormatting.DARK_AQUA));
        }
        for (int slot : filter.slots()) {
            tooltip.add(Component.literal("  ").append(describe(filter, slot)).withStyle(ChatFormatting.GRAY));
        }
        if (filter.isEmpty()) {
            // un filtre vide : l'importeur le traite comme l'absence de filtre
            tooltip.add(Component.translatable("tooltip.piko.filter.empty_importer").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (filter.blacklist()) {
            tooltip.add(Component.translatable("tooltip.piko.filter.exporter_blacklist").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
