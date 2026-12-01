package fr.piko.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.filter.PikoFilter.SlotTag;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/**
 * La correspondance du filtre Piko, sans monde : les etiquettes et les liquides des contenants passent par une {@link PikoFilter.Lookup} de
 * test (les etiquettes ne sont pas chargees dans JUnit). Puis la lecture d'un filtre de tuyau d'avant, telle que l'ancien code l'ecrivait.
 */
class PikoFilterTest {
    private static final ResourceLocation ORES = ResourceLocation.parse("c:ores");
    private static final ResourceLocation INGOTS = ResourceLocation.parse("c:ingots");
    private static final ResourceLocation WATER_TAG = ResourceLocation.parse("c:water");

    /** Les etiquettes du test : minerais de fer et d'or dans {@code c:ores}, lingots dans {@code c:ingots}, l'eau dans {@code c:water}. */
    private static final PikoFilter.Lookup LOOKUP = new PikoFilter.Lookup() {
        private final Map<ResourceLocation, Set<Item>> items = Map.of(ORES, Set.of(Items.IRON_ORE, Items.GOLD_ORE),
                INGOTS, Set.of(Items.IRON_INGOT, Items.GOLD_INGOT));

        @Override
        public Optional<FluidStack> fluidIn(ItemStack stack) {
            if (stack.is(Items.WATER_BUCKET)) {
                return Optional.of(new FluidStack(Fluids.WATER, 1000));
            }
            return stack.is(Items.LAVA_BUCKET) ? Optional.of(new FluidStack(Fluids.LAVA, 1000)) : Optional.empty();
        }

        @Nullable
        @Override
        public ResourceLocation chemicalIn(ItemStack stack) {
            return null;
        }

        @Override
        public boolean hasTag(ItemStack stack, TagKey<Item> tag) {
            return items.getOrDefault(tag.location(), Set.of()).contains(stack.getItem());
        }

        @Override
        public boolean hasTag(FluidStack fluid, TagKey<Fluid> tag) {
            return tag.location().equals(WATER_TAG) && fluid.is(Fluids.WATER);
        }

        @Override
        public List<SlotTag> tagsOf(ItemStack stack) {
            List<SlotTag> out = new java.util.ArrayList<>();
            items.entrySet().stream().filter(e -> e.getValue().contains(stack.getItem())).map(Map.Entry::getKey).sorted()
                    .forEach(id -> out.add(new SlotTag(0, id, false)));
            if (stack.is(Items.WATER_BUCKET)) {
                out.add(new SlotTag(0, WATER_TAG, true));
            }
            return out;
        }
    };

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    // ------------------------------------------------------------------------------------------------- objets

