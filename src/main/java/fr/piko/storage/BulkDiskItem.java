package fr.piko.storage;

import com.mojang.serialization.Codec;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Disque massif, d'apres la cellule « bulk » de MEGA Cells : un seul objet, en quantite sans limite (jusqu'a {@link Long#MAX_VALUE}). Son
 * objet se choisit par clic droit dans le vide, dans une case fantome ; sans objet choisi, il n'accepte rien. Le contenu vit dans les donnees
 * du monde comme celui des autres disques ({@link DiskStore}) ; l'objet ne porte que son choix, son identifiant et ses totaux.
 * <p>
 * Si on change l'objet d'un disque qui n'est pas vide, il n'accepte plus rien mais se vide normalement ; vide, il prend le nouvel objet.
 */
public class BulkDiskItem extends Item {
    public BulkDiskItem(Properties properties) {
        super(properties.stacksTo(1).component(PikoDataComponents.DISK_SUMMARY.get(), DiskSummary.EMPTY));
    }

    /** L'objet choisi pour ce disque (un exemplaire, composants compris), ou une pile vide. */
    public static ItemStack chosen(ItemStack disk) {
        return disk.getOrDefault(PikoDataComponents.BULK_ITEM.get(), Choice.NONE).template();
    }

    /** Choisit l'objet du disque ; une pile vide retire le choix. */
    public static void choose(ItemStack disk, ItemStack template) {
        if (template.isEmpty()) {
            disk.remove(PikoDataComponents.BULK_ITEM.get());
        } else {
            disk.set(PikoDataComponents.BULK_ITEM.get(), new Choice(template));
        }
    }

    /** L'objet que le disque garde (vide s'il est vide), tel que son infobulle le montre. */
    public static ItemStack content(ItemStack disk) {
        return disk.getOrDefault(PikoDataComponents.BULK_CONTENT.get(), Choice.NONE).template();
    }

    /** Ecrit dans l'objet ce que le disque garde, si cela a change (apres chaque operation du reseau). */
    static void showContent(ItemStack disk, ItemStack content) {
        Choice shown = new Choice(content);
        if (content.isEmpty()) {
            disk.remove(PikoDataComponents.BULK_CONTENT.get());
        } else if (!shown.equals(disk.get(PikoDataComponents.BULK_CONTENT.get()))) {
            disk.set(PikoDataComponents.BULK_CONTENT.get(), shown);
        }
    }

    /** Il garde autre chose que l'objet choisi : son choix a change, il se vide avant d'accepter le nouvel objet. */
    public static boolean mismatched(ItemStack disk) {
        ItemStack content = content(disk);
        return !content.isEmpty() && !ItemStack.isSameItemSameComponents(content, chosen(disk));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BulkDiskMenu(id, inventory, hand), stack.getHoverName()),
                    buf -> buf.writeEnum(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * L'objet choisi, comme composant : une pile n'a pas d'egalite par valeur, ce record compare objet et composants. Un modele que
     * {@link PatternStacks} refuse a la lecture devient l'objet nu : le disque se vide alors normalement et accepte l'objet nu.
     */
    public record Choice(ItemStack template) {
        public static final Choice NONE = new Choice(ItemStack.EMPTY);
        public static final Codec<Choice> CODEC = PatternStacks.sanitized(ItemStack.OPTIONAL_CODEC.listOf(), "Disque massif")
                .xmap(list -> list.isEmpty() ? NONE : new Choice(list.getFirst()), choice -> List.of(choice.template()));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choice> STREAM_CODEC = ItemStack.OPTIONAL_STREAM_CODEC.map(Choice::new, Choice::template);

        public Choice {
            template = template.isEmpty() ? ItemStack.EMPTY : template.copyWithCount(1);
        }

        public boolean matches(ItemStack stack) {
            return !template.isEmpty() && ItemStack.isSameItemSameComponents(template, stack);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Choice that && ItemStack.matches(template, that.template);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(template);
        }
    }
}
