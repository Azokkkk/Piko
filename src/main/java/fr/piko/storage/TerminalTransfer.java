package fr.piko.storage;

import fr.piko.api.storage.StackKey;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Le choix des ingredients d'un « + » de JEI vers le terminal de fabrication, sans JEI ni monde : le gestionnaire de JEI (cote client)
 * s'en sert pour dire ce qui manque, et le menu (cote serveur) suit les memes regles pour remplir. L'ordre est celui d'AE2 : une case dont la
 * pile convient deja est gardee ; les autres piles de la grille sont mises de cote et servent d'abord, puis le reseau, puis l'inventaire, et
 * dans chaque reserve l'alternative la plus abondante. Une case introuvable dont une alternative est fabricable sera planifiee (Ctrl).
 */
public final class TerminalTransfer {
    private TerminalTransfer() {}

    /** Ce qu'une case de la recette obtient : rien a poser, une pile trouvee (ou gardee), un objet a fabriquer, ou rien. */
    public enum Need { EMPTY, FOUND, CRAFTABLE, MISSING }

    /** Un objet fabricable a planifier : {@code cases} exemplaires, un par case qui l'a retenu (K12 : jamais multiplie par les jeux). */
    public record CraftRequest(ItemStack stack, int cases) {}

    /**
     * Ce qu'un jeu de la recette donnerait. Par case : son etat, et la pile posee (la pile gardee telle quelle, sinon l'alternative retenue
     * a 1 exemplaire, sinon vide). Puis les fabricables regroupes par objet, dans l'ordre de leur premiere case, et ce qui reste disponible
     * des objets que la recette demande (ses alternatives), dans les trois reserves, sans entree a 0.
     */
    public record Analysis(List<Need> cases, List<ItemStack> picks, List<CraftRequest> craftables, Map<StackKey, Long> left) {}

    /**
     * Le liquide du reseau qui remplit un seau vide, quand aucune reserve n'a le seau plein qu'une case demande : le terminal ne cree
     * jamais de seau, il remplit un seau vide deja la (mis de cote, au reseau, puis dans l'inventaire) de 1 000 mB.
     */
    public interface BucketFill {
        /** Aucun seau ne se remplit. */
        BucketFill NONE = new BucketFill() {
            @Override
            public FluidStack fluidOf(ItemStack bucket) {
                return FluidStack.EMPTY;
            }

            @Override
            public long amount(FluidStack fluid) {
                return 0;
            }
        };

        /** Le liquide d'un vrai seau plein ({@link BucketFluids#fluidOf}), vide si la pile n'en est pas un. */
        FluidStack fluidOf(ItemStack bucket);

        /** Ce que le reseau a de ce liquide, en mB. */
        long amount(FluidStack fluid);
    }

    /** {@link #analyse(List, Map, List, List, Predicate, BucketFill)} sans remplir de seau. */
    public static Analysis analyse(List<List<ItemStack>> cases, Map<StackKey, Long> network, List<ItemStack> inventory, List<ItemStack> grid,
                                   Predicate<ItemStack> craftable) {
        return analyse(cases, network, inventory, grid, craftable, BucketFill.NONE);
    }

