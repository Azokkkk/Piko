package fr.piko.client.screen;

import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.ResourceKind;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.api.storage.StackKey;
import fr.piko.storage.TerminalSort;
import fr.piko.storage.TerminalView;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Les cases de la grille d'un terminal : objets, liquides et produits chimiques du reseau dans une seule liste, comme AE2 qui montre
 * liquides et objets ensemble. Le filtre de sortes, la recherche puis le tri ({@link TerminalSort}) donnent ce que l'ecran affiche.
 */
final class TerminalGrid {
    /** Une case de la grille. {@link #amount} est la quantite en stock : des objets, ou des mB ; 0 pour ce que le reseau fabrique sans en avoir. */
    sealed interface Cell permits ItemCell, FluidCell, ChemicalCell, ResourceCell {
        TerminalSort.Types kind();

        long amount();

        /** Ce qui reconnait la case d'une liste a l'autre (l'ordre fige sous Maj). */
        Object identity();
    }

    record ItemCell(ItemStack template, long amount) implements Cell {
        @Override
        public TerminalSort.Types kind() {
            return TerminalSort.Types.ITEMS;
        }

        @Override
        public Object identity() {
            return new StackKey(template);
        }
    }

    record FluidCell(TerminalView.FluidEntry entry) implements Cell {
        @Override
        public TerminalSort.Types kind() {
            return TerminalSort.Types.FLUIDS;
        }

        @Override
        public long amount() {
            return entry.amount();
        }

        @Override
        public Object identity() {
            return CraftKey.of(entry.fluid());
        }
    }

    record ChemicalCell(ResourceLocation id, long amount) implements Cell {
        @Override
        public TerminalSort.Types kind() {
            return TerminalSort.Types.CHEMICALS;
        }

        @Override
        public Object identity() {
            return id;
        }
    }

    /** Une ressource d'addon ({@code piko:resource_kind}) : l'ADN de PikoFarmAddon. Elle se regarde, elle ne se prend pas. */
    record ResourceCell(ResourceKind<?> resourceKind, Object value, long amount) implements Cell {
        @Override
        public TerminalSort.Types kind() {
            return TerminalSort.Types.RESOURCES;
        }

        @Override
        public Object identity() {
            return new ResourceIdentity(resourceKind, value);
        }

        /** Le nom de la valeur, par son type. */
        @SuppressWarnings("unchecked")
        net.minecraft.network.chat.Component name() {
            return ((ResourceKind<Object>) resourceKind).name(value);
        }

        @SuppressWarnings("unchecked")
        ItemStack icon() {
            return ((ResourceKind<Object>) resourceKind).icon(value);
        }

        @SuppressWarnings("unchecked")
        net.minecraft.network.chat.Component amountText() {
            return ((ResourceKind<Object>) resourceKind).amountText(value, amount);
        }
    }

    /** Deux types d'addon peuvent avoir des valeurs egales : l'identite d'une case de ressource tient aussi son type. */
    private record ResourceIdentity(ResourceKind<?> kind, Object value) {}

    /** Le nom affiche, l'identifiant et le mod d'une case, pour la recherche et le tri. */
    private record Names(String name, String id, String namespace, String mod) {}

    /** Les noms deja lus, par case ; oublies quand la langue change. */
    private final Map<Object, Names> names = new HashMap<>();
    private static final Map<String, String> MOD_NAMES = new HashMap<>();
    @Nullable
    private String language;

