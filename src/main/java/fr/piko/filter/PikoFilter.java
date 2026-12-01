package fr.piko.filter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.storage.PatternStacks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * Le filtre Piko : {@value #SIZE} cases, chacune un modele (un exemplaire d'objet) et, au choix, une etiquette. Il sert aux tuyaux d'objets,
 * a l'importeur et a l'exportateur ; c'est le reglage que porte l'objet filtre ({@code piko:pipe_filter}).
 * <p>
 * Ce qu'une case nomme :
 * <ul>
 * <li>sans etiquette : l'objet du modele (sans ses composants, sauf en mode {@link #exact}) ; un seau ou une bonbonne pleine nomme aussi son
 * liquide, et une cuve chimique de Mekanism remplie son produit ;</li>
 * <li>avec une etiquette d'objet ({@code #c:ores}) : tout objet de l'etiquette ; le modele n'est plus que l'icone ;</li>
 * <li>avec une etiquette de liquide (celle du liquide d'un seau) : tout liquide de l'etiquette.</li>
 * </ul>
 * En liste blanche, seul ce que le filtre nomme passe ; en liste noire, tout sauf cela. Une liste blanche vide ne laisse donc rien passer : c'est
 * la regle du filtre de tuyau depuis toujours, gardee telle quelle ; un bloc sans objet filtre, lui, n'a pas de filtre et laisse tout passer.
 * L'importeur traite un filtre vide comme l'absence de filtre : il aspire tout ({@code ImporterBlockEntity#filter}).
 * <p>
 * Le codec relit tel quel un filtre de tuyau d'avant (ses seules cles {@code items} et {@code blacklist}) : les etiquettes et le mode exact sont
 * des champs facultatifs. Une etiquette qui n'existe plus (mod retire) se lit sans erreur : elle ne contient simplement rien.
 */
public record PikoFilter(List<ItemStack> items, List<SlotTag> tags, boolean blacklist, boolean exact) {
    public static final int SIZE = 18;
    public static final PikoFilter EMPTY = new PikoFilter(List.of(), List.of(), false, false);

    /** Un filtre a l'ancienne : des modeles, sans etiquette, hors mode exact (la forme du filtre de tuyau d'avant). */
    public PikoFilter(List<ItemStack> items, boolean blacklist) {
        this(items, List.of(), blacklist, false);
    }

    /** L'etiquette posee sur la case {@code slot} : d'objet, ou de liquide si {@code fluid}. */
    public record SlotTag(int slot, ResourceLocation id, boolean fluid) {
        public static final Codec<SlotTag> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(SlotTag::slot),
                ResourceLocation.CODEC.fieldOf("id").forGetter(SlotTag::id),
                Codec.BOOL.optionalFieldOf("fluid", false).forGetter(SlotTag::fluid)
        ).apply(i, SlotTag::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, SlotTag> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SlotTag::slot, ResourceLocation.STREAM_CODEC, SlotTag::id, ByteBufCodecs.BOOL, SlotTag::fluid, SlotTag::new);

        public TagKey<Item> itemTag() {
            return TagKey.create(Registries.ITEM, id);
        }

        public TagKey<Fluid> fluidTag() {
            return TagKey.create(Registries.FLUID, id);
        }

        /** Le texte que le joueur voit : {@code #c:ores}. */
        public String label() {
            return "#" + id;
        }

        /** La meme etiquette, sur une autre case. */
        public SlotTag at(int other) {
            return new SlotTag(other, id, fluid);
        }

        /** Meme etiquette (id et genre), quelle que soit la case. */
        public boolean sameTag(SlotTag other) {
            return other != null && fluid == other.fluid && id.equals(other.id);
        }
    }

    // un filtre est deja en service : la lecture ne le refuse jamais, elle remplace le modele que PatternStacks refuse (une boite de Shulker
    // pleine, un motif grave...) par l'objet nu, a sa place, avec une ligne au journal ; hors mode exact, allows() ne compare que l'objet
    public static final Codec<PikoFilter> CODEC = RecordCodecBuilder.create(i -> i.group(
            PatternStacks.sanitized(ItemStack.OPTIONAL_CODEC.listOf(), "Filtre Piko").fieldOf("items").forGetter(PikoFilter::items),
            SlotTag.CODEC.listOf().optionalFieldOf("tags", List.of()).forGetter(PikoFilter::tags),
            Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(PikoFilter::blacklist),
            Codec.BOOL.optionalFieldOf("exact", false).forGetter(PikoFilter::exact)
    ).apply(i, PikoFilter::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PikoFilter> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), PikoFilter::items,
            SlotTag.STREAM_CODEC.apply(ByteBufCodecs.list()), PikoFilter::tags,
            ByteBufCodecs.BOOL, PikoFilter::blacklist,
            ByteBufCodecs.BOOL, PikoFilter::exact, PikoFilter::new);

    /**
     * Ce que le filtre demande au monde : le liquide d'un contenant, le produit chimique d'une cuve, l'appartenance a une etiquette. Le jeu
     * passe {@link #WORLD} ; les tests JUnit, ou les etiquettes ne sont pas chargees, passent la leur.
     */
    public interface Lookup {
        Optional<FluidStack> fluidIn(ItemStack stack);

        @Nullable
        ResourceLocation chemicalIn(ItemStack stack);

        boolean hasTag(ItemStack stack, TagKey<Item> tag);

        boolean hasTag(FluidStack fluid, TagKey<Fluid> tag);

        /** Les etiquettes de l'objet, puis celles de son liquide : le choix qu'offre le clic droit dans l'ecran du filtre. */
        List<SlotTag> tagsOf(ItemStack stack);
    }

    public static final Lookup WORLD = new Lookup() {
        @Override
        public Optional<FluidStack> fluidIn(ItemStack stack) {
            return FluidUtil.getFluidContained(stack);
        }

        @Nullable
        @Override
        public ResourceLocation chemicalIn(ItemStack stack) {
            return MekanismCompat.chemicalIn(stack);
        }

        @Override
        public boolean hasTag(ItemStack stack, TagKey<Item> tag) {
            return stack.is(tag);
        }

        @Override
        public boolean hasTag(FluidStack fluid, TagKey<Fluid> tag) {
            return fluid.is(tag);
        }

        @Override
        public List<SlotTag> tagsOf(ItemStack stack) {
            List<SlotTag> out = new ArrayList<>();
            stack.getTags().map(TagKey::location).sorted(Comparator.comparing(ResourceLocation::toString))
                    .forEach(id -> out.add(new SlotTag(0, id, false)));
            fluidIn(stack).ifPresent(fluid -> fluid.getFluid().builtInRegistryHolder().tags().map(TagKey::location)
                    .sorted(Comparator.comparing(ResourceLocation::toString)).forEach(id -> out.add(new SlotTag(0, id, true))));
            return out;
        }
    };

    public ItemStack get(int slot) {
        return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    /** L'etiquette de la case, s'il y en a une (et que la case a un modele). */
    @Nullable
    public SlotTag tag(int slot) {
        if (get(slot).isEmpty()) {
            return null;
        }
        for (SlotTag tag : tags) {
            if (tag.slot() == slot) {
                return tag;
            }
        }
        return null;
    }

    /** Aucun modele. */
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    /** Les cases qui ont un modele, dans l'ordre. */
    public List<Integer> slots() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).isEmpty()) {
                out.add(i);
            }
        }
        return out;
    }

    // ----------------------------------------------------------------------------------------------------------------- correspondance

    /** La case nomme-t-elle cet objet ? */
    public boolean namesItem(int slot, ItemStack stack, Lookup lookup) {
        ItemStack model = get(slot);
        if (model.isEmpty() || stack.isEmpty()) {
            return false;
        }
        SlotTag tag = tag(slot);
        if (tag != null) {
            return !tag.fluid() && lookup.hasTag(stack, tag.itemTag());
        }
        return exact ? ItemStack.isSameItemSameComponents(model, stack) : ItemStack.isSameItem(model, stack);
    }

    /** La case nomme-t-elle ce liquide (celui de son contenant plein, ou son etiquette de liquide) ? */
    public boolean namesFluid(int slot, FluidStack fluid, Lookup lookup) {
        ItemStack model = get(slot);
        if (model.isEmpty() || fluid.isEmpty()) {
            return false;
        }
        SlotTag tag = tag(slot);
        if (tag != null) {
            return tag.fluid() && lookup.hasTag(fluid, tag.fluidTag());
        }
        return lookup.fluidIn(model).filter(f -> exact ? FluidStack.isSameFluidSameComponents(f, fluid) : FluidStack.isSameFluid(f, fluid))
                .isPresent();
    }

    /** La case nomme-t-elle ce produit chimique de Mekanism (une cuve remplie, sans etiquette) ? */
    public boolean namesChemical(int slot, ResourceLocation chemical, Lookup lookup) {
        ItemStack model = get(slot);
        return !model.isEmpty() && tag(slot) == null && chemical.equals(lookup.chemicalIn(model));
    }

    public boolean listsItem(ItemStack stack, Lookup lookup) {
        for (int slot = 0; slot < items.size(); slot++) {
            if (namesItem(slot, stack, lookup)) {
                return true;
            }
        }
        return false;
    }

    public boolean listsFluid(FluidStack fluid, Lookup lookup) {
        for (int slot = 0; slot < items.size(); slot++) {
            if (namesFluid(slot, fluid, lookup)) {
                return true;
            }
        }
        return false;
    }

    public boolean listsChemical(ResourceLocation chemical, Lookup lookup) {
        for (int slot = 0; slot < items.size(); slot++) {
            if (namesChemical(slot, chemical, lookup)) {
                return true;
            }
        }
        return false;
    }

    /** L'objet peut-il passer ? Liste blanche : s'il est nomme ; liste noire : s'il ne l'est pas. */
    public boolean allows(ItemStack stack, Lookup lookup) {
        return blacklist != listsItem(stack, lookup);
    }

    public boolean allows(ItemStack stack) {
        return allows(stack, WORLD);
    }

    public boolean allowsFluid(FluidStack fluid, Lookup lookup) {
        return blacklist != listsFluid(fluid, lookup);
    }

    public boolean allowsFluid(FluidStack fluid) {
        return allowsFluid(fluid, WORLD);
    }

    public boolean allowsChemical(ResourceLocation chemical, Lookup lookup) {
        return blacklist != listsChemical(chemical, lookup);
    }

    public boolean allowsChemical(ResourceLocation chemical) {
        return allowsChemical(chemical, WORLD);
    }

    // ----------------------------------------------------------------------------------------------------------------- reglage

    /** Pose un modele (un exemplaire) dans la case, ou la vide ; l'etiquette de la case s'en va avec l'ancien modele. */
    public PikoFilter with(int slot, ItemStack stack) {
        List<ItemStack> copy = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            copy.add(i == slot ? (stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1)) : get(i).copy());
        }
        List<SlotTag> kept = tags.stream().filter(t -> t.slot() != slot).toList();
        return new PikoFilter(List.copyOf(copy), kept, blacklist, exact);
    }

    /** Pose (ou retire, avec {@code null}) une etiquette sur la case ; sans modele dans la case, rien ne change. */
    public PikoFilter withTag(int slot, @Nullable SlotTag tag) {
        if (get(slot).isEmpty() && tag != null) {
            return this;
        }
        List<SlotTag> kept = new ArrayList<>(tags.stream().filter(t -> t.slot() != slot).toList());
        if (tag != null) {
            kept.add(tag.at(slot));
            kept.sort(Comparator.comparingInt(SlotTag::slot));
        }
        return new PikoFilter(items, List.copyOf(kept), blacklist, exact);
    }

    /**
     * L'etiquette qui suit celle de la case dans {@code choices} (les etiquettes de son modele) : aucune, puis la premiere, la deuxieme...,
     * puis de nouveau aucune. Une etiquette posee qui n'est plus parmi les choix repart de la premiere.
     */
    @Nullable
    public static SlotTag nextTag(@Nullable SlotTag current, List<SlotTag> choices) {
        if (choices.isEmpty()) {
            return null;
        }
        if (current == null) {
            return choices.getFirst();
        }
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).sameTag(current)) {
                return i + 1 < choices.size() ? choices.get(i + 1) : null;
            }
        }
        return choices.getFirst();
    }

    public PikoFilter withBlacklist(boolean value) {
        return new PikoFilter(items, tags, value, exact);
    }

    public PikoFilter withExact(boolean value) {
        return new PikoFilter(items, tags, blacklist, value);
    }

    /** Cases remplies. */
    public int count() {
        return (int) items.stream().filter(s -> !s.isEmpty()).count();
    }

    /** Cases avec une etiquette. */
    public int tagCount() {
        return (int) slots().stream().filter(slot -> tag(slot) != null).count();
    }

    /** Cases sans etiquette dont le modele contient un liquide (seau, bonbonne) ou un produit chimique. */
    public int fluidCount(Lookup lookup) {
        return (int) slots().stream().filter(slot -> tag(slot) == null
                && (lookup.fluidIn(get(slot)).isPresent() || lookup.chemicalIn(get(slot)) != null)).count();
    }

    // ItemStack n'a pas d'egalite par valeur : on compare objet + composants, case par case, puis les etiquettes de chaque case
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof PikoFilter that) || blacklist != that.blacklist || exact != that.exact) {
            return false;
        }
        for (int i = 0; i < Math.max(SIZE, Math.max(items.size(), that.items.size())); i++) {
            if (!ItemStack.matches(get(i), that.get(i))) {
                return false;
            }
            SlotTag mine = tag(i);
            SlotTag theirs = that.tag(i);
            if (mine == null ? theirs != null : !mine.sameTag(theirs)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = Boolean.hashCode(blacklist) * 2 + Boolean.hashCode(exact);
        for (int i = 0; i < SIZE; i++) {
            hash = 31 * hash + ItemStack.hashItemAndComponents(get(i));
            SlotTag tag = tag(i);
            hash = 31 * hash + (tag == null ? 0 : tag.id().hashCode() * 2 + Boolean.hashCode(tag.fluid()));
        }
        return hash;
    }
}
