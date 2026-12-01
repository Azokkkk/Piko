package fr.piko.storage;

import fr.piko.api.storage.StackKey;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/**
 * Motif de fabrication : une grille 3x3 d'objets modeles (un par case et par fabrication) et le resultat attendu.
 * Si {@code substitutes} est vrai, un ingredient de la grille peut etre remplace par un autre objet que la recette accepte a cette case.
 * {@code fluidCells} ({@code 1 << i} pour la case {@code i}) : les cases dont le seau plein se prend en liquide au reseau, 1 000 mB par
 * fabrication (la case « Liquides » de l'encodeur, voir {@link BucketFluids#fluidCells}) ; un seau plein du stock peut encore la remplacer.
 * Dans une grille reelle ({@link #allocate}), ce sont les cases qui ont recu le liquide. Seules les cases d'un vrai seau plein sont gardees.
 */
public record CraftingPattern(List<ItemStack> grid, ItemStack result, boolean substitutes, int fluidCells) implements Pattern {
    /** Energie (FE) d'une fabrication. */
    public static final int ENERGY_PER_OPERATION = 20;
    /** Objets de substitution proposes au plus pour une meme entree : un tag d'un mod peut en contenir des centaines. */
    public static final int MAX_ALTERNATIVES = 32;
    // MAP_CODEC sert au codec de Pattern (champ "kind" a cote) ; CODEC garde exactement le format deja grave dans les motifs :
    // "substitutes" n'est ecrit que s'il est vrai et "fluid_cells" que s'il n'est pas nul ; un motif ancien, qui n'en a pas, se lit sans
    // substitution ni liquide. A la lecture, une pile que PatternStacks refuse (contenu, motif grave, trop lourde) rend le motif illisible ;
    // a l'ecriture, rien n'est refuse
    public static final MapCodec<CraftingPattern> MAP_CODEC = PatternStacks.guarded(RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("grid").forGetter(CraftingPattern::grid),
            ItemStack.CODEC.fieldOf("result").forGetter(CraftingPattern::result),
            Codec.BOOL.optionalFieldOf("substitutes", false).forGetter(CraftingPattern::substitutes),
            Codec.INT.optionalFieldOf("fluid_cells", 0).forGetter(CraftingPattern::fluidCells)
    ).apply(i, CraftingPattern::new)), CraftingPattern::copiedStacks);
    public static final Codec<CraftingPattern> CODEC = MAP_CODEC.codec();
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftingPattern> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CraftingPattern::grid,
            ItemStack.STREAM_CODEC, CraftingPattern::result,
            ByteBufCodecs.BOOL, CraftingPattern::substitutes,
            ByteBufCodecs.VAR_INT, CraftingPattern::fluidCells, CraftingPattern::new);

    /** Ne garde, des cases a liquide, que celles des 9 de la recette qui portent un vrai seau plein. */
    public CraftingPattern {
        int kept = 0;
        for (int i = 0; i < Math.min(9, grid.size()); i++) {
            if (GridCraft.takesFluid(fluidCells, i) && BucketFluids.isFilled(grid.get(i))) {
                kept |= 1 << i;
            }
        }
        fluidCells = kept;
    }

    /** Motif sans liquide : la forme de la phase 3. */
    public CraftingPattern(List<ItemStack> grid, ItemStack result, boolean substitutes) {
        this(grid, result, substitutes, 0);
    }

    /** Motif sans substitution : la forme de la phase 1. */
    public CraftingPattern(List<ItemStack> grid, ItemStack result) {
        this(grid, result, false);
    }

    /** La case {@code i} prend-elle le liquide de son seau au reseau ? */
    public boolean takesFluid(int i) {
        return GridCraft.takesFluid(fluidCells, i);
    }

    /** Vrai si le planificateur et le repartiteur doivent lui chercher des remplacants : objets substituables, ou seaux pleins a la place d'un liquide. */
    public boolean hasAlternatives() {
        return substitutes || fluidCells != 0;
    }

    /** La cle d'une case non vide : son liquide si elle le prend au reseau, sinon son objet. */
    private CraftKey keyOf(int i) {
        ItemStack cell = grid.get(i);
        return takesFluid(i) ? CraftKey.of(BucketFluids.fluidOf(cell)) : CraftKey.of(cell);
    }

    /** Ce qu'une case non vide consomme par fabrication, sous {@link #keyOf} : 1 000 mB pour un liquide, le nombre de la pile sinon. */
    private long amountOf(int i) {
        return takesFluid(i) ? BucketFluids.BUCKET : grid.get(i).getCount();
    }

    public ItemStack slot(int i) {
        return i < grid.size() ? grid.get(i) : ItemStack.EMPTY;
    }

    /** Les piles que ce motif garde en copie : la grille et le resultat, sans les cases vides. */
    public List<ItemStack> copiedStacks() {
        List<ItemStack> out = new ArrayList<>(grid.size() + 1);
        for (ItemStack stack : grid) {
            if (!stack.isEmpty()) {
                out.add(stack);
            }
        }
        out.add(result);
        return out;
    }

    public CraftingInput input() {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(slot(i).copy());
        }
        return CraftingInput.of(3, 3, cells);
    }

    /** Ingredients d'une fabrication, regroupes : objet modele -> quantite. */
    public Map<StackKey, Integer> ingredients() {
        Map<StackKey, Integer> out = new LinkedHashMap<>();
        for (ItemStack stack : grid) {
            if (!stack.isEmpty()) {
                out.merge(new StackKey(stack), stack.getCount(), Integer::sum);
            }
        }
        return out;
    }

    @Override
    public String kind() {
        return "crafting";
    }

    /** Ingredients d'une fabrication comme cles generiques, dans l'ordre de la grille : une case a liquide demande 1 000 mB, pas son seau. */
    @Override
    public Map<CraftKey, Long> inputs() {
        Map<CraftKey, Long> out = new LinkedHashMap<>();
        for (int i = 0; i < grid.size(); i++) {
            if (!grid.get(i).isEmpty()) {
                out.merge(keyOf(i), amountOf(i), Long::sum);
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /** Une seule sortie : le resultat, en nombre d'objets par fabrication. */
    @Override
    public Map<CraftKey, Long> outputs() {
        return Collections.singletonMap(CraftKey.of(result), (long) result.getCount());
    }

    @Override
    public int energyPerOperation() {
        return ENERGY_PER_OPERATION;
    }

    /** Recette correspondant a la grille : recette d'ingenieur d'abord, puis recette d'etabli (la recherche est celle de {@link GridCraft#find}). */
    public static Optional<? extends Recipe<CraftingInput>> recipe(Level level, CraftingInput input) {
        return GridCraft.find(level, input, null).map(RecipeHolder::value);
    }

    /**
     * Les remplacants de chaque entree de la grille, par cle d'entree. Pour un motif qui substitue : les objets que la recette accepte
     * (dans l'ordre de son {@link Ingredient}, voir {@link #alternatives(Recipe, Level, HolderLookup.Provider)}), rien si la grille n'a pas
     * de recette. Pour une case a liquide : son seau plein, qui en couvre 1 000 mB ({@link fr.piko.storage.craft.CraftPlanner#coverage}).
     * Vide si le motif n'a ni l'un ni l'autre.
     */
    public Map<CraftKey, List<CraftKey>> alternatives(Level level) {
        Map<CraftKey, List<CraftKey>> out = new LinkedHashMap<>();
        if (substitutes) {
            recipe(level, input()).ifPresent(found -> out.putAll(alternatives(found, level, level.registryAccess())));
        }
        out.putAll(bucketAlternatives());
        return out.isEmpty() ? Map.of() : Collections.unmodifiableMap(out);
    }

    /** Pour chaque liquide des cases a liquide, les seaux pleins de ces cases, dans l'ordre de la grille : un seau du stock vaut 1 000 mB. */
    Map<CraftKey, List<CraftKey>> bucketAlternatives() {
        Map<CraftKey, List<CraftKey>> out = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(9, grid.size()); i++) {
            if (takesFluid(i)) {
                List<CraftKey> buckets = out.computeIfAbsent(keyOf(i), key -> new ArrayList<>());
                CraftKey bucket = CraftKey.of(grid.get(i));
                if (!buckets.contains(bucket)) {
                    buckets.add(bucket);
                }
            }
        }
        out.replaceAll((key, buckets) -> List.copyOf(buckets));
        return out;
    }

    /**
     * Les alternatives de ce motif d'apres sa propre recette (celle que la grille retrouve, pas une recherche pour chaque objet).
     * Un objet {@code A} est garde pour une cle {@code K} seulement si les deux conditions tiennent :
     * <ol>
     * <li>Les ingredients : on prend ceux de la recette qui acceptent l'objet de la case, et seuls comptent les objets que
     * <b>tous</b> acceptent : l'intersection, jamais l'union. C'est plus strict que de raisonner case par case, a dessein :
     * une recette ne dit pas quel ingredient va a quelle case (une recette sans forme les range dans n'importe quel ordre, et
     * deux cases de la meme cle peuvent recevoir deux objets differents), donc un objet n'est propose que s'il va partout ou
     * l'objet du motif va. Ils sont pris dans l'ordre du premier de ces ingredients.</li>
     * <li>La recette elle-meme : avec {@code A} dans toutes les cases de {@code K}, elle accepte encore la grille et assemble
     * exactement le meme resultat que {@link #result} (objet, composants, nombre). Certaines recettes donnent un autre resultat
     * selon l'ingredient, ou refusent des objets que leurs ingredients acceptent : un remplacant que {@link #matches} refuserait
     * a l'execution ne doit pas etre propose au plan.</li>
     * </ol>
     * La cle elle-meme est ecartee. Au plus {@link #MAX_ALTERNATIVES} objets sont gardes par cle, et au plus autant sont essayes
     * contre la recette : le cout reste borne meme pour un tag de mod. Une cle sans alternative n'a pas d'entree. Seules les
     * 9 cases de la recette comptent.
     * Ce n'est qu'une proposition : {@link #matches} reverifie, par une recherche de recette, la grille reelle a l'execution.
     * La recette est donnee, et non cherchee, pour que les tests la remplacent par une recette factice ({@code level} peut alors
     * etre nul si la recette ne s'en sert pas).
     */
    Map<CraftKey, List<CraftKey>> alternatives(Recipe<CraftingInput> recipe, @Nullable Level level, HolderLookup.Provider registries) {
        if (!substitutes) {
            return Map.of();
        }
        List<Ingredient> ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
        Map<CraftKey, List<CraftKey>> out = new LinkedHashMap<>();
        for (int i = 0; i < 9; i++) {
            ItemStack cell = slot(i);
            // une case a liquide n'a pas pour cle son objet : son seul remplacant est son seau plein (bucketAlternatives)
            if (cell.isEmpty() || takesFluid(i) || out.containsKey(CraftKey.of(cell))) {
                continue;
            }
            List<CraftKey> options = alternativesOf(cell, ingredients, recipe, level, registries);
            if (!options.isEmpty()) {
                out.put(CraftKey.of(cell), options);
            }
        }
        return Collections.unmodifiableMap(out);
    }

    // objets acceptes par tous les ingredients qui acceptent cette case (dans l'ordre du premier d'entre eux) et que la recette refait a l'identique
    private List<CraftKey> alternativesOf(ItemStack cell, List<Ingredient> ingredients, Recipe<CraftingInput> recipe, @Nullable Level level,
                                          HolderLookup.Provider registries) {
        ItemStack sample = cell.copyWithCount(1);
        List<Ingredient> accepting = ingredients.stream().filter(ingredient -> ingredient.test(sample)).toList();
        if (accepting.isEmpty()) {
            return List.of();
        }
        CraftKey own = CraftKey.of(cell);
        Set<CraftKey> found = new LinkedHashSet<>();
        int tested = 0;
        for (ItemStack candidate : accepting.getFirst().getItems()) {
            ItemStack one = candidate.copyWithCount(1);
            if (one.isEmpty() || CraftKey.of(one).equals(own) || !accepting.stream().allMatch(ingredient -> ingredient.test(one))) {
                continue;
            }
            if (tested++ >= MAX_ALTERNATIVES) {
                break;
            }
            if (recipeAccepts(recipe, level, registries, own, one)) {
                found.add(CraftKey.of(one));
            }
        }
        return List.copyOf(found);
    }

    // la recette accepte-t-elle la grille ou chaque case de cette cle porte l'objet, et fait-elle le meme resultat ?
    private boolean recipeAccepts(Recipe<CraftingInput> recipe, @Nullable Level level, HolderLookup.Provider registries, CraftKey replaced,
                                  ItemStack replacement) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            ItemStack cell = slot(i);
            cells.add(!cell.isEmpty() && CraftKey.of(cell).equals(replaced) ? replacement.copyWithCount(cell.getCount()) : cell.copy());
        }
        CraftingInput input = CraftingInput.of(3, 3, cells);
        return recipe.matches(input, level) && ItemStack.matches(recipe.assemble(input, registries), result);
    }

    /** Une grille reelle tiree de cette memoire, sans budget : tout ce que la memoire a est permis. Voir {@link #allocate(CraftingMemory, Map, Map)}. */
    @Nullable
    public CraftingPattern allocate(CraftingMemory memory, Map<CraftKey, List<CraftKey>> alternatives) {
        return allocate(memory, memory.view(), alternatives);
    }

    /**
     * Une grille reelle tiree de cette memoire pour une operation, ou {@code null} si une case reste vide. Elle ne prend, pour
     * chaque cle, que {@code min(memoire, budget)} : le budget est ce que le plan a donne a cette etape (l'objet exact, chaque
     * alternative, ce qui est fabrique sous la cle du motif), donc elle ne touche jamais ce que le plan a donne a une autre etape,
     * meme si la memoire l'a. Deux passes :
     * <ol>
     * <li>chaque case prend l'objet du motif s'il en reste assez dans cette borne, dans l'ordre ;</li>
     * <li>puis chaque case restante prend l'alternative dont cette borne a le plus (a egalite, la premiere de la liste).</li>
     * </ol>
     * Les alternatives ne passent donc jamais avant l'objet exact d'une autre case. Une case de plusieurs objets se prend d'une
     * seule cle. Les cases au-dela des 9 de la recette ne sont jamais remplacees. Une case a liquide prend d'abord 1 000 mB de son
     * liquide (elle reste alors une case a liquide de la grille rendue), sinon l'un de ses seaux pleins (elle redevient une case d'objet).
     * La grille rendue ne substitue plus ({@code substitutes} faux) et sa memoire contient tout ce qu'elle demande ; la memoire et le
     * budget ne sont que lus.
     */
    @Nullable
    public CraftingPattern allocate(CraftingMemory memory, Map<CraftKey, Long> budget, Map<CraftKey, List<CraftKey>> alternatives) {
        Map<CraftKey, Long> used = new HashMap<>(); // ce que les cases deja servies ont pris : la memoire n'est pas modifiee
        ItemStack[] real = new ItemStack[grid.size()];
        int fluids = 0; // les cases qui ont recu leur liquide
        for (int i = 0; i < real.length; i++) {
            ItemStack cell = grid.get(i);
            if (cell.isEmpty()) {
                real[i] = ItemStack.EMPTY;
                continue;
            }
            CraftKey exact = keyOf(i);
            if (within(memory, budget, used, exact) >= amountOf(i)) {
                used.merge(exact, amountOf(i), Long::sum);
                real[i] = cell.copy();
                fluids |= takesFluid(i) ? 1 << i : 0;
            }
        }
        for (int i = 0; i < real.length; i++) {
            if (real[i] != null) {
                continue;
            }
            ItemStack cell = grid.get(i);
            CraftKey exact = keyOf(i);
            CraftKey chosen = null;
            long chosenCount = 0;
            long best = 0;
            for (CraftKey alternative : i < 9 ? alternatives.getOrDefault(exact, List.of()) : List.<CraftKey>of()) {
                // un seau plein a la place d'une case a liquide : un seau pour 1 000 mB
                long count = Math.ceilDiv(amountOf(i), fr.piko.storage.craft.CraftPlanner.coverage(exact, alternative));
                long left = within(memory, budget, used, alternative);
                if (alternative instanceof CraftKey.ItemKey && left >= count && left > best) {
                    chosen = alternative;
                    chosenCount = count;
                    best = left; // strictement plus : a egalite, la premiere de la liste reste
                }
            }
            if (!(chosen instanceof CraftKey.ItemKey item)) {
                return null;
            }
            used.merge(chosen, chosenCount, Long::sum);
            real[i] = item.stack().stack().copyWithCount((int) chosenCount);
        }
        return new CraftingPattern(List.of(real), result, false, fluids);
    }

    // ce qu'il reste a prendre de cette cle : le plus petit de la memoire et du budget, moins ce que les cases deja servies ont pris
    private static long within(CraftingMemory memory, Map<CraftKey, Long> budget, Map<CraftKey, Long> used, CraftKey key) {
        return Math.min(memory.get(key), budget.getOrDefault(key, 0L)) - used.getOrDefault(key, 0L);
    }

    /** Vrai si la grille a une recette et que son resultat assemble est identique a {@link #result} (objet, composants et nombre). */
    public boolean matches(Level level) {
        CraftingInput input = input();
        return recipe(level, input).map(found -> ItemStack.matches(found.assemble(input, level.registryAccess()), result)).orElse(false);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof CraftingPattern that) || substitutes != that.substitutes || fluidCells != that.fluidCells
                || !ItemStack.matches(result, that.result)) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            if (!ItemStack.matches(slot(i), that.slot(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = (ItemStack.hashItemAndComponents(result) * 31 + (substitutes ? 1 : 0)) * 31 + fluidCells;
        for (int i = 0; i < 9; i++) {
            hash = 31 * hash + ItemStack.hashItemAndComponents(slot(i));
        }
        return hash;
    }
}