    /**
     * Les cases que la grille montre : les sortes du filtre, celles qui repondent a la recherche ({@code query} en minuscules : dans le nom
     * ou l'identifiant ; « @mod » cherche le mod), rangees selon le tri. {@code shown} non nul fige l'ordre de cette liste deja affichee.
     * Les ressources d'addon se montrent toutes avec Tout, et seulement celles de {@code tabKind} dans leur onglet.
     */
    List<Cell> build(TerminalView view, String query, TerminalSort.Types types, @Nullable ResourceKind<?> tabKind, TerminalSort.Order order,
                     TerminalSort.Direction direction, @Nullable List<Cell> shown) {
        String current = Minecraft.getInstance().options.languageCode;
        if (!current.equals(language)) {
            language = current;
            names.clear();
        }
        if (names.size() > 20_000) {
            names.clear(); // un reseau qui a vu passer des objets sans fin : la memoire ne grossit pas
        }
        List<Cell> cells = new ArrayList<>();
        if (types.shows(TerminalSort.Types.ITEMS)) {
            view.stock().forEach((key, count) -> cells.add(new ItemCell(key.stack(), count)));
            // les objets fabricables apparaissent meme sans stock (a 0)
            for (ItemStack craftable : view.craftables()) {
                if (view.count(craftable) == 0) {
                    cells.add(new ItemCell(craftable, 0));
                }
            }
        }
        if (types.shows(TerminalSort.Types.FLUIDS)) {
            for (TerminalView.FluidEntry entry : view.fluidEntries()) {
                cells.add(new FluidCell(entry));
            }
        }
        if (types.shows(TerminalSort.Types.CHEMICALS) && MekanismCompat.isLoaded()) {
            for (var chemical : view.chemicals()) {
                cells.add(new ChemicalCell(chemical.id(), chemical.amount()));
            }
        }
        if (types.shows(TerminalSort.Types.RESOURCES)) {
            for (var contents : view.addonResources()) {
                if (types == TerminalSort.Types.ALL || contents.kind() == tabKind) {
                    for (var entry : contents.entries()) {
                        cells.add(new ResourceCell(contents.kind(), entry.value(), entry.amount()));
                    }
                }
            }
        }
        List<Cell> matches = query.isEmpty() ? cells : cells.stream().filter(cell -> matches(cell, query)).toList();
        List<Cell> sorted = TerminalSort.sorted(matches, this::key, order, direction);
        return shown == null ? sorted : TerminalSort.frozen(sorted, shown, Cell::identity);
    }

    private boolean matches(Cell cell, String query) {
        Names n = names(cell);
        if (query.startsWith("@")) {
            String mod = query.substring(1);
            return n.namespace().contains(mod) || n.mod().toLowerCase(Locale.ROOT).contains(mod);
        }
        return n.name().toLowerCase(Locale.ROOT).contains(query) || n.id().contains(query);
    }

    private TerminalSort.Key key(Cell cell) {
        Names n = names(cell);
        // la quantite en unites d'AE2 : un objet, ou un seau (1 000 mB) de liquide ou de chimie
        double units = cell instanceof FluidCell || cell instanceof ChemicalCell ? cell.amount() / 1000.0 : cell.amount();
        return new TerminalSort.Key(n.name(), n.mod(), units, cell.kind());
    }

    private Names names(Cell cell) {
        return names.computeIfAbsent(cell.identity(), identity -> switch (cell) {
            case ItemCell item -> named(item.template().getHoverName().getString(), BuiltInRegistries.ITEM.getKey(item.template().getItem()));
            case FluidCell fluid -> named(fluid.entry().fluid().getHoverName().getString(),
                    BuiltInRegistries.FLUID.getKey(fluid.entry().fluid().getFluid()));
            case ChemicalCell chemical -> named(MekanismCompat.name(chemical.id()).getString(), chemical.id());
            // l'identifiant d'une ressource est celui de son type : « @pikofarm » trouve l'ADN
            case ResourceCell resource -> named(resource.name().getString(), kindId(resource.resourceKind()));
        });
    }

    private static ResourceLocation kindId(ResourceKind<?> kind) {
        ResourceLocation id = PikoRegistries.RESOURCE_KINDS.getKey(kind);
        return id == null ? ResourceLocation.fromNamespaceAndPath("piko", "unknown") : id;
    }

    private static Names named(String name, ResourceLocation id) {
        String namespace = id.getNamespace();
        return new Names(name, id.toString(), namespace, modName(namespace));
    }

    /** Le nom affiche du mod (« Create », « Minecraft ») : le tri par mod suit ce que le joueur lit, comme la liste des mods. */
    static String modName(String namespace) {
        return MOD_NAMES.computeIfAbsent(namespace, ns -> ModList.get() == null ? ns
                : ModList.get().getModContainerById(ns).map(container -> container.getModInfo().getDisplayName()).orElse(ns));
    }
}
