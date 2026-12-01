package fr.piko.test;

import fr.piko.Piko;
import fr.piko.compat.mystical.MysticalCompat;
import fr.piko.compat.mystical.MysticalProbe;
import fr.piko.compat.mystical.PikoCrops;
import fr.piko.registry.PikoItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Graines de Mystical Agriculture pour les ressources de Piko (compat/mystical). Avec Mystical Agriculture (lancer avec
 * {@code -Ppiko.mystical=true}) : les neuf cultures sont enregistrees au bon palier, chaque graine se plante, pousse et donne son essence, l'autel
 * d'infusion et l'etabli ont leurs recettes. Sans lui, les tests qui le demandent reussissent tout de suite, comme ceux de Create ; ceux de
 * « sans Mystical Agriculture » ne verifient que ce cas.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class MysticalSeedGameTests {
    static final BlockPos FARMLAND = new BlockPos(1, 1, 1);
    static final BlockPos CROP = FARMLAND.above();

    /** La graine de base des graines de ressources de Mystical Agriculture. */
    static Item prosperitySeedBase() {
        return MysticalCompat.item("prosperity_seed_base");
    }

    @GameTest(template = "empty")
    public static void cropsAreRegisteredAtTheirTier(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        for (PikoCrops.Crop crop : PikoCrops.ALL) {
            helper.assertTrue(MysticalProbe.registered(crop), crop.cropName() + " : la culture du registre est celle de Piko");
            helper.assertValueEqual(MysticalProbe.tier(crop), crop.tier(), crop.cropName() + " : palier");
            ResourceLocation type = crop.stellar() ? Piko.id("stellar") : ResourceLocation.fromNamespaceAndPath(MysticalCompat.MOD_ID, "resource");
            helper.assertValueEqual(MysticalProbe.type(crop), type, crop.cropName() + " : type");
            Item seedBase = crop.stellar() ? PikoItems.STELLAR_SEED_BASE.get() : prosperitySeedBase();
            helper.assertValueEqual(MysticalProbe.craftingSeed(crop), seedBase, crop.cropName() + " : graine de base");
            helper.assertValueEqual(MysticalCompat.item(crop.seedsPath()), MysticalProbe.seeds(crop), crop.seedsPath() + " enregistree");
            helper.assertValueEqual(MysticalCompat.item(crop.essencePath()), MysticalProbe.essence(crop), crop.essencePath() + " enregistree");
        }
        helper.succeed();
    }

    /** Les noms viennent de Piko : « Graines d'orichalque », pas la formule de Mystical Agriculture « Graines de %s ». */
    @GameTest(template = "empty")
    public static void seedsAndEssencesUsePikoNames(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        PikoCrops.Crop orichalcum = PikoCrops.byName("orichalcum");
        helper.assertValueEqual(new ItemStack(MysticalProbe.seeds(orichalcum)).getHoverName(),
                Component.translatable("item.mysticalagriculture.piko_orichalcum_seeds"), "nom de la graine");
        helper.assertValueEqual(new ItemStack(MysticalProbe.essence(orichalcum)).getHoverName(),
                Component.translatable("item.mysticalagriculture.piko_orichalcum_essence"), "nom de l'essence");
        helper.assertValueEqual(MysticalProbe.cropBlock(orichalcum).getDescriptionId(), "block.mysticalagriculture.piko_orichalcum_crop",
                "nom de la plante");
        helper.succeed();
    }

    /**
     * Chaque graine se plante sur la terre d'essence de son palier comme le ferait un joueur, pousse jusqu'a maturite (la poudre de fertilisation
     * de Mystical Agriculture et sa poudre d'os passent par {@code performBonemeal}) et donne son essence et sa graine.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everySeedGrowsAndDropsItsEssence(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos farmland = helper.absolutePos(FARMLAND);
        BlockPos pos = helper.absolutePos(CROP);
        for (PikoCrops.Crop crop : PikoCrops.ALL) {
            helper.setBlock(CROP, Blocks.AIR);
            helper.setBlock(FARMLAND, MysticalProbe.farmland(crop));
            ItemStack seeds = new ItemStack(MysticalProbe.seeds(crop));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(farmland).add(0, 0.5, 0), Direction.UP, farmland, false);
            boolean planted = ((BlockItem) seeds.getItem()).place(new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, seeds, hit))
                    .consumesAction();
            helper.assertTrue(planted, crop.seedsPath() + " se plante sur " + MysticalProbe.farmland(crop));
            BlockState state = level.getBlockState(pos);
            helper.assertValueEqual(state.getBlock(), MysticalProbe.cropBlock(crop), crop.cropName() + " : plante posee");
            CropBlock plant = (CropBlock) state.getBlock();
            helper.assertValueEqual(plant.getAge(state), 0, crop.cropName() + " : age a la plantation");
            helper.assertTrue(seeds.isEmpty(), crop.seedsPath() + " : la graine est consommee");

            // Avant maturite : la graine seule revient
            List<ItemStack> young = Block.getDrops(state, level, pos, null);
            helper.assertTrue(young.stream().noneMatch(stack -> stack.is(MysticalProbe.essence(crop))), crop.cropName() + " : pas d'essence jeune");

            for (int i = 0; i < 20 && !plant.isMaxAge(state); i++) {
                plant.performBonemeal(level, level.getRandom(), pos, state);
                state = level.getBlockState(pos);
            }
            helper.assertTrue(plant.isMaxAge(state), crop.cropName() + " : arrive a maturite (age " + plant.getAge(state) + ")");

            List<ItemStack> drops = Block.getDrops(state, level, pos, null);
            int essences = count(drops, MysticalProbe.essence(crop));
            int seedsBack = count(drops, MysticalProbe.seeds(crop));
            helper.assertTrue(essences >= 1 && essences <= 2, crop.cropName() + " : 1 ou 2 essences, pas " + essences + " " + drops);
            helper.assertTrue(seedsBack >= 1 && seedsBack <= 2, crop.cropName() + " : 1 ou 2 graines, pas " + seedsBack + " " + drops);
        }
        helper.succeed();
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * L'autel d'infusion (recette generee par Mystical Agriculture) : 4 ressources et 4 essences du palier autour de la graine de prosperite ;
     * autour de la graine stellaire de fabrication pour l'astralium, et pas l'inverse.
     */
    @GameTest(template = "empty")
    public static void infusionAltarMakesEverySeed(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        for (PikoCrops.Crop crop : PikoCrops.ALL) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MysticalCompat.MOD_ID, crop.cropName() + "_seeds_infusion");
            var holder = level.getRecipeManager().byKey(id);
            helper.assertTrue(holder.isPresent(), "recette d'infusion " + id);
            @SuppressWarnings("unchecked")
            Recipe<CraftingInput> recipe = (Recipe<CraftingInput>) holder.get().value();
            Item own = crop.stellar() ? PikoItems.STELLAR_SEED_BASE.get() : prosperitySeedBase();
            Item other = crop.stellar() ? prosperitySeedBase() : PikoItems.STELLAR_SEED_BASE.get();
            helper.assertTrue(recipe.matches(altar(crop, own), level), crop.seedsPath() + " : se fait autour de " + own);
            helper.assertFalse(recipe.matches(altar(crop, other), level), crop.seedsPath() + " : ne se fait pas autour de " + other);
            helper.assertTrue(ItemStack.isSameItem(recipe.getResultItem(level.registryAccess()), new ItemStack(MysticalProbe.seeds(crop))),
                    crop.seedsPath() + " : resultat");
        }
        helper.succeed();
    }

    /** Le contenu de l'autel : la graine de base au centre (case 0), puis ressource et essence en alternance. */
    private static CraftingInput altar(PikoCrops.Crop crop, Item seedBase) {
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(seedBase));
        for (int i = 0; i < 4; i++) {
            items.add(new ItemStack(crop.result().get()));
            items.add(new ItemStack(MysticalProbe.tierEssence(crop)));
        }
        return CraftingInput.of(3, 3, items);
    }

    /** A l'etabli : 8 essences en anneau (9 pour l'astralium) donnent la ressource, au rendement valide. */
    @GameTest(template = "empty")
    public static void essencesCraftIntoResources(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        for (PikoCrops.Crop crop : PikoCrops.ALL) {
            ItemStack essence = new ItemStack(MysticalProbe.essence(crop));
            List<ItemStack> grid = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                grid.add(i == 4 && crop.essences() == 8 ? ItemStack.EMPTY : essence.copy());
            }
            CraftingInput input = CraftingInput.of(3, 3, grid);
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(recipe.isPresent(), crop.essencePath() + " : recette a l'etabli");
            helper.assertValueEqual(recipe.get().id(), Piko.id("mystical/" + crop.name() + "_from_essence"), crop.essencePath() + " : recette");
            ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
            helper.assertTrue(result.is(crop.result().get()), crop.essencePath() + " : donne " + crop.result().get() + ", pas " + result);
            helper.assertValueEqual(result.getCount(), crop.count(), crop.essencePath() + " : quantite");
        }
        helper.succeed();
    }

    /** La graine stellaire de fabrication : graine de prosperite, 2 lingots d'astralium, 2 noyaux stellaires. */
    @GameTest(template = "empty")
    public static void stellarSeedBaseIsCraftable(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        ItemStack core = new ItemStack(PikoItems.STELLAR_CORE.get());
        ItemStack ingot = new ItemStack(PikoItems.ASTRALIUM_INGOT.get());
        CraftingInput input = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, core, ItemStack.EMPTY, ingot, new ItemStack(prosperitySeedBase()),
                ingot, ItemStack.EMPTY, core, ItemStack.EMPTY));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent(), "recette de la graine stellaire de fabrication");
        helper.assertTrue(recipe.get().value().assemble(input, level.registryAccess()).is(PikoItems.STELLAR_SEED_BASE.get()), "resultat");
        helper.succeed();
    }

    /**
     * Celestium et eclat celeste au palier 5, comme la nebulite et l'astralium que demande le portail de Stellaria ; aucune graine ne
     * donne un alliage de boss ni un objet de boss (anti-but « sauter un boss »). La liste suffit : ce test tourne avec et sans Mystical
     * Agriculture.
     */
    @GameTest(template = "empty")
    public static void stellariaSeedsDoNotSkipABoss(GameTestHelper helper) {
        helper.assertValueEqual(PikoCrops.byName("celestium").tier(), 5, "celestium : palier");
        helper.assertValueEqual(PikoCrops.byName("celestium").result().get(), PikoItems.CELESTIUM_INGOT.get(), "celestium : ressource");
        helper.assertValueEqual(PikoCrops.byName("celestial_shard").tier(), 5, "eclat celeste : palier");
        helper.assertValueEqual(PikoCrops.byName("celestial_shard").result().get(), PikoItems.CELESTIAL_SHARD.get(), "eclat celeste : ressource");
        helper.assertTrue(new ItemStack(PikoItems.CELESTIAL_SHARD.get()).is(PikoCrops.byName("celestial_shard").material()),
                "l'eclat celeste porte le tag de sa graine");
        List<Item> bossItems = List.of(PikoItems.ARDENT_CELESTIUM_INGOT.get(), PikoItems.AURORIUM_INGOT.get(), PikoItems.ABYSSIUM_INGOT.get(),
                PikoItems.GUARDIAN_CORE.get());
        for (PikoCrops.Crop crop : PikoCrops.ALL) {
            helper.assertFalse(bossItems.contains(crop.result().get()), crop.cropName() + " ne donne pas un objet ou un alliage de boss");
        }
        helper.succeed();
    }

    /** Sans Mystical Agriculture, ses recettes dans Piko sont ecartees par leur condition, et ses objets n'existent pas. */
    @GameTest(template = "empty")
    public static void withoutMysticalNothingIsLoaded(GameTestHelper helper) {
        if (MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        var recipes = helper.getLevel().getRecipeManager();
        helper.assertFalse(recipes.byKey(Piko.id("mystical/stellar_seed_base")).isPresent(), "pas de recette de la graine stellaire");
        for (PikoCrops.Crop crop : PikoCrops.ALL) {
            helper.assertFalse(recipes.byKey(Piko.id("mystical/" + crop.name() + "_from_essence")).isPresent(), crop.name() + " : pas de recette");
            helper.assertFalse(MysticalCompat.exists(crop.seedsPath()), crop.seedsPath() + " absente");
        }
        helper.succeed();
    }
}
