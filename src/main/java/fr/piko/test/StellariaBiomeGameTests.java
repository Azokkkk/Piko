package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaWoods;
import fr.piko.stellaria.FruitLeavesBlock;
import fr.piko.stellaria.HangingDecorator;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.StellariaBiomes;
import fr.piko.stellaria.StellariaFeatures;
import fr.piko.stellaria.StellariaStructures;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les dix biomes de Stellaria : presence, part de chacun dans le climat, liste partagee par les structures. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellariaBiomeGameTests {
    /** Les trois anciens biomes restent enregistres (les vieux mondes les gardent), puis les sept nouveaux. */
    @GameTest(template = "empty")
    public static void oldBiomesStillRegistered(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : StellariaBiomes.ALL) {
            helper.assertTrue(biomes.containsKey(key), key.location() + " absent");
        }
        helper.assertTrue(StellariaBiomes.ALL.size() == 10, "10 biomes");
        helper.assertTrue(StellariaBiomes.ALL.subList(0, 3).equals(List.of(Stellaria.STELLAR_MEADOWS, Stellaria.CRYSTAL_FIELDS, Stellaria.AURORA_GROVE)),
                "anciens d'abord");
        helper.succeed();
    }

    /** Chaque biome tient au moins 2 % des echantillons ; les trois biomes de contraste, entre 15 % et 35 % ensemble. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void climateSharesEveryBiome(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).get(Stellaria.NOISE);
        helper.assertTrue(settings != null, "reglages de bruit de Stellaria charges");
        RandomState random = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), 12345L);
        var source = MultiNoiseBiomeSource.createFromList(StellariaBiomes.parameters(registries.lookupOrThrow(Registries.BIOME)));
        Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>, Integer> counts = new HashMap<>();
        int total = 0;
        for (int i = 0; i < 128; i++) {
            for (int j = 0; j < 128; j++) {
                var biome = source.getNoiseBiome(QuartPos.fromBlock(i * 128), QuartPos.fromBlock(128), QuartPos.fromBlock(j * 128), random.sampler());
                counts.merge(biome.unwrapKey().orElseThrow(), 1, Integer::sum);
                total++;
            }
        }
        int contrast = 0;
        for (var key : StellariaBiomes.ALL) {
            int count = counts.getOrDefault(key, 0);
            helper.assertTrue(count >= total * 0.02, key.location() + " : part trop petite : " + 100.0 * count / total + " % (" + counts + ")");
            if (StellariaBiomes.CONTRAST.contains(key)) {
                contrast += count;
            }
        }
        double share = 100.0 * contrast / total;
        helper.assertTrue(share >= 15 && share <= 35, "biomes de contraste : " + share + " % (" + counts + ")");
        helper.succeed();
    }

    /** Le sanctuaire, l'abime, la couronne et le Cadran acceptent les dix biomes (les vieux mondes ne perdent rien). */
    @GameTest(template = "empty")
    public static void structuresAcceptEveryStellariaBiome(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var structures = registries.registryOrThrow(Registries.STRUCTURE);
        for (var structureKey : List.of(StellariaStructures.SANCTUARY, StellariaStructures.ABYSS, StellariaStructures.CELESTIAL_CROWN, StellariaStructures.STAR_DIAL)) {
            var structure = structures.get(structureKey);
            helper.assertTrue(structure != null, structureKey.location() + " absente");
            for (var biome : StellariaBiomes.ALL) {
                helper.assertTrue(structure.biomes().stream().anyMatch(holder -> holder.is(biome)),
                        structureKey.location() + " refuse " + biome.location());
            }
        }
        helper.succeed();
    }

    /** Garde : la dimension que le jeu charge (son JSON genere) utilise la table de StellariaBiomes, les dix biomes et les memes points. */
    @GameTest(template = "empty")
    public static void dimensionUsesBiomeTable(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var registries = server.registryAccess();
        var resource = server.getResourceManager().getResource(Piko.id("dimension/stellaria.json"));
        helper.assertTrue(resource.isPresent(), "piko:dimension/stellaria.json absent des ressources");
        net.minecraft.world.level.dimension.LevelStem stem;
        try (var reader = resource.get().openAsReader()) {
            var json = com.google.gson.JsonParser.parseReader(reader);
            var ops = net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, registries);
            stem = net.minecraft.world.level.dimension.LevelStem.CODEC.parse(ops, json).getOrThrow(IllegalStateException::new);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        helper.assertTrue(stem.generator().getBiomeSource() instanceof MultiNoiseBiomeSource, "source de biomes multi-bruit");
        // Les points ne sont pas accessibles : on compare les deux sources telles qu'elles s'ecrivent en JSON (biomes et points, dans l'ordre)
        var ops = net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, registries);
        var expectedSource = MultiNoiseBiomeSource.createFromList(StellariaBiomes.parameters(registries.lookupOrThrow(Registries.BIOME)));
        var actualJson = MultiNoiseBiomeSource.CODEC.codec().encodeStart(ops, (MultiNoiseBiomeSource) stem.generator().getBiomeSource()).getOrThrow(IllegalStateException::new);
        var expectedJson = MultiNoiseBiomeSource.CODEC.codec().encodeStart(ops, expectedSource).getOrThrow(IllegalStateException::new);
        helper.assertTrue(actualJson.getAsJsonObject().getAsJsonArray("biomes").size() == 10, "la dimension liste dix biomes : " + actualJson);
        helper.assertTrue(actualJson.equals(expectedJson), "la dimension n'utilise pas StellariaBiomes.parameters : " + actualJson);
        helper.succeed();
    }
    /** Sable, neige et cendre d'etoile n'ont pas de gravite : au-dessus du vide ils restent en place (sinon les iles s'effondrent). */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void starGroundsDoNotFall(GameTestHelper helper) {
        var blocks = List.of(StellariaBiomeBlocks.STAR_SAND, StellariaBiomeBlocks.STAR_SNOW, StellariaBiomeBlocks.STAR_ASH);
        for (int i = 0; i < blocks.size(); i++) {
            helper.setBlock(new BlockPos(1 + i, 3, 2), blocks.get(i).get());
        }
        helper.runAfterDelay(40, () -> {
            for (int i = 0; i < blocks.size(); i++) {
                helper.assertBlockPresent(blocks.get(i).get(), new BlockPos(1 + i, 3, 2));
            }
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, helper.getBounds().inflate(2)).isEmpty(),
                    "un bloc tombe");
            helper.succeed();
        });
    }

    /** Les herbes de pierre donnent de la pierre astrale, l'herbe du neant la terre du neant, la glace d'etoile rien sans Toucher de soie. */
    @GameTest(template = "empty5")
    public static void grassesDropAstralStoneWithoutSilkTouch(GameTestHelper helper) {
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        BlockPos pos = new BlockPos(2, 2, 2);
        for (var grass : StellariaBiomeBlocks.STONE_GRASSES) {
            helper.setBlock(pos, grass.get());
            var drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null, null, pickaxe);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(PikoBlocks.ASTRAL_STONE.get().asItem()), grass.getId() + " : " + drops);
        }
        helper.setBlock(pos, StellariaBiomeBlocks.VOID_GRASS.get());
        var voidDrops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null, null, new ItemStack(Items.IRON_SHOVEL));
        helper.assertTrue(voidDrops.size() == 1 && voidDrops.get(0).is(StellariaBiomeBlocks.VOID_SOIL.get().asItem()), "herbe du neant : " + voidDrops);
        helper.setBlock(pos, StellariaBiomeBlocks.STAR_ICE.get());
        var ice = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null, null, pickaxe);
        helper.assertTrue(ice.isEmpty(), "glace d'etoile sans Toucher de soie : " + ice);
        helper.succeed();
    }

    /** Un cochon qui se tient sur de la braise d'astre se brule, comme sur du magma. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void emberAshBurnsWalkers(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), StellariaBiomeBlocks.EMBER_ASH.get());
            }
        }
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        // le cochon garde son IA : sans elle il ne se deplace pas et le bloc ne sent pas ses pas
        float start = pig.getHealth();
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(pig.getHealth() < start, "le cochon n'a pas ete brule : " + pig.getHealth());
            helper.succeed();
        });
    }

    /**
     * La pousse de saule lunaire pousse sur l'herbe lunaire comme sur l'herbe de l'Overworld (deux coups d'engrais : le stade, puis
     * l'arbre), mais pas sur le sable d'etoile. Sans plafond de barrieres ({@code skyAccess}) : l'arbre monte plus haut que la structure.
     */
    @GameTest(template = "empty7", timeoutTicks = 200, skyAccess = true)
    public static void moonwillowSaplingGrowsOnStellarAndOverworldSoil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var wood = StellariaWoods.MOONWILLOW;
        BlockPos sand = new BlockPos(5, 1, 1);
        helper.setBlock(sand, StellariaBiomeBlocks.STAR_SAND.get());
        helper.assertFalse(wood.sapling().get().defaultBlockState().canSurvive(level, helper.absolutePos(sand.above())),
                "la pousse tient sur le sable d'etoile");
        List<BlockPos> grounds = List.of(new BlockPos(1, 1, 1), new BlockPos(5, 1, 5));
        List<Block> soils = List.of(StellariaBiomeBlocks.MOONLIT_GRASS.get(), Blocks.GRASS_BLOCK);
        for (int i = 0; i < grounds.size(); i++) {
            helper.setBlock(grounds.get(i), soils.get(i));
            BlockPos sapling = grounds.get(i).above();
            // helper.setBlock ne verifie pas la survie, l'arbre ne regarde pas le sol : on verifie que la pousse y tient
            helper.assertTrue(wood.sapling().get().defaultBlockState().canSurvive(level, helper.absolutePos(sapling)),
                    "la pousse ne tient pas sur " + soils.get(i));
            helper.setBlock(sapling, wood.sapling().get());
            for (int step = 0; step < 2; step++) {
                BlockState state = helper.getBlockState(sapling);
                helper.assertTrue(state.getBlock() instanceof BonemealableBlock, soils.get(i) + " : plus de pousse a l'etape " + step + " : " + state);
                ((BonemealableBlock) state.getBlock()).performBonemeal(level, level.getRandom(), helper.absolutePos(sapling), state);
            }
            helper.assertBlockPresent(wood.log().get(), sapling);
            helper.assertBlockPresent(wood.log().get(), sapling.above());
        }
        helper.succeed();
    }

    /** La liane pend sous les feuilles du saule ; cueillie, elle donne 1 ou 2 lunebaies et s'eteint ; manger nourrit et donne la vision nocturne. */
    @GameTest(template = "empty5")
    public static void moonberriesHarvestAndFeed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos leaves = new BlockPos(2, 3, 2);
        BlockPos vine = new BlockPos(2, 2, 2);
        helper.setBlock(leaves, StellariaWoods.MOONWILLOW.leaves().get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        helper.setBlock(vine, StellariaBiomeBlocks.MOONBERRY_VINES.get().defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
        BlockPos abs = helper.absolutePos(vine);
        BlockState lit = helper.getBlockState(vine);
        helper.assertTrue(lit.canSurvive(level, abs), "la liane ne tient pas sous les feuilles du saule");
        helper.assertTrue(lit.getLightEmission() == 14, "avec ses baies, la liane eclaire a 14 : " + lit.getLightEmission());

        var player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("piko_moonberries".getBytes()), "piko_moonberries"));
        var result = lit.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
        helper.assertTrue(result.consumesAction(), "la cueillette ne fait rien : " + result);
        int picked = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2)).stream()
                .filter(item -> item.getItem().is(StellariaBiomeBlocks.MOONBERRIES.get())).mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(picked >= 1 && picked <= 2, "1 ou 2 lunebaies attendues : " + picked);
        BlockState bare = helper.getBlockState(vine);
        helper.assertTrue(bare.is(StellariaBiomeBlocks.MOONBERRY_VINES.get()) && !bare.getValue(BlockStateProperties.BERRIES),
                "la liane garde ses baies : " + bare);
        helper.assertTrue(bare.getLightEmission() == 0, "sans baies, la liane n'eclaire pas : " + bare.getLightEmission());

        ItemStack berries = new ItemStack(StellariaBiomeBlocks.MOONBERRIES.get());
        helper.assertTrue(berries.getUseDuration(player) == 16, "mangees vite (16 ticks) : " + berries.getUseDuration(player));
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0);
        berries.finishUsingItem(level, player);
        helper.assertTrue(player.getFoodData().getFoodLevel() == 12, "faim +2 : " + player.getFoodData().getFoodLevel());
        // saturation = faim x modificateur x 2 = 2 x 0,4 x 2
        helper.assertTrue(Math.abs(player.getFoodData().getSaturationLevel() - 1.6f) < 0.001f,
                "saturation 1,6 : " + player.getFoodData().getSaturationLevel());
        var vision = player.getEffect(MobEffects.NIGHT_VISION);
        helper.assertTrue(vision != null && vision.getDuration() == 200, "vision nocturne 10 s : " + vision);
        helper.succeed();
    }

    /**
     * Chaque bois : etiquettes de Minecraft sur les blocs et les objets (recettes vanilla, combustible), 4 planches par buche, escaliers
     * et dalle a l'etabli. Feuilles et pousse sont facultatives (le bois calcine n'en a pas).
     */
    @GameTest(template = "empty")
    public static void everyWoodSetIsComplete(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertFalse(StellariaWoods.ALL.isEmpty(), "aucun bois");
        for (var wood : StellariaWoods.ALL) {
            String name = wood.name();
            BlockState log = wood.log().get().defaultBlockState();
            helper.assertTrue(log.is(BlockTags.LOGS) && log.is(BlockTags.LOGS_THAT_BURN), name + " : buche hors de logs / logs_that_burn");
            helper.assertTrue(new ItemStack(wood.log().get()).is(ItemTags.LOGS_THAT_BURN), name + " : l'objet buche ne fait pas de charbon de bois");
            helper.assertTrue(wood.planks().get().defaultBlockState().is(BlockTags.PLANKS), name + " : planches hors de planks");
            helper.assertTrue(new ItemStack(wood.planks().get()).is(ItemTags.PLANKS), name + " : l'objet planches hors de planks");
            helper.assertTrue(wood.stairs().get().defaultBlockState().is(BlockTags.WOODEN_STAIRS), name + " : escalier hors de wooden_stairs");
            helper.assertTrue(wood.slab().get().defaultBlockState().is(BlockTags.WOODEN_SLABS), name + " : dalle hors de wooden_slabs");
            if (wood.leaves() != null) {
                helper.assertTrue(wood.leaves().get().defaultBlockState().is(BlockTags.LEAVES), name + " : feuilles hors de leaves");
                helper.assertTrue(new ItemStack(wood.leaves().get()).is(ItemTags.LEAVES), name + " : l'objet feuilles hors de leaves");
            }
            if (wood.sapling() != null) {
                helper.assertTrue(wood.sapling().get().defaultBlockState().is(BlockTags.SAPLINGS), name + " : pousse hors de saplings");
                helper.assertTrue(new ItemStack(wood.sapling().get()).is(ItemTags.SAPLINGS), name + " : l'objet pousse hors de saplings");
            }
            ItemStack planks = craft(level, CraftingInput.of(1, 1, List.of(new ItemStack(wood.log().get()))));
            helper.assertTrue(planks.is(wood.planks().get().asItem()) && planks.getCount() == 4, name + " : 1 buche -> " + planks);
            ItemStack p = new ItemStack(wood.planks().get());
            ItemStack e = ItemStack.EMPTY;
            ItemStack stairs = craft(level, CraftingInput.of(3, 3, List.of(p, e, e, p, p, e, p, p, p)));
            helper.assertTrue(stairs.is(wood.stairs().get().asItem()) && stairs.getCount() == 4, name + " : 6 planches en escalier -> " + stairs);
            ItemStack slab = craft(level, CraftingInput.of(3, 1, List.of(p, p, p)));
            helper.assertTrue(slab.is(wood.slab().get().asItem()) && slab.getCount() == 6, name + " : 3 planches en ligne -> " + slab);
        }
        helper.succeed();
    }

    /**
     * Le decorateur des rideaux : sous chaque feuille qui donne sur l'air, il pend 1 a maxLength feuilles, dont la distance au tronc est
     * juste (elles ne tombent pas) ; il s'arrete avant la distance 7, ou elles tomberaient. Avec un degagement de 1, rien ne pend de la
     * feuille voisine du tronc (le tronc reste visible).
     */
    @GameTest(template = "empty7")
    public static void hangingDecoratorKeepsLeavesAlive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState leaf = StellariaWoods.MOONWILLOW.leaves().get().defaultBlockState();
        // une buche, puis une branche de six feuilles en l'air : distances 1 a 6
        BlockPos log = helper.absolutePos(new BlockPos(0, 5, 3));
        level.setBlock(log, StellariaWoods.MOONWILLOW.log().get().defaultBlockState(), 2);
        Set<BlockPos> leaves = new HashSet<>();
        for (int x = 1; x <= 6; x++) {
            BlockPos pos = log.east(x);
            level.setBlock(pos, leaf.setValue(LeavesBlock.DISTANCE, x), 2);
            leaves.add(pos);
        }
        var decorator = new HangingDecorator(BlockStateProvider.simple(leaf), BlockStateProvider.simple(leaf), 1.0f, 3, 1);
        decorator.place(new TreeDecorator.Context(level, (pos, state) -> level.setBlock(pos, state, 19), level.getRandom(), Set.of(log),
                leaves, Set.of()));
        for (int x = 1; x <= 6; x++) {
            BlockPos above = log.east(x);
            boolean hangs = level.getBlockState(above.below()).is(leaf.getBlock());
            helper.assertTrue(hangs == (x >= 2 && x <= 5), "feuille " + x + (hangs ? " : un rideau pend" : " : rien ne pend"));
            for (int i = 1; level.getBlockState(above.below(i)).is(leaf.getBlock()); i++) {
                int distance = level.getBlockState(above.below(i)).getValue(LeavesBlock.DISTANCE);
                helper.assertTrue(i <= 3, "rideau plus long que 3 sous la feuille " + x);
                helper.assertTrue(distance == x + i && distance < 7, "feuille " + x + ", rang " + i + " : distance " + distance);
            }
        }
        helper.succeed();
    }

    /** Chaque bois brule comme le chene : buche 5/5, planches, escalier et dalle 5/20, feuilles 30/60 (propagation/combustion). */
    @GameTest(template = "empty")
    public static void everyWoodSetBurnsLikeOak(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        for (var wood : StellariaWoods.ALL) {
            Map<Block, int[]> odds = new HashMap<>();
            odds.put(wood.log().get(), new int[] {5, 5});
            odds.put(wood.planks().get(), new int[] {5, 20});
            odds.put(wood.stairs().get(), new int[] {5, 20});
            odds.put(wood.slab().get(), new int[] {5, 20});
            if (wood.leaves() != null) {
                odds.put(wood.leaves().get(), new int[] {30, 60});
            }
            odds.forEach((block, expected) -> {
                BlockState state = block.defaultBlockState();
                int spread = state.getFireSpreadSpeed(level, pos, Direction.UP);
                int burn = state.getFlammability(level, pos, Direction.UP);
                helper.assertTrue(state.isFlammable(level, pos, Direction.UP) && spread == expected[0] && burn == expected[1],
                        block + " : feu " + spread + "/" + burn + ", attendu " + expected[0] + "/" + expected[1]);
            });
        }
        helper.succeed();
    }

    /**
     * Le saule montre son tronc argente : sous la couronne, les trois premieres buches n'ont rien autour d'elles (ni feuilles, ni
     * rideau, ni liane) sur 4 blocs. Six arbres de suite, pour couvrir les tirages.
     */
    @GameTest(template = "empty11", skyAccess = true)
    public static void moonwillowTrunkShowsUnderTheCrown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var tree = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolderOrThrow(StellariaFeatures.MOONWILLOW_TREE);
        Block log = StellariaWoods.MOONWILLOW.log().get();
        BlockPos base = new BlockPos(5, 2, 5);
        for (int n = 0; n < 6; n++) {
            for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 10, 16, 10)) {
                level.setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            helper.setBlock(base.below(), Blocks.GRASS_BLOCK);
            helper.assertTrue(tree.value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), helper.absolutePos(base)),
                    "arbre " + n + " : pas pose");
            for (int y = 0; y < 3; y++) {
                helper.assertBlockPresent(log, base.above(y));
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockPos around = base.offset(dx, y, dz);
                        if ((dx != 0 || dz != 0) && !helper.getBlockState(around).isAir()) {
                            helper.fail("arbre " + n + " : le tronc est cache a la hauteur " + y + " par " + helper.getBlockState(around), around);
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    /**
     * La pousse de nebulier se plante par 4, comme le chene noir : une pousse seule, meme a coups d'engrais, ne donne rien ; quatre en
     * carre 2 x 2 donnent un tronc 2 x 2 d'au moins 12 blocs. Sans plafond de barrieres : l'arbre monte jusqu'a 24 blocs.
     */
    @GameTest(template = "empty7", timeoutTicks = 200, skyAccess = true)
    public static void nebulwoodNeedsFourSaplings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var wood = StellariaWoods.NEBULWOOD;
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 6, 1, 6)) {
            helper.setBlock(pos, Blocks.GRASS_BLOCK);
        }
        // une pousse seule : dix coups d'engrais, aucune buche
        BlockPos alone = new BlockPos(5, 2, 5);
        helper.setBlock(alone, wood.sapling().get());
        for (int step = 0; step < 10; step++) {
            BlockState state = helper.getBlockState(alone);
            helper.assertTrue(state.getBlock() instanceof BonemealableBlock, "la pousse seule a disparu a l'etape " + step + " : " + state);
            ((BonemealableBlock) state.getBlock()).performBonemeal(level, level.getRandom(), helper.absolutePos(alone), state);
        }
        helper.assertBlockPresent(wood.sapling().get(), alone);
        helper.assertBlockNotPresent(wood.log().get(), alone);
        helper.assertBlockNotPresent(wood.log().get(), alone.above());
        helper.setBlock(alone, Blocks.AIR);

        // quatre pousses en carre 2 x 2
        BlockPos origin = new BlockPos(2, 2, 2);
        for (BlockPos pos : List.of(origin, origin.east(), origin.south(), origin.east().south())) {
            helper.setBlock(pos, wood.sapling().get());
        }
        for (int step = 0; step < 2; step++) {
            BlockState state = helper.getBlockState(origin);
            helper.assertTrue(state.getBlock() instanceof BonemealableBlock, "plus de pousse a l'etape " + step + " : " + state);
            ((BonemealableBlock) state.getBlock()).performBonemeal(level, level.getRandom(), helper.absolutePos(origin), state);
        }
        for (int y = 0; y < 12; y++) {
            for (BlockPos column : List.of(origin, origin.east(), origin.south(), origin.east().south())) {
                helper.assertBlockPresent(wood.log().get(), column.above(y));
            }
        }
        helper.succeed();
    }

    /** Les lianes nebuleuses eclairent a 10, tiennent sous les feuilles du nebulier (et sous une autre liane), pas dans le vide. */
    @GameTest(template = "empty5")
    public static void nebulaVinesGlowUnderNebulwoodLeaves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos leaves = new BlockPos(2, 3, 2);
        BlockPos vine = new BlockPos(2, 2, 2);
        helper.setBlock(leaves, StellariaWoods.NEBULWOOD.leaves().get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        BlockState state = StellariaBiomeBlocks.NEBULA_VINES.get().defaultBlockState();
        helper.assertTrue(state.getLightEmission() == 10, "les lianes eclairent a 10 : " + state.getLightEmission());
        helper.assertTrue(state.canSurvive(level, helper.absolutePos(vine)), "la liane ne tient pas sous les feuilles du nebulier");
        helper.assertTrue(StellariaWoods.NEBULWOOD.leaves().get().defaultBlockState().getLightEmission() == 4,
                "les feuilles du nebulier eclairent a 4");
        helper.assertFalse(state.canSurvive(level, helper.absolutePos(new BlockPos(2, 1, 1))), "la liane tient dans le vide");
        // une mise a jour de voisin sous des feuilles ne la fait pas tomber
        helper.setBlock(vine, state);
        helper.setBlock(leaves, StellariaWoods.NEBULWOOD.leaves().get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)
                .setValue(LeavesBlock.DISTANCE, 3));
        helper.assertBlockPresent(StellariaBiomeBlocks.NEBULA_VINES.get(), vine);
        helper.succeed();
    }

    /** La fougere nebuleuse est un buisson remplacable (un arbre ou un bloc la remplace), qui ne tient que sur l'herbe de nebuleuse. */
    @GameTest(template = "empty5")
    public static void nebulaFernIsReplaceableBush(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState fern = StellariaBiomeBlocks.NEBULA_FERN.get().defaultBlockState();
        helper.assertTrue(fern.is(BlockTags.REPLACEABLE), "la fougere n'est pas remplacable");
        helper.assertTrue(StellariaBiomeBlocks.NEBULA_FERN.get() instanceof net.minecraft.world.level.block.BushBlock, "la fougere n'est pas un buisson");
        helper.setBlock(new BlockPos(1, 1, 1), StellariaBiomeBlocks.NEBULA_GRASS.get());
        helper.assertTrue(fern.canSurvive(level, helper.absolutePos(new BlockPos(1, 2, 1))), "la fougere ne tient pas sur l'herbe de nebuleuse");
        helper.setBlock(new BlockPos(3, 1, 3), PikoBlocks.ASTRAL_STONE.get());
        helper.assertFalse(fern.canSurvive(level, helper.absolutePos(new BlockPos(3, 2, 3))), "la fougere tient sur la pierre nue");
        helper.succeed();
    }

    /**
     * Le nebulier de la generation : un tronc 2 x 2, et au moins une liane nebuleuse sur 4 arbres (0,25 par bloc de feuilles qui donne
     * sur l'air). Les arbres sortent de la boite de test : on balaie large.
     */
    @GameTest(template = "empty11", timeoutTicks = 200, skyAccess = true)
    public static void nebulwoodTreeHangsNebulaVines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var tree = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolderOrThrow(StellariaFeatures.NEBULWOOD_TREE);
        Block log = StellariaWoods.NEBULWOOD.log().get();
        BlockPos base = new BlockPos(5, 2, 5);
        int vines = 0;
        for (int n = 0; n < 4; n++) {
            for (BlockPos pos : BlockPos.betweenClosed(-6, 2, -6, 16, 30, 16)) {
                level.setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            for (BlockPos pos : BlockPos.betweenClosed(-6, 1, -6, 16, 1, 16)) {
                level.setBlock(helper.absolutePos(pos), StellariaBiomeBlocks.NEBULA_GRASS.get().defaultBlockState(), 2 | 16);
            }
            helper.assertTrue(tree.value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), helper.absolutePos(base)),
                    "arbre " + n + " : pas pose");
            for (int y = 0; y < 12; y++) {
                int logs = 0;
                for (BlockPos pos : BlockPos.betweenClosed(base.getX() - 1, base.getY() + y, base.getZ() - 1, base.getX() + 2, base.getY() + y, base.getZ() + 2)) {
                    if (helper.getBlockState(pos).is(log)) {
                        logs++;
                    }
                }
                helper.assertTrue(logs >= 4, "arbre " + n + " : tronc a moins de 4 buches a la hauteur " + y + " : " + logs);
            }
            for (BlockPos pos : BlockPos.betweenClosed(-6, 2, -6, 16, 30, 16)) {
                if (helper.getBlockState(pos).is(StellariaBiomeBlocks.NEBULA_VINES.get())) {
                    vines++;
                }
            }
        }
        helper.assertTrue(vines > 0, "aucune liane nebuleuse sur 4 arbres");
        helper.succeed();
    }

    /** Le bois de nebuleuse a son arbre et sa fougere ; les autres biomes n'ont pas son arbre. */
    @GameTest(template = "empty")
    public static void nebulaWoodsHasItsTreeAndFern(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var features = biomes.getOrThrow(StellariaBiomes.NEBULA_WOODS).getGenerationSettings().features().stream()
                .flatMap(step -> step.stream()).map(holder -> holder.unwrapKey().orElseThrow().location().getPath()).toList();
        helper.assertTrue(features.contains("stellaria/nebulwood_trees"), "pas de nebulier dans le bois de nebuleuse : " + features);
        helper.assertTrue(features.contains("stellaria/nebula_ferns"), "pas de fougere dans le bois de nebuleuse : " + features);
        for (var other : List.of(StellariaBiomes.LUNAR_GARDENS, StellariaBiomes.SKY_REEFS)) {
            var otherFeatures = biomes.getOrThrow(other).getGenerationSettings().features().stream()
                    .flatMap(step -> step.stream()).map(holder -> holder.unwrapKey().orElseThrow().location().getPath()).toList();
            helper.assertFalse(otherFeatures.contains("stellaria/nebulwood_trees") || otherFeatures.contains("stellaria/nebula_ferns"),
                    other.location() + " a l'arbre ou la fougere nebuleuse");
        }
        helper.succeed();
    }

    private static int countItems(ServerLevel level, BlockPos pos, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                .filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    /**
     * Un fruit mur se cueille d'un clic droit : 1 fruit, la feuille devient cueillie ; sans fruit mur, le clic droit ne fait rien.
     * Une buche voisine empeche la feuille de secher pendant le test (distance 1).
     */
    @GameTest(template = "empty5")
    public static void pickingRipeLeafGivesOneFruitAndLeavesPicked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos log = new BlockPos(2, 2, 2);
        BlockPos leaves = new BlockPos(2, 3, 2);
        helper.setBlock(log, StellariaWoods.SUNWOOD.log().get());
        helper.setBlock(leaves, sunLeaves(false, FruitLeavesBlock.Fruit.RIPE));
        BlockPos abs = helper.absolutePos(leaves);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("piko_sunfruit".getBytes()), "piko_sunfruit"));
        var hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false);
        var result = helper.getBlockState(leaves).useWithoutItem(level, player, hit);
        helper.assertTrue(result.consumesAction(), "la cueillette ne fait rien : " + result);
        helper.assertTrue(countItems(level, abs, StellariaBiomeBlocks.SUNFRUIT.get()) == 1, "1 fruit solaire attendu");
        helper.assertTrue(helper.getBlockState(leaves).getValue(FruitLeavesBlock.FRUIT) == FruitLeavesBlock.Fruit.PICKED,
                "la feuille cueillie n'est pas 'picked' : " + helper.getBlockState(leaves));
        helper.assertFalse(helper.getBlockState(leaves).useWithoutItem(level, player, hit).consumesAction(), "le clic droit sans fruit agit");
        helper.assertTrue(countItems(level, abs, StellariaBiomeBlocks.SUNFRUIT.get()) == 1, "un second fruit est apparu");
        helper.succeed();
    }

    /** Une feuille naturelle cueillie ('picked') redonne un fruit mur au fil des ticks aleatoires (source aleatoire fixe, 1 chance sur 20). */
    @GameTest(template = "empty5")
    public static void pickedSunLeavesRegrow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos log = new BlockPos(2, 2, 2);
        BlockPos leaves = new BlockPos(2, 3, 2);
        helper.setBlock(log, StellariaWoods.SUNWOOD.log().get());
        helper.setBlock(leaves, sunLeaves(false, FruitLeavesBlock.Fruit.PICKED));
        BlockPos abs = helper.absolutePos(leaves);
        helper.assertTrue(level.getBlockState(abs).isRandomlyTicking(), "une feuille cueillie naturelle ne tire pas au hasard");
        var random = net.minecraft.util.RandomSource.create(42L);
        BlockState state = level.getBlockState(abs);
        for (int tick = 0; tick < 400 && state.getValue(FruitLeavesBlock.FRUIT) != FruitLeavesBlock.Fruit.RIPE; tick++) {
            state.randomTick(level, abs, random);
            state = level.getBlockState(abs);
        }
        helper.assertTrue(state.is(StellariaWoods.SUNWOOD.leaves().get()), "la feuille a disparu : " + state);
        helper.assertTrue(state.getValue(FruitLeavesBlock.FRUIT) == FruitLeavesBlock.Fruit.RIPE, "le fruit n'a pas repousse en 400 ticks aleatoires");
        helper.succeed();
    }

    /** Une feuille naturelle sans fruit ('none') n'en porte jamais : elle ne tire pas au hasard (hors dessechement) et reste 'none'. */
    @GameTest(template = "empty5")
    public static void naturalBareSunLeavesNeverFruit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos log = new BlockPos(2, 2, 2);
        BlockPos leaves = new BlockPos(2, 3, 2);
        helper.setBlock(log, StellariaWoods.SUNWOOD.log().get());
        helper.setBlock(leaves, sunLeaves(false, FruitLeavesBlock.Fruit.NONE));
        BlockPos abs = helper.absolutePos(leaves);
        helper.assertFalse(level.getBlockState(abs).isRandomlyTicking(), "une feuille 'none' proche d'une buche tire au hasard");
        helper.assertFalse(sunLeaves(false, FruitLeavesBlock.Fruit.RIPE).isRandomlyTicking(), "une feuille mure tire au hasard");
        helper.assertTrue(sunLeaves(false, FruitLeavesBlock.Fruit.NONE).setValue(LeavesBlock.DISTANCE, 7).isRandomlyTicking(),
                "le dessechement des feuilles lointaines a disparu");
        var random = net.minecraft.util.RandomSource.create(7L);
        for (int tick = 0; tick < 5000; tick++) {
            level.getBlockState(abs).randomTick(level, abs, random);
        }
        helper.assertTrue(level.getBlockState(abs).getValue(FruitLeavesBlock.FRUIT) == FruitLeavesBlock.Fruit.NONE,
                "une feuille naturelle nue a fruit : " + level.getBlockState(abs));
        helper.succeed();
    }

    /** Le sable d'etoile fond en verre au four (la recette vanilla lit #minecraft:smelts_to_glass). */
    @GameTest(template = "empty5")
    public static void starSandSmeltsToGlass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var input = new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(StellariaBiomeBlocks.STAR_SAND_ITEM.get()));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        helper.assertTrue(recipe.isPresent(), "aucune recette de four pour le sable d'etoile");
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(Items.GLASS), "le sable d'etoile ne donne pas du verre : " + result);
        helper.succeed();
    }

    private static BlockState sunLeaves(boolean persistent, FruitLeavesBlock.Fruit fruit) {
        return StellariaWoods.SUNWOOD.leaves().get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, persistent)
                .setValue(LeavesBlock.DISTANCE, 1).setValue(FruitLeavesBlock.FRUIT, fruit);
    }

    /** Des feuilles posees par un joueur (persistantes) ne redonnent jamais de fruit, meme cueillies : pas de fruit gratuit a l'infini. */
    @GameTest(template = "empty5")
    public static void placedFruitLeavesNeverRegrow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos leaves = new BlockPos(2, 2, 2);
        for (var fruit : List.of(FruitLeavesBlock.Fruit.NONE, FruitLeavesBlock.Fruit.PICKED)) {
            helper.setBlock(leaves, sunLeaves(true, fruit));
            BlockPos abs = helper.absolutePos(leaves);
            for (int tick = 0; tick < 2000; tick++) {
                level.getBlockState(abs).randomTick(level, abs, level.getRandom());
            }
            helper.assertTrue(level.getBlockState(abs).getValue(FruitLeavesBlock.FRUIT) == fruit,
                    "des feuilles posees (" + fruit + ") ont change de fruit : " + level.getBlockState(abs));
            helper.assertFalse(level.getBlockState(abs).isRandomlyTicking(), "des feuilles posees (" + fruit + ") tirent encore au hasard");
        }
        helper.assertTrue(new ItemStack(StellariaWoods.SUNWOOD.leaves().get()).getItem() instanceof net.minecraft.world.item.BlockItem item
                && item.getBlock().defaultBlockState().getValue(FruitLeavesBlock.FRUIT) == FruitLeavesBlock.Fruit.NONE,
                "la feuille posee ne commence pas a 'none'");
        helper.succeed();
    }

    /** Un fruit visible ne se perd pas quand la feuille casse (meme aux cisailles) ; sans fruit, la feuille en donne un 1 fois sur 20 environ. */
    @GameTest(template = "empty5")
    public static void sunLeavesDropTheirFruit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
        Block leaves = StellariaWoods.SUNWOOD.leaves().get();
        BlockState bearing = leaves.defaultBlockState().setValue(FruitLeavesBlock.FRUIT, FruitLeavesBlock.Fruit.RIPE);
        BlockState bare = leaves.defaultBlockState().setValue(FruitLeavesBlock.FRUIT, FruitLeavesBlock.Fruit.NONE);
        var fruit = StellariaBiomeBlocks.SUNFRUIT.get();
        for (ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.SHEARS))) {
            var drops = Block.getDrops(bearing, level, abs, null, null, tool);
            helper.assertTrue(drops.stream().filter(drop -> drop.is(fruit)).mapToInt(ItemStack::getCount).sum() >= 1,
                    "la feuille a fruit ne donne pas son fruit avec " + tool + " : " + drops);
        }
        helper.assertTrue(Block.getDrops(bare, level, abs, null, null, new ItemStack(Items.SHEARS))
                .stream().anyMatch(drop -> drop.is(leaves.asItem())), "les cisailles ne donnent pas la feuille");
        int fruits = 0;
        for (int n = 0; n < 1000; n++) {
            fruits += Block.getDrops(bare, level, abs, null, null, ItemStack.EMPTY).stream().filter(drop -> drop.is(fruit)).mapToInt(ItemStack::getCount).sum();
        }
        helper.assertTrue(fruits > 10 && fruits < 120, "environ 50 fruits sur 1000 feuilles nues attendus : " + fruits);
        helper.succeed();
    }

    /** Le fruit solaire : faim 5, saturation 0,8 (x 2 x 5 = 8), Regeneration I 5 s. */
    @GameTest(template = "empty5")
    public static void sunfruitFeeds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("piko_sunfruit_food".getBytes()), "piko_sunfruit_food"));
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0);
        new ItemStack(StellariaBiomeBlocks.SUNFRUIT.get()).finishUsingItem(level, player);
        helper.assertTrue(player.getFoodData().getFoodLevel() == 15, "faim +5 : " + player.getFoodData().getFoodLevel());
        helper.assertTrue(Math.abs(player.getFoodData().getSaturationLevel() - 8f) < 0.001f, "saturation 8 : " + player.getFoodData().getSaturationLevel());
        var regeneration = player.getEffect(MobEffects.REGENERATION);
        helper.assertTrue(regeneration != null && regeneration.getDuration() == 100 && regeneration.getAmplifier() == 0, "regeneration I 5 s : " + regeneration);
        helper.succeed();
    }

    /** Le petale-soleil est une petite fleur (Saturation 7 ticks) qui se teint en orange. */
    @GameTest(template = "empty5")
    public static void sunPetalIsASmallFlowerAndDyes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var petal = StellariaBiomeBlocks.SUNPETAL.get();
        helper.assertTrue(petal instanceof net.minecraft.world.level.block.FlowerBlock, "le petale n'est pas une fleur");
        helper.assertTrue(petal.defaultBlockState().is(BlockTags.SMALL_FLOWERS), "pas dans small_flowers");
        var effects = ((net.minecraft.world.level.block.FlowerBlock) petal).getSuspiciousEffects().effects();
        helper.assertTrue(effects.size() == 1 && effects.get(0).effect() == MobEffects.SATURATION && effects.get(0).duration() == 7,
                "effet Saturation 7 ticks attendu : " + effects);
        ItemStack dye = craft(level, CraftingInput.of(1, 1, List.of(new ItemStack(StellariaBiomeBlocks.SUNPETAL_ITEM.get()))));
        helper.assertTrue(dye.is(Items.ORANGE_DYE), "1 petale -> 1 colorant orange : " + dye);
        helper.succeed();
    }

    /** Le verger a l'arbre solaire et ses petales ; les autres biomes n'en ont pas. Les feuilles de l'arbre portent des fruits (15 %). */
    @GameTest(template = "empty11", timeoutTicks = 200, skyAccess = true)
    public static void sunwoodTreesBearFruitInTheOrchards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var features = biomes.getOrThrow(StellariaBiomes.SUNFRUIT_ORCHARDS).getGenerationSettings().features().stream()
                .flatMap(step -> step.stream()).map(holder -> holder.unwrapKey().orElseThrow().location().getPath()).toList();
        helper.assertTrue(features.contains("stellaria/sunwood_trees") && features.contains("stellaria/sun_petals"),
                "pas d'arbre solaire ou de petales dans le verger : " + features);
        helper.assertFalse(biomes.getOrThrow(StellariaBiomes.NEBULA_WOODS).getGenerationSettings().features().stream()
                .flatMap(step -> step.stream()).anyMatch(holder -> holder.unwrapKey().orElseThrow().location().getPath().contains("sun")),
                "le bois de nebuleuse a l'arbre solaire");

        var tree = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolderOrThrow(StellariaFeatures.SUNWOOD_TREE);
        BlockPos base = new BlockPos(5, 2, 5);
        int bearing = 0;
        int bare = 0;
        for (int n = 0; n < 4; n++) {
            for (BlockPos pos : BlockPos.betweenClosed(-6, 2, -6, 16, 16, 16)) {
                level.setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            for (BlockPos pos : BlockPos.betweenClosed(-6, 1, -6, 16, 1, 16)) {
                level.setBlock(helper.absolutePos(pos), StellariaBiomeBlocks.SUNLIT_GRASS.get().defaultBlockState(), 2 | 16);
            }
            helper.assertTrue(tree.value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), helper.absolutePos(base)),
                    "arbre " + n + " : pas pose");
            for (BlockPos pos : BlockPos.betweenClosed(-6, 2, -6, 16, 16, 16)) {
                BlockState state = helper.getBlockState(pos);
                if (state.is(StellariaWoods.SUNWOOD.leaves().get())) {
                    helper.assertFalse(state.getValue(LeavesBlock.PERSISTENT), "feuille de la generation persistante : " + state);
                    if (state.getValue(FruitLeavesBlock.FRUIT) == FruitLeavesBlock.Fruit.RIPE) {
                        bearing++;
                    } else {
                        bare++;
                    }
                }
            }
        }
        helper.assertTrue(bearing > 0 && bare > bearing, "fruits visibles : " + bearing + " sur " + (bearing + bare) + " feuilles");
        helper.succeed();
    }

    /**
     * La pousse de pin givre tient sur la neige d'etoile (et la terre), donne un pin de buches FROSTPINE a l'engrais ; la pousse du
     * saule lunaire ne tient pas sur la neige. Sans plafond de barrieres : le pin monte plus haut que la structure.
     */
    @GameTest(template = "empty7", timeoutTicks = 200, skyAccess = true)
    public static void frostpineGrowsOnStarSnow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var wood = StellariaWoods.FROSTPINE;
        BlockPos snow = new BlockPos(3, 1, 3);
        helper.setBlock(snow, StellariaBiomeBlocks.STAR_SNOW.get());
        BlockPos sapling = snow.above();
        helper.assertTrue(wood.sapling().get().defaultBlockState().canSurvive(level, helper.absolutePos(sapling)),
                "la pousse de pin givre ne tient pas sur la neige d'etoile");
        helper.assertFalse(StellariaWoods.MOONWILLOW.sapling().get().defaultBlockState().canSurvive(level, helper.absolutePos(sapling)),
                "la pousse de saule tient sur la neige d'etoile");
        BlockPos dirt = new BlockPos(1, 1, 1);
        helper.setBlock(dirt, Blocks.GRASS_BLOCK);
        helper.assertTrue(wood.sapling().get().defaultBlockState().canSurvive(level, helper.absolutePos(dirt.above())),
                "la pousse de pin givre ne tient pas sur l'herbe");
        helper.assertFalse(wood.sapling().get().defaultBlockState().canSurvive(level, helper.absolutePos(new BlockPos(5, 2, 5))),
                "la pousse de pin givre tient sur le vide");
        helper.setBlock(sapling, wood.sapling().get());
        // graine fixe : la forme du pin depend du tirage, le test doit voir le meme arbre a chaque passage
        RandomSource random = RandomSource.create(7);
        for (int step = 0; step < 2; step++) {
            BlockState state = helper.getBlockState(sapling);
            helper.assertTrue(state.getBlock() instanceof BonemealableBlock, "plus de pousse a l'etape " + step + " : " + state);
            ((BonemealableBlock) state.getBlock()).performBonemeal(level, random, helper.absolutePos(sapling), state);
        }
        helper.assertBlockPresent(wood.log().get(), sapling);
        helper.assertBlockPresent(wood.log().get(), sapling.above());
        boolean leaves = false;
        for (BlockPos pos : BlockPos.betweenClosed(sapling.offset(-3, 2, -3), sapling.offset(3, 12, 3))) {
            leaves |= helper.getBlockState(pos).is(wood.leaves().get());
        }
        helper.assertTrue(leaves, "aucune feuille de pin givre autour du tronc");
        helper.succeed();
    }

    /**
     * L'arbre calcine ne se pose que sur la cendre d'etoile : un pied de 3 buches debout au moins, un tronc qui peut pencher,
     * des branches en escalier ou en moignon, sur au moins deux cotes, toutes reliees au pied (aucune buche en l'air), aucune feuille. Sur l'air ou la neige, rien n'est pose. Huit arbres, pour couvrir les tirages.
     */
    @GameTest(template = "empty7")
    public static void charredTreeStandsOnAsh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block log = StellariaWoods.CHARWOOD.log().get();
        var feature = StellariaFeatures.CHARRED_TREE.get();
        BlockPos base = new BlockPos(3, 2, 3);
        BlockPos origin = helper.absolutePos(base);
        for (int n = 0; n < 8; n++) {
            for (BlockPos pos : BlockPos.betweenClosed(-3, 2, -3, 9, 12, 9)) {
                level.setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            // sur l'air, sur la neige : rien
            helper.setBlock(base.below(), Blocks.AIR);
            helper.assertFalse(feature.place(NoneFeatureConfiguration.INSTANCE, level, level.getChunkSource().getGenerator(), level.getRandom(), origin),
                    "arbre calcine pose sur l'air");
            helper.setBlock(base.below(), StellariaBiomeBlocks.STAR_SNOW.get());
            helper.assertFalse(feature.place(NoneFeatureConfiguration.INSTANCE, level, level.getChunkSource().getGenerator(), level.getRandom(), origin),
                    "arbre calcine pose sur la neige");
            for (BlockPos pos : BlockPos.betweenClosed(-3, 2, -3, 9, 12, 9)) {
                helper.assertBlockNotPresent(log, pos);
            }
            helper.setBlock(base.below(), StellariaBiomeBlocks.STAR_ASH.get());
            helper.assertTrue(feature.place(NoneFeatureConfiguration.INSTANCE, level, level.getChunkSource().getGenerator(), level.getRandom(), origin),
                    "arbre " + n + " : pas pose sur la cendre");
            // le pied : au moins 3 buches debout au-dessus de la cendre
            for (int y = 0; y < 3; y++) {
                helper.assertTrue(helper.getBlockState(base.above(y)).is(log)
                        && helper.getBlockState(base.above(y)).getValue(BlockStateProperties.AXIS) == Direction.Axis.Y, "arbre " + n + " : pied a la hauteur " + y);
            }
            List<BlockPos> logs = new java.util.ArrayList<>();
            int lying = 0;
            int top = 0;
            Set<Direction> sides = new HashSet<>();
            for (BlockPos pos : BlockPos.betweenClosed(-3, 2, -3, 9, 12, 9)) {
                BlockState state = helper.getBlockState(pos);
                helper.assertFalse(state.is(BlockTags.LEAVES), "arbre " + n + " : feuilles en " + pos);
                if (!state.is(log)) {
                    continue;
                }
                logs.add(pos.immutable());
                top = Math.max(top, pos.getY() - base.getY());
                if (state.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y) {
                    lying++;
                    Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
                    BlockPos inner = pos.relative(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE));
                    BlockPos outer = pos.relative(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE));
                    helper.assertTrue(helper.getBlockState(inner).is(log) || helper.getBlockState(outer).is(log), "arbre " + n + " : buche couchee seule en " + pos);
                    // le cote de la branche, vu du pied de l'arbre
                    sides.add(Math.abs(pos.getX() - base.getX()) >= Math.abs(pos.getZ() - base.getZ())
                            ? (pos.getX() > base.getX() ? Direction.EAST : Direction.WEST) : (pos.getZ() > base.getZ() ? Direction.SOUTH : Direction.NORTH));
                }
            }
            // aucune buche en l'air : tout se relie au pied par les faces
            Set<BlockPos> reached = new HashSet<>(List.of(base));
            List<BlockPos> frontier = new java.util.ArrayList<>(List.of(base));
            while (!frontier.isEmpty()) {
                BlockPos cell = frontier.remove(frontier.size() - 1);
                for (Direction d : Direction.values()) {
                    BlockPos next = cell.relative(d);
                    if (logs.contains(next) && reached.add(next)) {
                        frontier.add(next);
                    }
                }
            }
            helper.assertTrue(reached.size() == logs.size(), "arbre " + n + " : " + (logs.size() - reached.size()) + " buches en l'air");
            helper.assertTrue(top >= 4 && top <= 10, "arbre " + n + " : hauteur " + top);
            helper.assertTrue(lying >= 4, "arbre " + n + " : seulement " + lying + " buches couchees");
            helper.assertTrue(sides.size() >= 2, "arbre " + n + " : branches d'un seul cote : " + sides);
        }
        helper.succeed();
    }

    /** Le bois d'ombre : sa buche eclaire a 3 (les veines cyan) ; les feuilles et le pin givre ne luisent pas. */
    @GameTest(template = "empty")
    public static void shadewoodLogGlowsFaintly(GameTestHelper helper) {
        helper.assertTrue(StellariaWoods.SHADEWOOD.log().get().defaultBlockState().getLightEmission() == 3, "buche d'ombre : lumiere "
                + StellariaWoods.SHADEWOOD.log().get().defaultBlockState().getLightEmission());
        helper.assertTrue(StellariaWoods.SHADEWOOD.leaves().get().defaultBlockState().getLightEmission() == 0, "feuilles d'ombre lumineuses");
        helper.assertTrue(StellariaWoods.FROSTPINE.log().get().defaultBlockState().getLightEmission() == 0, "buche de pin givre lumineuse");
        helper.assertTrue(StellariaWoods.CHARWOOD.log().get().defaultBlockState().getLightEmission() == 0, "buche calcinee lumineuse");
        helper.succeed();
    }

    /** Le bois calcine n'a ni feuilles, ni pousse, ni objet qui les porte : bûche, planches, escalier et dalle seulement. */
    @GameTest(template = "empty")
    public static void charwoodHasNoLeavesNorSapling(GameTestHelper helper) {
        var wood = StellariaWoods.CHARWOOD;
        helper.assertTrue(wood.leaves() == null && wood.sapling() == null, "le bois calcine a des feuilles ou une pousse");
        helper.assertTrue(wood.blocks().size() == 4, "le bois calcine a " + wood.blocks().size() + " blocs");
        for (String name : List.of("charwood_leaves", "charwood_sapling")) {
            helper.assertFalse(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(Piko.id(name)), name + " existe");
            helper.assertFalse(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(Piko.id(name)), name + " existe (objet)");
        }
        helper.succeed();
    }

    /** Chaque plante des biomes sombres ne tient que sur son sol : champignon sur l'herbe et la terre du neant, fougere sur la neige, brindille sur la cendre. */
    @GameTest(template = "empty5")
    public static void contrastPlantsKeepToTheirSoils(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState shroom = StellariaBiomeBlocks.SHADE_SHROOM.get().defaultBlockState();
        BlockState fern = StellariaBiomeBlocks.FROST_FERN.get().defaultBlockState();
        BlockState twig = StellariaBiomeBlocks.CINDER_TWIG.get().defaultBlockState();
        helper.assertTrue(shroom.getLightEmission() == 4, "champignon d'ombre : lumiere " + shroom.getLightEmission());
        helper.assertTrue(fern.getLightEmission() == 0 && twig.getLightEmission() == 0, "fougere ou brindille lumineuse");
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockPos abs = helper.absolutePos(pos);
        var plants = List.of(shroom, fern, twig);
        var soils = List.of(StellariaBiomeBlocks.VOID_GRASS.get(), StellariaBiomeBlocks.VOID_SOIL.get(), StellariaBiomeBlocks.STAR_SNOW.get(),
                StellariaBiomeBlocks.STAR_ASH.get(), StellariaBiomeBlocks.STAR_SAND.get(), PikoBlocks.ASTRAL_STONE.get());
        boolean[][] expected = {{true, true, false, false, false, false}, {false, false, true, false, false, false},
                {false, false, false, true, false, false}};
        for (int p = 0; p < plants.size(); p++) {
            for (int s = 0; s < soils.size(); s++) {
                helper.setBlock(pos.below(), soils.get(s));
                helper.assertTrue(plants.get(p).canSurvive(level, abs) == expected[p][s],
                        plants.get(p).getBlock() + " sur " + soils.get(s) + " : attendu " + expected[p][s]);
            }
        }
        helper.assertTrue(fern.is(BlockTags.REPLACEABLE) && twig.is(BlockTags.REPLACEABLE), "fougere ou brindille non remplacable");
        helper.assertFalse(shroom.is(BlockTags.MINEABLE_WITH_PICKAXE) || fern.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || twig.is(BlockTags.MINEABLE_WITH_PICKAXE), "une plante se mine a la pioche");
        helper.succeed();
    }

    /** Le champignon se redonne, la fougere seulement aux cisailles, la brindille donne toujours exactement un baton. */
    @GameTest(template = "empty5")
    public static void contrastPlantsDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockState shroom = StellariaBiomeBlocks.SHADE_SHROOM.get().defaultBlockState();
        BlockState fern = StellariaBiomeBlocks.FROST_FERN.get().defaultBlockState();
        BlockState twig = StellariaBiomeBlocks.CINDER_TWIG.get().defaultBlockState();
        ItemStack shears = new ItemStack(Items.SHEARS);
        var shroomDrops = Block.getDrops(shroom, level, abs, null);
        helper.assertTrue(shroomDrops.size() == 1 && shroomDrops.get(0).is(StellariaBiomeBlocks.SHADE_SHROOM_ITEM.get()) && shroomDrops.get(0).getCount() == 1,
                "champignon : " + shroomDrops);
        helper.assertTrue(Block.getDrops(fern, level, abs, null).isEmpty(), "la fougere se donne sans cisailles");
        var fernDrops = Block.getDrops(fern, level, abs, null, null, shears);
        helper.assertTrue(fernDrops.size() == 1 && fernDrops.get(0).is(StellariaBiomeBlocks.FROST_FERN_ITEM.get()), "fougere aux cisailles : " + fernDrops);
        for (ItemStack tool : List.of(ItemStack.EMPTY, shears)) {
            var twigDrops = Block.getDrops(twig, level, abs, null, null, tool);
            helper.assertTrue(twigDrops.size() == 1 && twigDrops.get(0).is(Items.STICK) && twigDrops.get(0).getCount() == 1,
                    "brindille avec " + tool + " : " + twigDrops);
        }
        helper.succeed();
    }

    /** Chaque biome sombre a son arbre et sa plante, et eux seuls ; les arbres et plantes des autres biomes n'y sont pas. */
    @GameTest(template = "empty")
    public static void contrastBiomesHaveTheirOwnTreesAndPlants(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var own = Map.of(
                StellariaBiomes.VOID_THICKET, List.of("stellaria/shadewood_trees", "stellaria/shade_shrooms"),
                StellariaBiomes.STARFROST_WASTES, List.of("stellaria/frostpine_trees", "stellaria/frost_ferns"),
                StellariaBiomes.ASHEN_HEATH, List.of("stellaria/charred_trees", "stellaria/cinder_twigs"));
        var all = own.values().stream().flatMap(List::stream).toList();
        for (var entry : own.entrySet()) {
            var features = biomes.getOrThrow(entry.getKey()).getGenerationSettings().features().stream()
                    .flatMap(step -> step.stream()).map(holder -> holder.unwrapKey().orElseThrow().location().getPath()).toList();
            for (String name : all) {
                helper.assertTrue(features.contains(name) == entry.getValue().contains(name), entry.getKey().location() + " : " + name + " mal place : " + features);
            }
        }
        for (var other : List.of(StellariaBiomes.LUNAR_GARDENS, StellariaBiomes.NEBULA_WOODS, StellariaBiomes.SUNFRUIT_ORCHARDS, StellariaBiomes.SKY_REEFS)) {
            var features = biomes.getOrThrow(other).getGenerationSettings().features().stream()
                    .flatMap(step -> step.stream()).map(holder -> holder.unwrapKey().orElseThrow().location().getPath()).toList();
            helper.assertTrue(features.stream().noneMatch(all::contains), other.location() + " a un arbre ou une plante sombre : " + features);
        }
        helper.succeed();
    }

    /** Sur une dalle de cendre de 3 blocs : rien ne change ; a mi-ile (un bord dans la cuvette) : rien non plus ; sur 10 blocs : bord de scorie, fond de braise, rien sous y - 4. */
    @GameTest(template = "empty11")
    public static void craterNeverPiercesThinIslands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState ash = StellariaBiomeBlocks.STAR_ASH.get().defaultBlockState();
        BlockPos center = helper.absolutePos(new BlockPos(5, 12, 5));
        // dalle mince
        fillBox(level, center.offset(-9, -2, -9), center.offset(9, 0, 9), ash);
        String before = snapshot(level, center.offset(-9, -12, -9), center.offset(9, 2, 9));
        for (long seed = 0; seed < 20; seed++) {
            helper.assertFalse(placeCrater(level, center.above(), seed), "cratere sur 3 blocs d'epaisseur, graine " + seed);
        }
        helper.assertTrue(before.equals(snapshot(level, center.offset(-9, -12, -9), center.offset(9, 2, 9))), "la dalle mince a change");
        // ile epaisse a l'ouest seulement : le bord de l'ile passe dans la cuvette
        fillBox(level, center.offset(-9, -9, -9), center.offset(9, 0, 9), ash);
        fillBox(level, center.offset(1, -9, -9), center.offset(9, 0, 9), Blocks.AIR.defaultBlockState());
        before = snapshot(level, center.offset(-9, -12, -9), center.offset(9, 2, 9));
        for (long seed = 0; seed < 20; seed++) {
            helper.assertFalse(placeCrater(level, center.above(), seed), "cratere sur un bord d'ile, graine " + seed);
        }
        helper.assertTrue(before.equals(snapshot(level, center.offset(-9, -12, -9), center.offset(9, 2, 9))), "le bord d'ile a change");
        // dalle epaisse (10 blocs) : le cratere se creuse
        fillBox(level, center.offset(-9, -9, -9), center.offset(9, 0, 9), ash);
        BlockState scoria = StellariaBiomeBlocks.SCORIA.get().defaultBlockState();
        BlockState ember = StellariaBiomeBlocks.EMBER_ASH.get().defaultBlockState();
        boolean placed = placeCrater(level, center.above(), 3);
        helper.assertTrue(placed, "cratere refuse sur 10 blocs d'epaisseur");
        int scoriaCount = 0;
        int emberCount = 0;
        int dug = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-9, -9, -9), center.offset(9, 1, 9))) {
            BlockState now = level.getBlockState(pos);
            scoriaCount += now.is(scoria.getBlock()) ? 1 : 0;
            emberCount += now.is(ember.getBlock()) ? 1 : 0;
            dug += now.isAir() && pos.getY() <= center.getY() ? 1 : 0;
            if (pos.getY() < center.getY() - 4) {
                helper.assertTrue(now.is(ash.getBlock()), "bloc modifie sous y - 4 : " + pos + " " + now);
            }
            if (!now.isAir() && !now.is(scoria.getBlock()) && !now.is(ember.getBlock())) {
                helper.assertTrue(now.is(ash.getBlock()), "bloc etranger : " + now);
            }
        }
        helper.assertTrue(scoriaCount > 8 && emberCount > 3 && dug > 15, "scorie " + scoriaCount + ", braise " + emberCount + ", creuse " + dug);
        BlockPos floor = center.above();
        while (level.getBlockState(floor).isAir()) {
            floor = floor.below();
        }
        helper.assertTrue(center.getY() - floor.getY() >= 2 && center.getY() - floor.getY() <= 4, "profondeur au centre : " + (center.getY() - floor.getY()));
        helper.assertTrue(level.getBlockState(floor).is(ember.getBlock()) || level.getBlockState(floor).is(scoria.getBlock()),
                "le fond n'est ni de la braise ni de la scorie : " + level.getBlockState(floor));
        // seule la cendre porte un cratere
        fillBox(level, center.offset(-9, -9, -9), center.offset(9, 2, 9), Blocks.AIR.defaultBlockState());
        fillBox(level, center.offset(-9, -9, -9), center.offset(9, 0, 9), StellariaBiomeBlocks.STAR_SAND.get().defaultBlockState());
        helper.assertFalse(placeCrater(level, center.above(), 3), "cratere sur du sable");
        fillBox(level, center.offset(-9, -9, -9), center.offset(9, 2, 9), Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    /** Sur du sable d'etoile : au moins 6 blocs de corail, d'une seule couleur ; sur de l'herbe stellaire : rien. */
    @GameTest(template = "empty11")
    public static void coralOnlyOnStarSand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var corals = List.of(StellariaBiomeBlocks.SKY_CORAL_PINK.get(), StellariaBiomeBlocks.SKY_CORAL_TEAL.get(), StellariaBiomeBlocks.SKY_CORAL_LILAC.get());
        BlockPos origin = helper.absolutePos(new BlockPos(5, 2, 5));
        Set<Block> colours = new HashSet<>();
        for (long seed = 0; seed < 12; seed++) {
            fillBox(level, origin.offset(-8, -1, -8), origin.offset(8, 12, 8), Blocks.AIR.defaultBlockState());
            fillBox(level, origin.offset(-8, -1, -8), origin.offset(8, -1, 8), StellariaBiomeBlocks.STAR_SAND.get().defaultBlockState());
            helper.assertTrue(placeFeature(StellariaFeatures.SKY_CORAL.get(), level, origin, seed), "corail refuse sur du sable, graine " + seed);
            Set<Block> here = new HashSet<>();
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, 0, -8), origin.offset(8, 12, 8))) {
                Block block = level.getBlockState(pos).getBlock();
                if (corals.contains(block)) {
                    count++;
                    here.add(block);
                } else {
                    helper.assertTrue(level.getBlockState(pos).isAir(), "bloc etranger " + block + " en " + pos);
                }
            }
            helper.assertTrue(count >= 6, "au moins 6 blocs de corail, trouve " + count + " (graine " + seed + ")");
            helper.assertTrue(here.size() == 1, "un corail d'une seule couleur : " + here);
            colours.addAll(here);
        }
        helper.assertTrue(colours.size() == 3, "les trois couleurs apparaissent : " + colours);
        // sur l'herbe stellaire : rien ; sur du sable mais avec un bloc au-dessus du sol (pas d'air) : rien de pose a la place du bloc
        fillBox(level, origin.offset(-8, -1, -8), origin.offset(8, 12, 8), Blocks.AIR.defaultBlockState());
        fillBox(level, origin.offset(-8, -1, -8), origin.offset(8, -1, 8), PikoBlocks.STELLAR_GRASS.get().defaultBlockState());
        for (long seed = 0; seed < 12; seed++) {
            helper.assertFalse(placeFeature(StellariaFeatures.SKY_CORAL.get(), level, origin, seed), "corail sur de l'herbe stellaire");
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, 0, -8), origin.offset(8, 12, 8))) {
            helper.assertTrue(level.getBlockState(pos).isAir(), "un bloc pose sur l'herbe : " + pos);
        }
        // le corail ne remplace jamais un bloc : une pierre en travers du tronc l'arrete, la pierre reste
        fillBox(level, origin.offset(-8, -1, -8), origin.offset(8, -1, 8), StellariaBiomeBlocks.STAR_SAND.get().defaultBlockState());
        level.setBlock(origin.above(), Blocks.STONE.defaultBlockState(), 2);
        placeFeature(StellariaFeatures.SKY_CORAL.get(), level, origin, 1L);
        helper.assertTrue(level.getBlockState(origin.above()).is(Blocks.STONE), "la pierre a ete remplacee");
        fillBox(level, origin.offset(-8, -1, -8), origin.offset(8, 12, 8), Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    /** Le pic part de la neige ou de la glace d'etoile (et d'elles seules), mesure 6 a 14 de haut (ou 20 a 30), ne pose que de la glace d'etoile, rien sous la surface. */
    @GameTest(template = "empty11")
    public static void starIceSpikeStartsFromSnowOrIceAndStaysAbove(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState ice = StellariaBiomeBlocks.STAR_ICE.get().defaultBlockState();
        BlockPos origin = helper.absolutePos(new BlockPos(5, 2, 5));
        int tall = 0;
        for (long seed = 0; seed < 60; seed++) {
            var ground = seed % 2 == 0 ? StellariaBiomeBlocks.STAR_SNOW : StellariaBiomeBlocks.STAR_ICE;
            fillBox(level, origin.offset(-5, -3, -5), origin.offset(5, 32, 5), Blocks.AIR.defaultBlockState());
            fillBox(level, origin.offset(-5, -3, -5), origin.offset(5, -1, 5), ground.get().defaultBlockState());
            String below = snapshot(level, origin.offset(-5, -3, -5), origin.offset(5, -1, 5));
            helper.assertTrue(placeFeature(StellariaFeatures.STAR_ICE_SPIKE.get(), level, origin, seed), "pic refuse, graine " + seed);
            helper.assertTrue(below.equals(snapshot(level, origin.offset(-5, -3, -5), origin.offset(5, -1, 5))), "le sol a change sous la surface (graine " + seed + ")");
            int top = -1;
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-5, 0, -5), origin.offset(5, 32, 5))) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir()) {
                    helper.assertTrue(state.is(ice.getBlock()), "bloc autre que de la glace d'etoile : " + state);
                    top = Math.max(top, pos.getY() - origin.getY() + 1);
                    count++;
                }
            }
            boolean small = top >= 6 && top <= 14;
            boolean giant = top >= 20 && top <= 30;
            helper.assertTrue(small || giant, "hauteur " + top + " (graine " + seed + ")");
            helper.assertTrue(count >= top, "le pic est creux : " + count + " blocs pour " + top + " de haut");
            tall += giant ? 1 : 0;
        }
        helper.assertTrue(tall >= 1 && tall <= 12, "grands pics sur 60 : " + tall + " (environ 1 sur 15)");
        // d'autres sols : rien
        for (var other : List.of(StellariaBiomeBlocks.STAR_SAND.get(), StellariaBiomeBlocks.STAR_ASH.get(), PikoBlocks.STELLAR_GRASS.get(), Blocks.PACKED_ICE)) {
            fillBox(level, origin.offset(-5, -3, -5), origin.offset(5, 32, 5), Blocks.AIR.defaultBlockState());
            fillBox(level, origin.offset(-5, -3, -5), origin.offset(5, -1, 5), other.defaultBlockState());
            helper.assertFalse(placeFeature(StellariaFeatures.STAR_ICE_SPIKE.get(), level, origin, 4L), "pic sur " + other);
            helper.assertTrue(level.getBlockState(origin).isAir() && level.getBlockState(origin.above(5)).isAir(), "un bloc pose sur " + other);
        }
        // au bord d'une ile (du vide sous une partie de la base) : aucun bloc ne flotte
        fillBox(level, origin.offset(-5, -3, -5), origin.offset(5, 32, 5), Blocks.AIR.defaultBlockState());
        fillBox(level, origin.offset(-5, -3, -5), origin.offset(0, -1, 5), StellariaBiomeBlocks.STAR_SNOW.get().defaultBlockState());
        for (long seed = 0; seed < 20; seed++) {
            placeFeature(StellariaFeatures.STAR_ICE_SPIKE.get(), level, origin, seed);
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-5, 0, -5), origin.offset(5, 32, 5))) {
                if (level.getBlockState(pos).is(ice.getBlock()) && pos.getY() == origin.getY()) {
                    helper.assertTrue(!level.getBlockState(pos.below()).isAir(), "une base de pic au-dessus du vide : " + pos);
                }
            }
            fillBox(level, origin.offset(-5, 0, -5), origin.offset(5, 32, 5), Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /** Les trois blocs de corail sont des blocs simples a la pioche qui se redonnent, sans lumiere ni escalier ; l'anemone luit (9), tient sur le sable d'etoile et se teint en cyan. */
    @GameTest(template = "empty5")
    public static void skyCoralBlocksAndAnemone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
        for (String colour : List.of("pink", "teal", "lilac")) {
            Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(Piko.id("sky_coral_" + colour));
            helper.assertTrue(block != Blocks.AIR && block.getClass() == Block.class, "sky_coral_" + colour + " : " + block);
            BlockState state = block.defaultBlockState();
            helper.assertTrue(state.getLightEmission() == 0, "corail lumineux");
            helper.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), "corail pas a la pioche");
            var drops = Block.getDrops(state, level, abs, null);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()), "le corail se redonne : " + drops);
            for (String suffix : List.of("_stairs", "_slab", "_wall")) {
                helper.assertFalse(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(Piko.id("sky_coral_" + colour + suffix)), "sky_coral_" + colour + suffix + " existe");
            }
            helper.setBlock(new BlockPos(2, 2, 2), state);
            helper.assertTrue(level.getBlockState(abs).is(block), "le corail meurt hors de l'eau : " + level.getBlockState(abs));
        }
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
        BlockState anemone = StellariaBiomeBlocks.SKY_ANEMONE.get().defaultBlockState();
        helper.assertTrue(anemone.getLightEmission() == 9, "anemone : lumiere " + anemone.getLightEmission());
        helper.assertFalse(anemone.is(BlockTags.MINEABLE_WITH_PICKAXE), "anemone a la pioche");
        BlockPos pos = new BlockPos(2, 2, 2);
        var soils = List.of(StellariaBiomeBlocks.STAR_SAND.get(), StellariaBiomeBlocks.STAR_SNOW.get(), StellariaBiomeBlocks.STAR_ASH.get(),
                StellariaBiomeBlocks.VOID_SOIL.get(), PikoBlocks.STELLAR_GRASS.get(), PikoBlocks.ASTRAL_STONE.get());
        for (int s = 0; s < soils.size(); s++) {
            helper.setBlock(pos.below(), soils.get(s));
            helper.assertTrue(anemone.canSurvive(level, abs) == (s == 0), "anemone sur " + soils.get(s));
        }
        var drops = Block.getDrops(anemone, level, abs, null);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(StellariaBiomeBlocks.SKY_ANEMONE_ITEM.get()), "l'anemone se redonne : " + drops);
        ItemStack dye = craft(level, CraftingInput.of(1, 1, List.of(new ItemStack(StellariaBiomeBlocks.SKY_ANEMONE_ITEM.get()))));
        helper.assertTrue(dye.is(Items.CYAN_DYE) && dye.getCount() == 1, "1 anemone -> 1 colorant cyan : " + dye);
        helper.succeed();
    }

    /** Chaque relief n'est que dans son biome, a l'etape voulue (cratere : modifications locales, pic : structures de surface, corail : vegetation). */
    @GameTest(template = "empty")
    public static void reliefsOnlyInTheirBiomesAtTheirSteps(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var reliefs = Map.of(
                StellariaBiomes.SKY_REEFS, List.of(Map.entry(net.minecraft.world.level.levelgen.GenerationStep.Decoration.VEGETAL_DECORATION, "stellaria/sky_corals"),
                        Map.entry(net.minecraft.world.level.levelgen.GenerationStep.Decoration.VEGETAL_DECORATION, "stellaria/sky_anemones")),
                StellariaBiomes.STARFROST_WASTES, List.of(Map.entry(net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES, "stellaria/star_ice_spikes")),
                StellariaBiomes.ASHEN_HEATH, List.of(Map.entry(net.minecraft.world.level.levelgen.GenerationStep.Decoration.LOCAL_MODIFICATIONS, "stellaria/craters")));
        var names = reliefs.values().stream().flatMap(List::stream).map(Map.Entry::getValue).toList();
        for (var biome : List.of(StellariaBiomes.SKY_REEFS, StellariaBiomes.STARFROST_WASTES, StellariaBiomes.ASHEN_HEATH, StellariaBiomes.LUNAR_GARDENS,
                StellariaBiomes.NEBULA_WOODS, StellariaBiomes.SUNFRUIT_ORCHARDS, StellariaBiomes.VOID_THICKET, StellariaBiomes.STELLAR_MEADOWS,
                StellariaBiomes.CRYSTAL_FIELDS, StellariaBiomes.AURORA_GROVE)) {
            var steps = biomes.getOrThrow(biome).getGenerationSettings().features();
            var own = reliefs.getOrDefault(biome, List.of());
            for (String name : names) {
                var where = new java.util.ArrayList<net.minecraft.world.level.levelgen.GenerationStep.Decoration>();
                for (int i = 0; i < steps.size(); i++) {
                    if (steps.get(i).stream().anyMatch(h -> h.unwrapKey().orElseThrow().location().getPath().equals(name))) {
                        where.add(net.minecraft.world.level.levelgen.GenerationStep.Decoration.values()[i]);
                    }
                }
                var expected = own.stream().filter(e -> e.getValue().equals(name)).map(Map.Entry::getKey).toList();
                helper.assertTrue(where.equals(expected), biome.location() + " : " + name + " aux etapes " + where + ", attendu " + expected);
            }
        }
        helper.succeed();
    }

    /**
     * Un seul ordre pour toutes les decorations vegetales : Minecraft trie les decorations de tous les biomes d'une dimension et refuse
     * un cycle ; chaque biome est donc une sous-suite de VEGETATION_ORDER, qui n'a pas de doublon et contient tout ce qui est pose.
     */
    @GameTest(template = "empty")
    public static void decorationOrderHasNoCycle(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var holders = StellariaBiomes.ALL.stream().map(biomes::getHolderOrThrow).toList();
        try {
            net.minecraft.world.level.biome.FeatureSorter.buildFeaturesPerStep(holders, holder -> holder.value().getGenerationSettings().features(), true);
        } catch (IllegalStateException cycle) {
            helper.fail("cycle d'ordre entre les biomes de Stellaria : " + cycle.getMessage());
        }
        var order = StellariaBiomes.VEGETATION_ORDER;
        helper.assertTrue(new HashSet<>(order).size() == order.size(), "doublon dans VEGETATION_ORDER : " + order);
        int vegetal = net.minecraft.world.level.levelgen.GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.placement.PlacedFeature>> used = new HashSet<>();
        for (var biome : holders) {
            var steps = biome.value().getGenerationSettings().features();
            int last = -1;
            for (var feature : steps.get(vegetal)) {
                var key = feature.unwrapKey().orElseThrow();
                used.add(key);
                int index = order.indexOf(key);
                helper.assertTrue(index >= 0, biome.key().location() + " : " + key.location() + " absent de VEGETATION_ORDER");
                helper.assertTrue(index > last, biome.key().location() + " : " + key.location() + " hors de l'ordre commun");
                last = index;
            }
        }
        helper.assertTrue(used.equals(new HashSet<>(order)), "VEGETATION_ORDER contient des decorations qu'aucun biome n'utilise : " + order);
        helper.succeed();
    }

    /** L'herbe argentee : un buisson remplacable qui tient sur l'herbe lunaire, ne se ramasse qu'aux cisailles, et ne pousse que dans les Jardins lunaires. */
    @GameTest(template = "empty5")
    public static void silverleafIsShearsOnlyAndLunarOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block silverleaf = StellariaBiomeBlocks.SILVERLEAF.get();
        BlockState state = silverleaf.defaultBlockState();
        helper.assertTrue(silverleaf instanceof fr.piko.stellaria.StarGrassBlock, "l'herbe argentee n'est pas une herbe basse");
        helper.assertTrue(state.is(BlockTags.REPLACEABLE) && state.is(BlockTags.REPLACEABLE_BY_TREES), "l'herbe argentee n'est pas remplacable");
        helper.assertFalse(state.is(BlockTags.MINEABLE_WITH_PICKAXE), "l'herbe argentee est minable a la pioche");
        helper.setBlock(new BlockPos(1, 1, 1), StellariaBiomeBlocks.MOONLIT_GRASS.get());
        helper.assertTrue(state.canSurvive(level, helper.absolutePos(new BlockPos(1, 2, 1))), "l'herbe argentee ne tient pas sur l'herbe lunaire");
        helper.setBlock(new BlockPos(3, 1, 3), PikoBlocks.ASTRAL_STONE.get());
        helper.assertFalse(state.canSurvive(level, helper.absolutePos(new BlockPos(3, 2, 3))), "l'herbe argentee tient sur la pierre nue");
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, silverleaf);
        var bare = Block.getDrops(helper.getBlockState(pos), level, helper.absolutePos(pos), null, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(bare.isEmpty(), "l'herbe argentee donne quelque chose sans cisailles : " + bare);
        var sheared = Block.getDrops(helper.getBlockState(pos), level, helper.absolutePos(pos), null, null, new ItemStack(Items.SHEARS));
        helper.assertTrue(sheared.size() == 1 && sheared.get(0).is(StellariaBiomeBlocks.SILVERLEAF_ITEM.get()), "aux cisailles : " + sheared);
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        for (var biome : StellariaBiomes.ALL) {
            var features = biomes.getOrThrow(biome).getGenerationSettings().features().stream()
                    .flatMap(step -> step.stream()).map(holder -> holder.unwrapKey().orElseThrow().location().getPath()).toList();
            boolean lunar = biome == StellariaBiomes.LUNAR_GARDENS;
            helper.assertTrue(features.contains("stellaria/silverleaf") == lunar, biome.location() + " : herbe argentee mal placee : " + features);
            // les fleurs de lune des Jardins lunaires remplacent le semis des prairies, elles ne s'y ajoutent pas
            helper.assertTrue(features.contains("stellaria/lunar_moon_blooms") == lunar, biome.location() + " : fleurs de lune des jardins mal placees : " + features);
            if (lunar) {
                helper.assertFalse(features.contains("stellaria/meadow_moon_blooms"), "les jardins lunaires cumulent deux semis de fleurs de lune : " + features);
            }
        }
        helper.succeed();
    }

    private static void fillBox(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, 2);
        }
    }

    private static String snapshot(ServerLevel level, BlockPos from, BlockPos to) {
        StringBuilder out = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            out.append(level.getBlockState(pos).hashCode()).append(',');
        }
        return out.toString();
    }

    /** Le progres « Explorateur des etoiles » : un critere par biome, tous requis, et exactement les dix biomes de Stellaria. */
    @GameTest(template = "empty")
    public static void starExplorerNeedsEveryBiome(GameTestHelper helper) {
        var holder = helper.getLevel().getServer().getAdvancements().get(Piko.id("star_explorer"));
        helper.assertTrue(holder != null, "le progres piko:star_explorer existe");
        var advancement = holder.value();
        helper.assertTrue(advancement.parent().orElseThrow().equals(Piko.id("stellaria")), "son parent est stellaria");
        Set<String> expected = new HashSet<>();
        for (var biome : StellariaBiomes.ALL) {
            expected.add(biome.location().toString());
        }
        helper.assertTrue(advancement.criteria().keySet().equals(expected),
                "un critere par biome de StellariaBiomes.ALL, trouve " + advancement.criteria().keySet());
        helper.assertTrue(advancement.requirements().size() == 10, "dix exigences, une par critere");
        for (var requirement : advancement.requirements().requirements()) {
            helper.assertTrue(requirement.size() == 1, "chaque biome est requis (aucun OU), trouve " + requirement);
        }
        helper.assertTrue(advancement.rewards().experience() == 100, "100 points d'experience");
        helper.assertTrue(advancement.display().orElseThrow().getType() == net.minecraft.advancements.AdvancementType.CHALLENGE, "un defi");
        helper.succeed();
    }

    private static boolean placeFeature(net.minecraft.world.level.levelgen.feature.Feature<NoneFeatureConfiguration> feature, ServerLevel level, BlockPos origin, long seed) {
        return feature.place(new net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<>(java.util.Optional.empty(), level,
                level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE));
    }

    private static boolean placeCrater(ServerLevel level, BlockPos origin, long seed) {
        return placeFeature(StellariaFeatures.CRATER.get(), level, origin, seed);
    }

    private static ItemStack craft(ServerLevel level, CraftingInput input) {
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }
}
