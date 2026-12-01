package fr.piko.storage.craft;

import fr.piko.storage.CraftingPattern;
import fr.piko.storage.ProcessingPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/** Aides de test partagees par les tests de motifs et de calcul (a importer en statique). */
public final class CraftFixtures {
    // 4 batons : deux planches de chene, une au-dessus de l'autre dans la colonne de gauche
    public static final CraftingPattern STICKS = new CraftingPattern(grid(Items.OAK_PLANKS, Items.OAK_PLANKS), new ItemStack(Items.STICK, 4));
    // meme motif, mais n'importe quelle planche convient
    public static final CraftingPattern STICKS_SUB = new CraftingPattern(STICKS.grid(), STICKS.result(), true);
    // la planche de chene peut etre remplacee par de l'epicea ou du bouleau (dans cet ordre en cas d'egalite)
    public static final Map<CraftKey, List<CraftKey>> PLANK_ALTS = Map.of(key(Items.OAK_PLANKS), List.of(key(Items.SPRUCE_PLANKS), key(Items.BIRCH_PLANKS)));

    private CraftFixtures() {}

    private static List<ItemStack> grid(Item top, Item below) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(i == 0 ? new ItemStack(top) : i == 3 ? new ItemStack(below) : ItemStack.EMPTY);
        }
        return cells;
    }

    public static CraftKey key(Item item) {
        return CraftKey.of(new ItemStack(item));
    }

    public static CraftingMemory.Contents.Entry e(Item item, long amount) {
        return new CraftingMemory.Contents.Entry(key(item), amount);
    }

    public static CraftingMemory.Contents.Entry e(Fluid fluid, long mb) {
        return new CraftingMemory.Contents.Entry(CraftKey.of(new FluidStack(fluid, 1)), mb);
    }

    public static ProcessingPattern proc(List<CraftingMemory.Contents.Entry> in, List<CraftingMemory.Contents.Entry> out) {
        return new ProcessingPattern(in, out);
    }
}
