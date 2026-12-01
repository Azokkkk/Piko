package fr.pikofarm.resource;

import fr.pikofarm.PikoFarm;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Toutes les matieres copiables : les fichiers du datapack, puis les definitions automatiques tirees des etiquettes communes (une
 * matiere qu'on trouve dans le monde, par {@code c:ores/<m>} ou {@code c:raw_materials/<m>}, et dont la forme produite existe). Il est
 * reconstruit a chaque rechargement des etiquettes, des deux cotes : le client a les memes etiquettes et le meme registre que le
 * serveur. Les objets de {@code pikofarm:not_replicable} ne s'analysent ni ne se produisent. Au lot 5 s'ajoute ce que font les fermes du
 * serveur ({@link FarmOutput}) : un objet que ni les fichiers ni les etiquettes ne produisent ou n'analysent devient une matiere
 * {@code pikofarm:<espace>/<chemin>}.
 */
public final class ResourceCatalog {
    private static final String[] PRODUCT_ORDER = {"ingots", "gems", "dusts"};
    private static final String[] INPUT_TAGS = {"ores", "raw_materials", "dusts", "ingots", "gems"};
    /** Le plus d'objets qu'une matiere de ferme donne par cycle. */
    public static final int FARM_COUNT_MAX = 16;
    /** Le plus pour un objet du desintegrateur : 8 de ces blocs rendent 1 matiere, et un cycle en coute au moins 1. */
    public static final int DISINTEGRABLE_COUNT_MAX = 4;
    private static volatile ResourceCatalog current = new ResourceCatalog(Map.of(), Map.of(), Map.of(), Map.of());

    private final Map<ResourceLocation, ResourceDefinition> definitions;
    private final Map<Item, ResourceLocation> byItem;
    private final Map<ResourceLocation, Item> products;
    private final List<ResourceLocation> ids;
    /** La matiere du rayon de chaque abeille : la sortie principale de sa centrifugeuse. */
    private final Map<ResourceLocation, ResourceLocation> combs;

    private ResourceCatalog(Map<ResourceLocation, ResourceDefinition> definitions, Map<Item, ResourceLocation> byItem,
                            Map<ResourceLocation, Item> products, Map<ResourceLocation, ResourceLocation> combs) {
        this.definitions = Map.copyOf(definitions);
        this.byItem = Map.copyOf(byItem);
        this.products = Map.copyOf(products);
        this.ids = List.copyOf(new TreeSet<>(definitions.keySet()));
        this.combs = Map.copyOf(combs);
    }

    /** Ce que le catalogue lit des etiquettes {@code c:…} et de l'exclusion. */
    public interface TagView {
        /** Les noms de matiere des etiquettes {@code c:<prefix>/<nom>}. */
        List<String> materials(String prefix);

        /** Les objets de l'etiquette {@code c:<path>}. */
        List<Item> items(String path);

        /** L'objet est-il dans {@code pikofarm:not_replicable} ? */
        boolean excluded(Item item);

        /** L'objet est-il dans {@code pikofarm:disintegrable} (le desintegrateur en fait de la matiere) ? */
        default boolean disintegrable(Item item) {
            return false;
        }

        /**
         * L'objet existe-t-il dans le jeu ? Une definition dont le catalyseur n'existe pas encore (l'orichalque et le catalyseur du
         * Nether, qui vient au lot 3) reste inactive : son analyse prendrait des objets pour une fiole que rien ne saurait copier.
         */
        default boolean known(ResourceLocation item) {
            return BuiltInRegistries.ITEM.containsKey(item);
        }

        /** Les objets d'un ingredient ; une etiquette vide ne donne rien (le jeu la montre par une barriere). */
        default List<Item> resolve(Ingredient ingredient) {
            return Arrays.stream(ingredient.getItems()).map(ItemStack::getItem).filter(item -> item != Items.BARRIER).distinct().toList();
        }
    }

    /** Le dernier catalogue construit ; vide tant que les etiquettes ne sont pas chargees. */
    public static ResourceCatalog get() {
        return current;
    }

    public static void set(ResourceCatalog catalog) {
        current = catalog;
    }

    public static ResourceCatalog build(Map<ResourceLocation, ResourceDefinition> files, TagView tags) {
        return build(files, tags, List.of());
    }

    public static ResourceCatalog build(Map<ResourceLocation, ResourceDefinition> files, TagView tags, List<FarmOutput> farms) {
        Map<ResourceLocation, ResourceDefinition> definitions = new LinkedHashMap<>();
        Map<Item, ResourceLocation> byItem = new HashMap<>();
        Map<ResourceLocation, Item> products = new HashMap<>();
        // 1. les fichiers, par identifiant : une forme produite vide ou exclue, ou un catalyseur qui n'existe pas encore, rend la
        // definition inactive (et sa matiere ne prend pas de definition automatique a la place)
        // les objets que reclame un fichier, actif ou non : ils ne passent pas a une definition automatique d'un autre nom (les debris
        // antiques, en attente du catalyseur du Nether, s'ouvraient sinon au rang I sous « netherite_scrap »)
        Set<Item> claimedByFiles = new HashSet<>();
        for (ResourceLocation id : new TreeSet<>(files.keySet())) {
            ResourceDefinition definition = files.get(id);
            for (Ingredient input : definition.inputs()) {
                claimedByFiles.addAll(tags.resolve(input));
            }
            claimedByFiles.addAll(tags.resolve(definition.product()));
            Item product = preferred(tags.resolve(definition.product()));
            if (product == null || tags.excluded(product) || !tags.known(definition.catalyst())) {
                continue;
            }
            definitions.put(id, definition);
            products.put(id, product);
            for (Ingredient input : definition.inputs()) {
                index(byItem, tags.resolve(input), id, tags);
            }
        }
        // 2. les definitions automatiques, pour une matiere trouvee dans le monde
        Set<String> found = new TreeSet<>(tags.materials("ores"));
        found.addAll(tags.materials("raw_materials"));
        Set<Item> madeByFiles = new HashSet<>(products.values());
        for (String material : found) {
            ResourceLocation id = PikoFarm.id(material);
            if (definitions.containsKey(id) || files.containsKey(id)) {
                continue;
            }
            String productTag = null;
            Item product = null;
            for (String kind : PRODUCT_ORDER) {
                product = preferred(tags.items(kind + "/" + material));
                if (product != null) {
                    productTag = kind + "/" + material;
                    break;
                }
            }
            if (product == null || tags.excluded(product) || madeByFiles.contains(product)) {
                continue;
            }
            List<Ingredient> inputs = new ArrayList<>();
            List<Item> inputItems = new ArrayList<>();
            for (String kind : INPUT_TAGS) {
                List<Item> items = tags.items(kind + "/" + material);
                if (!items.isEmpty()) {
                    inputs.add(Ingredient.of(items.toArray(Item[]::new)));
                    inputItems.addAll(items);
                }
            }
            if (claimedByFiles.contains(product) || inputItems.stream().anyMatch(claimedByFiles::contains)) {
                continue;
            }
            definitions.put(id, ResourceDefinition.auto(inputs, Ingredient.of(product)));
            products.put(id, product);
            index(byItem, inputItems, id, tags);
        }
        // 3. ce que font les fermes, pour un objet que rien d'autre ne produit ni n'analyse
        Map<Item, FarmOutput> chosen = new HashMap<>();
        for (FarmOutput output : farms) {
            chosen.merge(output.item(), output, (a, b) -> FarmOutput.before(b, a) ? b : a);
        }
        Set<Item> made = new HashSet<>(products.values());
        List<Item> farmItems = new ArrayList<>(chosen.keySet());
        farmItems.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item)));
        for (Item item : farmItems) {
            if (item == Items.AIR || tags.excluded(item) || item instanceof SpawnEggItem || made.contains(item) || byItem.containsKey(item)
                    || claimedByFiles.contains(item)) {
                continue;
            }
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            ResourceLocation id = PikoFarm.id(key.getNamespace() + "/" + key.getPath());
            if (definitions.containsKey(id) || files.containsKey(id)) {
                continue;
            }
            // les abeilles seules donnent un objet par cycle ; une recette de Mystical, ce qu'elle donne par essence
            int count = chosen.get(item).tier() <= FarmOutput.BEES ? 1 : Math.max(1, Math.min(FARM_COUNT_MAX, chosen.get(item).count()));
            if (tags.disintegrable(item)) {
                count = Math.min(count, DISINTEGRABLE_COUNT_MAX);
            }
            count = Math.min(count, item.getDefaultMaxStackSize());
            definitions.put(id, chosen.get(item).definition(count));
            products.put(id, item);
            byItem.put(item, id);
        }
        return new ResourceCatalog(definitions, byItem, products, Map.of());
    }

    /**
     * Le meme catalogue, ou le rayon de chaque abeille designe la matiere de sa sortie principale (celle qui analyse cet objet : le fer
     * brut est une forme du fer). Une sortie qui ne s'analyse pas ne donne rien.
     */
    public ResourceCatalog withCombs(Map<ResourceLocation, Item> mains) {
        Map<ResourceLocation, ResourceLocation> out = new HashMap<>();
        mains.forEach((bee, item) -> {
            ResourceLocation id = byItem.get(item);
            if (id != null) {
                out.put(bee, id);
            }
        });
        return new ResourceCatalog(definitions, byItem, products, out);
    }

    /** La matiere que donne le rayon de cette abeille, d'apres sa centrifugeuse. */
    public Optional<ResourceLocation> combResource(ResourceLocation bee) {
        return Optional.ofNullable(combs.get(bee));
    }

    private static void index(Map<Item, ResourceLocation> byItem, List<Item> items, ResourceLocation id, TagView tags) {
        for (Item item : items) {
            if (!tags.excluded(item)) {
                byItem.putIfAbsent(item, id);
            }
        }
    }

    /** L'objet produit parmi plusieurs : celui de l'espace minecraft d'abord, puis le premier par identifiant ; null si aucun. */
    public static Item preferred(List<Item> items) {
        return items.stream().min(Comparator.comparing((Item item) -> !BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"))
                .thenComparing(item -> BuiltInRegistries.ITEM.getKey(item))).orElse(null);
    }

    public Optional<ResourceDefinition> definition(ResourceLocation id) {
        return Optional.ofNullable(definitions.get(id));
    }

    /** La matiere dont cet objet est une forme (minerai, brut, poudre, lingot, gemme), s'il s'analyse. */
    public Optional<ResourceLocation> forItem(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.ofNullable(byItem.get(stack.getItem()));
    }

    /** Une pile de la forme produite, du nombre d'un cycle (borne a la taille de pile de l'objet) ; vide pour une matiere inconnue. */
    public ItemStack product(ResourceLocation id) {
        Item item = products.get(id);
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item);
        stack.setCount(Math.min(definitions.get(id).count(), stack.getMaxStackSize()));
        return stack;
    }

    /** Les matieres connues, triees par identifiant. */
    public List<ResourceLocation> ids() {
        return Collections.unmodifiableList(ids);
    }
}
