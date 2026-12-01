package fr.piko.storage;

import static fr.piko.storage.craft.CraftFixtures.STICKS;
import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.proc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import fr.piko.filter.PikoFilter;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/**
 * Les piles qu'un objet peut garder en copie (motifs, filtres de tuyau) : le predicat unique, puis les codecs qui le font valoir a la
 * lecture. Une boite de Shulker vide, un sac vide et un terminal sans fil a grille vide restent permis : ce que le predicat coupe, c'est la
 * chaine « objet qui garde une copie d'un objet qui garde une copie... », sans borne, qui banirait celui qui la voit.
 */
class PatternStacksTest {
    private static final com.mojang.serialization.DynamicOps<Tag> OPS = NbtOps.INSTANCE;

    private static ItemStack box(ItemStack... inside) {
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(inside)));
        return box;
    }

    private static ItemStack fullBox() {
        return box(new ItemStack(Items.DIAMOND, 3));
    }

    private static ItemStack craftingPatternStack() {
        ItemStack stack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
        stack.set(PikoDataComponents.CRAFTING_PATTERN.get(), STICKS);
        return stack;
    }

    private static ItemStack processingPatternStack() {
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.IRON_INGOT, 1))));
        return stack;
    }

    private static ItemStack withData(int chars) {
        CompoundTag data = new CompoundTag();
        data.putString("note", "x".repeat(chars));
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    // -- le predicat ---------------------------------------------------------------------------------------------------------------

    @Test
    void ordinaryStacksAreEncodable() {
        assertTrue(PatternStacks.encodable(ItemStack.EMPTY, OPS), "rien a copier");
        assertTrue(PatternStacks.encodable(new ItemStack(Items.OAK_PLANKS, 64), OPS));
        assertTrue(PatternStacks.encodable(new ItemStack(PikoItems.BLANK_PATTERN.get()), OPS), "un motif vierge ne porte rien");
        ItemStack named = new ItemStack(Items.DIAMOND_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Ma pioche"));
        assertTrue(PatternStacks.encodable(named, OPS));
    }

    @Test
    void anEmptyShulkerBoxStaysEncodable() {
        assertTrue(PatternStacks.encodable(new ItemStack(Items.SHULKER_BOX), OPS), "l'autocraft des boites de Shulker marche");
        assertTrue(PatternStacks.encodable(box(), OPS), "composant vide");
        assertTrue(PatternStacks.encodable(box(ItemStack.EMPTY, ItemStack.EMPTY), OPS), "des cases vides ne sont pas un contenu");
    }

    @Test
    void aFullShulkerBoxIsRefused() {
        assertFalse(PatternStacks.encodable(fullBox(), OPS));
        assertFalse(PatternStacks.encodable(box(ItemStack.EMPTY, new ItemStack(Items.DIRT)), OPS), "une seule pile suffit");
    }

    @Test
    void aBundleWithContentIsRefusedAndAnEmptyOneIsNot() {
        ItemStack empty = new ItemStack(Items.BUNDLE);
        assertTrue(PatternStacks.encodable(empty, OPS));
        ItemStack full = new ItemStack(Items.BUNDLE);
        full.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.DIRT, 4))));
        assertFalse(PatternStacks.encodable(full, OPS));
    }

    @Test
    void aWirelessTerminalWithALoadedGridIsRefused() {
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        assertTrue(PatternStacks.encodable(terminal, OPS), "le terminal sans grille est permis");
        terminal.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(List.of(ItemStack.EMPTY, ItemStack.EMPTY)));
        assertTrue(PatternStacks.encodable(terminal, OPS), "une grille dont toutes les cases sont vides ne porte rien");
        terminal.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(List.of(ItemStack.EMPTY, new ItemStack(Items.OAK_PLANKS))));
        assertFalse(PatternStacks.encodable(terminal, OPS), "meme regle que canFitInsideContainerItems : le contenu, pas le composant");
    }

    @Test
    void anEncodedPatternIsRefusedWhateverItsKind() {
        assertFalse(PatternStacks.encodable(craftingPatternStack(), OPS));
        assertFalse(PatternStacks.encodable(processingPatternStack(), OPS));
    }

    @Test
    void aPipeFilterWithModelsAndAMemoryWithContentAreRefused() {
        ItemStack filter = new ItemStack(PikoItems.PIPE_FILTER.get());
        assertTrue(PatternStacks.encodable(filter, OPS), "un filtre sans reglage ne porte rien");
        filter.set(PikoDataComponents.PIPE_FILTER.get(), PikoFilter.EMPTY.with(2, new ItemStack(Items.DIAMOND)));
        assertFalse(PatternStacks.encodable(filter, OPS));

        ItemStack processor = new ItemStack(PikoItems.CRAFTING_PROCESSOR.get());
        processor.set(PikoDataComponents.CRAFTING_MEMORY.get(), CraftingMemory.Contents.EMPTY);
        assertTrue(PatternStacks.encodable(processor, OPS), "une memoire vide ne porte rien");
        processor.set(PikoDataComponents.CRAFTING_MEMORY.get(), new CraftingMemory.Contents(List.of(e(Items.DIRT, 5))));
        assertFalse(PatternStacks.encodable(processor, OPS));
    }

    @Test
    void theBoundIsMeasuredByTheCodec() {
        ItemStack small = withData(100);
        ItemStack big = withData(5000);
        int smallSize = PatternStacks.size(small, OPS);
        int bigSize = PatternStacks.size(big, OPS);
        assertTrue(smallSize > 100 && smallSize <= PatternStacks.MAX_BYTES, "la mesure compte les octets de la pile : " + smallSize);
        assertTrue(bigSize > PatternStacks.MAX_BYTES, "la grosse pile depasse la borne : " + bigSize);
        assertTrue(PatternStacks.encodable(small, OPS));
        assertFalse(PatternStacks.encodable(big, OPS), "une pile plus grosse que la borne est refusee, quoi qu'elle contienne");
        // juste au bord : la borne elle-meme passe, un octet de plus non
        int overhead = smallSize - 100;
        assertTrue(PatternStacks.encodable(withData(PatternStacks.MAX_BYTES - overhead), OPS), "pile de la taille exacte de la borne");
        assertFalse(PatternStacks.encodable(withData(PatternStacks.MAX_BYTES - overhead + 1), OPS), "un octet de plus");
    }

    // -- la lecture des motifs : une pile refusee rend le motif illisible, sans exception ----------------------------------------------

    private static <A> boolean unreadable(com.mojang.serialization.Codec<A> codec, A value) {
        Tag tag = codec.encodeStart(OPS, value).getOrThrow(); // l'ecriture ne refuse jamais : un objet deja la ne disparait pas a la sauvegarde
        DataResult<A> read = codec.parse(OPS, tag);
        return read.result().isEmpty() && read.resultOrPartial(message -> {}).isEmpty();
    }

    private static List<ItemStack> gridWith(ItemStack first) {
        List<ItemStack> cells = new ArrayList<>(STICKS.grid());
        cells.set(0, first);
        return cells;
    }

    @Test
    void aCraftingPatternWithARefusedStackIsUnreadable() {
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(gridWith(fullBox()), new ItemStack(Items.STICK, 4))), "boite pleine en entree");
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(STICKS.grid(), fullBox())), "boite pleine en sortie");
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(gridWith(craftingPatternStack()), new ItemStack(Items.STICK, 4))), "motif dans un motif");
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(STICKS.grid(), withData(5000))), "pile trop grosse");
        assertTrue(unreadable(Pattern.CODEC, new CraftingPattern(gridWith(fullBox()), new ItemStack(Items.STICK, 4))), "meme chose par le codec commun des motifs");
    }

    @Test
    void aCraftingPatternOfAnEmptyShulkerBoxStillLoads() {
        CraftingPattern pattern = new CraftingPattern(gridWith(new ItemStack(Items.SHULKER_BOX)), new ItemStack(Items.SHULKER_BOX));
        Tag tag = CraftingPattern.CODEC.encodeStart(OPS, pattern).getOrThrow();
        assertEquals(pattern, CraftingPattern.CODEC.parse(OPS, tag).getOrThrow());
    }

    @Test
    void aProcessingPatternWithARefusedStackIsUnreadable() {
        CraftingMemory.Contents.Entry planks = e(Items.OAK_PLANKS, 2);
        CraftingMemory.Contents.Entry boxEntry = new CraftingMemory.Contents.Entry(CraftKey.of(fullBox()), 1);
        CraftingMemory.Contents.Entry patternEntry = new CraftingMemory.Contents.Entry(CraftKey.of(processingPatternStack()), 1);
        assertTrue(unreadable(ProcessingPattern.CODEC, proc(List.of(boxEntry), List.of(planks))), "boite pleine en entree");
        assertTrue(unreadable(ProcessingPattern.CODEC, proc(List.of(planks), List.of(boxEntry))), "boite pleine en sortie");
        assertTrue(unreadable(ProcessingPattern.CODEC, proc(List.of(patternEntry), List.of(planks))), "motif encode en entree");
        assertTrue(unreadable(Pattern.CODEC, proc(List.of(planks), List.of(patternEntry))), "motif encode en sortie, par le codec commun");
    }

    @Test
    void aProcessingPatternOfAnEmptyShulkerBoxStillLoads() {
        ProcessingPattern pattern = proc(List.of(new CraftingMemory.Contents.Entry(CraftKey.of(new ItemStack(Items.SHULKER_BOX)), 1)),
                List.of(e(Items.OAK_PLANKS, 2)));
        Tag tag = ProcessingPattern.CODEC.encodeStart(OPS, pattern).getOrThrow();
        assertEquals(pattern, ProcessingPattern.CODEC.parse(OPS, tag).getOrThrow());
    }

    // -- un filtre de tuyau est deja en service : , jamais le filtre entier -------------------------------

    @Test
    void aPipeFilterReplacesTheRefusedModelWithTheBareItemOnLoad() {
        PikoFilter filter = new PikoFilter(List.of(new ItemStack(Items.DIRT), fullBox(), new ItemStack(Items.STONE), craftingPatternStack()), true);
        Tag tag = PikoFilter.CODEC.encodeStart(OPS, filter).getOrThrow();
        PikoFilter read = PikoFilter.CODEC.parse(OPS, tag).getOrThrow();
        assertTrue(read.blacklist(), "le reglage de la liste noire est garde");
        assertTrue(read.get(0).is(Items.DIRT) && read.get(2).is(Items.STONE), "les autres modeles restent a leur place");
        assertTrue(read.get(1).is(Items.SHULKER_BOX) && read.get(1).getComponentsPatch().isEmpty(), "la boite pleine devient la boite nue : " + read.get(1));
        assertTrue(read.get(3).is(PikoItems.CRAFTING_PATTERN.get()) && read.get(3).getComponentsPatch().isEmpty(), "le motif grave devient l'objet motif nu : " + read.get(3));
        assertEquals(1, read.get(1).getCount(), "un seul exemplaire, comme un modele");
        assertEquals(4, read.count(), "aucun modele ne tombe : la case ne se vide pas");
        // le filtre ne compare que l'objet : il se comporte exactement comme avant
        for (ItemStack probe : List.of(fullBox(), new ItemStack(Items.SHULKER_BOX), new ItemStack(Items.DIRT), new ItemStack(Items.STONE), new ItemStack(Items.DIAMOND),
                craftingPatternStack(), processingPatternStack())) {
            assertEquals(filter.allows(probe), read.allows(probe), "meme verdict qu'avant pour " + probe);
        }
    }

    @Test
    void anOrdinaryPipeFilterLoadsAsBefore() {
        PikoFilter filter = PikoFilter.EMPTY.with(0, new ItemStack(Items.DIAMOND)).with(4, new ItemStack(Items.SHULKER_BOX));
        Tag tag = PikoFilter.CODEC.encodeStart(OPS, filter).getOrThrow();
        assertEquals(filter, PikoFilter.CODEC.parse(OPS, tag).getOrThrow());
    }

    // -- les liquides : un FluidStack porte, lui aussi, n'importe quel composant ------------------------------------------------------

    private static FluidStack water() {
        return new FluidStack(Fluids.WATER, 1000);
    }

    private static FluidStack fluidWithContents() {
        FluidStack fluid = water();
        fluid.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 3))));
        return fluid;
    }

    private static FluidStack heavyFluid(int chars) {
        CompoundTag data = new CompoundTag();
        data.putString("note", "x".repeat(chars));
        FluidStack fluid = water();
        fluid.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return fluid;
    }

    @Test
    void ordinaryFluidsAreEncodable() {
        assertTrue(PatternStacks.encodable(FluidStack.EMPTY, OPS), "rien a copier");
        assertTrue(PatternStacks.encodable(water(), OPS));
        assertTrue(PatternStacks.encodable(heavyFluid(100), OPS), "quelques octets de donnees passent");
    }

    @Test
    void aFluidThatHoldsContentsOrIsTooBigIsRefused() {
        assertFalse(PatternStacks.encodable(fluidWithContents(), OPS), "un liquide qui porte une boite pleine");
        FluidStack bundle = water();
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.DIRT))));
        assertFalse(PatternStacks.encodable(bundle, OPS));
        FluidStack engraved = water();
        engraved.set(PikoDataComponents.CRAFTING_PATTERN.get(), STICKS);
        assertFalse(PatternStacks.encodable(engraved, OPS), "un motif grave");
        assertTrue(PatternStacks.size(heavyFluid(5000), OPS) > PatternStacks.MAX_BYTES, "la mesure est celle du codec du liquide");
        assertFalse(PatternStacks.encodable(heavyFluid(5000), OPS), "plus gros que la borne");
        int overhead = PatternStacks.size(heavyFluid(100), OPS) - 100;
        assertTrue(PatternStacks.encodable(heavyFluid(PatternStacks.MAX_BYTES - overhead), OPS), "la taille exacte de la borne");
        assertFalse(PatternStacks.encodable(heavyFluid(PatternStacks.MAX_BYTES - overhead + 1), OPS), "un octet de plus");
    }

    @Test
    void aProcessingPatternWithARefusedFluidIsUnreadable() {
        CraftingMemory.Contents.Entry planks = e(Items.OAK_PLANKS, 2);
        CraftingMemory.Contents.Entry boxed = new CraftingMemory.Contents.Entry(CraftKey.of(fluidWithContents()), 1000);
        CraftingMemory.Contents.Entry heavy = new CraftingMemory.Contents.Entry(CraftKey.of(heavyFluid(5000)), 1000);
        assertTrue(unreadable(ProcessingPattern.CODEC, proc(List.of(planks), List.of(boxed))), "liquide a contenu en sortie");
        assertTrue(unreadable(ProcessingPattern.CODEC, proc(List.of(boxed), List.of(planks))), "liquide a contenu en entree");
        assertTrue(unreadable(Pattern.CODEC, proc(List.of(planks), List.of(heavy))), "liquide trop gros, par le codec commun");
        ProcessingPattern ordinary = proc(List.of(planks), List.of(e(Fluids.WATER, 1000)));
        Tag tag = ProcessingPattern.CODEC.encodeStart(OPS, ordinary).getOrThrow();
        assertEquals(ordinary, ProcessingPattern.CODEC.parse(OPS, tag).getOrThrow(), "un motif a liquide ordinaire se relit");
    }

    // -- la lecture a une marge : une mise a jour qui grossit un encodage de quelques octets ne tue pas un motif legitime ---------------

    @Test
    void readingAdmitsTwiceTheWriteBoundButStillRefusesContents() {
        assertEquals(2 * PatternStacks.MAX_BYTES, PatternStacks.MAX_READ_BYTES);
        ItemStack between = withData(3000); // entre la borne d'ecriture (2 Kio) et celle de lecture (4 Kio)
        assertTrue(PatternStacks.size(between, OPS) > PatternStacks.MAX_BYTES && PatternStacks.size(between, OPS) <= PatternStacks.MAX_READ_BYTES,
                "la pile d'essai est entre les deux bornes : " + PatternStacks.size(between, OPS));
        assertFalse(PatternStacks.encodable(between, OPS), "l'ecriture la refuse");
        CraftingPattern crafting = new CraftingPattern(gridWith(between), new ItemStack(Items.STICK, 4));
        Tag tag = CraftingPattern.CODEC.encodeStart(OPS, crafting).getOrThrow();
        assertEquals(crafting, CraftingPattern.CODEC.parse(OPS, tag).getOrThrow(), "la lecture l'admet : le motif grave avant une mise a jour reste lisible");
        ProcessingPattern processing = proc(List.of(new CraftingMemory.Contents.Entry(CraftKey.of(between), 1)), List.of(e(Items.OAK_PLANKS, 2)));
        assertEquals(processing, ProcessingPattern.CODEC.parse(OPS, ProcessingPattern.CODEC.encodeStart(OPS, processing).getOrThrow()).getOrThrow());
        FluidStack fluid = heavyFluid(3000);
        assertFalse(PatternStacks.encodable(fluid, OPS));
        ProcessingPattern withFluid = proc(List.of(e(Items.OAK_PLANKS, 2)), List.of(new CraftingMemory.Contents.Entry(CraftKey.of(fluid), 1000)));
        assertEquals(withFluid, ProcessingPattern.CODEC.parse(OPS, ProcessingPattern.CODEC.encodeStart(OPS, withFluid).getOrThrow()).getOrThrow(), "meme marge pour un liquide");

        // au-dela de la borne de lecture, ou avec un contenu, ou un motif grave : illisible, comme avant
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(gridWith(withData(2 * PatternStacks.MAX_READ_BYTES)), new ItemStack(Items.STICK, 4))));
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(gridWith(fullBox()), new ItemStack(Items.STICK, 4))));
        assertTrue(unreadable(CraftingPattern.CODEC, new CraftingPattern(gridWith(craftingPatternStack()), new ItemStack(Items.STICK, 4))));
    }

    @Test
    void aPipeFilterKeepsAModelBetweenTheTwoBoundsOnLoad() {
        ItemStack between = withData(3000);
        ItemStack huge = withData(2 * PatternStacks.MAX_READ_BYTES);
        PikoFilter filter = new PikoFilter(List.of(between, huge), false);
        PikoFilter read = PikoFilter.CODEC.parse(OPS, PikoFilter.CODEC.encodeStart(OPS, filter).getOrThrow()).getOrThrow();
        assertTrue(ItemStack.matches(read.get(0), between), "entre les deux bornes : garde tel quel");
        assertTrue(read.get(1).is(Items.PAPER) && read.get(1).getComponentsPatch().isEmpty(), "au-dela : l'objet nu");
    }
}
