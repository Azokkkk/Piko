package fr.pikofarm.test;

import fr.piko.api.machine.MachineTier;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.logic.ChamberShape;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.chamber.FusionChamberBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** La chambre de fusion : ses coeurs, ses vitres et sa forme, dans le gabarit vide de 5 x 5 x 5. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChamberGameTests {
    /** Le cube en (1..3, 1..3, 1..3), son centre en (2, 2, 2) ; le controleur au centre de la face nord, tourne vers le nord. */
    static final BlockPos CENTER = new BlockPos(2, 2, 2);
    static final BlockPos CONTROLLER = new BlockPos(2, 2, 1);
    /** Devant le controleur, hors du cube : la place du reseau ou de la baie a modules. */
    static final BlockPos FRONT = new BlockPos(2, 2, 0);

    private ChamberGameTests() {}

    /** Le cube de coeurs {@code core}, ses cinq vitres et son controleur ; le controleur relit la forme a son premier tick. */
    static FusionChamberBlockEntity build(GameTestHelper helper, Block core) {
        for (BlockPos pos : ChamberShape.positions(CENTER)) {
            switch (ChamberShape.role(CENTER, pos)) {
                case CORE -> helper.setBlock(pos, core);
                case FACE -> helper.setBlock(pos, pos.equals(CONTROLLER) ? controller(Direction.NORTH) : FarmBlocks.CONTAINMENT_GLASS.get().defaultBlockState());
                default -> {}
            }
        }
        return (FusionChamberBlockEntity) helper.getBlockEntity(CONTROLLER);
    }

    static BlockState controller(Direction facing) {
        return FarmBlocks.FUSION_CHAMBER.get().defaultBlockState().setValue(FusionChamberBlock.FACING, facing);
    }

    /** 20 coeurs de cuivre, 5 vitres et le controleur forment la chambre, au palier de base. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void copperChamberForms(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(chamber.formed(), "la chambre est formee ; defaut " + chamber.defect());
            helper.assertTrue(helper.getBlockState(CONTROLLER).getValue(FusionChamberBlock.FORMED), "l'etat de bloc le dit");
            helper.assertValueEqual(chamber.tier(), MachineTier.BASE, "palier de base");
            helper.assertTrue(chamber.defect().isEmpty(), "aucun defaut");
            helper.succeed();
        });
    }

    /** R50 et chaque coeur porte son palier ; celui de la chambre est le plus faible : 19 coeurs cosmiques et 1 d'acier donnent l'avance. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void weakestCoreSetsTheTier(GameTestHelper helper) {
        helper.assertValueEqual(List.of(FarmBlocks.COPPER_MACHINE_CORE.get().tier(), FarmBlocks.STEEL_MACHINE_CORE.get().tier(),
                FarmBlocks.COSMIC_MACHINE_CORE.get().tier(), FarmBlocks.STELLAR_MACHINE_CORE.get().tier()), List.of(MachineTier.values()),
                "un coeur par palier");
        FusionChamberBlockEntity chamber = build(helper, FarmBlocks.COSMIC_MACHINE_CORE.get());
        helper.setBlock(new BlockPos(3, 3, 3), FarmBlocks.STEEL_MACHINE_CORE.get());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(chamber.formed(), "formee ; defaut " + chamber.defect());
            helper.assertValueEqual(chamber.tier(), MachineTier.ADVANCED, "le coeur d'acier fixe le palier");
            helper.assertValueEqual(chamber.getEnergy().getMaxEnergyStored(), fr.pikofarm.logic.ChamberMath.capacity(MachineTier.ADVANCED),
                    "la reserve du palier avance");
            helper.assertValueEqual(helper.getBlockState(CONTROLLER).getValue(MachineTier.PROPERTY), MachineTier.ADVANCED, "la bande du controleur suit");
            helper.succeed();
        });
    }

    /** Review Focus 2 : une forme presque juste ne se forme pas, et la chambre nomme son premier defaut. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void chamberNamesItsFirstDefect(GameTestHelper helper) {
        Block core = FarmBlocks.COPPER_MACHINE_CORE.get();
        Block glass = FarmBlocks.CONTAINMENT_GLASS.get();
        FusionChamberBlockEntity chamber = build(helper, core);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(chamber.validate().isEmpty() && chamber.formed(), "la forme juste");
            BlockPos face = new BlockPos(2, 2, 3), edge = new BlockPos(1, 1, 2), corner = new BlockPos(3, 3, 3);
            // deux controleurs : une vitre devient un controleur
            helper.setBlock(face, controller(Direction.SOUTH));
            defect(helper, chamber, "gui.pikofarm.chamber.defect.controllers", face);
            helper.setBlock(face, glass);
            // une vitre sur une arete
            helper.setBlock(edge, glass);
            defect(helper, chamber, "gui.pikofarm.chamber.defect.core", edge);
            helper.setBlock(edge, core);
            // un coeur au centre
            helper.setBlock(CENTER, core);
            defect(helper, chamber, "gui.pikofarm.chamber.defect.center", CENTER);
            helper.setBlock(CENTER, Blocks.AIR);
            // un controleur sur un coin
            helper.setBlock(corner, controller(Direction.NORTH));
            defect(helper, chamber, "gui.pikofarm.chamber.defect.misplaced", corner);
            helper.setBlock(corner, core);
            helper.assertTrue(chamber.validate().isEmpty() && chamber.formed(), "la forme rendue se reforme");
            helper.succeed();
        });
    }

    /** Le premier defaut est {@code key} en {@code relative} (ses coordonnees dans le monde), et la chambre est defaite. */
    static void defect(GameTestHelper helper, fr.pikofarm.machine.chamber.ShellMachineBlockEntity chamber, String key, BlockPos relative) {
        Optional<Component> defect = chamber.validate();
        BlockPos at = helper.absolutePos(relative);
        boolean named = defect.isPresent() && defect.get().getContents() instanceof TranslatableContents t && t.getKey().equals(key)
                && List.of(t.getArgs()).equals(List.of(at.getX(), at.getY(), at.getZ()));
        helper.assertTrue(named, "le defaut " + key + " en " + at + " ; obtenu " + defect);
        helper.assertFalse(chamber.formed(), "la chambre est defaite : " + key);
        helper.assertTrue(chamber.defect().equals(defect), "l'ecran garde le defaut");
    }

    /** la chambre relit sa forme toutes les 20 ticks, pas a chaque tick : un coeur casse la defait a la relecture suivante. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void chamberRechecksEveryTwentyTicks(GameTestHelper helper) {
        Block copper = FarmBlocks.COPPER_MACHINE_CORE.get();
        FusionChamberBlockEntity chamber = build(helper, copper);
        BlockPos core = new BlockPos(1, 1, 1);
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(chamber.formed(), "formee");
            helper.setBlock(core, Blocks.AIR);
        });
        helper.runAtTickTime(26, () -> helper.assertTrue(chamber.formed(), "pas de relecture a chaque tick"));
        helper.runAtTickTime(50, () -> {
            helper.assertFalse(chamber.formed(), "defaite a la relecture suivante");
            helper.assertFalse(helper.getBlockState(CONTROLLER).getValue(FusionChamberBlock.FORMED), "l'etat de bloc aussi");
            helper.setBlock(core, copper);
        });
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(chamber.formed(), "reformee");
            helper.succeed();
        });
    }

    /** un clic droit sur le controleur relit la forme tout de suite. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void rightClickRechecks(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(chamber.formed(), "formee");
            helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
            helper.useBlock(CONTROLLER, helper.makeMockPlayer(GameType.SURVIVAL));
            helper.assertFalse(chamber.formed(), "le clic droit la defait aussitot");
            helper.succeed();
        });
    }

    /** R50 et les recettes des coeurs (celui d'avant, le metal et le circuit du kit de palier de Piko de meme niveau), de la vitre et du controleur. */
    @GameTest(template = "empty")
    public static void coresAndGlassHaveRecipes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ShapedRecipe copper = shaped(helper, PikoFarm.id("copper_machine_core"));
        helper.assertTrue(copper.getResultItem(registries).is(FarmBlocks.COPPER_MACHINE_CORE.get().asItem()) && copper.getResultItem(registries).getCount() == 4,
                "4 coeurs de cuivre");
        helper.assertValueEqual(count(copper, Items.COPPER_INGOT), 4, "4 lingots de cuivre");
        helper.assertValueEqual(count(copper, Items.IRON_INGOT), 4, "4 lingots de fer");
        helper.assertValueEqual(count(copper, item("piko", "machine_frame")), 1, "un chassis de machine");
        String[][] tiers = {{"steel_machine_core", "copper_machine_core", "advanced"}, {"cosmic_machine_core", "steel_machine_core", "elite"},
                {"stellar_machine_core", "cosmic_machine_core", "ultimate"}};
        for (String[] tier : tiers) {
            ShapedRecipe recipe = shaped(helper, PikoFarm.id(tier[0]));
            // le kit de Piko, une recette d'ingenierie (piko:engineering) : ICI / PMP / ICI, le metal en 0 et le circuit en 1
            var kit = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("piko", "engineering/" + tier[2] + "_tier_kit"))
                    .orElseThrow(() -> new net.minecraft.gametest.framework.GameTestAssertException("le kit " + tier[2] + " de Piko")).value();
            Item metal = kit.getIngredients().get(0).getItems()[0].getItem();
            Item circuit = kit.getIngredients().get(1).getItems()[0].getItem();
            helper.assertTrue(recipe.getResultItem(registries).is(item("pikofarm", tier[0])) && recipe.getResultItem(registries).getCount() == 4,
                    "4 coeurs " + tier[0]);
            helper.assertValueEqual(count(recipe, item("pikofarm", tier[1])), 4, tier[0] + " : 4 coeurs d'avant");
            helper.assertValueEqual(count(recipe, metal), 4, tier[0] + " : 4 du metal du kit");
            helper.assertValueEqual(count(recipe, circuit), 1, tier[0] + " : le circuit du kit");
        }
        ShapedRecipe glass = shaped(helper, PikoFarm.id("containment_glass"));
        helper.assertTrue(glass.getResultItem(registries).is(FarmBlocks.CONTAINMENT_GLASS.get().asItem()) && glass.getResultItem(registries).getCount() == 4,
                "4 vitres");
        helper.assertValueEqual(count(glass, Items.MAGENTA_DYE), 1, "une teinture magenta");
        ShapedRecipe controller = shaped(helper, PikoFarm.id("fusion_chamber"));
        helper.assertTrue(controller.getResultItem(registries).is(FarmBlocks.FUSION_CHAMBER.get().asItem()), "le controleur");
        helper.assertValueEqual(List.of(count(controller, item("piko", "machine_frame")), count(controller, item("piko", "advanced_circuit")),
                count(controller, FarmBlocks.CONTAINMENT_GLASS.get().asItem()), count(controller, Items.COPPER_INGOT)), List.of(1, 1, 2, 4),
                "chassis, circuit avance, 2 vitres, 4 lingots de cuivre");
        helper.succeed();
    }

    private static ShapedRecipe shaped(GameTestHelper helper, ResourceLocation id) {
        var holder = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof ShapedRecipe, "une recette d'etabli " + id);
        return (ShapedRecipe) holder.value();
    }

    private static int count(ShapedRecipe recipe, Item item) {
        ItemStack stack = new ItemStack(item);
        return (int) recipe.getIngredients().stream().filter(i -> !i.isEmpty() && i.test(stack)).count();
    }

    private static Item item(String namespace, String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }
    /**
     * Revue finale un tuyau d'objets de Piko pose contre un coeur avant la fin du cube se relie quand la chambre se
     * forme (le tuyau ne relit ses cotes qu'a la mise a jour de ses voisins).
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void pipeOnShellConnectsWhenChamberForms(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        helper.setBlock(pipe, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("piko", "copper_item_pipe")));
        FusionChamberBlockEntity chamber = build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(chamber.formed(), "formee ; defaut " + chamber.defect());
            helper.assertTrue(helper.getBlockState(pipe).toString().contains("east=connected"),
                    "le tuyau se relie au coeur : " + helper.getBlockState(pipe));
            helper.succeed();
        });
    }

    /** Revue finale le controleur casse, un cache de capacite branche sur la coque ne garde pas l'ancienne poignee. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void brokenControllerClearsShellCapabilities(GameTestHelper helper) {
        build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        var cache = net.neoforged.neoforge.capabilities.BlockCapabilityCache.create(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, helper.getLevel(),
                helper.absolutePos(new BlockPos(3, 3, 3)), Direction.EAST);
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(cache.getCapability() != null, "la coque formee porte les objets");
            helper.setBlock(CONTROLLER, Blocks.AIR);
            helper.assertTrue(cache.getCapability() == null, "controleur casse : la coque ne porte plus rien");
            helper.succeed();
        });
    }

    /** Revue finale le controleur tourne a la cle, l'ancienne coque ne garde pas ses poignees. */
    @GameTest(template = "empty5", timeoutTicks = 80)
    public static void turnedControllerClearsOldShell(GameTestHelper helper) {
        build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        var cache = net.neoforged.neoforge.capabilities.BlockCapabilityCache.create(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, helper.getLevel(),
                helper.absolutePos(new BlockPos(1, 1, 3)), Direction.SOUTH);
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(cache.getCapability() != null, "la coque formee porte les objets");
            helper.setBlock(CONTROLLER, controller(Direction.SOUTH));
        });
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(cache.getCapability() == null, "controleur tourne : l'ancienne coque ne porte plus rien");
            helper.succeed();
        });
    }
    /**
     * la forme generalisee exige un palier de coeur (le fabricateur Piko : l'ultime) ; un coeur cosmique parmi les stellaires est
     * nomme, et la meme forme sans exigence se forme.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void weakCoreIsNamedWhenTierIsRequired(GameTestHelper helper) {
        build(helper, FarmBlocks.STELLAR_MACHINE_CORE.get());
        BlockPos weak = new BlockPos(3, 3, 3);
        helper.setBlock(weak, FarmBlocks.COSMIC_MACHINE_CORE.get());
        fr.pikofarm.machine.chamber.ChamberStructure.Result strict = fr.pikofarm.machine.chamber.ChamberStructure.check(helper.getLevel(),
                helper.absolutePos(CONTROLLER), Direction.NORTH, block -> block instanceof FusionChamberBlock, MachineTier.ULTIMATE);
        BlockPos at = helper.absolutePos(weak);
        boolean named = strict.defect().isPresent() && strict.defect().get().getContents() instanceof TranslatableContents t
                && t.getKey().equals("gui.pikofarm.chamber.defect.core_tier") && List.of(t.getArgs()).equals(List.of(at.getX(), at.getY(), at.getZ()));
        helper.assertTrue(named && !strict.formed(), "le coeur trop faible est nomme : " + strict);
        fr.pikofarm.machine.chamber.ChamberStructure.Result loose = fr.pikofarm.machine.chamber.ChamberStructure.check(helper.getLevel(),
                helper.absolutePos(CONTROLLER), Direction.NORTH, block -> block instanceof FusionChamberBlock, MachineTier.BASE);
        helper.assertTrue(loose.formed() && loose.tier() == MachineTier.ELITE, "sans exigence, elle se forme au palier cosmique : " + loose);
        helper.succeed();
    }
}
