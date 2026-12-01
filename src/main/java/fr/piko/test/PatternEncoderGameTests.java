package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.fakePlayer;
import static fr.piko.test.AutocraftGameTests.wire;
import static fr.piko.test.AutocraftMachineGameTests.entry;

import fr.piko.Piko;
import fr.piko.network.PatternEncoderAmountPayload;
import fr.piko.network.PatternEncoderFillPayload;
import fr.piko.network.PatternEncoderGhostPayload;
import fr.piko.network.PatternEncoderNetworkPayload;
import fr.piko.network.PatternEncoderSlotPayload;
import fr.piko.network.PatternEncoderSyncPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoRecipeTypes;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.EncoderFill;
import fr.piko.storage.PatternEncoderBlockEntity;
import fr.piko.storage.PatternEncoderBlockEntity.Mode;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.PatternEncoderMenu.SlotAction;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Encodeur v2 : onglet traitement, substitution, quantites a la molette. Le joueur est un joueur factice (jamais
 * {@code makeMockServerPlayerInLevel}, qui fait planter le serveur de test quand Create est charge) avec le menu de l'encodeur
 * dans {@code containerMenu}, a portee de l'encodeur : les memes gardes que le paquet reel.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PatternEncoderGameTests {
    private static final BlockPos ENCODER = new BlockPos(1, 1, 1);

    /** Un encodeur pose, le joueur a cote et son menu ouvert. */
    private record Bench(PatternEncoderBlockEntity encoder, ServerPlayer player, PatternEncoderMenu menu) {}

    private static Bench bench(GameTestHelper helper, String name) {
        return benchAt(helper, ENCODER, name);
    }

    private static Bench benchAt(GameTestHelper helper, BlockPos pos, String name) {
        helper.setBlock(pos, PikoBlocks.PATTERN_ENCODER.get());
        PatternEncoderBlockEntity encoder = helper.getBlockEntity(pos);
        ServerPlayer player = fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        PatternEncoderMenu menu = new PatternEncoderMenu(7, player.getInventory(), helper.absolutePos(pos));
        player.containerMenu = menu;
        return new Bench(encoder, player, menu);
    }

    /** Ce que le client envoie : l'action sur une case, par le meme chemin que le paquet (toutes les gardes). */
    private static void act(Bench bench, int slot, SlotAction action) {
        PatternEncoderSlotPayload.apply(bench.player(), new PatternEncoderSlotPayload(bench.menu().containerId, slot, action.ordinal()));
    }

    private static void repeat(Bench bench, int times, int slot, SlotAction action) {
        for (int i = 0; i < times; i++) {
            act(bench, slot, action);
        }
    }

    private static boolean button(Bench bench, int id) {
        return bench.menu().clickMenuButton(bench.player(), id);
    }

    private static void carry(Bench bench, ItemStack stack) {
        bench.menu().setCarried(stack);
    }

    private static CraftingMemory.Contents.Entry water(long millibuckets) {
        return entry(Fluids.WATER, millibuckets);
    }

    private static CraftingMemory.Contents.Entry cell(PatternEncoderBlockEntity encoder, int slot) {
        return slot < 9 ? encoder.processingInputs().get(slot).orElse(null) : encoder.processingOutputs().get(slot - 9).orElse(null);
    }

    /** Planches en case 0 et 3 : 4 batons. */
    private static void sticksGrid(PatternEncoderBlockEntity encoder) {
        encoder.grid().set(0, new ItemStack(Items.OAK_PLANKS));
        encoder.grid().set(3, new ItemStack(Items.OAK_PLANKS));
    }

    /** Le motif de 4 batons, tel que l'encodeur le grave. */
    private static ItemStack sticksPattern(GameTestHelper helper) {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 0 || i == 3 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
        }
        CraftingPattern pattern = PatternEncoderBlockEntity.preview(helper.getLevel(), grid);
        helper.assertTrue(pattern != null, "la grille correspond a une recette");
        ItemStack stack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
        stack.set(PikoDataComponents.CRAFTING_PATTERN.get(), pattern);
        return stack;
    }

    /** Deux minerais et un seau d'eau donnent deux fers bruts : l'encodage de bout en bout, par les gestes du joueur, sans rien lui prendre. */
    @GameTest(template = "empty")
    public static void processingEncodeMakesAProcessingPattern(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_traitement");
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 3));
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING) && b.encoder().mode() == Mode.PROCESSING, "onglet traitement");

        ItemStack ore = new ItemStack(Items.IRON_ORE, 2);
        carry(b, ore);
        act(b, 0, SlotAction.LEFT);
        helper.assertTrue(entry(Items.IRON_ORE, 2).equals(cell(b.encoder(), 0)), "clic gauche : 2 minerais : " + cell(b.encoder(), 0));

        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        carry(b, bucket);
        act(b, 1, SlotAction.RIGHT);
        helper.assertTrue(water(1000).equals(cell(b.encoder(), 1)), "clic droit avec un seau : 1 000 mB d'eau : " + cell(b.encoder(), 1));
        act(b, 1, SlotAction.WHEEL_DOWN);
        helper.assertTrue(water(900).equals(cell(b.encoder(), 1)), "molette vers le bas : -100 mB : " + cell(b.encoder(), 1));
        helper.assertTrue(b.menu().getCarried() == bucket && bucket.is(Items.WATER_BUCKET) && bucket.getCount() == 1, "le seau n'a pas bouge : " + bucket);

        ItemStack iron = new ItemStack(Items.RAW_IRON, 2);
        carry(b, iron);
        act(b, 9, SlotAction.LEFT);
        helper.assertTrue(entry(Items.RAW_IRON, 2).equals(cell(b.encoder(), 9)), "la sortie principale : 2 fers bruts : " + cell(b.encoder(), 9));
        helper.assertTrue(b.menu().getCarried() == iron && iron.getCount() == 2, "les fers bruts en main n'ont pas bouge");
        helper.assertTrue(ore.getCount() == 2 && ore.is(Items.IRON_ORE), "les minerais en main n'ont pas bouge");

        helper.assertTrue(button(b, PatternEncoderMenu.ENCODE), "le motif est grave");
        ItemStack out = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT);
        ProcessingPattern pattern = out.get(PikoDataComponents.PROCESSING_PATTERN.get());
        helper.assertTrue(out.is(PikoItems.PROCESSING_PATTERN.get()) && pattern != null, "la sortie est un motif de traitement : " + out);
        helper.assertTrue(pattern.equals(new ProcessingPattern(List.of(entry(Items.IRON_ORE, 2), water(900)), List.of(entry(Items.RAW_IRON, 2)))),
                "le motif : " + pattern);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 2, "un motif vierge consomme : 2 restent");
        helper.succeed();
    }

    /** La molette ne sort jamais de [1, maximum] : un objet jusqu'a 64 piles, un liquide jusqu'a 64 000 mB. */
    @GameTest(template = "empty")
    public static void wheelClampsToBounds(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_molette");
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");
        // une case vide n'a rien a changer
        act(b, 5, SlotAction.WHEEL_UP_FAST);
        helper.assertTrue(cell(b.encoder(), 5) == null, "molette sur une case vide : rien");

        carry(b, new ItemStack(Items.STICK));
        act(b, 0, SlotAction.RIGHT);
        helper.assertTrue(entry(Items.STICK, 1).equals(cell(b.encoder(), 0)), "clic droit avec un objet : x1 : " + cell(b.encoder(), 0));
        act(b, 0, SlotAction.WHEEL_DOWN);
        helper.assertTrue(entry(Items.STICK, 1).equals(cell(b.encoder(), 0)), "a 1, la molette vers le bas reste a 1 : " + cell(b.encoder(), 0));
        act(b, 0, SlotAction.WHEEL_UP);
        act(b, 0, SlotAction.WHEEL_UP);
        helper.assertTrue(entry(Items.STICK, 3).equals(cell(b.encoder(), 0)), "+1 par cran : " + cell(b.encoder(), 0));
        act(b, 0, SlotAction.WHEEL_UP_FAST);
        helper.assertTrue(entry(Items.STICK, 19).equals(cell(b.encoder(), 0)), "+16 avec Maj : " + cell(b.encoder(), 0));
        act(b, 0, SlotAction.WHEEL_DOWN_FAST);
        act(b, 0, SlotAction.WHEEL_DOWN_FAST);
        helper.assertTrue(entry(Items.STICK, 1).equals(cell(b.encoder(), 0)), "-16 avec Maj, jamais sous 1 : " + cell(b.encoder(), 0));

        carry(b, new ItemStack(Items.ENDER_PEARL));
        act(b, 1, SlotAction.LEFT);
        repeat(b, 300, 1, SlotAction.WHEEL_UP_FAST);
        helper.assertTrue(entry(Items.ENDER_PEARL, 1024).equals(cell(b.encoder(), 1)), "perles : 64 piles de 16 au plus : " + cell(b.encoder(), 1));

        carry(b, new ItemStack(Items.WATER_BUCKET));
        act(b, 2, SlotAction.RIGHT);
        act(b, 2, SlotAction.WHEEL_UP);
        helper.assertTrue(water(1100).equals(cell(b.encoder(), 2)), "+100 mB par cran : " + cell(b.encoder(), 2));
        repeat(b, 100, 2, SlotAction.WHEEL_UP_FAST);
        helper.assertTrue(water(64_000).equals(cell(b.encoder(), 2)), "eau : 64 000 mB au plus : " + cell(b.encoder(), 2));
        act(b, 2, SlotAction.WHEEL_DOWN_FAST);
        helper.assertTrue(water(63_000).equals(cell(b.encoder(), 2)), "-1 000 mB avec Maj : " + cell(b.encoder(), 2));
        repeat(b, 80, 2, SlotAction.WHEEL_DOWN_FAST);
        helper.assertTrue(water(1).equals(cell(b.encoder(), 2)), "jamais sous 1 mB : " + cell(b.encoder(), 2));
        helper.succeed();
    }

    /** Encoder par-dessus un motif grave le remplace sans prendre de vierge ; une entree invalide ne touche a rien. */
    @GameTest(template = "empty")
    public static void encodeOverEncodedPatternKeepsBlanks(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_par_dessus");
        ItemStack sticks = sticksPattern(helper);
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.OUTPUT, sticks.copy());
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");

        // une entree et aucune sortie : refus, le motif d'etabli reste tel quel et rien ne devient vierge
        b.encoder().setProcessing(0, entry(Items.IRON_ORE, 1));
        helper.assertFalse(b.encoder().encode(), "sans sortie : refus");
        ItemStack kept = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT);
        helper.assertTrue(ItemStack.isSameItemSameComponents(kept, sticks), "le motif d'etabli est intact : " + kept);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).isEmpty(), "aucun vierge n'apparait");
        helper.assertFalse(kept.is(PikoItems.BLANK_PATTERN.get()), "le motif ne redevient jamais vierge");

        // une sortie de plus : l'encodage valide remplace le motif d'etabli, sans vierge (il n'y en a pas)
        b.encoder().setProcessing(9, entry(Items.RAW_IRON, 2));
        helper.assertTrue(b.encoder().encode(), "valide : le motif est remplace");
        ItemStack replaced = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT);
        ProcessingPattern pattern = replaced.get(PikoDataComponents.PROCESSING_PATTERN.get());
        helper.assertTrue(replaced.is(PikoItems.PROCESSING_PATTERN.get()) && pattern != null
                && pattern.equals(new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of(entry(Items.RAW_IRON, 2)))), "motif de traitement : " + replaced);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).isEmpty(), "0 vierge consomme");
        helper.assertFalse(b.encoder().encode(), "le meme motif deja grave : rien a faire");

        // avec des vierges : ils ne servent pas non plus, et un motif de traitement se remplace par un autre
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 2));
        b.encoder().setProcessing(9, entry(Items.RAW_IRON, 3));
        helper.assertTrue(b.encoder().encode(), "un autre motif remplace le premier");
        ProcessingPattern again = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).get(PikoDataComponents.PROCESSING_PATTERN.get());
        helper.assertTrue(again != null && again.outputEntries().equals(List.of(entry(Items.RAW_IRON, 3))), "3 fers bruts : " + again);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 2, "les 2 vierges sont toujours la");

        // sortie vide et pas de vierge : refus
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.OUTPUT, ItemStack.EMPTY);
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.BLANK, ItemStack.EMPTY);
        helper.assertFalse(b.encoder().encode(), "sortie vide, pas de vierge : refus");
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).isEmpty(), "rien n'est ecrit");
        helper.succeed();
    }

    /** Les sorties tournent d'un cran sans trou ; les onglets, la grille et les vraies cases ne s'effacent jamais l'un l'autre. */
    @GameTest(template = "empty")
    public static void cycleOutputsAndTabsKeepContents(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_onglets");
        PatternEncoderBlockEntity encoder = b.encoder();
        encoder.setProcessing(9, entry(Items.COAL, 1));
        encoder.setProcessing(11, entry(Items.IRON_INGOT, 2));
        helper.assertFalse(button(b, PatternEncoderMenu.CYCLE_OUTPUTS), "dans l'onglet etabli, tourner les sorties ne fait rien");
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");
        helper.assertTrue(button(b, PatternEncoderMenu.CYCLE_OUTPUTS), "les sorties tournent");
        helper.assertTrue(encoder.processingOutputs().equals(List.of(Optional.of(entry(Items.IRON_INGOT, 2)), Optional.of(entry(Items.COAL, 1)), Optional.empty())),
                "[A, -, B] devient [B, A, -] : " + encoder.processingOutputs());
        button(b, PatternEncoderMenu.CYCLE_OUTPUTS);
        helper.assertTrue(encoder.processingOutputs().equals(List.of(Optional.of(entry(Items.COAL, 1)), Optional.of(entry(Items.IRON_INGOT, 2)), Optional.empty())),
                "un second cran ramene A en tete : " + encoder.processingOutputs());
        encoder.setProcessing(11, entry(Items.GOLD_INGOT, 3));
        button(b, PatternEncoderMenu.CYCLE_OUTPUTS);
        helper.assertTrue(encoder.processingOutputs().equals(List.of(Optional.of(entry(Items.IRON_INGOT, 2)), Optional.of(entry(Items.GOLD_INGOT, 3)),
                Optional.of(entry(Items.COAL, 1)))), "trois sorties : [A, B, C] devient [B, C, A] : " + encoder.processingOutputs());

        // l'onglet etabli et les vraies cases survivent aux allers-retours
        encoder.grid().set(4, new ItemStack(Items.OAK_LOG));
        encoder.grid().set(0, new ItemStack(Items.STICK));
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 5));
        ItemStack held = sticksPattern(helper);
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.OUTPUT, held.copy());
        List<Optional<CraftingMemory.Contents.Entry>> outputs = encoder.processingOutputs();
        // dans l'onglet traitement, la grille d'etabli est inactive, et un clic force dessus ne la change pas ; les vraies cases restent actives
        for (int i = 0; i < 9; i++) {
            helper.assertFalse(b.menu().slots.get(i).isActive(), "la case de grille " + i + " est inactive en traitement");
        }
        helper.assertTrue(b.menu().slots.get(9).isActive() && b.menu().slots.get(10).isActive(), "le motif vierge et la sortie restent actifs");
        carry(b, new ItemStack(Items.DIAMOND));
        b.menu().clicked(1, 0, ClickType.PICKUP, b.player());
        helper.assertTrue(encoder.grid().get(1).isEmpty(), "un clic force sur la grille inactive ne fait rien");
        carry(b, ItemStack.EMPTY);
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_CRAFTING) && encoder.mode() == Mode.CRAFTING, "retour a l'etabli");
        helper.assertTrue(IntStream.range(0, 9).allMatch(i -> b.menu().slots.get(i).isActive()), "la grille est de nouveau active");
        helper.assertTrue(encoder.grid().get(4).is(Items.OAK_LOG) && encoder.grid().get(0).is(Items.STICK), "la grille est intacte");
        helper.assertTrue(encoder.processingOutputs().equals(outputs), "les sorties de traitement sont intactes");
        helper.assertFalse(button(b, PatternEncoderMenu.MODE_CRAFTING), "deja dans cet onglet : rien ne change");
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "retour au traitement");
        helper.assertTrue(encoder.grid().get(4).is(Items.OAK_LOG) && encoder.processingOutputs().equals(outputs), "tout est intact apres l'aller-retour");
        helper.assertTrue(encoder.items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 5
                && ItemStack.isSameItemSameComponents(encoder.items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT), held), "les vraies cases sont intactes");

        // Vider ne vide que l'onglet courant, jamais les vraies cases
        helper.assertTrue(button(b, PatternEncoderMenu.CLEAR), "vider l'onglet traitement");
        helper.assertTrue(encoder.processingInputs().stream().allMatch(Optional::isEmpty) && encoder.processingOutputs().stream().allMatch(Optional::isEmpty),
                "les cases de traitement sont vides");
        helper.assertTrue(encoder.grid().get(4).is(Items.OAK_LOG), "la grille d'etabli n'est pas touchee");
        helper.assertFalse(button(b, PatternEncoderMenu.CLEAR), "deja vide : rien ne change");
        button(b, PatternEncoderMenu.MODE_CRAFTING);
        helper.assertTrue(button(b, PatternEncoderMenu.CLEAR), "vider l'onglet etabli");
        helper.assertTrue(encoder.grid().stream().allMatch(ItemStack::isEmpty), "la grille est vide");
        helper.assertTrue(encoder.items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 5
                && ItemStack.isSameItemSameComponents(encoder.items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT), held), "les vraies cases restent");
        helper.succeed();
    }

    /** La case Substituer est lue a l'encodage : le motif d'etabli grave la porte. */
    @GameTest(template = "empty")
    public static void substituteFlagIsEncoded(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_substitue");
        sticksGrid(b.encoder());
        b.encoder().items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 3));
        helper.assertFalse(b.encoder().substitutes(), "par defaut, pas de substitution");
        helper.assertTrue(button(b, PatternEncoderMenu.TOGGLE_SUBSTITUTE) && b.encoder().substitutes(), "la case est cochee");
        helper.assertTrue(button(b, PatternEncoderMenu.ENCODE), "le motif est grave");
        CraftingPattern pattern = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).get(PikoDataComponents.CRAFTING_PATTERN.get());
        helper.assertTrue(pattern != null && pattern.substitutes() && pattern.result().is(Items.STICK) && pattern.result().getCount() == 4,
                "4 batons qui substituent : " + pattern);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 2, "un vierge consomme");

        // decochee, un nouvel encodage remplace le motif : sans substitution, et sans consommer de vierge
        helper.assertTrue(button(b, PatternEncoderMenu.TOGGLE_SUBSTITUTE) && !b.encoder().substitutes(), "la case est decochee");
        helper.assertTrue(button(b, PatternEncoderMenu.ENCODE), "le motif est regrave");
        CraftingPattern plain = b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).get(PikoDataComponents.CRAFTING_PATTERN.get());
        helper.assertTrue(plain != null && !plain.substitutes(), "sans substitution : " + plain);
        helper.assertTrue(b.encoder().items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 2, "le remplacement ne prend pas de vierge");

        // le reglage est celui de l'onglet etabli : il ne bouge pas depuis l'onglet traitement
        button(b, PatternEncoderMenu.MODE_PROCESSING);
        helper.assertFalse(button(b, PatternEncoderMenu.TOGGLE_SUBSTITUTE), "dans l'onglet traitement, Substituer ne fait rien");
        helper.assertFalse(b.encoder().substitutes(), "toujours decoche");
        helper.succeed();
    }

    /** Un encodeur sauve avant la phase 2 (« items » et « grid » seuls) se lit comme l'onglet etabli, grille et vierges intacts. */
    @GameTest(template = "empty")
    public static void oldEncoderLoadsAsCraftingTab(GameTestHelper helper) {
        helper.setBlock(ENCODER, PikoBlocks.PATTERN_ENCODER.get());
        PatternEncoderBlockEntity encoder = helper.getBlockEntity(ENCODER);
        var registries = helper.getLevel().registryAccess();
        encoder.grid().set(4, new ItemStack(Items.OAK_LOG));
        encoder.grid().set(1, new ItemStack(Items.STICK));
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 5));
        CompoundTag saved = encoder.saveWithoutMetadata(registries);
        helper.assertTrue(saved.contains("items") && saved.contains("grid"), "les cles de la phase 1 sont toujours ecrites : " + saved);
        CompoundTag old = new CompoundTag();
        old.put("items", saved.get("items"));
        old.put("grid", saved.get("grid"));

        // un encodeur deja en traitement, avec un reglage et des cases : la lecture d'un ancien tag remet tout a l'etabli
        encoder.setMode(Mode.PROCESSING);
        encoder.toggleSubstitutes();
        encoder.setProcessing(0, entry(Items.IRON_ORE, 4));
        encoder.setProcessing(9, water(500));
        encoder.grid().set(4, ItemStack.EMPTY);
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.BLANK, ItemStack.EMPTY);
        encoder.loadWithComponents(old, registries);

        helper.assertTrue(encoder.mode() == Mode.CRAFTING, "onglet etabli : " + encoder.mode());
        helper.assertFalse(encoder.substitutes(), "pas de substitution");
        helper.assertTrue(encoder.processingInputs().stream().allMatch(Optional::isEmpty) && encoder.processingOutputs().stream().allMatch(Optional::isEmpty),
                "cases de traitement vides : " + encoder.processingInputs() + " " + encoder.processingOutputs());
        helper.assertTrue(encoder.grid().get(4).is(Items.OAK_LOG) && encoder.grid().get(1).is(Items.STICK) && encoder.grid().get(0).isEmpty(), "grille intacte");
        helper.assertTrue(encoder.items().getStackInSlot(PatternEncoderBlockEntity.BLANK).is(PikoItems.BLANK_PATTERN.get())
                && encoder.items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 5, "motifs vierges intacts");

        // et la forme nouvelle se relit a l'identique, liquide compris, avec une case illisible ou hors borne ignoree
        encoder.setMode(Mode.PROCESSING);
        encoder.toggleSubstitutes();
        encoder.setProcessing(2, entry(Items.IRON_ORE, 4));
        encoder.setProcessing(4, water(500));
        encoder.setProcessing(10, entry(Items.RAW_IRON, 2));
        CompoundTag current = encoder.saveWithoutMetadata(registries);
        helper.assertTrue("processing".equals(current.getString("mode")) && current.getBoolean("substitutes")
                && current.getList("processing_inputs", 10).size() == 2 && current.getList("processing_outputs", 10).size() == 1, "forme ecrite : " + current);
        var inputsList = current.getList("processing_inputs", 10);
        CompoundTag stray = inputsList.getCompound(0).copy();
        stray.putInt("slot", 99);
        inputsList.add(stray);
        CompoundTag broken = inputsList.getCompound(0).copy();
        broken.put("key", new CompoundTag());
        broken.putInt("slot", 7);
        inputsList.add(broken);
        encoder.setMode(Mode.CRAFTING);
        encoder.toggleSubstitutes();
        encoder.setProcessing(2, null);
        encoder.loadWithComponents(current, registries);
        helper.assertTrue(encoder.mode() == Mode.PROCESSING && encoder.substitutes(), "reglages relus");
        helper.assertTrue(entry(Items.IRON_ORE, 4).equals(cell(encoder, 2)) && water(500).equals(cell(encoder, 4)) && entry(Items.RAW_IRON, 2).equals(cell(encoder, 10)),
                "cases relues : " + encoder.processingInputs() + " " + encoder.processingOutputs());
        helper.assertTrue(cell(encoder, 7) == null && encoder.processingInputs().stream().filter(Optional::isPresent).count() == 2, "les cases hors borne ou illisibles sont ignorees");
        helper.succeed();
    }

    /** Un paquet forge ne change rien : autre menu, autre identifiant, case hors borne, action inconnue, joueur trop loin. */
    @GameTest(template = "empty")
    public static void slotPayloadIgnoresForeignMenu(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_paquet_forge");
        PatternEncoderBlockEntity encoder = b.encoder();
        carry(b, new ItemStack(Items.STICK, 5));
        int revision = encoder.revision();
        int id = b.menu().containerId;
        int left = SlotAction.LEFT.ordinal();

        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(id + 1, 0, left));
        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(-1, 0, left));
        for (int slot : new int[] {-1, 12, 13, 1000, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(id, slot, left));
        }
        for (int action : new int[] {99, -1, SlotAction.values().length, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(id, 0, action));
        }
        // le joueur a un autre menu ouvert (son inventaire) : l'identifiant du menu de l'encodeur n'y mene pas
        b.player().containerMenu = b.player().inventoryMenu;
        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(id, 0, left));
        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(b.player().inventoryMenu.containerId, 0, left));
        b.player().containerMenu = b.menu();
        // trop loin pour garder l'encodeur ouvert
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 30.5));
        b.player().moveTo(far.x, far.y, far.z);
        helper.assertFalse(b.menu().stillValid(b.player()), "le joueur est trop loin");
        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(id, 0, left));
        helper.assertTrue(encoder.revision() == revision, "aucun changement : la revision est la meme (" + revision + " -> " + encoder.revision() + ")");
        helper.assertTrue(encoder.processingInputs().stream().allMatch(Optional::isEmpty) && encoder.processingOutputs().stream().allMatch(Optional::isEmpty),
                "toutes les cases sont vides");
        helper.assertTrue(b.menu().getCarried().getCount() == 5, "la main n'a pas bouge");

        // le meme paquet, valide, passe : le test ci-dessus ne depend donc pas d'un paquet toujours ignore
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        b.player().moveTo(near.x, near.y, near.z);
        PatternEncoderSlotPayload.apply(b.player(), new PatternEncoderSlotPayload(id, 0, left));
        helper.assertTrue(entry(Items.STICK, 5).equals(cell(encoder, 0)) && encoder.revision() > revision, "un paquet valide agit : " + cell(encoder, 0));
        helper.succeed();
    }

    /** Les paquets de l'encodeur se relisent a l'identique, et une liste plus longue que 9 entrees ou 3 sorties est refusee au decodage. */
    @GameTest(template = "empty")
    public static void encoderPayloadsSurviveAndAreBounded(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_fil");
        b.encoder().setMode(Mode.PROCESSING);
        b.encoder().toggleSubstitutes();
        b.encoder().setProcessing(0, entry(Items.IRON_ORE, 2));
        b.encoder().setProcessing(8, water(900));
        b.encoder().setProcessing(9, entry(Items.RAW_IRON, 2));
        PatternEncoderSyncPayload sync = PatternEncoderSyncPayload.of(b.menu().containerId, b.encoder());
        helper.assertTrue(sync.inputs().size() == 9 && sync.outputs().size() == 3 && sync.mode() == Mode.PROCESSING.ordinal() && sync.substitutes(),
                "le paquet porte 9 entrees, 3 sorties, le mode et la substitution : " + sync);
        PatternEncoderSyncPayload read = wire(helper, PatternEncoderSyncPayload.STREAM_CODEC, sync);
        helper.assertTrue(read.equals(sync), "le paquet de synchronisation se relit a l'identique : " + read);
        PatternEncoderSlotPayload slot = new PatternEncoderSlotPayload(3, 11, SlotAction.WHEEL_DOWN_FAST.ordinal());
        helper.assertTrue(wire(helper, PatternEncoderSlotPayload.STREAM_CODEC, slot).equals(slot), "le paquet de case se relit a l'identique");

        for (int[] sizes : new int[][] {{10, 0}, {0, 4}}) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                var unbounded = ByteBufCodecs.optional(CraftingMemory.Contents.Entry.STREAM_CODEC).apply(ByteBufCodecs.list());
                buf.writeVarInt(1);
                buf.writeVarInt(0);
                buf.writeBoolean(false);
                buf.writeBoolean(true);
                unbounded.encode(buf, java.util.Collections.nCopies(sizes[0], Optional.of(entry(Items.STICK, 1))));
                unbounded.encode(buf, java.util.Collections.nCopies(sizes[1], Optional.of(entry(Items.STICK, 1))));
                boolean refused = false;
                try {
                    PatternEncoderSyncPayload.STREAM_CODEC.decode(buf);
                } catch (DecoderException e) {
                    refused = true;
                }
                helper.assertTrue(refused, "une liste de " + sizes[0] + " entrees et " + sizes[1] + " sorties est refusee au decodage");
            } finally {
                buf.release();
            }
        }
        helper.succeed();
    }

    private static void amount(Bench bench, int slot, long amount) {
        PatternEncoderAmountPayload.apply(bench.player(), new PatternEncoderAmountPayload(bench.menu().containerId, slot, amount));
    }

    /** La saisie exacte pose la quantite demandee (250 mB d'eau, 37 minerais) sans toucher au seau ni aux objets portes. */
    @GameTest(template = "empty")
    public static void amountPayloadSetsExactAmount(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_saisie");
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        carry(b, bucket);
        act(b, 1, SlotAction.RIGHT);
        ItemStack ore = new ItemStack(Items.IRON_ORE, 2);
        carry(b, ore);
        act(b, 0, SlotAction.LEFT);
        helper.assertTrue(water(1000).equals(cell(b.encoder(), 1)) && entry(Items.IRON_ORE, 2).equals(cell(b.encoder(), 0)), "depart : 1 000 mB et 2 minerais");

        carry(b, bucket);
        int revision = b.encoder().revision();
        amount(b, 1, 250);
        helper.assertTrue(water(250).equals(cell(b.encoder(), 1)), "l'eau passe a 250 mB : " + cell(b.encoder(), 1));
        amount(b, 0, 37);
        helper.assertTrue(entry(Items.IRON_ORE, 37).equals(cell(b.encoder(), 0)), "le minerai passe a 37 : " + cell(b.encoder(), 0));
        helper.assertTrue(b.encoder().revision() > revision, "la revision avance : le client est prevenu");
        helper.assertTrue(b.menu().getCarried() == bucket && bucket.is(Items.WATER_BUCKET) && bucket.getCount() == 1, "le seau n'a pas bouge : " + bucket);
        helper.assertTrue(ore.is(Items.IRON_ORE) && ore.getCount() == 2, "les minerais portes avant n'ont pas bouge : " + ore);
        // sur une sortie aussi, et la quantite exacte vaut pour un liquide en mB
        carry(b, new ItemStack(Items.RAW_IRON, 3));
        act(b, 9, SlotAction.LEFT);
        amount(b, 9, 12);
        helper.assertTrue(entry(Items.RAW_IRON, 12).equals(cell(b.encoder(), 9)), "la sortie principale passe a 12 : " + cell(b.encoder(), 9));
        PatternEncoderAmountPayload forged = new PatternEncoderAmountPayload(3, 11, Long.MAX_VALUE);
        helper.assertTrue(wire(helper, PatternEncoderAmountPayload.STREAM_CODEC, forged).equals(forged), "le paquet se relit a l'identique, meme au maximum");
        helper.succeed();
    }

    /** Une quantite demesuree est ramenee au maximum de la cle, et 0 ou moins vide la case. */
    @GameTest(template = "empty")
    public static void amountPayloadClampsAndClears(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_saisie_bornes");
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");
        carry(b, new ItemStack(Items.ENDER_PEARL));
        act(b, 0, SlotAction.LEFT);
        amount(b, 0, Long.MAX_VALUE);
        helper.assertTrue(entry(Items.ENDER_PEARL, 1024).equals(cell(b.encoder(), 0)), "perles : 1 024 au plus : " + cell(b.encoder(), 0));
        carry(b, new ItemStack(Items.WATER_BUCKET));
        act(b, 1, SlotAction.RIGHT);
        amount(b, 1, 1_000_000_000L);
        helper.assertTrue(water(64_000).equals(cell(b.encoder(), 1)), "eau : 64 000 mB au plus : " + cell(b.encoder(), 1));
        amount(b, 1, 64_001);
        helper.assertTrue(water(64_000).equals(cell(b.encoder(), 1)), "juste au-dessus du maximum : ramenee a 64 000 : " + cell(b.encoder(), 1));
        amount(b, 1, 1);
        helper.assertTrue(water(1).equals(cell(b.encoder(), 1)), "1 mB est une quantite valable : " + cell(b.encoder(), 1));

        amount(b, 0, 0);
        helper.assertTrue(cell(b.encoder(), 0) == null, "0 vide la case");
        amount(b, 1, -5);
        helper.assertTrue(cell(b.encoder(), 1) == null, "-5 vide la case");
        carry(b, new ItemStack(Items.STICK));
        act(b, 2, SlotAction.LEFT);
        amount(b, 2, Long.MIN_VALUE);
        helper.assertTrue(cell(b.encoder(), 2) == null, "le plus petit des longs vide aussi la case");
        helper.succeed();
    }

    /** Une case vide, un autre menu, un autre identifiant, une case hors borne, un spectateur ou un joueur trop loin : rien ne change. */
    @GameTest(template = "empty")
    public static void amountPayloadIgnoresEmptyAndForeign(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_saisie_forgee");
        PatternEncoderBlockEntity encoder = b.encoder();
        int id = b.menu().containerId;
        amount(b, 5, 10);
        helper.assertTrue(cell(encoder, 5) == null && encoder.revision() == 0, "une case vide ne se remplit pas par la saisie : " + cell(encoder, 5));

        carry(b, new ItemStack(Items.STICK, 3));
        act(b, 0, SlotAction.LEFT);
        int revision = encoder.revision();
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(id + 1, 0, 50));
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(-1, 0, 50));
        for (int slot : new int[] {-1, 12, 13, 1000, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(id, slot, 50));
        }
        b.player().containerMenu = b.player().inventoryMenu;
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(id, 0, 50));
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(b.player().inventoryMenu.containerId, 0, 50));
        b.player().containerMenu = b.menu();
        b.player().setGameMode(GameType.SPECTATOR);
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(id, 0, 50));
        b.player().setGameMode(GameType.SURVIVAL);
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 30.5));
        b.player().moveTo(far.x, far.y, far.z);
        helper.assertFalse(b.menu().stillValid(b.player()), "le joueur est trop loin");
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(id, 0, 50));
        helper.assertTrue(entry(Items.STICK, 3).equals(cell(encoder, 0)) && encoder.revision() == revision,
                "rien n'a change : " + cell(encoder, 0) + ", revision " + revision + " -> " + encoder.revision());

        // le meme paquet, valide, passe
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        b.player().moveTo(near.x, near.y, near.z);
        PatternEncoderAmountPayload.apply(b.player(), new PatternEncoderAmountPayload(id, 0, 50));
        helper.assertTrue(entry(Items.STICK, 50).equals(cell(encoder, 0)) && encoder.revision() > revision, "un paquet valide agit : " + cell(encoder, 0));
        helper.succeed();
    }

    private static PatternEncoderFillPayload processingFill(Bench bench, List<CraftingMemory.Contents.Entry> inputs, List<CraftingMemory.Contents.Entry> outputs) {
        return PatternEncoderFillPayload.chosen(bench.menu().containerId, true, List.of(), inputs, outputs);
    }

    private static PatternEncoderFillPayload craftingFill(Bench bench, List<ItemStack> grid) {
        return PatternEncoderFillPayload.chosen(bench.menu().containerId, false, grid, List.of(), List.of());
    }

    private static boolean emptyCells(List<Optional<CraftingMemory.Contents.Entry>> cells, int from) {
        return cells.subList(from, cells.size()).stream().allMatch(Optional::isEmpty);
    }

    /**
     * Un remplissage venu de JEI est ramene aux bornes du motif : une quantite nulle ou negative devient 1, une quantite demesuree le
     * maximum de la cle, une cle vide (air) disparait et les autres se tassent. Il ne touche ni a l'inventaire du joueur, ni a son objet
     * porte, ni aux motifs de l'encodeur, et il remplace toutes les cases fantomes de l'onglet.
     */
    @GameTest(template = "empty")
    public static void fillPayloadIsClamped(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_remplir_borne");
        PatternEncoderBlockEntity encoder = b.encoder();
        ItemStack held = new ItemStack(Items.STICK, 5);
        carry(b, held);
        b.player().getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 4));
        ItemStack engraved = sticksPattern(helper);
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.OUTPUT, engraved.copy());
        sticksGrid(encoder);
        // l'ancien contenu du traitement est remplace en entier : la case 5 se vide, la sortie 11 aussi
        encoder.setProcessing(5, entry(Items.COAL, 2));
        encoder.setProcessing(11, entry(Items.GRAVEL, 7));

        PatternEncoderFillPayload.apply(b.player(), processingFill(b,
                List.of(entry(Items.IRON_ORE, 0), entry(Items.ENDER_PEARL, Long.MAX_VALUE), water(1_000_000_000), entry(Items.AIR, 5)),
                List.of(entry(Items.RAW_IRON, -3))));

        helper.assertTrue(encoder.mode() == Mode.PROCESSING, "le remplissage passe dans l'onglet traitement : " + encoder.mode());
        List<Optional<CraftingMemory.Contents.Entry>> inputs = encoder.processingInputs();
        helper.assertTrue(entry(Items.IRON_ORE, 1).equals(inputs.get(0).orElse(null)), "quantite 0 : ramenee a 1 : " + inputs.get(0));
        helper.assertTrue(entry(Items.ENDER_PEARL, 1024).equals(inputs.get(1).orElse(null)), "perles : 1 024 au plus : " + inputs.get(1));
        helper.assertTrue(water(64_000).equals(inputs.get(2).orElse(null)), "eau : 64 000 mB au plus, l'air est retire et l'eau se tasse : " + inputs.get(2));
        helper.assertTrue(emptyCells(inputs, 3), "le reste des entrees est vide (dont l'ancienne case 5) : " + inputs);
        List<Optional<CraftingMemory.Contents.Entry>> outputs = encoder.processingOutputs();
        helper.assertTrue(entry(Items.RAW_IRON, 1).equals(outputs.get(0).orElse(null)), "sortie -3 : ramenee a 1 : " + outputs.get(0));
        helper.assertTrue(emptyCells(outputs, 1), "les autres sorties sont vides : " + outputs);

        helper.assertTrue(b.menu().getCarried() == held && held.is(Items.STICK) && held.getCount() == 5, "l'objet porte n'a pas bouge : " + held);
        ItemStack diamonds = b.player().getInventory().getItem(0);
        helper.assertTrue(diamonds.is(Items.DIAMOND) && diamonds.getCount() == 3, "l'inventaire n'a pas bouge : " + diamonds);
        helper.assertTrue(encoder.items().getStackInSlot(PatternEncoderBlockEntity.BLANK).getCount() == 4, "les motifs vierges n'ont pas bouge");
        helper.assertTrue(ItemStack.matches(encoder.items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT), engraved), "le motif grave n'a pas bouge");
        helper.assertTrue(encoder.grid().get(0).is(Items.OAK_PLANKS) && encoder.grid().get(3).is(Items.OAK_PLANKS), "la grille d'etabli garde son contenu");
        helper.succeed();
    }

    /** Le remplissage de l'etabli met 1 objet par case, laisse vides les cases absentes, ignore l'excedent et garde le traitement. */
    @GameTest(template = "empty")
    public static void fillPayloadCraftingKeepsOtherTab(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_remplir_etabli");
        PatternEncoderBlockEntity encoder = b.encoder();
        encoder.setMode(Mode.PROCESSING);
        encoder.setProcessing(0, entry(Items.COAL, 2));
        encoder.setGrid(8, new ItemStack(Items.DIAMOND));
        // 12 cases : seules les 9 premieres comptent ; la case 8 est absente du paquet court plus bas
        List<ItemStack> twelve = new ArrayList<>(Collections.nCopies(12, ItemStack.EMPTY));
        twelve.set(0, new ItemStack(Items.OAK_PLANKS, 64));
        twelve.set(4, new ItemStack(Items.STICK, 5));
        twelve.set(10, new ItemStack(Items.DIRT));
        PatternEncoderFillPayload.apply(b.player(), craftingFill(b, twelve));
        helper.assertTrue(encoder.mode() == Mode.CRAFTING, "le remplissage passe dans l'onglet etabli : " + encoder.mode());
        helper.assertTrue(encoder.grid().get(0).is(Items.OAK_PLANKS) && encoder.grid().get(0).getCount() == 1, "64 planches : 1 par case : " + encoder.grid().get(0));
        helper.assertTrue(encoder.grid().get(4).is(Items.STICK) && encoder.grid().get(4).getCount() == 1, "5 batons : 1 par case : " + encoder.grid().get(4));
        helper.assertTrue(encoder.grid().get(8).isEmpty(), "l'ancienne case 8 est videe : " + encoder.grid().get(8));
        helper.assertTrue(encoder.grid().stream().filter(stack -> !stack.isEmpty()).count() == 2, "la case 10 est hors de la grille : " + encoder.grid());
        helper.assertTrue(entry(Items.COAL, 2).equals(cell(encoder, 0)), "le traitement garde son contenu : " + cell(encoder, 0));

        PatternEncoderFillPayload.apply(b.player(), craftingFill(b, List.of(new ItemStack(Items.DIRT))));
        helper.assertTrue(encoder.grid().get(0).is(Items.DIRT) && encoder.grid().stream().filter(stack -> !stack.isEmpty()).count() == 1,
                "une liste courte vide les cases absentes : " + encoder.grid());
        helper.succeed();
    }

    /**
     * Un « + » vers le traitement qui donne plus de 9 entrees differentes est refuse en entier : rien n'est rempli, ni l'onglet ni les
     * cases ne changent (avant, la dixieme entree etait coupee sans rien dire). Exactement 9 entrees passent.
     */
    @GameTest(template = "empty")
    public static void fillPayloadTooManyInputsIsRefused(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_remplir_trop");
        PatternEncoderBlockEntity encoder = b.encoder();
        encoder.setMode(Mode.CRAFTING);
        encoder.setProcessing(0, entry(Items.COAL, 2));
        List<CraftingMemory.Contents.Entry> ten = List.of(entry(Items.IRON_ORE, 1), entry(Items.GOLD_ORE, 1), entry(Items.COPPER_ORE, 1),
                entry(Items.COAL, 1), entry(Items.STICK, 1), entry(Items.DIRT, 1), entry(Items.SAND, 1), entry(Items.GRAVEL, 1),
                entry(Items.CLAY_BALL, 1), entry(Items.FLINT, 1));
        PatternEncoderFillPayload.apply(b.player(), processingFill(b, ten, List.of(entry(Items.RAW_IRON, 1))));
        helper.assertTrue(encoder.mode() == Mode.CRAFTING, "10 entrees : l'onglet ne change pas : " + encoder.mode());
        helper.assertTrue(entry(Items.COAL, 2).equals(cell(encoder, 0)) && cell(encoder, 1) == null && cell(encoder, 9) == null,
                "10 entrees : aucune case n'est remplie : " + encoder.processingInputs());

        PatternEncoderFillPayload.apply(b.player(), processingFill(b, ten.subList(0, 9), List.of(entry(Items.RAW_IRON, 1))));
        helper.assertTrue(encoder.mode() == Mode.PROCESSING, "9 entrees : le remplissage passe : " + encoder.mode());
        helper.assertTrue(entry(Items.IRON_ORE, 1).equals(cell(encoder, 0)) && entry(Items.CLAY_BALL, 1).equals(cell(encoder, 8)),
                "9 entrees : les 9 cases sont remplies : " + encoder.processingInputs());
        helper.succeed();
    }

    /**
     * Le paquet du « + » porte, desormais, les alternatives de chaque case : plus de 9 cases d'etabli, de 27 cases d'entree, de 32
     * alternatives dans une case ou de 3 sorties est refuse au decodage ; les bornes elles-memes passent et se relisent.
     */
    @GameTest(template = "empty")
    public static void fillPayloadDecodeIsBounded(GameTestHelper helper) {
        var entries = CraftingMemory.Contents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list());
        var entryCases = CraftingMemory.Contents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list());
        var stackCases = ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list());
        int cases = PatternEncoderFillPayload.MAX_INPUT_CASES;
        int alternatives = PatternEncoderFillPayload.MAX_ALTERNATIVES;
        // {cases de l'etabli, alternatives par case de l'etabli, cases d'entree, alternatives par entree, sorties}
        for (int[] sizes : new int[][] {{10, 1, 0, 0, 0}, {1, alternatives + 1, 0, 0, 0}, {0, 0, cases + 1, 1, 0}, {0, 0, 1, alternatives + 1, 0},
                {0, 0, 0, 0, 4}, {0, 0, 1000, 1, 0}}) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                buf.writeVarInt(1);
                buf.writeBoolean(true);
                stackCases.encode(buf, Collections.nCopies(sizes[0], Collections.nCopies(sizes[1], new ItemStack(Items.STICK))));
                entryCases.encode(buf, Collections.nCopies(sizes[2], Collections.nCopies(sizes[3], entry(Items.STICK, 1))));
                entries.encode(buf, Collections.nCopies(sizes[4], entry(Items.STICK, 1)));
                boolean refused = false;
                try {
                    PatternEncoderFillPayload.STREAM_CODEC.decode(buf);
                } catch (DecoderException e) {
                    refused = true;
                }
                helper.assertTrue(refused, "le paquet " + Arrays.toString(sizes) + " est refuse au decodage");
            } finally {
                buf.release();
            }
        }
        PatternEncoderFillPayload full = new PatternEncoderFillPayload(3, true,
                Collections.nCopies(9, Collections.nCopies(alternatives, new ItemStack(Items.STICK))),
                Collections.nCopies(cases, Collections.nCopies(alternatives, entry(Items.IRON_ORE, 3))),
                List.of(entry(Items.RAW_IRON, 2), water(250), entry(Items.GRAVEL, 1)));
        PatternEncoderFillPayload read = wire(helper, PatternEncoderFillPayload.STREAM_CODEC, full);
        boolean sameGrid = read.grid().size() == 9;
        for (int i = 0; sameGrid && i < 9; i++) {
            sameGrid = ItemStack.listMatches(read.grid().get(i), full.grid().get(i));
        }
        helper.assertTrue(read.containerId() == 3 && read.processing() && sameGrid && read.inputs().equals(full.inputs()) && read.outputs().equals(full.outputs()),
                "un paquet a la borne se relit a l'identique : " + read);
        helper.succeed();
    }

    /** Un autre menu, un autre identifiant, un spectateur ou un joueur trop loin : le remplissage ne change rien, dans l'un ni l'autre onglet. */
    @GameTest(template = "empty")
    public static void fillPayloadForeignMenuIgnored(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_remplir_etranger");
        PatternEncoderBlockEntity encoder = b.encoder();
        encoder.setProcessing(0, entry(Items.COAL, 2));
        encoder.setMode(Mode.PROCESSING);
        int revision = encoder.revision();
        int id = b.menu().containerId;
        List<PatternEncoderFillPayload> forged = new ArrayList<>();
        for (int wrong : new int[] {id + 1, -1, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            forged.add(PatternEncoderFillPayload.chosen(wrong, false, List.of(new ItemStack(Items.OAK_PLANKS)), List.of(), List.of()));
            forged.add(PatternEncoderFillPayload.chosen(wrong, true, List.of(), List.of(entry(Items.IRON_ORE, 1)), List.of(entry(Items.RAW_IRON, 1))));
        }
        forged.forEach(payload -> PatternEncoderFillPayload.apply(b.player(), payload));
        // le joueur a un autre menu ouvert (son inventaire) : l'identifiant de l'encodeur n'y mene pas
        b.player().containerMenu = b.player().inventoryMenu;
        PatternEncoderFillPayload.apply(b.player(), craftingFill(b, List.of(new ItemStack(Items.OAK_PLANKS))));
        PatternEncoderFillPayload.apply(b.player(), PatternEncoderFillPayload.chosen(b.player().inventoryMenu.containerId, false,
                List.of(new ItemStack(Items.OAK_PLANKS)), List.of(), List.of()));
        b.player().containerMenu = b.menu();
        b.player().setGameMode(GameType.SPECTATOR);
        PatternEncoderFillPayload.apply(b.player(), craftingFill(b, List.of(new ItemStack(Items.OAK_PLANKS))));
        b.player().setGameMode(GameType.SURVIVAL);
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 30.5));
        b.player().moveTo(far.x, far.y, far.z);
        helper.assertFalse(b.menu().stillValid(b.player()), "le joueur est trop loin");
        PatternEncoderFillPayload.apply(b.player(), craftingFill(b, List.of(new ItemStack(Items.OAK_PLANKS))));
        helper.assertTrue(encoder.mode() == Mode.PROCESSING && encoder.grid().stream().allMatch(ItemStack::isEmpty), "ni l'onglet ni la grille n'ont change");
        helper.assertTrue(entry(Items.COAL, 2).equals(cell(encoder, 0)) && cell(encoder, 9) == null, "le traitement n'a pas change : " + cell(encoder, 0));
        helper.assertTrue(encoder.revision() == revision, "aucun changement : la revision est la meme (" + revision + " -> " + encoder.revision() + ")");

        // le meme paquet, valide, passe : le test ne depend pas d'un paquet toujours ignore
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        b.player().moveTo(near.x, near.y, near.z);
        PatternEncoderFillPayload.apply(b.player(), craftingFill(b, List.of(new ItemStack(Items.OAK_PLANKS))));
        helper.assertTrue(encoder.mode() == Mode.CRAFTING && encoder.grid().get(0).is(Items.OAK_PLANKS) && encoder.revision() > revision,
                "un paquet valide agit : " + encoder.mode() + ", " + encoder.grid());
        helper.succeed();
    }

    private static Recipe<?> recipe(GameTestHelper helper, String id) {
        return helper.getLevel().getRecipeManager().byKey(ResourceLocation.withDefaultNamespace(id)).orElseThrow().value();
    }

    /**
     * La grille d'une recette : une recette avec forme est posee en haut a gauche, une recette sans forme dans l'ordre, un ingredient
     * donne sa premiere alternative en stock sinon sa premiere. Une recette de plus de 9 ingredients ou sans ingredient n'a pas de grille.
     */
    @GameTest(template = "empty")
    public static void craftingGridFromRecipes(GameTestHelper helper) {
        // les batons : une colonne de 2 planches, cases 0 et 3
        Recipe<?> sticks = recipe(helper, "stick");
        List<ItemStack> grid = EncoderFill.craftingGrid(sticks, stack -> false);
        helper.assertTrue(grid != null && grid.size() == 9, "9 cases : " + grid);
        for (int i = 0; i < 9; i++) {
            boolean planks = i == 0 || i == 3;
            helper.assertTrue(planks ? grid.get(i).is(ItemTags.PLANKS) : grid.get(i).isEmpty(), "case " + i + " des batons : " + grid.get(i));
        }
        List<ItemStack> birch = EncoderFill.craftingGrid(sticks, stack -> stack.is(Items.BIRCH_PLANKS));
        helper.assertTrue(birch != null && birch.get(0).is(Items.BIRCH_PLANKS) && birch.get(3).is(Items.BIRCH_PLANKS),
                "ce que le joueur a prime : du bouleau aux cases 0 et 3 : " + birch);
        helper.assertTrue(grid.stream().allMatch(stack -> stack.isEmpty() || stack.getCount() == 1), "un objet par case");

        // une recette sans forme : dans l'ordre, a partir de la case 0
        List<ItemStack> lighter = EncoderFill.craftingGrid(recipe(helper, "flint_and_steel"), stack -> false);
        helper.assertTrue(lighter != null && lighter.get(0).is(Items.IRON_INGOT) && lighter.get(1).is(Items.FLINT)
                && lighter.subList(2, 9).stream().allMatch(ItemStack::isEmpty), "briquet : fer puis silex, dans l'ordre : " + lighter);

        // une recette d'ingenieur 3x3 : 9 cases, et la grille redonne bien l'encodeur
        Recipe<?> engineering = helper.getLevel().getRecipeManager().getAllRecipesFor(PikoRecipeTypes.ENGINEERING.get()).stream()
                .map(RecipeHolder::value).filter(r -> r.result().is(PikoItems.PATTERN_ENCODER.get())).findFirst().orElseThrow();
        List<ItemStack> engineered = EncoderFill.craftingGrid(engineering, stack -> false);
        helper.assertTrue(engineered != null && engineered.size() == 9 && engineered.stream().noneMatch(ItemStack::isEmpty), "recette 3x3 : 9 cases : " + engineered);
        CraftingPattern preview = PatternEncoderBlockEntity.preview(helper.getLevel(), engineered);
        helper.assertTrue(preview != null && preview.result().is(PikoItems.PATTERN_ENCODER.get()), "la grille redonne l'encodeur : " + preview);

        // 10 ingredients ou aucun : pas de grille
        NonNullList<Ingredient> ten = NonNullList.withSize(10, Ingredient.of(Items.STICK));
        helper.assertTrue(EncoderFill.craftingGrid(new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.STICK), ten), stack -> false) == null,
                "10 ingredients : pas de grille");
        helper.assertTrue(EncoderFill.craftingGrid(new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.STICK), NonNullList.create()), stack -> false) == null,
                "aucun ingredient : pas de grille");
        helper.succeed();
    }

    // une case de JEI : ses alternatives
    private static List<Object> slot(Object... alternatives) {
        return Arrays.asList(alternatives);
    }

    /** Les cases se condensent par cle (somme), les alternatives en stock passent d'abord, les types inconnus sont ignores, et au-dela de {@code max} cles : rien. */
    @GameTest(template = "empty")
    public static void condenseMergesAndBounds(GameTestHelper helper) {
        List<CraftingMemory.Contents.Entry> merged = EncoderFill.condense(
                List.of(slot(new ItemStack(Items.IRON_ORE, 1)), slot(new ItemStack(Items.IRON_ORE, 2))), stack -> false, 9);
        helper.assertTrue(merged != null && merged.equals(List.of(entry(Items.IRON_ORE, 3))), "deux cases du meme minerai : 3 : " + merged);
        List<CraftingMemory.Contents.Entry> fluid = EncoderFill.condense(List.of(slot(new FluidStack(Fluids.WATER, 250))), stack -> false, 9);
        helper.assertTrue(fluid != null && fluid.equals(List.of(water(250))), "250 mB d'eau : " + fluid);
        List<CraftingMemory.Contents.Entry> mixed = EncoderFill.condense(
                List.of(slot(new FluidStack(Fluids.WATER, 250)), slot(new ItemStack(Items.STICK, 2)), slot(new FluidStack(Fluids.WATER, 750))), stack -> false, 9);
        helper.assertTrue(mixed != null && mixed.equals(List.of(water(1000), entry(Items.STICK, 2))), "les liquides se somment aussi, dans l'ordre de la premiere case : " + mixed);

        // une alternative en stock passe devant la premiere ; sinon la premiere
        List<Object> choice = slot(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS), new ItemStack(Items.SPRUCE_PLANKS));
        List<CraftingMemory.Contents.Entry> inStock = EncoderFill.condense(List.of(choice), stack -> stack.is(Items.BIRCH_PLANKS), 9);
        helper.assertTrue(inStock != null && inStock.equals(List.of(entry(Items.BIRCH_PLANKS, 1))), "bouleau en stock : " + inStock);
        List<CraftingMemory.Contents.Entry> none = EncoderFill.condense(List.of(choice), stack -> false, 9);
        helper.assertTrue(none != null && none.equals(List.of(entry(Items.OAK_PLANKS, 1))), "rien en stock : la premiere : " + none);

        // un type inconnu est ignore, une case sans rien de lisible ne donne rien
        List<CraftingMemory.Contents.Entry> unknown = EncoderFill.condense(
                List.of(slot("pas un objet", new ItemStack(Items.COAL, 4)), slot(42, "x"), slot()), stack -> false, 9);
        helper.assertTrue(unknown != null && unknown.equals(List.of(entry(Items.COAL, 4))), "types inconnus ignores : " + unknown);

        // 9 cles distinctes passent, 10 non ; 10 cases de 2 cles seulement passent
        List<List<Object>> ten = new ArrayList<>();
        List<Item> items = List.of(Items.STICK, Items.COAL, Items.DIRT, Items.GRAVEL, Items.SAND, Items.CLAY_BALL, Items.FLINT, Items.BONE, Items.STRING, Items.FEATHER);
        for (Item item : items) {
            ten.add(slot(new ItemStack(item)));
        }
        helper.assertTrue(EncoderFill.condense(ten.subList(0, 9), stack -> false, 9) != null, "9 cles distinctes, max 9 : ca passe");
        helper.assertTrue(EncoderFill.condense(ten, stack -> false, 9) == null, "10 cles distinctes, max 9 : null");
        helper.assertTrue(EncoderFill.condense(ten.subList(0, 4), stack -> false, 3) == null, "4 cles, max 3 : null");
        List<List<Object>> repeated = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            repeated.add(slot(new ItemStack(i % 2 == 0 ? Items.COAL : Items.STICK, 1)));
        }
        List<CraftingMemory.Contents.Entry> two = EncoderFill.condense(repeated, stack -> false, 3);
        helper.assertTrue(two != null && two.equals(List.of(entry(Items.COAL, 5), entry(Items.STICK, 5))), "10 cases, 2 cles : elles passent : " + two);
        helper.succeed();
    }

    private static PatternEncoderGhostPayload ghostItem(Bench bench, Mode tab, int slot, ItemStack stack) {
        return new PatternEncoderGhostPayload(bench.menu().containerId, tab.ordinal(), slot, Optional.of(stack), Optional.empty());
    }

    private static PatternEncoderGhostPayload ghostFluid(Bench bench, Mode tab, int slot, FluidStack fluid) {
        return new PatternEncoderGhostPayload(bench.menu().containerId, tab.ordinal(), slot, Optional.empty(), Optional.of(fluid));
    }

    /**
     * Glisser depuis JEI sur l'onglet traitement : un objet, un liquide, sur une entree comme sur une sortie, remplace la case. Les
     * quantites sont ramenees aux bornes (64 seaux au plus, 64 000 mB), et ni l'objet porte, ni l'inventaire, ni l'etabli ne bougent.
     */
    @GameTest(template = "empty")
    public static void ghostPayloadFillsProcessingCells(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_glisser_traitement");
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");
        PatternEncoderBlockEntity encoder = b.encoder();
        ItemStack held = new ItemStack(Items.STICK, 5);
        carry(b, held);
        b.player().getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
        sticksGrid(encoder);

        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 0, new ItemStack(Items.IRON_ORE)));
        helper.assertTrue(entry(Items.IRON_ORE, 1).equals(cell(encoder, 0)), "un objet sur la case 0 : x1 : " + cell(encoder, 0));
        PatternEncoderGhostPayload.apply(b.player(), ghostFluid(b, Mode.PROCESSING, 1, new FluidStack(Fluids.WATER, 1000)));
        helper.assertTrue(water(1000).equals(cell(encoder, 1)), "de l'eau sur la case 1 : 1 000 mB : " + cell(encoder, 1));
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 9, new ItemStack(Items.RAW_IRON)));
        helper.assertTrue(entry(Items.RAW_IRON, 1).equals(cell(encoder, 9)), "un objet sur la sortie principale (case 9) : x1 : " + cell(encoder, 9));
        PatternEncoderGhostPayload.apply(b.player(), ghostFluid(b, Mode.PROCESSING, 11, new FluidStack(Fluids.LAVA, 1000)));
        helper.assertTrue(entry(Fluids.LAVA, 1000).equals(cell(encoder, 11)), "de la lave sur la derniere sortie (case 11) : " + cell(encoder, 11));
        // une case remplie est remplacee, par un liquide comme par un objet
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 1, new ItemStack(Items.COAL)));
        PatternEncoderGhostPayload.apply(b.player(), ghostFluid(b, Mode.PROCESSING, 0, new FluidStack(Fluids.WATER, 1000)));
        helper.assertTrue(entry(Items.COAL, 1).equals(cell(encoder, 1)) && water(1000).equals(cell(encoder, 0)), "les cases remplies sont remplacees : " + cell(encoder, 0) + ", " + cell(encoder, 1));

        // des quantites demesurees (paquet forge) sont ramenees aux bornes
        PatternEncoderGhostPayload.apply(b.player(), ghostFluid(b, Mode.PROCESSING, 2, new FluidStack(Fluids.WATER, Integer.MAX_VALUE)));
        helper.assertTrue(water(64_000).equals(cell(encoder, 2)), "eau : 64 000 mB au plus : " + cell(encoder, 2));
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 3, new ItemStack(Items.WATER_BUCKET, 99)));
        helper.assertTrue(entry(Items.WATER_BUCKET, 64).equals(cell(encoder, 3)), "seaux : 64 piles de 1 au plus : " + cell(encoder, 3));

        helper.assertTrue(b.menu().getCarried() == held && held.is(Items.STICK) && held.getCount() == 5, "l'objet porte n'a pas bouge : " + held);
        helper.assertTrue(b.player().getInventory().getItem(0).is(Items.DIAMOND) && b.player().getInventory().getItem(0).getCount() == 3, "l'inventaire n'a pas bouge");
        helper.assertTrue(encoder.grid().get(0).is(Items.OAK_PLANKS) && encoder.grid().get(3).is(Items.OAK_PLANKS), "la grille d'etabli n'a pas bouge");
        helper.assertTrue(encoder.mode() == Mode.PROCESSING, "l'onglet reste le traitement");
        helper.succeed();
    }

    /** Glisser sur l'etabli : un objet va dans la case de la grille (x1, sans toucher aux autres) ; un liquide n'a pas de cible et ne change rien. */
    @GameTest(template = "empty")
    public static void ghostPayloadFillsCraftingGrid(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_glisser_etabli");
        PatternEncoderBlockEntity encoder = b.encoder();
        encoder.setProcessing(0, entry(Items.COAL, 2));
        encoder.setGrid(0, new ItemStack(Items.STICK));
        helper.assertTrue(encoder.mode() == Mode.CRAFTING, "l'etabli est l'onglet de depart");

        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.CRAFTING, 4, new ItemStack(Items.OAK_PLANKS, 5)));
        helper.assertTrue(encoder.grid().get(4).is(Items.OAK_PLANKS) && encoder.grid().get(4).getCount() == 1, "une planche sur la case 4 : x1 : " + encoder.grid().get(4));
        helper.assertTrue(encoder.grid().get(0).is(Items.STICK) && encoder.grid().stream().filter(stack -> !stack.isEmpty()).count() == 2, "les autres cases n'ont pas bouge : " + encoder.grid());
        // la derniere case de la grille, et le remplacement d'une case remplie
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.CRAFTING, 8, new ItemStack(Items.DIAMOND)));
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.CRAFTING, 4, new ItemStack(Items.COAL)));
        helper.assertTrue(encoder.grid().get(8).is(Items.DIAMOND) && encoder.grid().get(4).is(Items.COAL), "case 8 et case 4 remplacee : " + encoder.grid());

        int revision = encoder.revision();
        PatternEncoderGhostPayload.apply(b.player(), ghostFluid(b, Mode.CRAFTING, 4, new FluidStack(Fluids.WATER, 1000)));
        PatternEncoderGhostPayload.apply(b.player(), ghostFluid(b, Mode.CRAFTING, 1, new FluidStack(Fluids.WATER, 1000)));
        helper.assertTrue(encoder.grid().get(4).is(Items.COAL) && encoder.grid().get(1).isEmpty() && encoder.revision() == revision, "un liquide sur la grille est ignore : " + encoder.grid());
        helper.assertTrue(entry(Items.COAL, 2).equals(cell(encoder, 0)) && encoder.mode() == Mode.CRAFTING, "le traitement n'a pas bouge et l'onglet reste l'etabli");
        helper.succeed();
    }

    /**
     * Un autre menu ou identifiant, un autre onglet, une case hors borne (la grille n'en a que 9, le traitement 12), un objet ou un liquide
     * vide, les deux ou aucun, un spectateur, un joueur trop loin : rien ne change, la revision non plus.
     */
    @GameTest(template = "empty")
    public static void ghostPayloadIgnoresForeignAndBadSlots(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_glisser_forge");
        PatternEncoderBlockEntity encoder = b.encoder();
        ItemStack stick = new ItemStack(Items.STICK);
        FluidStack water = new FluidStack(Fluids.WATER, 1000);
        int id = b.menu().containerId;
        // un etabli rempli, un traitement rempli : la revision et le contenu montrent ce qui change
        encoder.setProcessing(0, entry(Items.COAL, 2));
        encoder.setGrid(0, new ItemStack(Items.DIRT));
        int revision = encoder.revision();
        List<PatternEncoderGhostPayload> forged = new ArrayList<>();
        for (int wrong : new int[] {id + 1, -1, Integer.MAX_VALUE}) {
            forged.add(new PatternEncoderGhostPayload(wrong, Mode.CRAFTING.ordinal(), 1, Optional.of(stick), Optional.empty()));
        }
        // etabli : 9 cases ; un numero de case du traitement n'y mene pas
        for (int slot : new int[] {-1, 9, 11, 12, 1000, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            forged.add(ghostItem(b, Mode.CRAFTING, slot, stick));
        }
        // l'onglet du paquet n'est pas celui de l'encodeur, ou n'existe pas
        forged.add(ghostItem(b, Mode.PROCESSING, 1, stick));
        for (int tab : new int[] {-1, 2, 99, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            forged.add(new PatternEncoderGhostPayload(id, tab, 1, Optional.of(stick), Optional.empty()));
        }
        // rien, du vide, ou les deux a la fois
        forged.add(new PatternEncoderGhostPayload(id, Mode.CRAFTING.ordinal(), 1, Optional.empty(), Optional.empty()));
        forged.add(ghostItem(b, Mode.CRAFTING, 1, ItemStack.EMPTY));
        forged.add(new PatternEncoderGhostPayload(id, Mode.CRAFTING.ordinal(), 1, Optional.of(stick), Optional.of(water)));
        forged.forEach(payload -> PatternEncoderGhostPayload.apply(b.player(), payload));
        helper.assertTrue(encoder.grid().get(0).is(Items.DIRT) && encoder.grid().stream().filter(stack -> !stack.isEmpty()).count() == 1, "la grille n'a pas change : " + encoder.grid());
        helper.assertTrue(encoder.revision() == revision, "etabli : rien n'a change (" + revision + " -> " + encoder.revision() + ")");

        // traitement : 12 cases, les vides et les deux a la fois sont ignores
        helper.assertTrue(button(b, PatternEncoderMenu.MODE_PROCESSING), "onglet traitement");
        int processingRevision = encoder.revision();
        forged.clear();
        for (int slot : new int[] {-1, 12, 13, 1000, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            forged.add(ghostItem(b, Mode.PROCESSING, slot, stick));
            forged.add(ghostFluid(b, Mode.PROCESSING, slot, water));
        }
        forged.add(ghostItem(b, Mode.CRAFTING, 1, stick));
        forged.add(ghostItem(b, Mode.PROCESSING, 1, ItemStack.EMPTY));
        forged.add(ghostFluid(b, Mode.PROCESSING, 1, FluidStack.EMPTY));
        forged.add(new PatternEncoderGhostPayload(id, Mode.PROCESSING.ordinal(), 1, Optional.empty(), Optional.empty()));
        forged.add(new PatternEncoderGhostPayload(id, Mode.PROCESSING.ordinal(), 1, Optional.of(stick), Optional.of(water)));
        forged.add(new PatternEncoderGhostPayload(id + 1, Mode.PROCESSING.ordinal(), 1, Optional.of(stick), Optional.empty()));
        // un autre menu ouvert, un spectateur, un joueur trop loin
        b.player().containerMenu = b.player().inventoryMenu;
        forged.add(ghostItem(b, Mode.PROCESSING, 1, stick));
        forged.forEach(payload -> PatternEncoderGhostPayload.apply(b.player(), payload));
        b.player().containerMenu = b.menu();
        b.player().setGameMode(GameType.SPECTATOR);
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 1, stick));
        b.player().setGameMode(GameType.SURVIVAL);
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 30.5));
        b.player().moveTo(far.x, far.y, far.z);
        helper.assertFalse(b.menu().stillValid(b.player()), "le joueur est trop loin");
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 1, stick));
        helper.assertTrue(entry(Items.COAL, 2).equals(cell(encoder, 0)) && IntStream.range(1, 12).allMatch(i -> cell(encoder, i) == null), "le traitement n'a pas change");
        helper.assertTrue(encoder.revision() == processingRevision, "traitement : rien n'a change (" + processingRevision + " -> " + encoder.revision() + ")");

        // le meme paquet, valide, passe : le test ne depend pas d'un paquet toujours ignore
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        b.player().moveTo(near.x, near.y, near.z);
        PatternEncoderGhostPayload.apply(b.player(), ghostItem(b, Mode.PROCESSING, 1, stick));
        helper.assertTrue(entry(Items.STICK, 1).equals(cell(encoder, 1)) && encoder.revision() > processingRevision, "un paquet valide agit : " + cell(encoder, 1));
        helper.succeed();
    }

    /** Le paquet du glisser-deposer se relit a l'identique, pour un objet comme pour un liquide, et refuse un objet vide. */
    @GameTest(template = "empty")
    public static void ghostPayloadSurvivesTheWire(GameTestHelper helper) {
        PatternEncoderGhostPayload item = new PatternEncoderGhostPayload(4, Mode.PROCESSING.ordinal(), 11, Optional.of(new ItemStack(Items.IRON_ORE)), Optional.empty());
        PatternEncoderGhostPayload readItem = wire(helper, PatternEncoderGhostPayload.STREAM_CODEC, item);
        helper.assertTrue(readItem.containerId() == 4 && readItem.mode() == Mode.PROCESSING.ordinal() && readItem.slot() == 11 && readItem.fluid().isEmpty()
                && readItem.item().filter(stack -> ItemStack.matches(stack, new ItemStack(Items.IRON_ORE))).isPresent(), "l'objet se relit a l'identique : " + readItem);
        PatternEncoderGhostPayload fluid = new PatternEncoderGhostPayload(4, Mode.CRAFTING.ordinal(), 0, Optional.empty(), Optional.of(new FluidStack(Fluids.LAVA, 1000)));
        PatternEncoderGhostPayload readFluid = wire(helper, PatternEncoderGhostPayload.STREAM_CODEC, fluid);
        helper.assertTrue(readFluid.item().isEmpty() && readFluid.fluid().filter(stack -> FluidStack.matches(stack, new FluidStack(Fluids.LAVA, 1000))).isPresent(),
                "le liquide se relit a l'identique : " + readFluid);
        helper.succeed();
    }

    // --- l'encodeur colle au reseau de StorageGameTests (ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1)) et au processeur (1,1,2),
    // qui porte un motif de planches de chene et un motif de batons. L'encodeur est en (1,1,0), contre le cable : il n'est pas un bloc du reseau ---

    private static final BlockPos LINKED_ENCODER = new BlockPos(1, 1, 0);

    /** Le reseau, son processeur, et un encodeur colle au cable, le joueur a cote et son menu ouvert. */
    private static Bench linkedBench(GameTestHelper helper, String name) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        return benchAt(helper, LINKED_ENCODER, name);
    }

    private static StorageNetwork cableNetwork(GameTestHelper helper) {
        return StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE));
    }

    private static PatternEncoderFillPayload gridOf(Bench bench, List<ItemStack> alternatives) {
        List<List<ItemStack>> cases = new ArrayList<>(Collections.nCopies(9, List.of()));
        cases.set(0, alternatives);
        cases.set(3, alternatives);
        return new PatternEncoderFillPayload(bench.menu().containerId, false, cases, List.of(), List.of());
    }

    private static List<ItemStack> stacks(Item... items) {
        return Arrays.stream(items).map(ItemStack::new).toList();
    }

    /**
     * Encodeur colle au cable d'un reseau qui fabrique des planches et des batons : le menu serveur le voit, l'etat part au client (et se relit a
     * l'identique), et le menu marque les planches comme fabricables, pas la terre. L'encodeur n'est pas devenu membre du reseau.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void encoderNextToACableSeesCraftables(GameTestHelper helper) {
        Bench b = linkedBench(helper, "piko_enc_reseau_voit");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cableNetwork(helper) != null && cableNetwork(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    PatternEncoderNetworkPayload state = b.menu().networkState();
                    helper.assertTrue(state.linked(), "l'encodeur lit le reseau voisin");
                    helper.assertTrue(state.craftables().contains(CraftKey.of(new ItemStack(Items.OAK_PLANKS))) && state.craftables().contains(CraftKey.of(new ItemStack(Items.STICK))),
                            "planches et batons sont fabricables : " + state.craftables());
                    helper.assertTrue(wire(helper, PatternEncoderNetworkPayload.STREAM_CODEC, state).equals(state), "l'etat se relit a l'identique");
                    b.menu().broadcastChanges();
                    helper.assertTrue(b.menu().linked() && b.menu().craftable(new ItemStack(Items.OAK_PLANKS)), "apres l'envoi, les planches sont marquees");
                    helper.assertFalse(b.menu().craftable(new ItemStack(Items.DIRT)), "la terre n'a pas de motif");
                    helper.assertFalse(StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE)).members()
                            .contains(helper.absolutePos(LINKED_ENCODER)), "l'encodeur n'est pas un membre du reseau");
                }).thenSucceed();
    }

    /**
     * Le « + » de JEI avec les alternatives de chaque case : le serveur pose celle que le reseau fabrique (les planches de chene), meme quand le
     * joueur a du bouleau et que le chene n'est pas premier ; sans fabricable, celle que le reseau a en stock passe devant l'inventaire. Meme
     * choix pour une entree du traitement.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fillPayloadPicksTheCraftableAlternative(GameTestHelper helper) {
        Bench b = linkedBench(helper, "piko_enc_reseau_choix");
        b.player().getInventory().setItem(0, new ItemStack(Items.BIRCH_PLANKS, 3));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cableNetwork(helper) != null && cableNetwork(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    PatternEncoderBlockEntity encoder = b.encoder();
                    PatternEncoderFillPayload.apply(b.player(), gridOf(b, stacks(Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS, Items.OAK_PLANKS)));
                    helper.assertTrue(encoder.grid().get(0).is(Items.OAK_PLANKS) && encoder.grid().get(3).is(Items.OAK_PLANKS),
                            "le chene, que le reseau fabrique, passe devant le bouleau de l'inventaire : " + encoder.grid());
                    helper.assertTrue(PatternEncoderBlockEntity.preview(helper.getLevel(), encoder.grid()) != null, "la grille fait des batons");
                    cableNetwork(helper).insert(new ItemStack(Items.JUNGLE_PLANKS, 5), false);
                })
                // le stock du reseau est relu au plus une fois par tick : la jungle se voit au tick suivant
                .thenIdle(1)
                .thenExecute(() -> {
                    PatternEncoderBlockEntity encoder = b.encoder();
                    PatternEncoderFillPayload.apply(b.player(), gridOf(b, stacks(Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS, Items.JUNGLE_PLANKS)));
                    helper.assertTrue(encoder.grid().get(0).is(Items.JUNGLE_PLANKS), "rien de fabricable : le stock du reseau passe devant l'inventaire : " + encoder.grid());
                    PatternEncoderFillPayload.apply(b.player(), gridOf(b, stacks(Items.SPRUCE_PLANKS, Items.BIRCH_PLANKS)));
                    helper.assertTrue(encoder.grid().get(0).is(Items.BIRCH_PLANKS), "ni fabricable ni en stock : l'inventaire : " + encoder.grid());
                    PatternEncoderFillPayload.apply(b.player(), gridOf(b, stacks(Items.SPRUCE_PLANKS, Items.ACACIA_PLANKS)));
                    helper.assertTrue(encoder.grid().get(0).is(Items.SPRUCE_PLANKS), "rien de tout cela : la premiere : " + encoder.grid());

                    PatternEncoderFillPayload.apply(b.player(), new PatternEncoderFillPayload(b.menu().containerId, true, List.of(),
                            List.of(List.of(entry(Items.BIRCH_PLANKS, 2), entry(Items.OAK_PLANKS, 2))), List.of(entry(Items.STICK, 4))));
                    helper.assertTrue(encoder.mode() == Mode.PROCESSING && entry(Items.OAK_PLANKS, 2).equals(cell(encoder, 0)),
                            "le traitement prend aussi le chene fabricable : " + cell(encoder, 0));
                }).thenSucceed();
    }

    /**
     * Encodeur seul, loin de tout reseau : aucun etat de reseau, rien de marque, et le « + » choisit comme avant l'objet de
     * l'inventaire, sinon la premiere alternative (le meme choix que l'ancien chemin, {@link EncoderFill#craftingGrid(Recipe, java.util.function.Predicate)}).
     */
    @GameTest(template = "empty")
    public static void encoderAloneKeepsTheOldChoice(GameTestHelper helper) {
        Bench b = bench(helper, "piko_enc_seul");
        helper.assertTrue(b.encoder().network() == null, "aucun reseau voisin");
        helper.assertTrue(b.menu().networkState().equals(PatternEncoderNetworkPayload.offline(b.menu().containerId)), "etat hors reseau");
        b.menu().broadcastChanges();
        helper.assertFalse(b.menu().linked(), "l'encodeur n'est pas relie");
        helper.assertFalse(b.menu().craftable(new ItemStack(Items.OAK_PLANKS)), "rien n'est marque");

        PatternEncoderFillPayload.apply(b.player(), gridOf(b, stacks(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS)));
        helper.assertTrue(b.encoder().grid().get(0).is(Items.OAK_PLANKS), "rien dans l'inventaire : la premiere : " + b.encoder().grid());
        b.player().getInventory().setItem(0, new ItemStack(Items.BIRCH_PLANKS));
        PatternEncoderFillPayload.apply(b.player(), gridOf(b, stacks(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS)));
        helper.assertTrue(b.encoder().grid().get(0).is(Items.BIRCH_PLANKS) && b.encoder().grid().get(3).is(Items.BIRCH_PLANKS),
                "le bouleau de l'inventaire passe devant : " + b.encoder().grid());
        // le meme choix que l'ancien « + » (choix du client, inventaire puis premiere)
        Recipe<?> sticks = recipe(helper, "stick");
        List<ItemStack> old = EncoderFill.craftingGrid(sticks, stack -> b.player().getInventory().contains(have -> ItemStack.isSameItemSameComponents(have, stack)));
        List<List<ItemStack>> cells = EncoderFill.craftingCells(sticks);
        PatternEncoderFillPayload.apply(b.player(), new PatternEncoderFillPayload(b.menu().containerId, false, cells, List.of(), List.of()));
        helper.assertTrue(old != null && ItemStack.listMatches(old, b.encoder().grid()), "l'ancien choix et celui du serveur sont les memes : " + old + " / " + b.encoder().grid());
        helper.succeed();
    }

    /**
     * L'encodeur entre deux reseaux ne les joint pas : chacun garde son seul ordinateur central, et aucun ne compte l'encodeur parmi ses membres.
     * Le reseau du dessus (en ligne, la face du haut passe avant celle du sud) est celui que l'encodeur lit.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void encoderDoesNotJoinTheNetwork(GameTestHelper helper) {
        Bench b = linkedBench(helper, "piko_enc_deux_reseaux");
        BlockPos otherCable = new BlockPos(1, 2, 0);
        BlockPos otherController = new BlockPos(1, 3, 0);
        helper.setBlock(otherCable, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(otherController, PikoBlocks.STORAGE_CONTROLLER.get());
        StorageControllerBlockEntity controller = helper.getBlockEntity(otherController);
        controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(otherCable))
                        && cableNetwork(helper) != null && cableNetwork(helper).isActive(), "les deux reseaux en ligne"))
                .thenExecute(() -> {
                    BlockPos encoder = helper.absolutePos(LINKED_ENCODER);
                    StorageNetworkManager.Graph first = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE));
                    StorageNetworkManager.Graph second = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(otherCable));
                    helper.assertTrue(first.controllers().size() == 1 && second.controllers().size() == 1, "deux reseaux separes : "
                            + first.controllers() + " / " + second.controllers());
                    helper.assertFalse(first.members().contains(encoder) || second.members().contains(encoder), "l'encodeur n'est membre d'aucun");
                    helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), encoder).members().isEmpty(), "l'encodeur n'a pas de reseau a lui");
                    StorageNetwork read = b.encoder().network();
                    helper.assertTrue(read != null && read.patternHolders().isEmpty(), "l'encodeur lit le reseau du dessus, qui n'a pas de motif");
                    helper.assertFalse(b.menu().networkState().craftables().contains(CraftKey.of(new ItemStack(Items.OAK_PLANKS))),
                            "les motifs de l'autre reseau ne s'y melent pas");
                }).thenSucceed();
    }

    /**
     * Le paquet des fabricables est borne : plus de {@value PatternEncoderNetworkPayload#MAX_CRAFTABLES} cles est refuse au decodage, le
     * constructeur coupe ce qui depasse, et l'envoi coupe aussi au poids ({@link PatternEncoderNetworkPayload#MAX_BYTES}).
     */
    @GameTest(template = "empty")
    public static void networkPayloadIsBounded(GameTestHelper helper) {
        int max = PatternEncoderNetworkPayload.MAX_CRAFTABLES;
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            buf.writeVarInt(1);
            buf.writeBoolean(true);
            CraftKey.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, Collections.nCopies(max + 1, CraftKey.of(new ItemStack(Items.STICK))));
            boolean refused = false;
            try {
                PatternEncoderNetworkPayload.STREAM_CODEC.decode(buf);
            } catch (DecoderException e) {
                refused = true;
            }
            helper.assertTrue(refused, (max + 1) + " cles sont refusees au decodage");
        } finally {
            buf.release();
        }
        List<CraftKey> many = Collections.nCopies(max + 10, CraftKey.of(new ItemStack(Items.STICK)));
        helper.assertTrue(new PatternEncoderNetworkPayload(1, true, many).craftables().size() == max, "le constructeur coupe a " + max);
        PatternEncoderNetworkPayload full = new PatternEncoderNetworkPayload(1, true, many);
        helper.assertTrue(wire(helper, PatternEncoderNetworkPayload.STREAM_CODEC, full).equals(full), "un paquet a la borne se relit a l'identique");

        // des cles lourdes : un nom de 1 000 lettres chacune ; 1 000 cles depasseraient le poids permis
        List<CraftKey> heavy = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            ItemStack named = new ItemStack(Items.STICK);
            named.set(DataComponents.CUSTOM_NAME, Component.literal(i + "x".repeat(1000)));
            heavy.add(CraftKey.of(named));
        }
        PatternEncoderNetworkPayload cut = PatternEncoderNetworkPayload.fitting(1, true, heavy, helper.getLevel().registryAccess());
        helper.assertTrue(cut.craftables().size() > 0 && cut.craftables().size() < heavy.size(), "l'envoi coupe au poids : " + cut.craftables().size());
        RegistryFriendlyByteBuf sized = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            PatternEncoderNetworkPayload.STREAM_CODEC.encode(sized, cut);
            helper.assertTrue(sized.writerIndex() <= PatternEncoderNetworkPayload.MAX_BYTES + 16, "le paquet pese au plus la borne : " + sized.writerIndex());
        } finally {
            sized.release();
        }
        helper.succeed();
    }
}
