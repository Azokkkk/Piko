package fr.piko.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.AuroraVinesBlock;
import fr.piko.stellaria.DecorBlock;
import fr.piko.stellaria.StellariaFeatures;
import fr.piko.stellaria.TallDecorBlock;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Details de Stellaria : statue de deux blocs, vignes d'aurore, familles de construction, asteroides et dessous des
 * iles, batiments garnis des nouveaux blocs, modeles en voxels.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellariaDecorGameTests {

    /** La statue occupe deux blocs ; casser le haut fait tomber le tout, et une seule statue. */
    @GameTest(template = "empty5")
    public static void statueStandsTwoBlocksTall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.setBlock(new BlockPos(2, 0, 2), Blocks.STONE);
        BlockState state = PikoBlocks.STAR_STATUE.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.EAST);
        level.setBlock(lower, state, 3);
        state.getBlock().setPlacedBy(level, lower, state, null, ItemStack.EMPTY);
        BlockState upper = level.getBlockState(lower.above());
        helper.assertTrue(upper.is(PikoBlocks.STAR_STATUE.get()) && upper.getValue(TallDecorBlock.HALF) == DoubleBlockHalf.UPPER,
                "le haut de la statue est pose");
        helper.assertTrue(upper.getValue(DecorBlock.FACING) == Direction.EAST, "les deux moities regardent du meme cote");
        level.destroyBlock(lower.above(), true);
        helper.assertTrue(level.getBlockState(lower).isAir(), "le bas tombe avec le haut");
        helper.runAfterDelay(2, () -> {
            int statues = level.getEntitiesOfClass(ItemEntity.class, new AABB(lower).inflate(3)).stream()
                    .filter(item -> item.getItem().is(PikoItems.STAR_STATUE.get())).mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(statues == 1, "une seule statue tombe : " + statues);
            helper.succeed();
        });
    }

    /** Les vignes pendent, le dernier segment est le bout ; sans support elles tombent ; on y grimpe. */
    @GameTest(template = "empty5")
    public static void auroraVinesHangAndClimb(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 4, 2), PikoBlocks.ASTRAL_STONE.get());
        BlockState vine = PikoBlocks.AURORA_VINES.get().defaultBlockState();
        helper.setBlock(new BlockPos(2, 3, 2), vine);
        helper.setBlock(new BlockPos(2, 2, 2), vine);
        helper.setBlock(new BlockPos(2, 1, 2), vine);
        helper.assertTrue(!helper.getBlockState(new BlockPos(2, 3, 2)).getValue(AuroraVinesBlock.TIP), "le haut n'est pas le bout");
        helper.assertTrue(helper.getBlockState(new BlockPos(2, 1, 2)).getValue(AuroraVinesBlock.TIP), "le dernier segment est le bout");
        helper.assertTrue(vine.is(BlockTags.CLIMBABLE), "on grimpe aux vignes");
        helper.assertTrue(!vine.canSurvive(helper.getLevel(), helper.absolutePos(new BlockPos(0, 2, 0))), "pas de vigne sans support");
        helper.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);
        helper.succeedWhen(() -> {
            for (int y = 1; y <= 3; y++) {
                helper.assertBlockNotPresent(PikoBlocks.AURORA_VINES.get(), new BlockPos(2, y, 2));
            }
        });
    }

    /** Murets raccordes, familles dans les bons tags, recettes d'etabli et de tailleur de pierre. */
    @GameTest(template = "empty5")
    public static void buildingFamiliesWork(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 2), PikoBlocks.SANCTUARY_BRICK_WALL.get());
        helper.setBlock(new BlockPos(2, 1, 2), PikoBlocks.SANCTUARY_BRICK_WALL.get());
        helper.assertTrue(helper.getBlockState(new BlockPos(1, 1, 2)).getValue(WallBlock.EAST_WALL) != WallSide.NONE, "les murets se raccordent");
        helper.setBlock(new BlockPos(1, 1, 4), PikoBlocks.STARWOOD_FENCE.get());
        helper.setBlock(new BlockPos(2, 1, 4), PikoBlocks.STARWOOD_FENCE.get());
        helper.assertTrue(helper.getBlockState(new BlockPos(1, 1, 4)).getValue(FenceBlock.EAST), "les barrieres se raccordent");
        helper.assertTrue(PikoBlocks.ASTRAL_STONE_STAIRS.get().defaultBlockState().is(BlockTags.STAIRS), "escalier");
        helper.assertTrue(PikoBlocks.ASTRAL_BRICK_SLAB.get().defaultBlockState().is(BlockTags.SLABS), "dalle");
        helper.assertTrue(PikoBlocks.ASTRAL_STONE_WALL.get().defaultBlockState().is(BlockTags.WALLS), "muret");
        helper.assertTrue(PikoBlocks.STARWOOD_DOOR.get().defaultBlockState().is(BlockTags.WOODEN_DOORS), "porte en bois");
        helper.assertTrue(PikoBlocks.STARWOOD_TRAPDOOR.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE), "trappe a la hache");
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : new String[] {"astral_stone_stairs", "sanctuary_brick_wall", "starwood_door", "starwood_fence",
                "astral_brick_slab_from_astral_bricks_stonecutting", "sanctuary_pillar_from_sanctuary_bricks_stonecutting",
                "polished_astral_stone", "cracked_sanctuary_bricks", "chiseled_sanctuary_bricks", "telescope", "orrery", "star_statue"}) {
            helper.assertTrue(recipes.byKey(Piko.id(id)).isPresent(), "recette " + id);
        }
        helper.succeed();
    }

    /** Un asteroide se forme dans le vide (et pas dans une ile) ; des vignes ou un cristal pendent sous un plafond. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void asteroidsAndUndersides(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        BlockPos sky = helper.absolutePos(BlockPos.ZERO).above(130);
        boolean grown = place(StellariaFeatures.ASTEROID.get(), level, sky, 5);
        helper.assertTrue(grown, "l'asteroide se forme dans le vide");
        int rock = 0;
        for (BlockPos pos : BlockPos.betweenClosed(sky.offset(-6, -6, -6), sky.offset(6, 6, 6))) {
            if (level.getBlockState(pos).is(PikoBlocks.ASTRAL_STONE.get()) || level.getBlockState(pos).is(PikoBlocks.STELLAR_GRASS.get())) {
                rock++;
            }
        }
        helper.assertTrue(rock >= 20, "un vrai rocher : " + rock + " blocs");
        helper.assertTrue(!place(StellariaFeatures.ASTEROID.get(), level, sky, 6), "pas d'asteroide dans un rocher");
        // Plafond de pierre astrale : la face du dessous porte vignes ou cristal
        BlockPos ceiling = helper.absolutePos(BlockPos.ZERO).above(160);
        level.setBlock(ceiling, PikoBlocks.ASTRAL_STONE.get().defaultBlockState(), 2);
        boolean hung = StellariaFeatures.UNDERSIDE.get().hang(level, ceiling.below(), RandomSource.create(1));
        BlockState below = level.getBlockState(ceiling.below());
        helper.assertTrue(hung && (below.is(PikoBlocks.AURORA_VINES.get()) || below.is(PikoBlocks.SKY_CRYSTAL.get())), "sous le plafond");
        for (BlockPos pos : BlockPos.betweenClosed(sky.offset(-7, -7, -7), sky.offset(7, 7, 7))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos pos : BlockPos.betweenClosed(ceiling.below(9), ceiling)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    /** L'observatoire a ses instruments, la halte ses barrieres raccordees et son feu, l'epave fume encore. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void buildingsUseTheNewBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(BlockPos.ZERO).above(175);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-30, -3, -10), center.offset(30, -1, 10))) {
            level.setBlock(pos, PikoBlocks.STELLAR_GRASS.get().defaultBlockState(), 2);
        }
        BlockPos observatory = center.offset(-18, 0, 0), outpost = center, wreck = center.offset(18, 0, 0);
        helper.assertTrue(place(StellariaFeatures.OBSERVATORY.get(), level, observatory, 2), "l'observatoire se pose");
        helper.assertTrue(place(StellariaFeatures.OUTPOST.get(), level, outpost, 2), "la halte se pose");
        helper.assertTrue(place(StellariaFeatures.WRECK.get(), level, wreck, 2), "l'epave se pose");
        helper.assertTrue(count(level, observatory, 7, PikoBlocks.TELESCOPE.get().defaultBlockState()) >= 1, "telescope de l'observatoire");
        helper.assertTrue(count(level, observatory, 7, PikoBlocks.ORRERY.get().defaultBlockState()) == 1, "planetaire de l'observatoire");
        helper.assertTrue(count(level, observatory, 7, PikoBlocks.ASTRAL_BRICK_WALL.get().defaultBlockState()) >= 5, "colonnes en murets");
        boolean linked = false;
        for (BlockPos pos : BlockPos.betweenClosed(outpost.offset(-4, 0, -4), outpost.offset(4, 0, 4))) {
            BlockState state = level.getBlockState(pos);
            linked |= state.is(PikoBlocks.STARWOOD_FENCE.get()) && (state.getValue(FenceBlock.EAST) || state.getValue(FenceBlock.NORTH));
        }
        helper.assertTrue(linked, "les barrieres de la halte se raccordent");
        helper.assertTrue(level.getBlockState(outpost.offset(-2, 0, 3)).is(Blocks.SOUL_CAMPFIRE), "feu de camp d'ame");
        boolean smoke = false;
        for (BlockPos pos : BlockPos.betweenClosed(wreck.offset(-10, -3, -10), wreck.offset(10, 4, 10))) {
            BlockState state = level.getBlockState(pos);
            smoke |= state.is(Blocks.CAMPFIRE) && state.getValue(CampfireBlock.SIGNAL_FIRE);
        }
        helper.assertTrue(smoke, "l'epave fume");
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(center).inflate(32)).forEach(net.minecraft.world.entity.Mob::discard);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-31, -4, -11), center.offset(31, 10, 11))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    /**
     * Le controleur du portail (machine sculptee, pas un cube plein) ne cache plus les faces du cadre a cote de lui : on
     * ne voit plus a travers le bas de l'anneau. Son socle plein cache toujours le sol dessous.
     */
    @GameTest(template = "empty5")
    public static void portalControllerDoesNotHideItsFrame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = new BlockPos(2, 0, 2), controller = new BlockPos(2, 1, 2), frame = new BlockPos(1, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(controller, PikoBlocks.STELLAR_PORTAL_CONTROLLER.get());
        helper.setBlock(frame, PikoBlocks.STELLAR_PORTAL_FRAME.get());
        helper.assertTrue(net.minecraft.world.level.block.Block.shouldRenderFace(helper.getBlockState(frame), level, helper.absolutePos(frame),
                Direction.EAST, helper.absolutePos(controller)), "le cadre dessine sa face contre le controleur");
        helper.assertTrue(!net.minecraft.world.level.block.Block.shouldRenderFace(helper.getBlockState(floor), level, helper.absolutePos(floor),
                Direction.UP, helper.absolutePos(controller)), "le socle du controleur cache toujours le sol");
        for (var machine : java.util.List.of(PikoBlocks.CRUSHER, PikoBlocks.TELEPORTER, PikoBlocks.STORAGE_CONTROLLER)) {
            var shape = machine.get().defaultBlockState().getOcclusionShape(level, BlockPos.ZERO);
            helper.assertTrue(!net.minecraft.world.level.block.Block.isShapeFullBlock(shape), machine.getId() + " : pas un cube plein");
        }
        helper.succeed();
    }

    /**
     * Les modeles en voxels sont valides pour Minecraft : elements dans [-16, 32], au moins une face
     * chacun ; la baleine a un corps et une queue articulee.
     */
    @GameTest(template = "empty")
    public static void voxelModelsAreValid(GameTestHelper helper) {
        for (String model : new String[] {"block/decor/star_statue_lower", "block/decor/star_statue_upper", "block/decor/telescope",
                "block/decor/orrery", "item/decor/star_statue"}) {
            JsonObject json = read("/assets/piko/models/" + model + ".json");
            helper.assertTrue(json != null, "modele " + model);
            JsonArray elements = json.getAsJsonArray("elements");
            helper.assertTrue(elements.size() > 20, model + " : " + elements.size() + " paves");
            for (JsonElement element : elements) {
                JsonObject e = element.getAsJsonObject();
                for (String key : new String[] {"from", "to"}) {
                    for (JsonElement c : e.getAsJsonArray(key)) {
                        helper.assertTrue(c.getAsFloat() >= -16 && c.getAsFloat() <= 32, model + " : coordonnee hors limites");
                    }
                }
                helper.assertTrue(!e.getAsJsonObject("faces").isEmpty(), model + " : pave sans face");
            }
        }
        JsonObject whale = read("/assets/piko/voxels/sky_whale.json");
        helper.assertTrue(whale != null, "baleine voxel");
        int parts = 0;
        for (JsonElement part : whale.getAsJsonArray("parts")) {
            String name = part.getAsJsonObject().get("name").getAsString();
            helper.assertTrue(part.getAsJsonObject().getAsJsonArray("boxes").size() > 10, "partie " + name + " garnie");
            parts += name.equals("body") || name.equals("tail") ? 1 : 0;
        }
        helper.assertTrue(parts == 2, "corps et queue");
        helper.assertTrue(whale.getAsJsonArray("palette").size() >= 8, "palette de la baleine");
        helper.succeed();
    }

    private static boolean place(Feature<NoneFeatureConfiguration> feature, ServerLevel level, BlockPos pos, long seed) {
        return feature.place(new FeaturePlaceContext<>(java.util.Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), pos, NoneFeatureConfiguration.INSTANCE));
    }

    private static int count(ServerLevel level, BlockPos center, int radius, BlockState wanted) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 6, radius))) {
            n += level.getBlockState(pos).is(wanted.getBlock()) ? 1 : 0;
        }
        return n;
    }

    /** Fichier JSON des ressources du mod (null s'il manque ou n'est pas du JSON). */
    private static JsonObject read(String path) {
        try (InputStream in = Piko.class.getResourceAsStream(path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }
}
