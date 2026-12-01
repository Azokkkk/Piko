package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoTags;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaMonsters;
import fr.piko.stellaria.StellariaBiomes;
import fr.piko.stellaria.entity.FrostSpectre;
import fr.piko.stellaria.entity.ScoriaGolem;
import fr.piko.stellaria.entity.StellariaMonsterRules;
import fr.piko.stellaria.entity.ThrownFrostShard;
import fr.piko.stellaria.entity.VoidProwler;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le butin des monstres de Stellaria et ce qu'il fabrique : braise d'astre, eclats, sorbet et lanterne du neant. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellariaMonsterGameTests {
    /** Ce que l'etabli fait de ces objets poses dans une grille de cote donne (vide si aucune recette). */
    private static ItemStack craft(GameTestHelper helper, int side, ItemStack... cells) {
        List<ItemStack> grid = new ArrayList<>(Collections.nCopies(side * side, ItemStack.EMPTY));
        for (int i = 0; i < cells.length; i++) {
            grid.set(i, cells[i]);
        }
        CraftingInput input = CraftingInput.of(side, side, grid);
        var level = helper.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(RecipeHolder::value).map(recipe -> recipe.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "empty")
    public static void starEmberBurnsTwiceAsLongAsCoal(GameTestHelper helper) {
        int ember = new ItemStack(StellariaMonsters.STAR_EMBER.get()).getBurnTime(RecipeType.SMELTING);
        int coal = new ItemStack(Items.COAL).getBurnTime(RecipeType.SMELTING);
        helper.assertTrue(ember == 3200, "la braise d'astre brule 3200 ticks : " + ember);
        helper.assertTrue(ember == 2 * coal, "le double du charbon (" + coal + ") : " + ember);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void frostShardsMakeStarIce(GameTestHelper helper) {
        ItemStack shard = new ItemStack(StellariaMonsters.FROST_SHARD.get());
        ItemStack result = craft(helper, 2, shard.copy(), shard.copy(), shard.copy(), shard.copy());
        helper.assertTrue(result.is(StellariaBiomeBlocks.STAR_ICE_ITEM.get()) && result.getCount() == 1, "une glace d'etoile : " + result);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shadowShardMakesVoidLantern(GameTestHelper helper) {
        ItemStack nugget = new ItemStack(Items.IRON_NUGGET);
        ItemStack shard = new ItemStack(StellariaMonsters.SHADOW_SHARD.get());
        ItemStack result = craft(helper, 3, nugget.copy(), nugget.copy(), nugget.copy(), nugget.copy(), shard, nugget.copy(),
                nugget.copy(), nugget.copy(), nugget.copy());
        helper.assertTrue(result.is(StellariaMonsters.VOID_LANTERN_ITEM.get()) && result.getCount() == 1, "une lanterne du neant : " + result);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stellarSorbetRecipe(GameTestHelper helper) {
        ItemStack result = craft(helper, 3, new ItemStack(Items.BOWL), new ItemStack(StellariaBiomeBlocks.SUNFRUIT.get()),
                new ItemStack(StellariaMonsters.FROST_SHARD.get()));
        helper.assertTrue(result.is(StellariaMonsters.STELLAR_SORBET.get()) && result.getCount() == 1, "un sorbet stellaire : " + result);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stellarSorbetProtectsFromFire(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0);
        ItemStack sorbet = new ItemStack(StellariaMonsters.STELLAR_SORBET.get());
        helper.assertTrue(sorbet.getMaxStackSize() == 1, "pile de 1 : " + sorbet.getMaxStackSize());
        var food = sorbet.getFoodProperties(player);
        helper.assertTrue(food != null && food.nutrition() == 4 && !food.canAlwaysEat(), "faim 4, pas toujours comestible : " + food);
        ItemStack rest = sorbet.finishUsingItem(helper.getLevel(), player);
        var effect = player.getEffect(MobEffects.FIRE_RESISTANCE);
        helper.assertTrue(effect != null && effect.getDuration() == 1200, "Resistance au feu 1200 ticks : " + effect);
        helper.assertTrue(player.getFoodData().getFoodLevel() == 14, "faim +4 : " + player.getFoodData().getFoodLevel());
        helper.assertTrue(Math.abs(player.getFoodData().getSaturationLevel() - 4.8f) < 0.001f, "saturation +4,8 : " + player.getFoodData().getSaturationLevel());
        helper.assertTrue(rest.is(Items.BOWL), "le bol revient : " + rest);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void voidLanternHangsAndGlows(GameTestHelper helper) {
        BlockPos ceiling = new BlockPos(1, 3, 1);
        BlockPos lantern = ceiling.below();
        helper.setBlock(ceiling, Blocks.STONE);
        helper.setBlock(lantern, StellariaMonsters.VOID_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        helper.runAfterDelay(5, () -> {
            helper.assertBlock(lantern, block -> block == StellariaMonsters.VOID_LANTERN.get(), "la lanterne suspendue tient");
            var state = helper.getBlockState(lantern);
            helper.assertTrue(state.getValue(LanternBlock.HANGING), "elle est suspendue");
            helper.assertTrue(state.getLightEmission() == 13, "lumiere 13 : " + state.getLightEmission());
            helper.assertTrue(StellariaMonsters.VOID_LANTERN.get().defaultBlockState().getLightEmission() == 13, "lumiere 13 posee");
            helper.assertTrue(state.hasProperty(LanternBlock.WATERLOGGED), "elle se pose dans l'eau");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ l'apparition des monstres

    /** Les monstres de Stellaria : chaque tache en ajoute un ici, et tous les tests d'apparition le parcourent. */
    private static List<EntityType<? extends Mob>> monsters() {
        return List.of(StellariaMonsters.VOID_PROWLER.get(), StellariaMonsters.FROST_SPECTRE.get(), StellariaMonsters.SCORIA_GOLEM.get());
    }

    /** Pour chaque monstre, son biome (le seul ou il apparait), son poids et ses groupes. */
    private record Habitat(net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome, int weight, int min, int max) {}

    private static Habitat habitatOf(EntityType<?> type) {
        if (type == StellariaMonsters.VOID_PROWLER.get()) {
            return new Habitat(StellariaBiomes.VOID_THICKET, 8, 1, 2);
        }
        if (type == StellariaMonsters.FROST_SPECTRE.get()) {
            return new Habitat(StellariaBiomes.STARFROST_WASTES, 8, 1, 2);
        }
        if (type == StellariaMonsters.SCORIA_GOLEM.get()) {
            return new Habitat(StellariaBiomes.ASHEN_HEATH, 6, 1, 1);
        }
        throw new IllegalArgumentException("monstre sans habitat : " + type);
    }

    private static List<Block> monsterGrounds() {
        return List.of(StellariaBiomeBlocks.VOID_GRASS.get(), StellariaBiomeBlocks.VOID_SOIL.get(), StellariaBiomeBlocks.STAR_SNOW.get(),
                StellariaBiomeBlocks.STAR_ICE.get(), StellariaBiomeBlocks.STAR_ASH.get(), StellariaBiomeBlocks.SCORIA.get());
    }

    private static <T extends Mob> boolean naturalSpawnOk(EntityType<T> type, GameTestHelper helper, BlockPos spot) {
        return SpawnPlacements.checkSpawnRules(type, helper.getLevel(), MobSpawnType.NATURAL, helper.absolutePos(spot), RandomSource.create(7));
    }

    // Les tests qui comptent les monstres alentour (plafond de 2 a 32 blocs) ont leur propre lot : les lots se suivent, alors que les tests d'un meme
    // lot tournent ensemble, et un monstre pose par un autre test fausserait le compte.
    @GameTest(template = "empty", batch = "stellariaMonsterRules")
    public static void stellariaMonstersIgnoreDaylight(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getDifficulty() != Difficulty.PEACEFUL,
                "le serveur de test est en Paisible : les monstres n'y apparaissent jamais, le test ne prouverait rien");
        BlockPos floor = new BlockPos(1, 1, 1);
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        helper.setBlock(spot.east(), Blocks.GLOWSTONE);  // lumiere 15 a cote : la regle de l'obscurite des monstres vanilla ne joue pas
        for (var type : monsters()) {
            for (Block ground : monsterGrounds()) {
                helper.setBlock(floor, ground);
                helper.assertTrue(ground.defaultBlockState().is(PikoTags.Blocks.STELLARIA_MONSTER_GROUND), ground + " hors de stellaria_monster_ground");
                helper.assertTrue(naturalSpawnOk(type, helper, spot), type + " devrait apparaitre sur " + ground + " en pleine lumiere");
            }
            helper.setBlock(floor, Blocks.STONE);
            helper.assertFalse(naturalSpawnOk(type, helper, spot), type + " ne doit pas apparaitre sur la pierre");
        }
        helper.succeed();
    }

    /**
     * Les tests « pleine lumiere » n'affirment qu'une fois la lumiere calculee : le moteur de lumiere traite la pierre lumineuse sur son propre fil,
     * et sous charge le premier tick ne suffit pas. On attend donc (sans delai fixe) que la case de l'apparition soit a 14 ou plus, puis on affirme
     * une seule fois, sans rien relacher de ce qui est verifie.
     */
    private static void whenLit(GameTestHelper helper, BlockPos spot, Runnable assertions) {
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(spot)) >= 14,
                        "pleine lumiere a cote de la pierre lumineuse (la lumiere n'est pas encore calculee)"))
                .thenExecute(assertions)
                .thenSucceed();
    }

    /**
     * Le controle complet du moteur (EventHooks.checkSpawnPosition) et pas seulement SpawnPlacements : Monster.checkSpawnRules ajoute un second filtre de
     * lumiere (getWalkTargetValue) qui refuse le monstre en plein jour.
     */
    @GameTest(template = "empty", batch = "stellariaMonsterRules")
    public static void prowlerPassesTheFullEngineCheckInDaylight(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getDifficulty() != Difficulty.PEACEFUL, "le serveur de test est en Paisible");
        BlockPos floor = new BlockPos(1, 1, 1);
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        helper.setBlock(spot.east(), Blocks.GLOWSTONE);
        helper.setBlock(floor, StellariaBiomeBlocks.VOID_GRASS.get());
        whenLit(helper, spot, () -> {
            VoidProwler prowler = StellariaMonsters.VOID_PROWLER.get().create(helper.getLevel());
            BlockPos abs = helper.absolutePos(spot);
            prowler.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
            helper.assertTrue(net.neoforged.neoforge.event.EventHooks.checkSpawnPosition(prowler, helper.getLevel(), MobSpawnType.NATURAL),
                    "le rodeur est accepte par le controle complet du moteur en pleine lumiere");
        });
    }

    /** La sentinelle stellaire (generateurs des sanctuaires, salles eclairees) passe-t-elle le controle du moteur en pleine lumiere ? */
    @GameTest(template = "empty", batch = "stellariaMonsterRules")
    public static void sentinelPassesTheSpawnerCheckInDaylight(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getDifficulty() != Difficulty.PEACEFUL, "le serveur de test est en Paisible");
        BlockPos spot = new BlockPos(1, 2, 1);
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.east(), Blocks.GLOWSTONE);
        helper.setBlock(spot.below(), Blocks.STONE);
        whenLit(helper, spot, () -> {
            var sentinel = PikoEntities.SENTINEL.get().create(helper.getLevel());
            BlockPos abs = helper.absolutePos(spot);
            sentinel.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
            helper.assertTrue(net.neoforged.neoforge.event.EventHooks.checkSpawnPositionSpawner(sentinel, helper.getLevel(), MobSpawnType.SPAWNER,
                    new net.minecraft.world.level.SpawnData(), new net.minecraft.world.level.BaseSpawner() {
                        @Override
                        public void broadcastEvent(net.minecraft.world.level.Level level, BlockPos pos, int event) {}
                    }), "la sentinelle est acceptee en pleine lumiere (generateur)");
            helper.assertTrue(net.neoforged.neoforge.event.EventHooks.checkSpawnPosition(sentinel, helper.getLevel(), MobSpawnType.NATURAL),
                    "la sentinelle est acceptee en pleine lumiere (naturel)");
        });
    }

    @GameTest(template = "empty", batch = "stellariaMonsterRules")
    public static void nothingSpawnsOnArrivalPlatforms(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1, 1, 1);
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        List<EntityType<? extends Mob>> all = new ArrayList<>(monsters());
        all.add(PikoEntities.METEORITE.get());
        helper.setBlock(floor, Blocks.STONE);
        for (var type : all) {  // temoin : ailleurs que sur la plateforme, la meteorite apparait comme avant et les monstres selon leur sol
            if (type == PikoEntities.METEORITE.get()) {
                helper.assertTrue(naturalSpawnOk(type, helper, spot), type + " apparait toujours sur la pierre");
            }
        }
        for (var type : all) {
            for (Block brick : List.of(PikoBlocks.ASTRAL_BRICKS.get(), PikoBlocks.POLISHED_ASTRAL_STONE.get())) {
                helper.setBlock(floor, brick);
                helper.assertTrue(brick.defaultBlockState().is(PikoTags.Blocks.STELLARIA_ARRIVAL_PLATFORM), brick + " hors de stellaria_arrival_platform");
                helper.assertFalse(naturalSpawnOk(type, helper, spot), type + " ne doit pas apparaitre sur " + brick);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void monstersNeverSpawnInPeaceful(GameTestHelper helper) {
        BlockState grass = StellariaBiomeBlocks.VOID_GRASS.get().defaultBlockState();
        helper.assertFalse(StellariaMonsterRules.allowedToSpawn(Difficulty.PEACEFUL, grass, 0), "jamais en Paisible");
        for (Difficulty difficulty : List.of(Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD)) {
            helper.assertTrue(StellariaMonsterRules.allowedToSpawn(difficulty, grass, 0), "apparait en " + difficulty);
        }
        helper.assertFalse(StellariaMonsterRules.allowedToSpawn(Difficulty.NORMAL, Blocks.STONE.defaultBlockState(), 0), "pas sur la pierre");
        helper.succeed();
    }

    @GameTest(template = "empty11", batch = "stellariaMonsterGroups")
    public static void monstersSpawnInSmallGroups(GameTestHelper helper) {
        BlockState grass = StellariaBiomeBlocks.VOID_GRASS.get().defaultBlockState();
        helper.assertTrue(StellariaMonsterRules.allowedToSpawn(Difficulty.NORMAL, grass, 1), "un seul voisin : permis");
        helper.assertFalse(StellariaMonsterRules.allowedToSpawn(Difficulty.NORMAL, grass, 2), "deux voisins : refuse");
        BlockPos floor = new BlockPos(5, 1, 10);
        helper.setBlock(floor, StellariaBiomeBlocks.VOID_GRASS.get());
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        for (var type : monsters()) {
            // seule l'espece compte : deux meteorites alentour ne genent pas un monstre
            for (int i = 0; i < 2; i++) {
                helper.spawn(PikoEntities.METEORITE.get(), new BlockPos(i * 10, 1, 0)).setNoAi(true);
            }
            helper.assertTrue(naturalSpawnOk(type, helper, spot), "les autres especes ne comptent pas");
            Mob first = helper.spawn(type, new BlockPos(0, 1, 0));
            first.setNoAi(true);
            helper.assertTrue(naturalSpawnOk(type, helper, spot), type + " : un seul voisin, le suivant apparait");
            Mob second = helper.spawn(type, new BlockPos(10, 1, 0));
            second.setNoAi(true);
            helper.assertFalse(naturalSpawnOk(type, helper, spot), type + " : deux voisins a 10 blocs, un troisieme est refuse");
            first.discard();
            second.discard();
        }
        helper.getLevel().getEntitiesOfClass(Mob.class, helper.getBounds()).forEach(Mob::discard);
        helper.succeed();
    }

    /** Jamais {@code makeMockServerPlayerInLevel}, qui fait planter le serveur de test quand Create est charge : un joueur factice, ajoute aux joueurs du monde. */
    @GameTest(template = "empty11")
    public static void monstersStayWhileAPlayerIsNear(GameTestHelper helper) {
        var level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        player.moveTo(helper.absoluteVec(new Vec3(10.5, 1, 5.5)));
        level.players().add(player);
        try {
            for (var type : monsters()) {
                Mob monster = helper.spawn(type, new BlockPos(0, 1, 5));
                helper.assertTrue(level.getNearestPlayer(monster, -1.0) == player, "le joueur est bien le plus proche du " + type);
                for (int i = 0; i < 200; i++) {
                    monster.setNoActionTime(1000);  // inactif depuis longtemps : la regle de disparition aleatoire est la
                    monster.checkDespawn();
                }
                helper.assertTrue(monster.isAlive() && !monster.isRemoved(), type + " a disparu a 10 blocs d'un joueur");
                monster.discard();
            }
        } finally {
            level.players().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void biomesSpawnTheirMonsters(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : StellariaBiomes.ALL) {
            var settings = biomes.getOrThrow(key).getMobSettings();
            var monster = settings.getMobs(MobCategory.MONSTER).unwrap();
            for (var type : monsters()) {
                var habitat = habitatOf(type);
                var data = monster.stream().filter(d -> d.type == type).findFirst();
                helper.assertTrue(data.isPresent() == key.equals(habitat.biome()), key.location() + " : " + type + " present = " + data.isPresent());
                data.ifPresent(d -> helper.assertTrue(d.getWeight().asInt() == habitat.weight() && d.minCount == habitat.min() && d.maxCount == habitat.max(),
                        key.location() + " : poids " + habitat.weight() + ", groupes " + habitat.min() + " a " + habitat.max()));
                for (MobCategory category : List.of(MobCategory.CREATURE, MobCategory.AMBIENT)) {
                    helper.assertTrue(settings.getMobs(category).unwrap().stream().noneMatch(d -> d.type == type), key.location() + " : " + type + " dans " + category);
                }
            }
            var meteorite = monster.stream().filter(d -> d.type == PikoEntities.METEORITE.get()).findFirst();
            helper.assertTrue(meteorite.isPresent(), key.location() + " : meteorite");
            helper.assertTrue(meteorite.get().minCount == 1 && meteorite.get().maxCount == 2, key.location() + " : meteorites par 1 a 2");
            if (key.equals(StellariaBiomes.ASHEN_HEATH)) {
                helper.assertTrue(meteorite.get().getWeight().asInt() == 30, "lande cendree : les meteorites gardent leur poids de 30 : " + meteorite.get().getWeight().asInt());
            }
        }
        // les faunes ne bougent pas : le taillis du neant n'a toujours que le lapin lunaire et la meduse
        var thicket = biomes.getOrThrow(StellariaBiomes.VOID_THICKET).getMobSettings();
        helper.assertTrue(thicket.getMobs(MobCategory.CREATURE).unwrap().stream().allMatch(d -> d.type == PikoEntities.MOON_RABBIT.get()), "taillis : creatures");
        helper.assertTrue(thicket.getMobs(MobCategory.AMBIENT).unwrap().stream().allMatch(d -> d.type == PikoEntities.STAR_JELLYFISH.get()), "taillis : ambiance");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ le rodeur du neant

    @GameTest(template = "empty")
    public static void voidProwlerFadesWithDistance(GameTestHelper helper) {
        double[][] cases = {{20, 0.12}, {8, 0.12}, {6, 0.56}, {4, 1}, {1, 1}};
        for (double[] c : cases) {
            float alpha = VoidProwler.bodyAlpha(c[0]);
            helper.assertTrue(Math.abs(alpha - c[1]) < 0.001, "opacite a " + c[0] + " blocs : " + alpha + " au lieu de " + c[1]);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void voidProwlerStats(GameTestHelper helper) {
        VoidProwler prowler = helper.spawn(StellariaMonsters.VOID_PROWLER.get(), new BlockPos(1, 1, 1));
        helper.assertTrue(prowler.getAttributeBaseValue(Attributes.MAX_HEALTH) == 30, "30 PV : " + prowler.getAttributeBaseValue(Attributes.MAX_HEALTH));
        helper.assertTrue(prowler.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == 7, "7 degats : " + prowler.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
        helper.assertTrue(Math.abs(prowler.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) - 0.36) < 1e-6, "vitesse 0,36 : " + prowler.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
        helper.assertTrue(prowler.getAttributeBaseValue(Attributes.FOLLOW_RANGE) == 24, "suivi 24 : " + prowler.getAttributeBaseValue(Attributes.FOLLOW_RANGE));
        helper.assertTrue(prowler.getType().getCategory() == MobCategory.MONSTER, "categorie MONSTER");
        helper.assertTrue(Math.abs(prowler.getType().getWidth() - 0.9f) < 1e-6 && Math.abs(prowler.getType().getHeight() - 0.9f) < 1e-6, "taille 0,9 x 0,9");
        helper.assertTrue(prowler.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof LeapAtTargetGoal), "il bondit sur sa cible");
        helper.assertTrue(prowler.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof MeleeAttackGoal), "puis il frappe");
        prowler.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void voidProwlerLoot(GameTestHelper helper) {
        VoidProwler prowler = helper.spawn(StellariaMonsters.VOID_PROWLER.get(), new BlockPos(1, 1, 1));
        prowler.setNoAi(true);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(prowler.getLootTable());
        int min = 99, max = -1;
        for (int i = 0; i < 400; i++) {
            int shards = shadowShards(table.getRandomItems(lootParams(helper, prowler, null)));
            min = Math.min(min, shards);
            max = Math.max(max, shards);
        }
        helper.assertTrue(min == 0 && max == 2, "0 a 2 eclats d'ombre, bornes atteintes : " + min + " a " + max);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        int most = 0, least = 99;
        for (int i = 0; i < 400; i++) {
            int shards = shadowShards(table.getRandomItems(lootParams(helper, prowler, player)));
            most = Math.max(most, shards);
            least = Math.min(least, shards);
        }
        helper.assertTrue(most == 5 && least >= 3, "Butin III : +3 par niveau, de 3 a 5 : " + least + " a " + most);
        prowler.discard();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ le spectre de givre

    /** Comme celui du rodeur : le controle complet du moteur, ou Monster.checkSpawnRules refuserait le spectre en plein jour. */
    @GameTest(template = "empty", batch = "stellariaMonsterRules")
    public static void frostSpectreSpawnsInDaylight(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getDifficulty() != Difficulty.PEACEFUL, "le serveur de test est en Paisible");
        BlockPos floor = new BlockPos(1, 1, 1);
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        helper.setBlock(spot.east(), Blocks.GLOWSTONE);
        helper.setBlock(floor, StellariaBiomeBlocks.STAR_SNOW.get());
        whenLit(helper, spot, () -> {
            FrostSpectre spectre = StellariaMonsters.FROST_SPECTRE.get().create(helper.getLevel());
            BlockPos abs = helper.absolutePos(spot);
            spectre.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
            helper.assertTrue(net.neoforged.neoforge.event.EventHooks.checkSpawnPosition(spectre, helper.getLevel(), MobSpawnType.NATURAL),
                    "le spectre est accepte par le controle complet du moteur en pleine lumiere, sur la neige d'etoile");
        });
    }

    /** Un plancher de pierre de 11 x 11 a la hauteur 1 : les entites posees dessus ne tombent pas. */
    private static void stoneFloor(GameTestHelper helper) {
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /** Un eclat de givre tire par {@code owner} depuis {@code at} (coordonnees du test) avec cette vitesse : il ne rate rien, rien n'est sur sa route. */
    private static ThrownFrostShard shardFrom(GameTestHelper helper, FrostSpectre owner, Vec3 at, Vec3 velocity) {
        ThrownFrostShard shard = new ThrownFrostShard(helper.getLevel(), owner);
        shard.setPos(helper.absoluteVec(at));
        shard.shoot(velocity.x, velocity.y, velocity.z, (float) velocity.length(), 0);
        helper.getLevel().addFreshEntity(shard);
        return shard;
    }

    /** L'etat de chaque bloc du plateau (11 x 6 x 11) : pour verifier que rien n'a bouge. */
    private static List<BlockState> plateau(GameTestHelper helper) {
        List<BlockState> states = new ArrayList<>();
        for (int x = 0; x <= 10; x++) {
            for (int y = 0; y <= 5; y++) {
                for (int z = 0; z <= 10; z++) {
                    states.add(helper.getBlockState(new BlockPos(x, y, z)));
                }
            }
        }
        return states;
    }

    /** Un spectre cree par /summon ou un generateur est charge depuis un tag sans NoGravity : il ne doit pas tomber. */
    @GameTest(template = "empty11")
    public static void frostSpectreKeepsNoGravityWhenLoaded(GameTestHelper helper) {
        FrostSpectre spectre = StellariaMonsters.FROST_SPECTRE.get().create(helper.getLevel());
        spectre.load(new net.minecraft.nbt.CompoundTag());
        helper.assertTrue(spectre.isNoGravity(), "le spectre charge depuis un tag sans NoGravity vole toujours");
        helper.succeed();
    }

    // Un husk plutot qu'un zombie : le zombie brule au soleil de Stellaria (toujours midi), et ses points de vie bougeraient seuls.
    @GameTest(template = "empty11")
    public static void frostShardSlowsWhatItHits(GameTestHelper helper) {
        stoneFloor(helper);
        FrostSpectre spectre = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(2, 3, 5));
        spectre.setNoAi(true);
        Husk victim = helper.spawn(EntityType.HUSK, new BlockPos(8, 2, 5));
        victim.setNoAi(true);
        victim.getAttribute(Attributes.ARMOR).setBaseValue(0);  // la peau du zombie (armure 2) rognerait les 3 degats : on compte les degats bruts
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            victim.setItemSlot(slot, ItemStack.EMPTY);
        }
        List<BlockState> before = plateau(helper);
        float health = victim.getHealth();
        // l'eclat part a 1,5 bloc a l'ouest du husk, a mi-hauteur, droit sur lui
        ThrownFrostShard shard = shardFrom(helper, spectre, new Vec3(6.5, 2.9, 5.5), new Vec3(1, 0, 0));
        // un second tire droit sur le plancher : il disparait sans rien casser ni rien laisser
        ThrownFrostShard stray = shardFrom(helper, spectre, new Vec3(4.5, 2.6, 8.5), new Vec3(0, -1, 0));
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(shard.isRemoved(), "l'eclat a disparu a l'impact");
            helper.assertTrue(stray.isRemoved(), "l'eclat tombe sur le plancher a disparu");
            helper.assertTrue(Math.abs(health - victim.getHealth() - ThrownFrostShard.DAMAGE) < 0.001f, "3 degats : " + health + " -> " + victim.getHealth());
            var slow = victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            helper.assertTrue(slow != null && slow.getAmplifier() == 1, "Lenteur II : " + slow);
            helper.assertTrue(slow.getDuration() > 0 && slow.getDuration() <= 60, "Lenteur pendant 3 s au plus : " + slow.getDuration());
            helper.assertTrue(plateau(helper).equals(before), "aucun bloc du plateau n'a change");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, helper.getBounds()).isEmpty(), "rien ne reste a ramasser");
            spectre.discard();
            victim.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty11")
    public static void frostShardSparesSpectres(GameTestHelper helper) {
        stoneFloor(helper);
        FrostSpectre shooter = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(2, 3, 5));
        FrostSpectre other = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(8, 3, 5));
        shooter.setNoAi(true);
        other.setNoAi(true);
        float health = other.getHealth();
        ThrownFrostShard shard = shardFrom(helper, shooter, new Vec3(6.5, 3.8, 5.5), new Vec3(1, 0, 0));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(shard.isRemoved(), "l'eclat a disparu en touchant l'autre spectre");
            helper.assertTrue(other.getHealth() == health, "le spectre touche garde ses points de vie : " + other.getHealth());
            helper.assertTrue(other.getActiveEffects().isEmpty(), "et n'a aucun effet : " + other.getActiveEffects());
            shooter.discard();
            other.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty11")
    public static void frostSpectreNeverFalls(GameTestHelper helper) {
        stoneFloor(helper);
        FrostSpectre still = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(2, 7, 2));  // 5 blocs au-dessus du plancher (dessus a 2)
        still.setNoAi(true);
        FrostSpectre roaming = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(8, 7, 8));
        helper.assertTrue(still.isNoGravity() && roaming.isNoGravity(), "sans gravite");
        helper.runAfterDelay(100, () -> {
            for (FrostSpectre spectre : List.of(still, roaming)) {
                helper.assertTrue(spectre.fallDistance == 0, "aucune chute : " + spectre.fallDistance);
                helper.assertFalse(spectre.onGround(), "toujours en l'air");
                helper.assertTrue(spectre.getY() > helper.absoluteVec(new Vec3(0, 2.1, 0)).y, "au-dessus du sol : " + spectre.getY());
                helper.assertTrue(spectre.getHealth() == spectre.getMaxHealth(), "points de vie intacts : " + spectre.getHealth());
            }
            helper.assertFalse(roaming.causeFallDamage(20, 1, roaming.damageSources().fall()), "pas de degats de chute");
            still.discard();
            roaming.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty11")
    public static void frostSpectreHoversAboveIslands(GameTestHelper helper) {
        // tres haut au-dessus du plateau, pour que rien d'autre ne soit a moins de 6 blocs sous les colonnes essayees
        BlockPos slab = new BlockPos(3, 40, 3);
        helper.setBlock(slab, Blocks.STONE);
        var level = helper.getLevel();
        for (int above : new int[] {2, 3, 6}) {
            helper.assertTrue(FrostSpectre.isHoverSpot(level, helper.absolutePos(slab.above(above))), above + " blocs au-dessus de la dalle : un point de vol");
        }
        helper.assertFalse(FrostSpectre.isHoverSpot(level, helper.absolutePos(slab.above(7))), "7 blocs au-dessus : trop haut");
        helper.assertFalse(FrostSpectre.isHoverSpot(level, helper.absolutePos(slab.above(20))), "20 blocs au-dessus : trop haut");
        helper.assertFalse(FrostSpectre.isHoverSpot(level, helper.absolutePos(slab.above(1))), "contre la dalle : trop bas");
        helper.assertFalse(FrostSpectre.isHoverSpot(level, helper.absolutePos(new BlockPos(8, 43, 8))), "une colonne vide : pas de point de vol");
        helper.assertTrue(FrostSpectre.isHoverSpot(level, helper.absolutePos(slab.offset(0, 4, 0))), "4 blocs, au milieu");
        helper.setBlock(slab, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void frostSpectreStats(GameTestHelper helper) {
        FrostSpectre spectre = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(1, 1, 1));
        spectre.setNoAi(true);
        helper.assertTrue(spectre.getAttributeBaseValue(Attributes.MAX_HEALTH) == 20 && spectre.getHealth() == 20, "20 PV : " + spectre.getHealth());
        helper.assertTrue(Math.abs(spectre.getAttributeBaseValue(Attributes.FLYING_SPEED) - 0.6) < 1e-6, "vitesse de vol 0,6 : " + spectre.getAttributeBaseValue(Attributes.FLYING_SPEED));
        helper.assertTrue(Math.abs(spectre.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) - 0.3) < 1e-6, "vitesse 0,3 : " + spectre.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
        helper.assertTrue(spectre.getAttributeBaseValue(Attributes.FOLLOW_RANGE) == 24, "suivi 24 : " + spectre.getAttributeBaseValue(Attributes.FOLLOW_RANGE));
        helper.assertTrue(spectre.getType().getCategory() == MobCategory.MONSTER, "categorie MONSTER");
        helper.assertTrue(Math.abs(spectre.getType().getWidth() - 0.7f) < 1e-6 && Math.abs(spectre.getType().getHeight() - 1.6f) < 1e-6, "taille 0,7 x 1,6");
        helper.assertTrue(spectre.getMoveControl() instanceof FlyingMoveControl, "il vole");
        helper.assertTrue(spectre.getNavigation() instanceof FlyingPathNavigation, "et se dirige en l'air");
        helper.assertTrue(spectre.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof RangedAttackGoal), "il lance des eclats");
        var shard = StellariaMonsters.FROST_SHARD_ENTITY.get();
        helper.assertTrue(shard.getCategory() == MobCategory.MISC, "l'eclat lance : categorie MISC");
        helper.assertTrue(Math.abs(shard.getWidth() - 0.25f) < 1e-6 && Math.abs(shard.getHeight() - 0.25f) < 1e-6, "l'eclat lance : 0,25 x 0,25");
        helper.assertTrue(ThrownFrostShard.DAMAGE == 3, "3 degats");
        helper.assertTrue(StellariaMonsters.FROST_SPECTRE_SPAWN_EGG.get().getDefaultInstance().is(StellariaMonsters.FROST_SPECTRE_SPAWN_EGG.get()), "son oeuf existe");
        spectre.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void frostSpectreLoot(GameTestHelper helper) {
        FrostSpectre spectre = helper.spawn(StellariaMonsters.FROST_SPECTRE.get(), new BlockPos(1, 1, 1));
        spectre.setNoAi(true);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(spectre.getLootTable());
        int min = 99, max = -1;
        for (int i = 0; i < 400; i++) {
            int shards = frostShards(table.getRandomItems(lootParams(helper, spectre, null)));
            min = Math.min(min, shards);
            max = Math.max(max, shards);
        }
        helper.assertTrue(min == 1 && max == 2, "1 a 2 eclats de givre, bornes atteintes : " + min + " a " + max);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        int most = 0, least = 99;
        for (int i = 0; i < 400; i++) {
            int shards = frostShards(table.getRandomItems(lootParams(helper, spectre, player)));
            most = Math.max(most, shards);
            least = Math.min(least, shards);
        }
        helper.assertTrue(most == 5 && least >= 4, "Butin III : +1 par niveau, de 4 a 5 : " + least + " a " + most);
        spectre.discard();
        helper.succeed();
    }

    private static int frostShards(List<ItemStack> loot) {
        List<ItemStack> real = loot.stream().filter(stack -> !stack.isEmpty()).toList();
        if (!real.stream().allMatch(stack -> stack.is(StellariaMonsters.FROST_SHARD.get()))) {
            throw new AssertionError("rien d'autre que des eclats de givre : " + loot);
        }
        return real.stream().mapToInt(ItemStack::getCount).sum();
    }

    // ------------------------------------------------------------------------------------------------ le golem de scorie

    /** Comme le rodeur et le spectre : le controle complet du moteur, ou Monster.checkSpawnRules refuserait le golem en plein jour. */
    @GameTest(template = "empty", batch = "stellariaMonsterRules")
    public static void scoriaGolemSpawnsInDaylight(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getDifficulty() != Difficulty.PEACEFUL, "le serveur de test est en Paisible");
        BlockPos floor = new BlockPos(1, 1, 1);
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        helper.setBlock(spot.east(), Blocks.GLOWSTONE);
        helper.setBlock(floor, StellariaBiomeBlocks.STAR_ASH.get());
        whenLit(helper, spot, () -> {
            ScoriaGolem golem = StellariaMonsters.SCORIA_GOLEM.get().create(helper.getLevel());
            BlockPos abs = helper.absolutePos(spot);
            golem.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
            helper.assertTrue(net.neoforged.neoforge.event.EventHooks.checkSpawnPosition(golem, helper.getLevel(), MobSpawnType.NATURAL),
                    "le golem est accepte par le controle complet du moteur en pleine lumiere, sur la cendre d'etoile");
        });
    }

    @GameTest(template = "empty")
    public static void scoriaGolemIsHeavy(GameTestHelper helper) {
        ScoriaGolem golem = helper.spawn(StellariaMonsters.SCORIA_GOLEM.get(), new BlockPos(1, 1, 1));
        golem.setNoAi(true);
        helper.assertTrue(golem.getAttributeBaseValue(Attributes.MAX_HEALTH) == 50 && golem.getHealth() == 50, "50 PV : " + golem.getHealth());
        helper.assertTrue(golem.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == 9, "9 degats : " + golem.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
        helper.assertTrue(Math.abs(golem.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) - 0.2) < 1e-6, "vitesse 0,2 : " + golem.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
        helper.assertTrue(golem.getAttributeBaseValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "resistance au recul 1 : " + golem.getAttributeBaseValue(Attributes.KNOCKBACK_RESISTANCE));
        helper.assertTrue(Math.abs(golem.getAttributeBaseValue(Attributes.ATTACK_KNOCKBACK) - 1.5) < 1e-6, "recul d'attaque 1,5 : " + golem.getAttributeBaseValue(Attributes.ATTACK_KNOCKBACK));
        helper.assertTrue(golem.getAttributeBaseValue(Attributes.FOLLOW_RANGE) == 20, "suivi 20 : " + golem.getAttributeBaseValue(Attributes.FOLLOW_RANGE));
        helper.assertTrue(golem.getType().getCategory() == MobCategory.MONSTER, "categorie MONSTER");
        helper.assertTrue(Math.abs(golem.getType().getWidth() - 1.4f) < 1e-6 && Math.abs(golem.getType().getHeight() - 2.2f) < 1e-6, "taille 1,4 x 2,2");
        helper.assertTrue(golem.getType().fireImmune() && golem.fireImmune(), "insensible au feu");
        helper.assertTrue(golem.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof MeleeAttackGoal), "il frappe au corps a corps");
        helper.assertTrue(StellariaMonsters.SCORIA_GOLEM_SPAWN_EGG.get().getDefaultInstance().is(StellariaMonsters.SCORIA_GOLEM_SPAWN_EGG.get()), "son oeuf existe");
        golem.discard();
        helper.succeed();
    }

    /**
     * Le feu et la lave ne lui font rien, ni la cendre ardente (un bloc de magma : degats de sol brulant, qui sont du feu). Le temoin, une vache sans IA sur
     * la meme cendre, doit y perdre des PV : sans lui, le test ne prouverait rien.
     */
    @GameTest(template = "empty11")
    public static void scoriaGolemIgnoresFire(GameTestHelper helper) {
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 1, z), StellariaBiomeBlocks.EMBER_ASH.get());
            }
        }
        BlockPos pool = new BlockPos(8, 1, 8);
        helper.setBlock(pool, Blocks.LAVA);
        helper.setBlock(pool.above(), Blocks.LAVA);
        ScoriaGolem golem = helper.spawn(StellariaMonsters.SCORIA_GOLEM.get(), new BlockPos(2, 2, 2));
        golem.setRemainingFireTicks(400);
        ScoriaGolem swimmer = helper.spawn(StellariaMonsters.SCORIA_GOLEM.get(), new BlockPos(8, 2, 8));
        swimmer.setNoAi(true);  // sans IA, il ne sort pas de la lave : le test reste stable
        net.minecraft.world.entity.animal.Cow witness = helper.spawn(EntityType.COW, new BlockPos(5, 2, 5));
        var sources = helper.getLevel().damageSources();
        for (var source : List.of(sources.hotFloor(), sources.lava(), sources.inFire(), sources.onFire())) {
            helper.assertTrue(golem.isInvulnerableTo(source), "invulnerable a " + source.type().msgId());
            helper.assertFalse(witness.isInvulnerableTo(source), "temoin : la vache n'est pas invulnerable a " + source.type().msgId());
        }
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(golem.getHealth() == 50, "sur la cendre ardente et en feu : PV intacts : " + golem.getHealth());
            helper.assertTrue(swimmer.getHealth() == 50 && swimmer.isInLava(), "dans la lave : PV intacts : " + swimmer.getHealth() + ", dans la lave " + swimmer.isInLava());
            helper.assertTrue(witness.getHealth() < witness.getMaxHealth(), "temoin : la vache brule sur la cendre ardente : " + witness.getHealth());
            golem.discard();
            swimmer.discard();
            witness.discard();
            helper.succeed();
        });
    }

    /**
     * Un coup qui touche : 9 degats sur un husk (20 PV, jamais brule au soleil, sans resistance au recul), et une projection calculee des formules vanilla.
     * Le husk est colle au sud du golem (yaw 0 : il regarde vers le sud) et au sol ; sa vitesse est lue juste apres le coup, sans tick entre.
     * <ol>
     *   <li>LivingEntity.hurt le repousse de 0,4 en s'eloignant du golem (vers le sud) : z = 0,4, et y = min(0,4, 0 / 2 + 0,4) = 0,4 au sol ;</li>
     *   <li>Mob.doHurtTarget le repousse du recul d'attaque 1,5 x 0,5 = 0,75 dans le sens du regard : z = 0,4 / 2 + 0,75 = 0,95, et y = min(0,4, 0,4 / 2 + 0,75) = 0,4 ;</li>
     *   <li>le golem ajoute 0,4 vers le haut, comme le golem de fer : y = 0,8.</li>
     * </ol>
     */
    @GameTest(template = "empty11")
    public static void scoriaGolemHitsHardAndFar(GameTestHelper helper) {
        stoneFloor(helper);
        ScoriaGolem golem = StellariaMonsters.SCORIA_GOLEM.get().create(helper.getLevel());
        Husk husk = EntityType.HUSK.create(helper.getLevel());
        BlockPos abs = helper.absolutePos(new BlockPos(3, 2, 3));
        golem.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
        husk.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 1.4, 0, 0);
        golem.setNoAi(true);
        husk.setNoAi(true);
        helper.getLevel().addFreshEntity(golem);
        helper.getLevel().addFreshEntity(husk);
        husk.setOnGround(true);
        double expectedHorizontal = 0.4 / 2 + 1.5 * 0.5;
        double expectedVertical = Math.min(0.4, 0.4 / 2 + 1.5 * 0.5) + 0.4;
        helper.assertTrue(golem.doHurtTarget(husk), "le coup touche");
        // 9 degats, reduits par les 2 points d'armure naturelle du zombie (formule vanilla : 9 x (1 - 0,4 / 25) = 8,856)
        float dealt = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(husk, 9, husk.damageSources().mobAttack(golem), 2, 0);
        helper.assertTrue(Math.abs(dealt - 8.856f) < 1e-3, "formule vanilla : 8,856 : " + dealt);
        helper.assertTrue(Math.abs(husk.getHealth() - (20 - 8.856f)) < 1e-3, "20 PV - 8,856 = 11,144 : " + husk.getHealth());
        Vec3 speed = husk.getDeltaMovement();
        double horizontal = Math.sqrt(speed.x * speed.x + speed.z * speed.z);
        helper.assertTrue(Math.abs(horizontal - expectedHorizontal) < 1e-3 && horizontal >= 0.4, "vitesse horizontale " + expectedHorizontal + " : " + horizontal);
        helper.assertTrue(Math.abs(speed.y - expectedVertical) < 1e-3 && speed.y >= 0.4, "projete vers le haut : vitesse verticale " + expectedVertical + " : " + speed.y);
        // un coup qui rate (cible a l'abri : invulnerable) ne projette rien de plus
        husk.setDeltaMovement(Vec3.ZERO);
        husk.setInvulnerable(true);
        helper.assertFalse(golem.doHurtTarget(husk), "le coup ne touche pas une cible invulnerable");
        helper.assertTrue(husk.getDeltaMovement().y == 0, "un coup qui ne touche pas ne projette pas : " + husk.getDeltaMovement());
        golem.discard();
        husk.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void scoriaGolemLoot(GameTestHelper helper) {
        ScoriaGolem golem = helper.spawn(StellariaMonsters.SCORIA_GOLEM.get(), new BlockPos(1, 1, 1));
        golem.setNoAi(true);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(golem.getLootTable());
        int min = 99, max = -1, scoria = 0;
        for (int i = 0; i < 400; i++) {
            List<ItemStack> loot = table.getRandomItems(lootParams(helper, golem, null));
            int embers = golemLoot(loot, 0);
            min = Math.min(min, embers);
            max = Math.max(max, embers);
            scoria += golemLoot(loot, 1) > 0 ? 1 : 0;
        }
        helper.assertTrue(min == 1 && max == 3, "1 a 3 braises d'astre, bornes atteintes : " + min + " a " + max);
        helper.assertTrue(scoria >= 48 && scoria <= 112, "un bloc de scorie une fois sur 5 (12 a 28 % de 400 tirages) : " + scoria);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        int most = 0, least = 99;
        for (int i = 0; i < 400; i++) {
            int embers = golemLoot(table.getRandomItems(lootParams(helper, golem, player)), 0);
            most = Math.max(most, embers);
            least = Math.min(least, embers);
        }
        helper.assertTrue(most == 6 && least >= 4, "Butin III : +1 par niveau, de 4 a 6 : " + least + " a " + most);
        golem.discard();
        helper.succeed();
    }

    /** Le nombre de braises d'astre (kind 0) ou de blocs de scorie (kind 1) d'un tirage ; tout autre objet est une erreur. */
    private static int golemLoot(List<ItemStack> loot, int kind) {
        int embers = 0, scoria = 0;
        for (ItemStack stack : loot) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(StellariaMonsters.STAR_EMBER.get())) {
                embers += stack.getCount();
            } else if (stack.is(StellariaBiomeBlocks.SCORIA_ITEM.get())) {
                scoria += stack.getCount();
            } else {
                throw new AssertionError("rien d'autre que des braises d'astre et de la scorie : " + loot);
            }
        }
        return kind == 0 ? embers : scoria;
    }

    @GameTest(template = "empty")
    public static void biomesPlayTheirMusic(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> expected = new java.util.LinkedHashMap<>();
        for (var key : List.of(StellariaBiomes.STELLAR_MEADOWS, StellariaBiomes.CRYSTAL_FIELDS, StellariaBiomes.AURORA_GROVE)) {
            expected.put(key, fr.piko.registry.PikoSounds.MUSIC_STELLARIA);
        }
        expected.put(StellariaBiomes.LUNAR_GARDENS, fr.piko.registry.PikoSounds.MUSIC_LUNAR_GARDENS);
        expected.put(StellariaBiomes.NEBULA_WOODS, fr.piko.registry.PikoSounds.MUSIC_NEBULA_WOODS);
        expected.put(StellariaBiomes.SUNFRUIT_ORCHARDS, fr.piko.registry.PikoSounds.MUSIC_SUNFRUIT_ORCHARDS);
        expected.put(StellariaBiomes.SKY_REEFS, fr.piko.registry.PikoSounds.MUSIC_SKY_REEFS);
        expected.put(StellariaBiomes.VOID_THICKET, fr.piko.registry.PikoSounds.MUSIC_VOID_THICKET);
        expected.put(StellariaBiomes.STARFROST_WASTES, fr.piko.registry.PikoSounds.MUSIC_STARFROST_WASTES);
        expected.put(StellariaBiomes.ASHEN_HEATH, fr.piko.registry.PikoSounds.MUSIC_ASHEN_HEATH);
        helper.assertTrue(expected.keySet().containsAll(StellariaBiomes.ALL) && expected.size() == StellariaBiomes.ALL.size(), "les dix biomes sont dans le tableau");
        expected.forEach((key, sound) -> {
            var music = biomes.getOrThrow(key).getBackgroundMusic();
            helper.assertTrue(music.isPresent(), key.location() + " : une musique");
            helper.assertTrue(music.get().getEvent().value() == sound.value(), key.location() + " : musique " + music.get().getEvent().unwrapKey());
            helper.assertTrue(music.get().getMinDelay() == 2400 && music.get().getMaxDelay() == 7200, key.location() + " : silence de 2 a 6 minutes");
            helper.assertTrue(!music.get().replaceCurrentMusic(), key.location() + " : ne coupe pas le morceau en cours");
        });
        helper.succeed();
    }

    /** Chaque nouveau biome alterne son morceau Piko (en flux) et la musique de Minecraft qu'il jouait. */
    @GameTest(template = "empty")
    public static void biomeMusicMixesItsTrackAndMinecrafts(GameTestHelper helper) throws Exception {
        java.util.Map<String, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>> minecrafts = new java.util.LinkedHashMap<>();
        minecrafts.put("lunar_gardens", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_CHERRY_GROVE);
        minecrafts.put("nebula_woods", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_FOREST);
        minecrafts.put("sunfruit_orchards", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_MEADOW);
        minecrafts.put("sky_reefs", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_LUSH_CAVES);
        minecrafts.put("void_thicket", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_DEEP_DARK);
        minecrafts.put("starfrost_wastes", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_FROZEN_PEAKS);
        minecrafts.put("ashen_heath", net.minecraft.sounds.SoundEvents.MUSIC_BIOME_BADLANDS);
        com.google.gson.JsonObject root;
        try (var in = StellariaMonsterGameTests.class.getResourceAsStream("/assets/piko/sounds.json")) {
            helper.assertTrue(in != null, "sounds.json est dans le chemin de classes");
            root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        // Regle : une entree "type": "event" ne pese pas son propre poids, mais le poids total de l'evenement vise (somme des poids de
        // ses sons, SoundManager). Pour jouer le morceau Piko une fois sur deux, son poids doit donc egaler ce total (sounds.json 1.21.1).
        var expectedOwnWeight = java.util.Map.of("lunar_gardens", 13, "nebula_woods", 20, "sunfruit_orchards", 7, "sky_reefs", 25,
                "void_thicket", 2, "starfrost_wastes", 9, "ashen_heath", 14);
        for (var entry : minecrafts.entrySet()) {
            String biome = entry.getKey();
            helper.assertTrue(root.has("music_" + biome), "sounds.json : music_" + biome);
            var sounds = root.getAsJsonObject("music_" + biome).getAsJsonArray("sounds");
            helper.assertTrue(sounds.size() == 2, "music_" + biome + " : exactement deux sons, trouve " + sounds.size());
            var own = sounds.get(0).getAsJsonObject();
            var vanilla = sounds.get(1).getAsJsonObject();
            helper.assertTrue(own.get("name").getAsString().equals("piko:stellaria/music_" + biome), biome + " : morceau Piko " + own.get("name"));
            helper.assertTrue(own.has("stream") && own.get("stream").getAsBoolean(), biome + " : morceau en flux");
            helper.assertTrue(own.has("weight") && own.get("weight").getAsInt() == expectedOwnWeight.get(biome),
                    biome + " : poids du morceau = poids total de l'evenement de Minecraft (" + expectedOwnWeight.get(biome) + ")");
            helper.assertTrue(vanilla.get("name").getAsString().equals(entry.getValue().unwrapKey().orElseThrow().location().toString()),
                    biome + " : musique de Minecraft " + vanilla.get("name"));
            helper.assertTrue(vanilla.has("type") && vanilla.get("type").getAsString().equals("event"), biome + " : de type event");
            helper.assertTrue(!vanilla.has("weight") || vanilla.get("weight").getAsInt() == 1, biome + " : poids 1 pour Minecraft");
            helper.assertTrue(StellariaMonsterGameTests.class.getResource("/assets/piko/sounds/stellaria/music_" + biome + ".ogg") != null,
                    biome + " : le fichier .ogg existe");
        }
        helper.succeed();
    }

    /** Le spectre et le golem sont la : la liste des objets en attente est vide, et les trois objets sont dans l'onglet creatif et dans JEI. */
    @GameTest(template = "empty")
    public static void awaitingItemsAreShown(GameTestHelper helper) {
        helper.assertTrue(StellariaMonsters.AWAITING_THEIR_MONSTER.isEmpty(), "plus aucun objet en attente : " + StellariaMonsters.AWAITING_THEIR_MONSTER);
        for (var item : List.of(StellariaMonsters.FROST_SHARD, StellariaMonsters.STAR_EMBER, StellariaMonsters.STELLAR_SORBET)) {
            helper.assertTrue(fr.piko.registry.PikoCreativeTabs.shownInTab(item.get()), item.getId() + " est dans l'onglet creatif");
            helper.assertFalse(new ItemStack(item.get()).is(net.neoforged.neoforge.common.Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS),
                    item.getId() + " ne porte pas l'etiquette c:hidden_from_recipe_viewers");
        }
        helper.assertTrue(fr.piko.registry.PikoCreativeTabs.shownInTab(StellariaMonsters.SHADOW_SHARD.get()), "l'eclat d'ombre est dans l'onglet");
        helper.assertTrue(fr.piko.registry.PikoCreativeTabs.shownInTab(StellariaMonsters.VOID_LANTERN_ITEM.get()), "la lanterne du neant est dans l'onglet");
        helper.succeed();
    }

    private static int shadowShards(List<ItemStack> loot) {
        // un tirage a 0 donne une pile vide : elle ne compte pas
        List<ItemStack> real = loot.stream().filter(stack -> !stack.isEmpty()).toList();
        if (!real.stream().allMatch(stack -> stack.is(StellariaMonsters.SHADOW_SHARD.get()))) {
            throw new AssertionError("rien d'autre que des eclats d'ombre : " + loot);
        }
        return real.stream().mapToInt(ItemStack::getCount).sum();
    }

    private static LootParams lootParams(GameTestHelper helper, Mob mob, net.minecraft.world.entity.player.Player killer) {
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, mob)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(mob.blockPosition()))
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic());
        if (killer != null) {
            params.withParameter(LootContextParams.ATTACKING_ENTITY, killer);
        }
        return params.create(LootContextParamSets.ENTITY);
    }
}