    /**
     * Un jeu de la recette : {@code cases} donne, case par case, les alternatives de JEI ; {@code grid} est la grille actuelle (la case
     * {@code i} lit {@code grid.get(i)}, une pile au-dela de la recette est hors recette). Une case gardee ne puise rien ; chaque autre case,
     * dans l'ordre, prend un exemplaire dans les piles mises de cote, sinon dans le reseau, sinon dans l'inventaire (la plus abondante des
     * alternatives de la premiere reserve qui en a une), sinon remplit un seau vide de ces reserves du liquide du reseau ({@code buckets}),
     * sinon retient sa premiere alternative fabricable, sinon manque.
     * <p>
     * JEI refait cette analyse a chaque tick pour chaque recette visible : {@code network} n'est jamais copie (seuls les retraits sont
     * comptes a part), et le reste ne porte que sur les objets que la recette demande.
     */
    public static Analysis analyse(List<List<ItemStack>> cases, Map<StackKey, Long> network, List<ItemStack> inventory, List<ItemStack> grid,
                                   Predicate<ItemStack> craftable, BucketFill buckets) {
        int size = cases.size();
        boolean[] kept = new boolean[size];
        Map<StackKey, Long> displaced = new LinkedHashMap<>();
        for (int i = 0; i < grid.size(); i++) {
            ItemStack stack = grid.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (i < size && keeps(stack, cases.get(i))) {
                kept[i] = true;
            } else {
                displaced.merge(new StackKey(stack), (long) stack.getCount(), Long::sum);
            }
        }
        Map<StackKey, Long> held = new HashMap<>();
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty()) {
                held.merge(new StackKey(stack), (long) stack.getCount(), Long::sum);
            }
        }
        Reserve fromDisplaced = new Reserve(displaced);
        Reserve fromNetwork = new Reserve(network);
        Reserve fromInventory = new Reserve(held);

        Map<CraftKey, Long> poured = new HashMap<>();

        List<Need> needs = new ArrayList<>(size);
        List<ItemStack> picks = new ArrayList<>(size);
        Map<StackKey, CraftRequest> craftables = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            List<ItemStack> alternatives = cases.get(i);
            if (kept[i]) {
                needs.add(Need.FOUND);
                picks.add(grid.get(i).copy());
                continue;
            }
            if (alternatives.stream().allMatch(ItemStack::isEmpty)) {
                needs.add(Need.EMPTY);
                picks.add(ItemStack.EMPTY);
                continue;
            }
            ItemStack taken = fromDisplaced.take(alternatives);
            if (taken.isEmpty()) {
                taken = fromNetwork.take(alternatives);
            }
            if (taken.isEmpty()) {
                taken = fromInventory.take(alternatives);
            }
            if (taken.isEmpty()) {
                taken = filled(alternatives, buckets, poured, fromDisplaced, fromNetwork, fromInventory);
            }
            if (!taken.isEmpty()) {
                needs.add(Need.FOUND);
                picks.add(taken);
                continue;
            }
            picks.add(ItemStack.EMPTY);
            ItemStack wanted = alternatives.stream().filter(stack -> !stack.isEmpty() && craftable.test(stack)).findFirst().orElse(ItemStack.EMPTY);
            if (wanted.isEmpty()) {
                needs.add(Need.MISSING);
            } else {
                needs.add(Need.CRAFTABLE);
                craftables.merge(new StackKey(wanted), new CraftRequest(wanted.copyWithCount(1), 1),
                        (before, added) -> new CraftRequest(before.stack(), before.cases() + 1));
            }
        }

        // le reste : seulement les objets que la recette demande
        Map<StackKey, Long> left = new LinkedHashMap<>();
        for (List<ItemStack> alternatives : cases) {
            for (ItemStack alternative : alternatives) {
                if (alternative.isEmpty()) {
                    continue;
                }
                StackKey key = new StackKey(alternative);
                if (!left.containsKey(key)) {
                    long count = fromDisplaced.available(key) + fromNetwork.available(key) + fromInventory.available(key);
                    if (count > 0) {
                        left.put(key, count);
                    }
                }
            }
        }
        return new Analysis(List.copyOf(needs), List.copyOf(picks), List.copyOf(craftables.values()), Map.copyOf(left));
    }

    /**
     * Un seau plein d'une des alternatives, fait d'un seau vide des reserves (dans leur ordre) et de 1 000 mB du reseau ({@code poured}
     * compte ce que les cases precedentes ont deja verse) ; vide si aucune alternative n'est un seau plein, si le liquide manque ou s'il n'y
     * a aucun seau vide.
     */
    private static ItemStack filled(List<ItemStack> alternatives, BucketFill buckets, Map<CraftKey, Long> poured, Reserve... reserves) {
        for (ItemStack alternative : alternatives) {
            FluidStack fluid = alternative.isEmpty() ? FluidStack.EMPTY : buckets.fluidOf(alternative.copyWithCount(1));
            if (fluid.isEmpty()) {
                continue;
            }
            CraftKey key = CraftKey.of(fluid);
            if (buckets.amount(fluid) - poured.getOrDefault(key, 0L) < BucketFluids.BUCKET) {
                continue;
            }
            for (Reserve reserve : reserves) {
                if (!reserve.take(List.of(new ItemStack(Items.BUCKET))).isEmpty()) {
                    poured.merge(key, (long) BucketFluids.BUCKET, Long::sum);
                    return alternative.copyWithCount(1);
                }
            }
            return ItemStack.EMPTY;
        }
        return ItemStack.EMPTY;
    }

    /** Une reserve de l'analyse : ce qu'elle avait (jamais modifie, jamais copie) et ce que l'analyse lui a deja pris. */
    private static final class Reserve {
        private final Map<StackKey, Long> stock;
        private final Map<StackKey, Long> taken = new HashMap<>();

        Reserve(Map<StackKey, Long> stock) {
            this.stock = stock;
        }

        long available(StackKey key) {
            return Math.max(0, stock.getOrDefault(key, 0L) - taken.getOrDefault(key, 0L));
        }

        /** Un exemplaire de l'alternative la plus abondante de cette reserve, qui en perd un ; vide si elle n'en a aucune. */
        ItemStack take(List<ItemStack> alternatives) {
            int index = pick(alternatives, stack -> available(new StackKey(stack)));
            if (index < 0) {
                return ItemStack.EMPTY;
            }
            ItemStack chosen = alternatives.get(index);
            taken.merge(new StackKey(chosen), 1L, Long::sum);
            return chosen.copyWithCount(1);
        }
    }

    /** La pile de grille convient a sa case : meme objet et memes composants qu'une de ses alternatives. Elle est alors gardee telle quelle. */
    static boolean keeps(ItemStack stack, List<ItemStack> alternatives) {
        if (stack.isEmpty()) {
            return false;
        }
        for (ItemStack alternative : alternatives) {
            if (ItemStack.isSameItemSameComponents(stack, alternative)) {
                return true;
            }
        }
        return false;
    }

    /** L'index de l'alternative la plus disponible (plus de 0), la premiere a egalite ; -1 si aucune ne l'est. */
    public static int pick(List<ItemStack> alternatives, ToLongFunction<ItemStack> available) {
        int best = -1;
        long most = 0;
        for (int i = 0; i < alternatives.size(); i++) {
            ItemStack alternative = alternatives.get(i);
            if (alternative.isEmpty()) {
                continue;
            }
            long count = available.applyAsLong(alternative);
            if (count > most) {
                most = count;
                best = i;
            }
        }
        return best;
    }

    /**
     * Les alternatives d'une case, bornees a {@code max} (J1) : les vides ecartees, chacune a 1 exemplaire, d'abord les disponibles, puis les
     * fabricables, puis le reste, chaque groupe dans l'ordre de JEI. Une etiquette large (planches, minerais) garde ainsi ce qui peut servir.
     */
    public static List<ItemStack> trim(List<ItemStack> alternatives, Predicate<ItemStack> available, Predicate<ItemStack> craftable, int max) {
        List<ItemStack> present = new ArrayList<>();
        List<ItemStack> makeable = new ArrayList<>();
        List<ItemStack> others = new ArrayList<>();
        for (ItemStack alternative : alternatives) {
            if (alternative.isEmpty()) {
                continue;
            }
            ItemStack one = alternative.copyWithCount(1);
            if (available.test(one)) {
                present.add(one);
            } else if (craftable.test(one)) {
                makeable.add(one);
            } else {
                others.add(one);
            }
        }
        List<ItemStack> out = new ArrayList<>(Math.max(0, Math.min(max, alternatives.size())));
        for (List<ItemStack> group : List.of(present, makeable, others)) {
            for (ItemStack stack : group) {
                if (out.size() >= max) {
                    return out;
                }
                out.add(stack);
            }
        }
        return out;
    }

    /**
     * Le plus grand nombre de jeux entiers {@code s} de [1, {@code max}] (J4), les cases deja posees comprises. Une case qui s'empile (pile
     * max superieure a 1) limite {@code s} a sa pile max ; par objet, ce qu'il faut ajouter a ses cases qui s'empilent
     * ({@code s} moins le nombre deja pose) tient dans {@code available}. Une case qui ne s'empile pas reste a 1 et ne compte pas (K3).
     * Rien de pose : un jeu.
     */
    public static int wholeSets(List<ItemStack> posed, ToLongFunction<ItemStack> available, int max) {
        if (posed.stream().allMatch(ItemStack::isEmpty)) {
            return 1; // rien de pose : un seul jeu
        }
        int limit = Math.max(1, max);
        Map<StackKey, List<Integer>> counts = new LinkedHashMap<>();
        for (ItemStack stack : posed) {
            if (stack.isEmpty() || stack.getMaxStackSize() <= 1) {
                continue;
            }
            limit = Math.min(limit, stack.getMaxStackSize());
            counts.computeIfAbsent(new StackKey(stack), key -> new ArrayList<>()).add(stack.getCount());
        }
        Map<StackKey, Long> stock = new HashMap<>();
        counts.keySet().forEach(key -> stock.put(key, available.applyAsLong(key.stack())));
        for (int sets = limit; sets > 1; sets--) {
            if (fits(sets, counts, stock)) {
                return sets;
            }
        }
        return 1;
    }

    private static boolean fits(int sets, Map<StackKey, List<Integer>> counts, Map<StackKey, Long> stock) {
        for (Map.Entry<StackKey, List<Integer>> entry : counts.entrySet()) {
            long needed = 0;
            for (int count : entry.getValue()) {
                needed += Math.max(0, sets - count);
            }
            if (needed > stock.get(entry.getKey())) {
                return false;
            }
        }
        return true;
    }

    /** Les alternatives d'une case que la grille accepte, les vides ecartees. */
    public static List<ItemStack> acceptedBy(List<ItemStack> alternatives, Predicate<ItemStack> mayHold) {
        return alternatives.stream().filter(alternative -> !alternative.isEmpty() && mayHold.test(alternative)).toList();
    }

    /** Une case que la grille ne peut pas remplir : elle a des alternatives, et la grille les refuse toutes. */
    public static boolean blocked(List<ItemStack> alternatives, Predicate<ItemStack> mayHold) {
        return alternatives.stream().anyMatch(alternative -> !alternative.isEmpty()) && acceptedBy(alternatives, mayHold).isEmpty();
    }

    /** Les alternatives telles que le serveur les lit : chacune a 1 exemplaire, les vides ecartees. */
    static List<List<ItemStack>> ones(List<List<ItemStack>> cases) {
        List<List<ItemStack>> out = new ArrayList<>(cases.size());
        for (List<ItemStack> alternatives : cases) {
            List<ItemStack> clean = new ArrayList<>(alternatives.size());
            for (ItemStack alternative : alternatives) {
                if (!alternative.isEmpty()) {
                    clean.add(alternative.copyWithCount(1));
                }
            }
            out.add(clean);
        }
        return out;
    }
}