    @Test
    void aWhitelistLetsOnlyItsItemsThroughWhateverTheirComponents() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.DIAMOND_SWORD)).with(5, new ItemStack(Items.IRON_INGOT, 12));
        assertTrue(filter.allows(new ItemStack(Items.IRON_INGOT), LOOKUP));
        assertTrue(filter.allows(named(Items.DIAMOND_SWORD, "Excalibur"), LOOKUP), "objet seul : les composants ne comptent pas");
        assertFalse(filter.allows(new ItemStack(Items.GOLD_INGOT), LOOKUP));
        assertEquals(1, filter.get(5).getCount(), "un exemplaire par case");
        assertEquals(PikoFilter.SIZE, filter.items().size());
        assertEquals(List.of(0, 5), filter.slots());
    }

    @Test
    void exactModeComparesTheComponents() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, named(Items.DIAMOND_SWORD, "Excalibur")).withExact(true);
        assertTrue(filter.allows(named(Items.DIAMOND_SWORD, "Excalibur"), LOOKUP));
        assertFalse(filter.allows(new ItemStack(Items.DIAMOND_SWORD), LOOKUP), "une epee sans le nom ne passe pas");
        assertFalse(filter.withExact(false).allows(new ItemStack(Items.GOLD_INGOT), LOOKUP));
        assertTrue(filter.withExact(false).allows(new ItemStack(Items.DIAMOND_SWORD), LOOKUP));
    }

    @Test
    void aBlacklistLetsEverythingButItsItemsThrough() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.DIRT)).withBlacklist(true);
        assertFalse(filter.allows(new ItemStack(Items.DIRT), LOOKUP));
        assertTrue(filter.allows(new ItemStack(Items.STONE), LOOKUP));
    }

    /** La regle du filtre de tuyau depuis toujours : une liste blanche vide ne laisse rien passer, une liste noire vide laisse tout passer. */
    @Test
    void anEmptyWhitelistLetsNothingThroughAsThePipeFilterAlwaysDid() {
        assertFalse(PikoFilter.EMPTY.allows(new ItemStack(Items.DIRT), LOOKUP));
        assertFalse(PikoFilter.EMPTY.allowsFluid(new FluidStack(Fluids.WATER, 1), LOOKUP));
        assertTrue(PikoFilter.EMPTY.withBlacklist(true).allows(new ItemStack(Items.DIRT), LOOKUP));
        assertTrue(PikoFilter.EMPTY.isEmpty());
    }

    // ------------------------------------------------------------------------------------------------- etiquettes

    @Test
    void anItemTagNamesEveryItemOfTheTagButNotTheIconAlone() {
        PikoFilter filter = PikoFilter.EMPTY.with(2, new ItemStack(Items.IRON_ORE)).withTag(2, new SlotTag(0, ORES, false));
        assertEquals(new SlotTag(2, ORES, false), filter.tag(2), "l'etiquette est rangee sur sa case");
        assertTrue(filter.allows(new ItemStack(Items.IRON_ORE), LOOKUP));
        assertTrue(filter.allows(new ItemStack(Items.GOLD_ORE), LOOKUP), "l'or est aussi un minerai");
        assertFalse(filter.allows(new ItemStack(Items.STONE), LOOKUP));
        assertFalse(filter.withBlacklist(true).allows(new ItemStack(Items.GOLD_ORE), LOOKUP), "liste noire : aucun minerai");
        assertTrue(filter.withBlacklist(true).allows(new ItemStack(Items.STONE), LOOKUP));
        assertEquals(1, filter.tagCount());
    }

    @Test
    void anUnknownTagMatchesNothingWithoutError() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.STONE)).withTag(0, new SlotTag(0, ResourceLocation.parse("ancien_mod:disparu"), false));
        assertFalse(filter.allows(new ItemStack(Items.STONE), LOOKUP), "une etiquette inconnue ne contient rien, meme pas l'icone");
    }

    @Test
    void replacingAModelDropsItsTagAndAnEmptySlotTakesNoTag() {
        PikoFilter filter = PikoFilter.EMPTY.with(1, new ItemStack(Items.IRON_ORE)).withTag(1, new SlotTag(0, ORES, false));
        assertNull(filter.with(1, new ItemStack(Items.GOLD_ORE)).tag(1), "un nouveau modele repart sans etiquette");
        assertNull(filter.with(1, ItemStack.EMPTY).tag(1));
        assertNull(PikoFilter.EMPTY.withTag(3, new SlotTag(0, ORES, false)).tag(3), "pas d'etiquette sur une case vide");
        assertNull(filter.withTag(1, null).tag(1));
    }

    @Test
    void rightClickCyclesThroughTheTagsThenBackToNone() {
        List<SlotTag> choices = LOOKUP.tagsOf(new ItemStack(Items.WATER_BUCKET));
        assertEquals(List.of(new SlotTag(0, WATER_TAG, true)), choices);
        List<SlotTag> ingot = LOOKUP.tagsOf(new ItemStack(Items.IRON_INGOT));
        assertEquals(INGOTS, PikoFilter.nextTag(null, ingot).id());
        assertNull(PikoFilter.nextTag(ingot.getFirst(), ingot), "apres la derniere : aucune");
        List<SlotTag> two = List.of(new SlotTag(0, INGOTS, false), new SlotTag(0, ORES, false));
        assertEquals(ORES, PikoFilter.nextTag(new SlotTag(7, INGOTS, false), two).id(), "la case ne compte pas, seule l'etiquette");
        assertEquals(INGOTS, PikoFilter.nextTag(new SlotTag(0, WATER_TAG, true), two).id(), "une etiquette perdue repart de la premiere");
        assertNull(PikoFilter.nextTag(null, List.of()), "un objet sans etiquette reste sans etiquette");
    }

    // ------------------------------------------------------------------------------------------------- liquides

    @Test
    void aFullBucketNamesItsFluidAndStillItsItem() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.WATER_BUCKET));
        assertTrue(filter.allowsFluid(new FluidStack(Fluids.WATER, 250), LOOKUP));
        assertFalse(filter.allowsFluid(new FluidStack(Fluids.LAVA, 250), LOOKUP));
        assertTrue(filter.allows(new ItemStack(Items.WATER_BUCKET), LOOKUP), "un tuyau laisse passer les seaux d'eau, comme avant");
        assertTrue(filter.withBlacklist(true).allowsFluid(new FluidStack(Fluids.LAVA, 250), LOOKUP));
        assertFalse(filter.withBlacklist(true).allowsFluid(new FluidStack(Fluids.WATER, 250), LOOKUP));
        assertEquals(1, filter.fluidCount(LOOKUP));
        assertFalse(PikoFilter.EMPTY.with(0, new ItemStack(Items.DIRT)).allowsFluid(new FluidStack(Fluids.WATER, 1), LOOKUP),
                "une liste blanche d'objets ne laisse passer aucun liquide");
    }

    @Test
    void aFluidTagNamesTheFluidsOfTheTagAndNoItem() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.WATER_BUCKET)).withTag(0, new SlotTag(0, WATER_TAG, true));
        assertTrue(filter.allowsFluid(new FluidStack(Fluids.WATER, 1), LOOKUP));
        assertFalse(filter.allowsFluid(new FluidStack(Fluids.LAVA, 1), LOOKUP));
        assertFalse(filter.allows(new ItemStack(Items.WATER_BUCKET), LOOKUP), "une etiquette de liquide ne nomme pas d'objet");
    }

    @Test
    void exactFluidsCompareTheirComponents() {
        FluidStack plain = new FluidStack(Fluids.WATER, 1);
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.WATER_BUCKET)).withExact(true);
        assertTrue(filter.allowsFluid(plain, LOOKUP));
        FluidStack named = plain.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("eau benite"));
        assertFalse(filter.allowsFluid(named, LOOKUP));
        assertTrue(filter.withExact(false).allowsFluid(named, LOOKUP));
    }

    // ------------------------------------------------------------------------------------------------- sauvegarde

    /** Un filtre de tuyau tel que l'ancien code l'ecrivait : la liste {@code items} (9 cases, une case vide est {@code {}}) et {@code blacklist}. */
    private static CompoundTag oldPipeFilter(boolean blacklist, Item... items) {
        ListTag list = new ListTag();
        for (int i = 0; i < 9; i++) {
            CompoundTag stack = new CompoundTag();
            if (i < items.length && items[i] != Items.AIR) {
                stack.putString("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(items[i]).toString());
                stack.putInt("count", 1);
            }
            list.add(stack);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("items", list);
        tag.put("blacklist", ByteTag.valueOf(blacklist));
        return tag;
    }

    @Test
    void anOldPipeFilterReadsAsTheSameList() {
        PikoFilter read = PikoFilter.CODEC.parse(NbtOps.INSTANCE, oldPipeFilter(true, Items.DIAMOND, Items.AIR, Items.DIRT)).getOrThrow();
        assertTrue(read.blacklist());
        assertFalse(read.exact(), "l'ancien filtre ne comparait que l'objet");
        assertTrue(read.tags().isEmpty());
        assertTrue(read.get(0).is(Items.DIAMOND) && read.get(1).isEmpty() && read.get(2).is(Items.DIRT), "chaque modele a sa place : " + read.items());
        assertEquals(2, read.count());
        assertFalse(read.allows(named(Items.DIAMOND, "brillant"), LOOKUP));
        assertTrue(read.allows(new ItemStack(Items.STONE), LOOKUP));
        PikoFilter whitelist = PikoFilter.CODEC.parse(NbtOps.INSTANCE, oldPipeFilter(false, Items.DIAMOND)).getOrThrow();
        assertTrue(whitelist.allows(new ItemStack(Items.DIAMOND), LOOKUP) && !whitelist.allows(new ItemStack(Items.DIRT), LOOKUP));
        PikoFilter none = PikoFilter.CODEC.parse(NbtOps.INSTANCE, oldPipeFilter(false)).getOrThrow();
        assertFalse(none.allows(new ItemStack(Items.DIRT), LOOKUP), "un ancien filtre vide bloquait tout : il bloque toujours tout");
    }

    @Test
    void aFilterWithTagsAndExactModeSurvivesARoundTrip() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_ORE)).withTag(0, new SlotTag(0, ORES, false))
                .with(4, new ItemStack(Items.WATER_BUCKET)).withTag(4, new SlotTag(0, WATER_TAG, true))
                .with(9, named(Items.DIAMOND_SWORD, "Excalibur")).withExact(true).withBlacklist(true);
        Tag tag = PikoFilter.CODEC.encodeStart(NbtOps.INSTANCE, filter).getOrThrow();
        PikoFilter read = PikoFilter.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(filter, read);
        assertEquals(filter.hashCode(), read.hashCode());
        assertEquals(new SlotTag(4, WATER_TAG, true), read.tag(4));
        assertNotEquals(filter, filter.withTag(0, null), "l'etiquette compte dans l'egalite");
        assertNotEquals(filter, filter.withExact(false));
    }

    /**
     * Retour a un jar d'avant : l'ancien codec ({@code items} + {@code blacklist}, les autres cles ignorees) relit un filtre neuf. Il garde ses
     * objets et son mode ; ses etiquettes et le mode exact se perdent, comme l'analyse l'annonce.
     */
    @Test
    void anOldJarKeepsTheItemsOfANewFilter() {
        record Old(List<ItemStack> items, boolean blacklist) {}
        Codec<Old> oldCodec = RecordCodecBuilder.create(i -> i.group(
                ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(Old::items),
                Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(Old::blacklist)).apply(i, Old::new));
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_ORE)).withTag(0, new SlotTag(0, ORES, false))
                .with(3, new ItemStack(Items.DIRT)).withBlacklist(true).withExact(true);
        Old old = oldCodec.parse(NbtOps.INSTANCE, PikoFilter.CODEC.encodeStart(NbtOps.INSTANCE, filter).getOrThrow()).getOrThrow();
        assertTrue(old.blacklist());
        assertTrue(old.items().get(0).is(Items.IRON_ORE) && old.items().get(3).is(Items.DIRT));
    }

    @Test
    void equalFiltersCompareEqualWhateverTheModelCount() {
        PikoFilter a = PikoFilter.EMPTY.with(1, new ItemStack(Items.DIRT));
        PikoFilter b = PikoFilter.EMPTY.with(1, new ItemStack(Items.DIRT, 5));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, b.withBlacklist(true));
        assertEquals(new PikoFilter(List.of(new ItemStack(Items.DIRT)), false).items().size(), 1, "la forme d'avant se construit encore");
    }
}
