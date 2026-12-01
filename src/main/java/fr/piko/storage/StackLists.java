package fr.piko.storage;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * Ecriture et lecture en NBT des piles que garde un assembleur (la file et le tampon de celui du processeur, la grille, le tampon et
 * l'amelioration de l'assembleur moleculaire). Une pile qui ne se lit plus (objet d'un mod absent) est ecartee et signalee au journal : jamais le reste.
 */
final class StackLists {
    private static final Logger LOGGER = LogUtils.getLogger();

    private StackLists() {}

    /** Les piles dans l'ordre, cases vides comprises ({@code ItemStack.OPTIONAL_CODEC} les ecrit comme une table vide). */
    static ListTag write(List<ItemStack> stacks, RegistryOps<Tag> ops) {
        ListTag out = new ListTag();
        for (ItemStack stack : stacks) {
            ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).resultOrPartial(LOGGER::error).ifPresent(out::add);
        }
        return out;
    }

    /**
     * Lit les piles une a une dans {@code into} ; renvoie faux si l'une d'elles n'a pas pu etre lue (elle est signalee).
     * {@code keepEmpty} : une grille garde ses cases vides, qui fixent la place des autres, et une pile illisible y laisse une case vide
     * (jamais de decalage : dans une grille de fabrication, la place est la recette) ; un tampon n'en garde pas, ni pour l'une ni pour l'autre.
     */
    static boolean read(ListTag list, RegistryOps<Tag> ops, List<ItemStack> into, boolean keepEmpty) {
        boolean whole = true;
        for (Tag element : list) {
            Optional<ItemStack> stack = ItemStack.OPTIONAL_CODEC.parse(ops, element).resultOrPartial(LOGGER::error);
            if (stack.isPresent()) {
                if (keepEmpty || !stack.get().isEmpty()) {
                    into.add(stack.get());
                }
            } else {
                whole = false;
                if (keepEmpty) {
                    into.add(ItemStack.EMPTY);
                }
            }
        }
        return whole;
    }

    /** Une pile seule ; vide (et signalee) si elle ne s'ecrit pas. */
    static Tag writeOne(ItemStack stack, RegistryOps<Tag> ops) {
        return ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).resultOrPartial(LOGGER::error).orElseGet(CompoundTag::new);
    }

    /** La pile de cette cle ; une cle absente ou illisible (signalee) donne une case vide. */
    static ItemStack readOne(CompoundTag tag, String key, RegistryOps<Tag> ops) {
        Tag saved = tag.get(key);
        return saved == null ? ItemStack.EMPTY : ItemStack.OPTIONAL_CODEC.parse(ops, saved).resultOrPartial(LOGGER::error).orElse(ItemStack.EMPTY);
    }
}
