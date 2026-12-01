package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaCreatures;
import fr.piko.stellaria.StellariaBiomes;
import fr.piko.stellaria.entity.AstralChicken;
import fr.piko.stellaria.entity.Cloudfish;
import fr.piko.stellaria.entity.CometCow;
import fr.piko.stellaria.entity.ThrownStarEgg;
import fr.piko.stellaria.entity.NebulaSheep;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

/** Les creatures de Stellaria et ce qu'elles donnent : aliments crus et cuits, cuisson, etiquettes. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellariaCreatureGameTests {
    /** cru, cuit, faim crue, modificateur cru, faim cuite, modificateur cuit */
    private record Food(DeferredItem<Item> raw, DeferredItem<Item> cooked, int rawHunger, float rawMod, int cookedHunger, float cookedMod) {}

    private static final List<Food> FOODS = List.of(
            new Food(StellariaCreatures.NEBULA_MUTTON, StellariaCreatures.COOKED_NEBULA_MUTTON, 2, 0.3f, 7, 0.8f),
            new Food(StellariaCreatures.COMET_STEAK, StellariaCreatures.COOKED_COMET_STEAK, 3, 0.3f, 9, 0.8f),
            new Food(StellariaCreatures.ASTRAL_WING, StellariaCreatures.COOKED_ASTRAL_WING, 2, 0.3f, 7, 0.6f),
            new Food(StellariaCreatures.CLOUDFISH, StellariaCreatures.COOKED_CLOUDFISH, 2, 0.1f, 6, 0.8f));

    @GameTest(template = "empty")
    public static void stellariaFoodsHaveTheirValues(GameTestHelper helper) {
        for (Food food : FOODS) {
            check(helper, food.raw(), food.rawHunger(), food.rawMod());
            check(helper, food.cooked(), food.cookedHunger(), food.cookedMod());
        }
        for (Food food : FOODS) {
            if (food.raw() != StellariaCreatures.ASTRAL_WING && food.raw() != StellariaCreatures.CLOUDFISH
                    && !new ItemStack(food.raw().get()).getFoodProperties(null).effects().isEmpty()) {
                helper.fail("pas d'effet attendu sur " + food.raw().getId());
            }
        }
        helper.assertTrue(new ItemStack(StellariaCreatures.ASTRAL_WING.get()).getFoodProperties(null).effects().isEmpty(),
                "l'aile astrale crue ne donne pas de Faim");
        var fall = new ItemStack(StellariaCreatures.COOKED_CLOUDFISH.get()).getFoodProperties(null).effects();
        helper.assertTrue(fall.size() == 1 && fall.get(0).probability() == 1f && fall.get(0).effect().getEffect().is(MobEffects.SLOW_FALLING)
                && fall.get(0).effect().getDuration() == 200, "chute lente 200 ticks attendue : " + fall);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, DeferredItem<Item> item, int hunger, float modifier) {
        var food = new ItemStack(item.get()).getFoodProperties(null);
        helper.assertTrue(food != null, item.getId() + " n'est pas un aliment");
        helper.assertTrue(food.nutrition() == hunger, item.getId() + " faim " + food.nutrition() + " au lieu de " + hunger);
        float saturation = hunger * modifier * 2f;
        helper.assertTrue(Math.abs(food.saturation() - saturation) < 0.001f, item.getId() + " saturation " + food.saturation() + " au lieu de " + saturation);
    }

    @GameTest(template = "empty")
    public static void rawStellariaFoodsCookThreeWays(GameTestHelper helper) {
        var level = helper.getLevel();
        for (Food food : FOODS) {
            var input = new SingleRecipeInput(new ItemStack(food.raw().get()));
            for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
                var result = level.getRecipeManager().getRecipeFor(type, input, level)
                        .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
                helper.assertTrue(result.is(food.cooked().get()), food.raw().getId() + " -> " + type + " : " + result);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stellariaFoodsAreTagged(GameTestHelper helper) {
        for (Food food : FOODS) {
            boolean fish = food.raw() == StellariaCreatures.CLOUDFISH;
            var rawTag = fish ? Tags.Items.FOODS_RAW_FISH : Tags.Items.FOODS_RAW_MEAT;
            var cookedTag = fish ? Tags.Items.FOODS_COOKED_FISH : Tags.Items.FOODS_COOKED_MEAT;
            var family = fish ? ItemTags.FISHES : ItemTags.MEAT;
            helper.assertTrue(new ItemStack(food.raw().get()).is(rawTag), food.raw().getId() + " hors de " + rawTag.location());
            helper.assertTrue(new ItemStack(food.cooked().get()).is(cookedTag), food.cooked().getId() + " hors de " + cookedTag.location());
            helper.assertTrue(new ItemStack(food.raw().get()).is(family) && new ItemStack(food.cooked().get()).is(family),
                    food.raw().getId() + " hors de " + family.location());
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ le mouton nebuleux

    private static NebulaSheep sheep(GameTestHelper helper, int x, int z) {
        NebulaSheep sheep = helper.spawn(StellariaCreatures.NEBULA_SHEEP.get(), new BlockPos(x, 1, z));
        sheep.setNoAi(true);
        return sheep;
    }

    private static List<ItemEntity> drops(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2));
    }

    private static void assertNebulaWools(GameTestHelper helper, List<ItemEntity> drops) {
        int count = drops.stream().mapToInt(drop -> drop.getItem().getCount()).sum();
        helper.assertTrue(count >= 1 && count <= 3, "1 a 3 laines attendues : " + count);
        for (ItemEntity drop : drops) {
            helper.assertTrue(NebulaSheep.WOOLS.contains(drop.getItem().getItem()), "laine hors de WOOLS : " + drop.getItem());
        }
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepShearedByPlayerDropsNebulaWool(GameTestHelper helper) {
        NebulaSheep sheep = sheep(helper, 2, 2);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        player.interactOn(sheep, InteractionHand.MAIN_HAND);
        helper.assertTrue(sheep.isSheared(), "le mouton est tondu");
        assertNebulaWools(helper, drops(helper));
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepShearedByDispenserDropsNebulaWool(GameTestHelper helper) {
        NebulaSheep sheep = sheep(helper, 3, 1);
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, net.minecraft.core.Direction.EAST));
        var dispenser = (DispenserBlockEntity) helper.getBlockEntity(new BlockPos(2, 1, 1));
        dispenser.setItem(0, new ItemStack(Items.SHEARS));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(sheep.isSheared(), "le distributeur tond le mouton");
            assertNebulaWools(helper, drops(helper));
            helper.succeed();
        });
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepIgnoresDye(GameTestHelper helper) {
        NebulaSheep sheep = sheep(helper, 2, 2);
        DyeColor before = sheep.getColor();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack dye = new ItemStack(Items.RED_DYE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, dye);
        player.interactOn(sheep, InteractionHand.MAIN_HAND);
        helper.assertTrue(sheep.getColor() == before, "couleur inchangee : " + sheep.getColor());
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 3, "colorant non consomme");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepRegrowsAfterGrazing(GameTestHelper helper) {
        helper.assertTrue(NebulaSheep.canGrazeOn(StellariaBiomeBlocks.MOONLIT_GRASS.get().defaultBlockState()), "herbe de lune");
        helper.assertTrue(NebulaSheep.canGrazeOn(Blocks.GRASS_BLOCK.defaultBlockState()), "herbe vanilla");
        helper.assertTrue(NebulaSheep.canGrazeOn(PikoBlocks.STELLAR_GRASS.get().defaultBlockState()), "herbe stellaire");
        helper.assertFalse(NebulaSheep.canGrazeOn(Blocks.STONE.defaultBlockState()), "pas la pierre");
        NebulaSheep sheep = sheep(helper, 2, 2);
        sheep.setSheared(true);
        sheep.ate();
        helper.assertFalse(sheep.isSheared(), "la laine a repousse");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepGrazesWithoutChangingTheGround(GameTestHelper helper) {
        BlockPos ground = new BlockPos(2, 0, 2);
        helper.setBlock(ground, StellariaBiomeBlocks.MOONLIT_GRASS.get());
        NebulaSheep sheep = helper.spawn(StellariaCreatures.NEBULA_SHEEP.get(), new BlockPos(2, 1, 2));
        sheep.setSheared(true);
        var goal = new NebulaSheep.GrazeGoal(sheep);
        helper.assertTrue(goal.canGraze(), "elle peut brouter ici");
        goal.start();
        for (int i = 0; i < 40; i++) {
            goal.tick();
        }
        helper.assertFalse(sheep.isSheared(), "la laine a repousse en broutant");
        helper.assertBlock(ground, block -> block == StellariaBiomeBlocks.MOONLIT_GRASS.get(), () -> "l'herbe est intacte");
        helper.succeed();
    }

    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void nebulaSheepBreedsWithMoonberries(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        NebulaSheep a = helper.spawn(StellariaCreatures.NEBULA_SHEEP.get(), new BlockPos(1, 1, 1));
        NebulaSheep b = helper.spawn(StellariaCreatures.NEBULA_SHEEP.get(), new BlockPos(3, 1, 3));
        helper.assertTrue(a.isFood(new ItemStack(StellariaBiomeBlocks.MOONBERRIES.get())), "lunebaie = nourriture");
        helper.assertFalse(a.isFood(new ItemStack(Items.WHEAT)), "pas le ble");
        a.setInLove(null);
        b.setInLove(null);
        helper.succeedWhen(() -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(NebulaSheep.class, helper.getBounds()).stream()
                .anyMatch(NebulaSheep::isBaby), "un petit mouton nebuleux"));
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepDoesNotBreedWithSheep(GameTestHelper helper) {
        NebulaSheep sheep = sheep(helper, 1, 1);
        Sheep vanilla = helper.spawn(EntityType.SHEEP, new BlockPos(3, 1, 3));
        sheep.setInLove(null);
        vanilla.setInLove(null);
        helper.assertFalse(sheep.canMate(vanilla), "pas avec un mouton vanilla");
        helper.assertFalse(vanilla.canMate(sheep), "ni l'inverse");
        helper.succeed();
    }

    private static List<ItemStack> lootOf(GameTestHelper helper, NebulaSheep sheep) {
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(sheep.getLootTable());
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, sheep)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(sheep.blockPosition()))
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY);
        return table.getRandomItems(params);
    }

    @GameTest(template = "empty5")
    public static void nebulaSheepLoot(GameTestHelper helper) {
        NebulaSheep sheep = sheep(helper, 2, 2);
        for (int i = 0; i < 20; i++) {
            List<ItemStack> loot = lootOf(helper, sheep);
            int mutton = loot.stream().filter(s -> s.is(StellariaCreatures.NEBULA_MUTTON.get())).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(mutton >= 1 && mutton <= 2, "1 a 2 gigots : " + loot);
            long wools = loot.stream().filter(s -> NebulaSheep.WOOLS.contains(s.getItem())).count();
            helper.assertTrue(wools == 1, "une laine nebuleuse : " + loot);
            helper.assertTrue(loot.stream().allMatch(s -> s.is(StellariaCreatures.NEBULA_MUTTON.get()) || NebulaSheep.WOOLS.contains(s.getItem())),
                    "rien d'autre : " + loot);
        }
        sheep.setSheared(true);
        helper.assertTrue(lootOf(helper, sheep).stream().noneMatch(s -> NebulaSheep.WOOLS.contains(s.getItem())), "tondu : pas de laine");
        sheep.setRemainingFireTicks(100);
        List<ItemStack> burnt = lootOf(helper, sheep);
        helper.assertTrue(burnt.stream().anyMatch(s -> s.is(StellariaCreatures.COOKED_NEBULA_MUTTON.get()))
                && burnt.stream().noneMatch(s -> s.is(StellariaCreatures.NEBULA_MUTTON.get())), "en feu : gigot cuit " + burnt);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stellariaGrassesAcceptAnimals(GameTestHelper helper) {
        for (var grass : List.of(PikoBlocks.STELLAR_GRASS.get(), StellariaBiomeBlocks.MOONLIT_GRASS.get(), StellariaBiomeBlocks.NEBULA_GRASS.get(),
                StellariaBiomeBlocks.SUNLIT_GRASS.get())) {
            helper.assertTrue(grass.defaultBlockState().is(BlockTags.ANIMALS_SPAWNABLE_ON), grass + " hors de ANIMALS_SPAWNABLE_ON");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void biomesSpawnTheirAnimals(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : StellariaBiomes.ALL) {
            var settings = biomes.getOrThrow(key).getMobSettings();
            boolean sheep = settings.getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(data -> data.type == StellariaCreatures.NEBULA_SHEEP.get());
            boolean expected = key.equals(StellariaBiomes.STELLAR_MEADOWS) || key.equals(StellariaBiomes.LUNAR_GARDENS);
            helper.assertTrue(sheep == expected, key.location() + " : moutons " + sheep + " au lieu de " + expected);
            boolean cow = settings.getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(data -> data.type == StellariaCreatures.COMET_COW.get());
            boolean cowExpected = key.equals(StellariaBiomes.NEBULA_WOODS) || key.equals(StellariaBiomes.AURORA_GROVE);
            helper.assertTrue(cow == cowExpected, key.location() + " : vaches-cometes " + cow + " au lieu de " + cowExpected);
            helper.assertTrue(settings.getMobs(MobCategory.AMBIENT).unwrap().stream().anyMatch(d -> d.type == PikoEntities.STAR_JELLYFISH.get()),
                    key.location() + " : meduse");
            helper.assertTrue(settings.getMobs(MobCategory.MONSTER).unwrap().stream().anyMatch(d -> d.type == PikoEntities.METEORITE.get()),
                    key.location() + " : meteorite");
            helper.assertTrue(settings.getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(d -> d.type == PikoEntities.MOON_RABBIT.get()),
                    key.location() + " : lapin lunaire");
        }
        for (var key : List.of(StellariaBiomes.STELLAR_MEADOWS, StellariaBiomes.LUNAR_GARDENS)) {
            var data = biomes.getOrThrow(key).getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream()
                    .filter(d -> d.type == StellariaCreatures.NEBULA_SHEEP.get()).findFirst().orElseThrow();
            helper.assertTrue(data.getWeight().asInt() == 12 && data.minCount == 2 && data.maxCount == 4, key.location() + " : poids 12, groupes 2 a 4");
        }
        for (var key : List.of(StellariaBiomes.NEBULA_WOODS, StellariaBiomes.AURORA_GROVE)) {
            var data = biomes.getOrThrow(key).getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream()
                    .filter(d -> d.type == StellariaCreatures.COMET_COW.get()).findFirst().orElseThrow();
            helper.assertTrue(data.getWeight().asInt() == 8 && data.minCount == 2 && data.maxCount == 4, key.location() + " : poids 8, groupes 2 a 4");
        }
        for (var key : StellariaBiomes.ALL) {
            var chicken = biomes.getOrThrow(key).getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream()
                    .filter(d -> d.type == StellariaCreatures.ASTRAL_CHICKEN.get()).findFirst();
            boolean chickenExpected = key.equals(StellariaBiomes.SUNFRUIT_ORCHARDS) || key.equals(StellariaBiomes.STELLAR_MEADOWS);
            helper.assertTrue(chicken.isPresent() == chickenExpected, key.location() + " : poules astrales " + chicken.isPresent() + " au lieu de " + chickenExpected);
            chicken.ifPresent(data -> helper.assertTrue(data.getWeight().asInt() == 10 && data.minCount == 2 && data.maxCount == 4,
                    key.location() + " : poids 10, groupes 2 a 4"));
        }
        for (var key : StellariaBiomes.ALL) {
            var fish = biomes.getOrThrow(key).getMobSettings().getMobs(MobCategory.AMBIENT).unwrap().stream()
                    .filter(d -> d.type == StellariaCreatures.CLOUDFISH_ENTITY.get()).findFirst();
            boolean fishExpected = key.equals(StellariaBiomes.SKY_REEFS);
            helper.assertTrue(fish.isPresent() == fishExpected, key.location() + " : poissons des nues " + fish.isPresent() + " au lieu de " + fishExpected);
            fish.ifPresent(data -> helper.assertTrue(data.getWeight().asInt() == 10 && data.minCount == 3 && data.maxCount == 6,
                    key.location() + " : poids 10, groupes 3 a 6"));
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ la vache-comete et le lait d'etoile

    private static CometCow cow(GameTestHelper helper, int x, int z) {
        CometCow cow = helper.spawn(StellariaCreatures.COMET_COW.get(), new BlockPos(x, 1, z));
        cow.setNoAi(true);
        return cow;
    }

    @GameTest(template = "empty5")
    public static void milkingGivesStarMilk(GameTestHelper helper) {
        CometCow cow = cow(helper, 2, 2);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        player.interactOn(cow, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(StellariaCreatures.STAR_MILK_BUCKET.get()),
                "lait d'etoile attendu : " + player.getItemInHand(InteractionHand.MAIN_HAND));
        CometCow calf = cow(helper, 3, 3);
        calf.setAge(-24000);
        var other = helper.makeMockPlayer(GameType.SURVIVAL);
        other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        other.interactOn(calf, InteractionHand.MAIN_HAND);
        helper.assertTrue(other.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET), "un veau ne se trait pas : " + other.getItemInHand(InteractionHand.MAIN_HAND));
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void milkingTakesOneBucketFromAStack(GameTestHelper helper) {
        CometCow cow = cow(helper, 2, 2);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET, 16));
        player.interactOn(cow, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET) && player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 15,
                "15 seaux attendus : " + player.getItemInHand(InteractionHand.MAIN_HAND));
        int milk = player.getInventory().items.stream().filter(s -> s.is(StellariaCreatures.STAR_MILK_BUCKET.get())).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(milk == 1, "un lait d'etoile dans l'inventaire : " + milk);
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void starMilkClearsEffectsThenSlowFalls(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600));
        ItemStack milk = new ItemStack(StellariaCreatures.STAR_MILK_BUCKET.get());
        helper.assertTrue(milk.getMaxStackSize() == 1, "pile de 1");
        player.setItemInHand(InteractionHand.MAIN_HAND, milk);
        ItemStack result = milk.finishUsingItem(helper.getLevel(), player);
        helper.assertFalse(player.hasEffect(MobEffects.POISON), "plus de Poison");
        helper.assertFalse(player.hasEffect(MobEffects.DAMAGE_BOOST), "plus de Force");
        var slow = player.getEffect(MobEffects.SLOW_FALLING);
        helper.assertTrue(slow != null && slow.getDuration() == 600, "chute lente 600 ticks : " + slow);
        helper.assertTrue(result.is(Items.BUCKET), "le seau vide revient : " + result);
        helper.succeed();
    }

    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void cometCowBreedsWithNebulaFern(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        CometCow a = helper.spawn(StellariaCreatures.COMET_COW.get(), new BlockPos(1, 1, 1));
        CometCow b = helper.spawn(StellariaCreatures.COMET_COW.get(), new BlockPos(3, 1, 3));
        helper.assertTrue(a.isFood(new ItemStack(StellariaBiomeBlocks.NEBULA_FERN_ITEM.get())), "fougere nebuleuse = nourriture");
        helper.assertFalse(a.isFood(new ItemStack(Items.WHEAT)), "pas le ble");
        a.setInLove(null);
        b.setInLove(null);
        helper.succeedWhen(() -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(CometCow.class, helper.getBounds()).stream()
                .anyMatch(CometCow::isBaby), "un petit vache-comete"));
    }

    @GameTest(template = "empty5")
    public static void cometCowLoot(GameTestHelper helper) {
        CometCow cow = cow(helper, 2, 2);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(cow.getLootTable());
        for (int i = 0; i < 30; i++) {
            List<ItemStack> loot = lootOf(helper, cow, table);
            int leather = loot.stream().filter(s -> s.is(Items.LEATHER)).mapToInt(ItemStack::getCount).sum();
            int steak = loot.stream().filter(s -> s.is(StellariaCreatures.COMET_STEAK.get())).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(leather >= 0 && leather <= 2, "0 a 2 cuirs : " + loot);
            helper.assertTrue(steak >= 1 && steak <= 3, "1 a 3 steaks : " + loot);
        }
        cow.setRemainingFireTicks(100);
        List<ItemStack> burnt = lootOf(helper, cow, table);
        helper.assertTrue(burnt.stream().anyMatch(s -> s.is(StellariaCreatures.COOKED_COMET_STEAK.get()))
                && burnt.stream().noneMatch(s -> s.is(StellariaCreatures.COMET_STEAK.get())), "en feu : steak cuit " + burnt);
        helper.succeed();
    }

    private static List<ItemStack> lootOf(GameTestHelper helper, net.minecraft.world.entity.LivingEntity cow, net.minecraft.world.level.storage.loot.LootTable table) {
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, cow)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(cow.blockPosition()))
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY);
        return table.getRandomItems(params);
    }

    // ------------------------------------------------------------------------------------------------ la poule astrale et les oeufs d'etoile

    private static AstralChicken chicken(GameTestHelper helper, int x, int z) {
        AstralChicken chicken = helper.spawn(StellariaCreatures.ASTRAL_CHICKEN.get(), new BlockPos(x, 1, z));
        chicken.setNoAi(true);
        return chicken;
    }

    @GameTest(template = "empty5")
    public static void astralChickenLaysStarEggs(GameTestHelper helper) {
        AstralChicken chicken = chicken(helper, 2, 2);
        chicken.eggTime = 1;
        helper.runAfterDelay(5, () -> {
            var eggs = drops(helper);
            helper.assertTrue(eggs.stream().anyMatch(d -> d.getItem().is(StellariaCreatures.STAR_EGG.get())), "un oeuf d'etoile pondu : " + eggs);
            helper.assertTrue(eggs.stream().noneMatch(d -> d.getItem().is(Items.EGG)), "aucun oeuf vanilla : " + eggs);
            helper.succeed();
        });
    }

    @GameTest(template = "empty5")
    public static void astralChickenNeverLaysVanillaEggs(GameTestHelper helper) {
        AstralChicken chicken = chicken(helper, 2, 2);
        ItemEntity laid = chicken.spawnAtLocation(new ItemStack(Items.EGG, 2));
        helper.assertTrue(laid != null && laid.getItem().is(StellariaCreatures.STAR_EGG.get()) && laid.getItem().getCount() == 2, "oeuf d'etoile : " + laid);
        ItemEntity other = chicken.spawnAtLocation(new ItemStack(Items.FEATHER));
        helper.assertTrue(other != null && other.getItem().is(Items.FEATHER), "le reste est intact : " + other);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void starEggHatchChancesMatchVanilla(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20261128L);
        int draws = 100_000;
        int hatched = 0;
        int four = 0;
        for (int i = 0; i < draws; i++) {
            int count = ThrownStarEgg.hatchCount(random);
            helper.assertTrue(count == 0 || count == 1 || count == 4, "0, 1 ou 4 poussins : " + count);
            hatched += count > 0 ? 1 : 0;
            four += count == 4 ? 1 : 0;
        }
        // un tirage sur 8 eclot (12 500 attendus), dont un sur 32 donne quatre poussins (~390)
        helper.assertTrue(hatched > 12_000 && hatched < 13_000, "~1/8 d'eclosions : " + hatched);
        helper.assertTrue(four > 280 && four < 500, "~1/32 des eclosions donnent 4 poussins : " + four);
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void thrownStarEggHatchesAstralChicks(GameTestHelper helper) {
        ThrownStarEgg egg = new ThrownStarEgg(helper.getLevel(), helper.absoluteVec(new Vec3(2.5, 1.0, 2.5)).x, helper.absoluteVec(new Vec3(2.5, 1.0, 2.5)).y,
                helper.absoluteVec(new Vec3(2.5, 1.0, 2.5)).z);
        egg.hatch(4);
        var chicks = helper.getLevel().getEntitiesOfClass(Chicken.class, helper.getBounds().inflate(2));
        helper.assertTrue(chicks.size() == 4, "quatre poussins : " + chicks.size());
        helper.assertTrue(chicks.stream().allMatch(c -> c instanceof AstralChicken && c.isBaby()), "des poussins astraux : " + chicks);
        helper.succeed();
    }

    /** Un oeuf qui eclot dans un bloc plein ne donne rien : comme l'oeuf vanilla, qui replace le poussin (fudgePositionAfterSizeChange) ou s'arrete. */
    @GameTest(template = "empty5")
    public static void starEggDoesNotHatchInsideSolidBlocks(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            for (int y = 1; y <= 3; y++) {
                for (int z = 1; z <= 3; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        Vec3 inside = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        new ThrownStarEgg(helper.getLevel(), inside.x, inside.y, inside.z).hatch(4);
        var chicks = helper.getLevel().getEntitiesOfClass(Chicken.class, helper.getBounds().inflate(2));
        helper.assertTrue(chicks.isEmpty(), "aucun poussin dans la pierre : " + chicks);
        helper.succeed();
    }

    /** Le chemin reel : 128 oeufs lances par {@link fr.piko.stellaria.StarEggItem#use} contre le sol, jusqu'a l'impact. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void thrownStarEggsHatchOnImpact(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
        player.setPos(at.x, at.y, at.z);
        player.setXRot(90.0F);  // droit vers le bas
        ItemStack eggs = new ItemStack(StellariaCreatures.STAR_EGG.get(), 128);
        player.setItemInHand(InteractionHand.MAIN_HAND, eggs);
        for (int i = 0; i < 128; i++) {
            player.getItemInHand(InteractionHand.MAIN_HAND).getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        }
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "les 128 oeufs sont lances : " + player.getItemInHand(InteractionHand.MAIN_HAND));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ThrownStarEgg.class, helper.getBounds().inflate(8)).isEmpty(), "des oeufs volent encore");
            var chicks = helper.getLevel().getEntitiesOfClass(Chicken.class, helper.getBounds().inflate(8));
            helper.assertFalse(chicks.isEmpty(), "aucun poussin sur 128 oeufs (chance sur 25 millions)");
            helper.assertTrue(chicks.stream().allMatch(c -> c instanceof AstralChicken && c.isBaby()), "que des poussins astraux : " + chicks);
        });
    }

    @GameTest(template = "empty5")
    public static void dispensedStarEggIsThrown(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, net.minecraft.core.Direction.EAST));
        var dispenser = (DispenserBlockEntity) helper.getBlockEntity(new BlockPos(2, 1, 1));
        dispenser.setItem(0, new ItemStack(StellariaCreatures.STAR_EGG.get(), 3));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertTrue(dispenser.getItem(0).getCount() == 2, "la pile diminue : " + dispenser.getItem(0));
            helper.assertFalse(helper.getLevel().getEntitiesOfClass(ThrownStarEgg.class, helper.getBounds().inflate(10)).isEmpty(), "un oeuf d'etoile lance");
        });
    }

    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void astralChickenBreedsWithSunpetals(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        AstralChicken a = helper.spawn(StellariaCreatures.ASTRAL_CHICKEN.get(), new BlockPos(1, 1, 1));
        AstralChicken b = helper.spawn(StellariaCreatures.ASTRAL_CHICKEN.get(), new BlockPos(3, 1, 3));
        helper.assertTrue(a.isFood(new ItemStack(StellariaBiomeBlocks.SUNPETAL_ITEM.get())), "petale-soleil = nourriture");
        helper.assertFalse(a.isFood(new ItemStack(Items.WHEAT_SEEDS)), "pas les graines");
        a.setInLove(null);
        b.setInLove(null);
        helper.succeedWhen(() -> {
            var chicks = helper.getLevel().getEntitiesOfClass(Chicken.class, helper.getBounds()).stream().filter(Chicken::isBaby).toList();
            helper.assertTrue(!chicks.isEmpty() && chicks.stream().allMatch(c -> c instanceof AstralChicken), "un poussin astral : " + chicks);
        });
    }

    @GameTest(template = "empty5")
    public static void astralChickenLoot(GameTestHelper helper) {
        AstralChicken chicken = chicken(helper, 2, 2);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(chicken.getLootTable());
        for (int i = 0; i < 30; i++) {
            List<ItemStack> loot = lootOf(helper, chicken, table);
            int feathers = loot.stream().filter(s -> s.is(Items.FEATHER)).mapToInt(ItemStack::getCount).sum();
            int wings = loot.stream().filter(s -> s.is(StellariaCreatures.ASTRAL_WING.get())).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(feathers >= 0 && feathers <= 2, "0 a 2 plumes : " + loot);
            helper.assertTrue(wings == 1, "1 aile astrale : " + loot);
        }
        chicken.setRemainingFireTicks(100);
        List<ItemStack> burnt = lootOf(helper, chicken, table);
        helper.assertTrue(burnt.stream().anyMatch(s -> s.is(StellariaCreatures.COOKED_ASTRAL_WING.get()))
                && burnt.stream().noneMatch(s -> s.is(StellariaCreatures.ASTRAL_WING.get())), "en feu : aile cuite " + burnt);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ le poisson des nues

    private static Cloudfish cloudfish(GameTestHelper helper, int x, int y, int z) {
        return helper.spawn(StellariaCreatures.CLOUDFISH_ENTITY.get(), new BlockPos(x, y, z));
    }

    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cloudfishNeverFalls(GameTestHelper helper) {
        Cloudfish fish = cloudfish(helper, 2, 10, 2);
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(fish.isAlive(), "le poisson est mort");
            helper.assertTrue(fish.isNoGravity(), "sans gravite");
            helper.assertTrue(fish.fallDistance == 0, "distance de chute " + fish.fallDistance);
            double above = fish.getY() - helper.absolutePos(BlockPos.ZERO).getY();
            helper.assertTrue(above > 4, "tombe : a " + above + " blocs du sol du test");
            helper.succeed();
        });
    }

    @GameTest(template = "empty5")
    public static void cloudfishSpawnsOnlyNearIslands(GameTestHelper helper) {
        var level = helper.getLevel();
        var type = StellariaCreatures.CLOUDFISH_ENTITY.get();
        var random = RandomSource.create(5);
        for (int y = 2; y <= 12; y++) {  // d'autres tests ont pu laisser des blocs au-dessus de leur structure : on ne veut rien dans la colonne
            helper.setBlock(new BlockPos(2, y, 2), Blocks.AIR);
        }
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE_SLAB);
            }
        }
        BlockPos above3 = helper.absolutePos(new BlockPos(2, 4, 2));
        helper.assertTrue(Cloudfish.checkSpawnRules(type, level, MobSpawnType.NATURAL, above3, random), "a 3 blocs au-dessus d'une dalle");
        helper.assertTrue(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, above3, random),
                "la regle n'est pas enregistree pour le poisson des nues");
        helper.assertTrue(SpawnPlacements.isSpawnPositionOk(type, level, above3), "le type de placement refuse l'air libre");
        helper.assertTrue(Cloudfish.checkSpawnRules(type, level, MobSpawnType.NATURAL, helper.absolutePos(new BlockPos(2, 7, 2)), random),
                "a 6 blocs au-dessus de la dalle");
        helper.assertFalse(Cloudfish.checkSpawnRules(type, level, MobSpawnType.NATURAL, helper.absolutePos(new BlockPos(2, 8, 2)), random),
                "a 7 blocs au-dessus de la dalle, c'est trop haut : " + java.util.stream.IntStream.rangeClosed(-3, 7)
                        .filter(y -> !level.getBlockState(helper.absolutePos(new BlockPos(2, y, 2))).isAir()).boxed().toList());
        helper.assertFalse(Cloudfish.checkSpawnRules(type, level, MobSpawnType.NATURAL, helper.absolutePos(new BlockPos(2, 20, 2)), random),
                "a 20 blocs du sol : rien a portee");
        helper.setBlock(new BlockPos(2, 5, 2), Blocks.STONE);
        helper.assertFalse(Cloudfish.checkSpawnRules(type, level, MobSpawnType.NATURAL, helper.absolutePos(new BlockPos(2, 5, 2)), random),
                "dans un bloc plein");
        helper.setBlock(new BlockPos(2, 5, 2), Blocks.AIR);
        // isNearIsland : 8 blocs sous soi ou 4 sur le cote, les bornes comprises
        BlockPos rock = helper.absolutePos(new BlockPos(2, 30, 2));
        level.setBlock(rock, Blocks.STONE.defaultBlockState(), 2);
        helper.assertTrue(Cloudfish.isNearIsland(level, rock.above(8)), "8 blocs au-dessus du bloc");
        helper.assertFalse(Cloudfish.isNearIsland(level, rock.above(9)), "9 blocs au-dessus du bloc");
        helper.assertTrue(Cloudfish.isNearIsland(level, rock.east(4)), "4 blocs sur le cote");
        helper.assertFalse(Cloudfish.isNearIsland(level, rock.east(5)), "5 blocs sur le cote");
        helper.assertFalse(Cloudfish.isNearIsland(level, rock.below(2).east(5)), "plus bas et loin sur le cote");
        level.setBlock(rock, Blocks.AIR.defaultBlockState(), 2);
        helper.succeed();
    }

    /** Un suiveur retire (mort, disparu ou decharge) rend sa place au meneur. */
    @GameTest(template = "empty5")
    public static void cloudfishRemovalFreesTheSchool(GameTestHelper helper) {
        Cloudfish leader = cloudfish(helper, 1, 3, 1);
        List<Cloudfish> followers = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Cloudfish f = cloudfish(helper, 3, 3, 3);
            f.startFollowing(leader);
            followers.add(f);
        }
        helper.assertFalse(leader.canBeFollowed(), "banc plein : 6 poissons");
        followers.get(0).discard();
        helper.assertTrue(leader.canBeFollowed(), "un suiveur retire, une place se libere");
        followers.get(1).remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        followers.get(2).remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        followers.get(3).discard();
        followers.get(4).discard();
        helper.assertFalse(leader.hasFollowers(), "tous partis : le meneur est seul");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void landAnimalsSpawnOnStellariaGrassesOnly(GameTestHelper helper) {
        var level = helper.getLevel();
        var random = RandomSource.create(7);
        BlockPos floor = new BlockPos(2, 1, 2);
        BlockPos spot = floor.above();
        helper.setBlock(spot, Blocks.AIR);
        helper.setBlock(spot.above(), Blocks.AIR);
        helper.setBlock(spot.east(), Blocks.GLOWSTONE);  // la lumiere que la regle des animaux exige
        for (var type : List.of(StellariaCreatures.NEBULA_SHEEP.get(), StellariaCreatures.COMET_COW.get(), StellariaCreatures.ASTRAL_CHICKEN.get())) {
            for (var grass : List.of(PikoBlocks.STELLAR_GRASS.get(), StellariaBiomeBlocks.MOONLIT_GRASS.get(), StellariaBiomeBlocks.NEBULA_GRASS.get(),
                    StellariaBiomeBlocks.SUNLIT_GRASS.get())) {
                helper.setBlock(floor, grass);
                helper.assertTrue(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, helper.absolutePos(spot), random),
                        type + " devrait apparaitre sur " + grass);
            }
            helper.setBlock(floor, Blocks.STONE);
            helper.assertFalse(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, helper.absolutePos(spot), random),
                    type + " ne doit pas apparaitre sur la pierre");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void starMilkBucketIsNotAMilkFluidContainer(GameTestHelper helper) {
        var milk = fr.piko.storage.BucketFluids.fluidOf(new ItemStack(Items.MILK_BUCKET));
        helper.assertTrue(milk.getAmount() == 1000 && milk.getFluid() == net.neoforged.neoforge.common.NeoForgeMod.MILK.get(), "le seau de lait est 1 000 mB de lait : " + milk);
        helper.assertTrue(fr.piko.storage.BucketFluids.fluidOf(new ItemStack(StellariaCreatures.STAR_MILK_BUCKET.get())).isEmpty(),
                "le lait d'etoile ne devient pas du lait ordinaire dans le reseau");
        helper.assertFalse(fr.piko.storage.BucketFluids.isFilled(new ItemStack(StellariaCreatures.STAR_MILK_BUCKET.get())), "pas un seau plein de liquide");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void cloudfishWandersNearIslands(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Cloudfish fish = cloudfish(helper, 2, 4, 2);
        var random = RandomSource.create(2024);
        int found = 0;
        for (int i = 0; i < 200; i++) {
            BlockPos target = fish.pickWanderTarget(random);
            if (target != null) {
                found++;
                helper.assertTrue(Cloudfish.isNearIsland(level, target), "cible hors de portee d'une ile : " + target);
                helper.assertTrue(level.getBlockState(target).getCollisionShape(level, target).isEmpty(), "cible dans un bloc : " + target);
            }
        }
        helper.assertTrue(found >= 100, "trop peu de cibles : " + found + " sur 200");
        // loin de toute ile, il n'en vise aucune
        Cloudfish lost = cloudfish(helper, 2, 40, 2);
        for (int i = 0; i < 200; i++) {
            helper.assertTrue(lost.pickWanderTarget(random) == null, "il vise le vide");
        }
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void cloudfishLoot(GameTestHelper helper) {
        Cloudfish fish = cloudfish(helper, 2, 2, 2);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(fish.getLootTable());
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, fish)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(fish.blockPosition()))
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY);
        int meal = 0;
        for (int i = 0; i < 400; i++) {
            List<ItemStack> loot = table.getRandomItems(params, new java.util.Random(i).nextLong());  // des graines fixes, melangees (des graines voisines donnent des premiers tirages voisins)
            int fishCount = loot.stream().filter(s -> s.is(StellariaCreatures.CLOUDFISH.get())).mapToInt(ItemStack::getCount).sum();
            int boneMeal = loot.stream().filter(s -> s.is(Items.BONE_MEAL)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(fishCount == 1, "1 poisson des nues : " + loot);
            helper.assertTrue(boneMeal <= 1 && loot.size() == fishCount + boneMeal, "au plus 1 poudre d'os, rien d'autre : " + loot);
            meal += boneMeal;
        }
        helper.assertTrue(meal >= 5 && meal <= 45, "environ 1 fois sur 20 : " + meal + " poudres d'os sur 400");
        fish.setRemainingFireTicks(100);
        List<ItemStack> burnt = table.getRandomItems(params, 7);
        helper.assertTrue(burnt.stream().anyMatch(s -> s.is(StellariaCreatures.COOKED_CLOUDFISH.get()))
                && burnt.stream().noneMatch(s -> s.is(StellariaCreatures.CLOUDFISH.get())), "en feu : poisson cuit " + burnt);
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void cloudfishSchoolsAndDespawns(GameTestHelper helper) {
        var wild = StellariaCreatures.CLOUDFISH_ENTITY.get().create(helper.getLevel());  // helper.spawn rend persistant : on en cree un a part
        helper.assertTrue(wild.removeWhenFarAway(1_000_000) && !wild.isPersistenceRequired(), "il disparait loin des joueurs");
        Cloudfish a = cloudfish(helper, 1, 3, 1);
        Cloudfish b = cloudfish(helper, 3, 3, 3);
        b.startFollowing(a);
        helper.assertTrue(b.isFollower() && a.hasFollowers() && !a.isFollower(), "b suit a");
        helper.assertTrue(a.getMaxSpawnClusterSize() == 6, "groupes jusqu'a 6");
        a.discard();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(!b.isFollower(), "le meneur parti, il ne suit plus");
            helper.succeed();
        });
    }
}
