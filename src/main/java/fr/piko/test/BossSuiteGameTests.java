package fr.piko.test;

import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.joined;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.orCleanUp;

import fr.piko.Piko;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.boss.ParryItems;
import fr.piko.stellaria.boss.AstralDamage;
import fr.piko.stellaria.boss.archon.Archon;
import fr.piko.stellaria.boss.ArenaGuard;
import fr.piko.stellaria.boss.star.DyingStar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests de la suite des boss (tranche 3) : degats d'astre, epuisement. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossSuiteGameTests {
    private static final BlockPos BOSS = new BlockPos(3, 2, 3);

    private BossSuiteGameTests() {}

    private static Archon archon(GameTestHelper helper) {
        return helper.spawn(PikoEntities.ARCHON.get(), BOSS);
    }

    /** Un vrai joueur dans le niveau, a 20 PV, sorti de son invulnerabilite d'arrivee. */
    private static TestPlayer victim(GameTestHelper helper, Archon archon, String name) {
        TestPlayer player = joined(helper, archon, name, 3);
        player.settle();
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        player.setHealth(20);
        return player;
    }

    /** Les degats d'astre passent l'armure, les enchantements et la resistance : 35 % de 20 PV, 7 PV, quoi qu'il arrive. */
    @GameTest(template = "empty7")
    public static void astralIgnoresArmorAndResistance(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer player = victim(helper, archon, "astre_armure");
        BossTestKit.orCleanUp(player::leave, () -> {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 4));
            helper.assertTrue(AstralDamage.strike(archon, player, 0.35f), "les astres frappent");
            helper.assertTrue(Math.abs(player.getHealth() - 13f) < 0.01f, "PV attendus 13, pas " + player.getHealth());
            player.leave();
            helper.succeed();
        });
    }

    /** Un joueur en creatif n'est pas touche. */
    @GameTest(template = "empty7")
    public static void astralSparesCreative(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer player = victim(helper, archon, "astre_creatif");
        BossTestKit.orCleanUp(player::leave, () -> {
            player.setGameMode(GameType.CREATIVE);
            helper.assertFalse(AstralDamage.strike(archon, player, 0.35f), "le creatif est epargne");
            helper.assertTrue(player.getHealth() == 20f, "PV inchanges, pas " + player.getHealth());
            player.leave();
            helper.succeed();
        });
    }

    /** Epuise, le boss perd le double de ce qu'il perd d'ordinaire, et ses plafonds de coup et de seconde doublent aussi. */
    @GameTest(template = "empty7")
    public static void exhaustionDoublesDamageAndCaps(GameTestHelper helper) {
        Archon archon = archon(helper);
        float max = archon.getMaxHealth();
        float[] normalLoss = new float[1];
        helper.startSequence()
                .thenExecute(() -> {
                    float before = archon.getHealth();
                    helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "epuise_un", 3)), 10), "premier coup");
                    normalLoss[0] = before - archon.getHealth();
                    helper.assertTrue(normalLoss[0] > 0, "le coup enleve des PV");
                    archon.exhaust(200);
                    helper.assertTrue(archon.isExhausted(), "epuise");
                })
                .thenIdle(11)
                .thenExecute(() -> {
                    float before = archon.getHealth();
                    helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "epuise_deux", 3)), 10), "second coup");
                    float loss = before - archon.getHealth();
                    helper.assertTrue(Math.abs(loss - 2 * normalLoss[0]) < 0.01f,
                            "epuise : " + loss + " PV perdus, le double de " + normalLoss[0]);
                })
                .thenIdle(21)
                .thenExecute(() -> {
                    float before = archon.getHealth();
                    helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "epuise_trois", 3)), 10_000), "gros coup epuise");
                    float loss = before - archon.getHealth();
                    helper.assertTrue(Math.abs(loss - max * 0.10f) < 0.01f, "plafond double : " + loss + " PV perdus, pas " + max * 0.10f);
                })
                .thenSucceed();
    }

    /** L'epuisement a une fin, et il survit a la sauvegarde (l'heure de jeu de sa fin). */
    @GameTest(template = "empty7")
    public static void exhaustionEndsAndIsSaved(GameTestHelper helper) {
        Archon archon = archon(helper);
        archon.exhaust(40);
        Archon copy = PikoEntities.ARCHON.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "une Archonte neuve");
        copy.load(archon.saveWithoutId(new CompoundTag()));
        helper.assertTrue(copy.isExhausted(), "epuisement relu apres la sauvegarde");
        helper.startSequence()
                .thenIdle(41)
                .thenExecute(() -> {
                    helper.assertFalse(archon.isExhausted(), "plus epuise");
                    helper.assertTrue(archon.damageMultiplier() == 1f, "multiplicateur 1, pas " + archon.damageMultiplier());
                })
                .thenSucceed();
    }

    /** La parade marche depuis n'importe quelle case : rangees, main secondaire ; et pas sans le voile. */
    @GameTest(template = "empty")
    public static void parryWorksFromAnySlot(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "parade");
        helper.assertFalse(ParryItems.has(player, PikoItems.VOID_VEIL.get()), "pas de voile, pas de parade");
        player.getInventory().setItem(30, new ItemStack(PikoItems.VOID_VEIL.get()));
        helper.assertTrue(ParryItems.has(player, PikoItems.VOID_VEIL.get()), "voile en case 30");
        player.getInventory().setItem(30, ItemStack.EMPTY);
        helper.assertFalse(ParryItems.has(player, PikoItems.VOID_VEIL.get()), "voile retire");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(PikoItems.VOID_VEIL.get()));
        helper.assertTrue(ParryItems.has(player, PikoItems.VOID_VEIL.get()), "voile en main secondaire");
        helper.succeed();
    }

    /** Le sablier de cendre marche depuis n'importe quelle case, comme le voile, et pas sans lui. */
    @GameTest(template = "empty")
    public static void ashHourglassWorksFromAnySlot(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "sablier");
        helper.assertFalse(ParryItems.has(player, PikoItems.ASH_HOURGLASS.get()), "pas de sablier, pas de parade");
        player.getInventory().setItem(30, new ItemStack(PikoItems.ASH_HOURGLASS.get()));
        helper.assertTrue(ParryItems.has(player, PikoItems.ASH_HOURGLASS.get()), "sablier en case 30");
        player.getInventory().setItem(30, ItemStack.EMPTY);
        helper.assertFalse(ParryItems.has(player, PikoItems.ASH_HOURGLASS.get()), "sablier retire");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(PikoItems.ASH_HOURGLASS.get()));
        helper.assertTrue(ParryItems.has(player, PikoItems.ASH_HOURGLASS.get()), "sablier en main secondaire");
        helper.succeed();
    }

    /** Recette sans forme : 4 cendres, 2 lingots d'abyssium et 1 verre donnent 1 sablier de cendre. */
    @GameTest(template = "empty")
    public static void ashHourglassRecipe(GameTestHelper helper) {
        ItemStack ash = new ItemStack(PikoItems.WHITE_DWARF_ASH.get());
        ItemStack abyssium = new ItemStack(PikoItems.ABYSSIUM_INGOT.get());
        ItemStack glass = new ItemStack(Blocks.GLASS);
        ServerLevel level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, List.of(ash, abyssium, ash, glass, ItemStack.EMPTY, abyssium, ash, ItemStack.EMPTY, ash));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("ash_hourglass")), "la recette piko:ash_hourglass : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.ASH_HOURGLASS.get()) && result.getCount() == 1, "un sablier de cendre : " + result);
        helper.succeed();
    }

    /** Recette sans forme : 2 cendres, 4 lingots d'abyssium et 1 horloge donnent 1 remontoir des astres. */
    @GameTest(template = "empty")
    public static void starWinderRecipe(GameTestHelper helper) {
        ItemStack ash = new ItemStack(PikoItems.WHITE_DWARF_ASH.get());
        ItemStack abyssium = new ItemStack(PikoItems.ABYSSIUM_INGOT.get());
        ItemStack clock = new ItemStack(net.minecraft.world.item.Items.CLOCK);
        ServerLevel level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, List.of(ash, abyssium, abyssium, clock, ItemStack.EMPTY, abyssium, ash, abyssium, ItemStack.EMPTY));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("star_winder")), "la recette piko:star_winder : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.STAR_WINDER.get()) && result.getCount() == 1, "un remontoir des astres : " + result);
        helper.assertTrue(new ItemStack(PikoItems.STAR_WINDER.get()).getMaxStackSize() == 16, "il s'empile par 16");
        helper.succeed();
    }

    /** L'ancre d'eternite marche depuis n'importe quelle case, comme le sablier, et pas sans elle. */
    @GameTest(template = "empty")
    public static void eternityAnchorWorksFromAnySlot(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "ancre");
        helper.assertFalse(ParryItems.has(player, PikoItems.ETERNITY_ANCHOR.get()), "pas d'ancre, pas de parade");
        player.getInventory().setItem(30, new ItemStack(PikoItems.ETERNITY_ANCHOR.get()));
        helper.assertTrue(ParryItems.has(player, PikoItems.ETERNITY_ANCHOR.get()), "ancre en case 30");
        player.getInventory().setItem(30, ItemStack.EMPTY);
        helper.assertFalse(ParryItems.has(player, PikoItems.ETERNITY_ANCHOR.get()), "ancre retiree");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(PikoItems.ETERNITY_ANCHOR.get()));
        helper.assertTrue(ParryItems.has(player, PikoItems.ETERNITY_ANCHOR.get()), "ancre en main secondaire");
        helper.succeed();
    }

    /** Recette sans forme : 4 rouages, 4 lingots d'abyssium et 1 enclume donnent 1 ancre d'eternite. */
    @GameTest(template = "empty")
    public static void eternityAnchorRecipe(GameTestHelper helper) {
        ItemStack cog = new ItemStack(PikoItems.ETERNITY_COG.get());
        ItemStack abyssium = new ItemStack(PikoItems.ABYSSIUM_INGOT.get());
        ItemStack anvil = new ItemStack(net.minecraft.world.item.Items.ANVIL);
        ServerLevel level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, List.of(cog, abyssium, cog, abyssium, anvil, abyssium, cog, abyssium, cog));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("eternity_anchor")), "la recette piko:eternity_anchor : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.ETERNITY_ANCHOR.get()) && result.getCount() == 1, "une ancre d'eternite : " + result);
        helper.assertTrue(new ItemStack(PikoItems.ETERNITY_ANCHOR.get()).getMaxStackSize() == 1, "l'ancre ne s'empile pas");
        helper.succeed();
    }

    /** Recette sans forme : 2 rouages, 4 lingots d'abyssium et 1 etoile du Nether donnent 1 etoile captive. */
    @GameTest(template = "empty")
    public static void captiveStarRecipe(GameTestHelper helper) {
        ItemStack cog = new ItemStack(PikoItems.ETERNITY_COG.get());
        ItemStack abyssium = new ItemStack(PikoItems.ABYSSIUM_INGOT.get());
        ItemStack star = new ItemStack(net.minecraft.world.item.Items.NETHER_STAR);
        ServerLevel level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, List.of(cog, abyssium, abyssium, star, ItemStack.EMPTY, abyssium, cog, abyssium, ItemStack.EMPTY));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("captive_star")), "la recette piko:captive_star : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.CAPTIVE_STAR.get()) && result.getCount() == 1, "une etoile captive : " + result);
        helper.assertTrue(new ItemStack(PikoItems.CAPTIVE_STAR.get()).getMaxStackSize() == 16, "elle s'empile par 16");
        helper.succeed();
    }

    /** Un essai de casse puis de pose en {@code pos} par {@code who} : {casse annulee, pose annulee}. */
    private static boolean[] attempt(ServerLevel level, BlockPos pos, Player who) {
        BlockState state = Blocks.STONE.defaultBlockState();
        BlockEvent.BreakEvent breaking = new BlockEvent.BreakEvent(level, pos, state, who);
        NeoForge.EVENT_BUS.post(breaking);
        BlockEvent.EntityPlaceEvent placing = new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(level.dimension(), level, pos),
                Blocks.STONE.defaultBlockState(), who);
        NeoForge.EVENT_BUS.post(placing);
        return new boolean[] {breaking.isCanceled(), placing.isCanceled()};
    }

    private static TestPlayer survivor(GameTestHelper helper, String name) {
        TestPlayer player = new TestPlayer(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** Autour de l'Etoile, un joueur en survie ne casse ni ne pose, au combat comme au repos ; plus loin, ou l'Etoile partie, si. */
    @GameTest(template = "empty7", batch = "guard_building")
    public static void buildingRefusedDuringFight(GameTestHelper helper) {
        DyingStar star = StarTestKit.star(helper);
        TestPlayer player = survivor(helper, "garde_survie");
        BlockPos near = star.home().offset(5, 0, 0);
        boolean[] fight = attempt(helper.getLevel(), near, player);
        helper.assertTrue(fight[0] && fight[1], "casse et pose annulees a 5 blocs : " + fight[0] + " " + fight[1]);
        star.startRest();
        helper.assertTrue(star.isResting(), "l'Etoile est au repos");
        boolean[] resting = attempt(helper.getLevel(), near, player);
        helper.assertTrue(resting[0] && resting[1], "annulees aussi au repos : " + resting[0] + " " + resting[1]);
        boolean[] far = attempt(helper.getLevel(), star.home().offset(25, 0, 0), player);
        helper.assertFalse(far[0] || far[1], "rien d'annule a 25 blocs");
        star.discard();
        boolean[] gone = attempt(helper.getLevel(), near, player);
        helper.assertFalse(gone[0] || gone[1], "rien d'annule une fois l'Etoile retiree");
        helper.succeed();
    }

    /** Un joueur en creatif construit quand meme ; une machine (faux joueur), non. */
    @GameTest(template = "empty7", batch = "guard_creative")
    public static void creativeMayBuildDuringFight(GameTestHelper helper) {
        DyingStar star = StarTestKit.star(helper);
        TestPlayer player = survivor(helper, "garde_creatif");
        player.setGameMode(GameType.CREATIVE);
        BlockPos near = star.home().offset(5, 0, 0);
        boolean[] creative = attempt(helper.getLevel(), near, player);
        helper.assertFalse(creative[0] || creative[1], "le creatif construit");
        player.setGameMode(GameType.SPECTATOR);
        boolean[] spectator = attempt(helper.getLevel(), near, player);
        helper.assertFalse(spectator[0] || spectator[1], "le spectateur n'est pas refuse");
        boolean[] machine = attempt(helper.getLevel(), near, FakePlayerFactory.getMinecraft(helper.getLevel()));
        helper.assertTrue(machine[0] && machine[1], "une machine est refusee");
        helper.succeed();
    }

    /** Une explosion dont la liste couvre l'arene en ressort sans les blocs gardes, et garde ceux de loin. */
    @GameTest(template = "empty7", batch = "guard_explosion")
    public static void explosionSparesGuardedArena(GameTestHelper helper) {
        DyingStar star = StarTestKit.star(helper);
        BlockPos guarded = star.home().offset(3, 0, 0);
        BlockPos far = star.home().offset(40, 0, 0);
        helper.assertTrue(ArenaGuard.guarded(helper.getLevel(), guarded), "zone gardee");
        helper.assertFalse(ArenaGuard.guarded(helper.getLevel(), far), "hors zone");
        List<BlockPos> blown = new ArrayList<>(List.of(guarded, far, star.home().offset(0, -(ArenaGuard.BELOW + 1) - 4, 0)));
        Vec3 at = Vec3.atCenterOf(guarded);
        Explosion explosion = new Explosion(helper.getLevel(), null, at.x, at.y, at.z, 4f, false, Explosion.BlockInteraction.DESTROY, blown);
        ExplosionEvent.Detonate event = new ExplosionEvent.Detonate(helper.getLevel(), explosion, new ArrayList<>());
        NeoForge.EVENT_BUS.post(event);
        helper.assertFalse(event.getAffectedBlocks().contains(guarded), "le bloc garde est epargne");
        helper.assertTrue(event.getAffectedBlocks().contains(far), "le bloc lointain saute toujours");
        helper.succeed();
    }

    /**
     * Un objet tombe sous l'arene revient au point de retour au plus tard au 2e passage de la garde (20 ticks de cadence, depuis un premier
     * tick de l'Etoile qui peut venir un peu apres l'apparition) ; hors du rayon, il ne bouge pas. Le test attend la condition jusqu'a
     * cette echeance au lieu d'un delai fixe, et degage le point de retour (le terrain de test est plein la ou la Couronne a de l'air) :
     * un objet pose dans un bloc plein y est repousse, ce qui n'a rien a voir avec la regle testee.
     */
    @GameTest(template = "empty7", batch = "guard_items", timeoutTicks = 100)
    public static void fallenItemReturns(GameTestHelper helper) {
        DyingStar star = StarTestKit.star(helper);
        BossTestKit.loadChunksAround(helper.getLevel(), star.home(), 3);
        double below = star.arenaFloorY() - 20;
        Vec3 inside = new Vec3(star.home().getX() + 5.5, below, star.home().getZ() + 0.5);
        Vec3 outside = new Vec3(star.home().getX() + 30.5, below, star.home().getZ() + 0.5);
        ItemEntity fallen = new ItemEntity(helper.getLevel(), inside.x, inside.y, inside.z, new ItemStack(Items.DIAMOND));
        ItemEntity elsewhere = new ItemEntity(helper.getLevel(), outside.x, outside.y, outside.z, new ItemStack(Items.EMERALD));
        BlockPos land = star.returnPoint();
        List<BlockPos> room = List.of(land, land.above());
        List<BlockState> before = room.stream().map(pos -> helper.getLevel().getBlockState(pos)).toList();
        Runnable cleanUp = () -> {
            fallen.discard();
            elsewhere.discard();
            star.discard();
            for (int i = 0; i < room.size(); i++) {
                helper.getLevel().setBlock(room.get(i), before.get(i), 2);
            }
        };
        for (BlockPos pos : room) {
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        for (ItemEntity item : List.of(fallen, elsewhere)) {
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
            helper.getLevel().addFreshEntity(item);
        }
        Vec3 target = Vec3.atBottomCenterOf(land);
        StringBuilder trace = new StringBuilder();
        int[] ticks = {0};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            ticks[0]++;
            trace.append(String.format(Locale.ROOT, "%.2f ", fallen.getY()));
            helper.assertTrue(elsewhere.position().equals(outside), "l'objet hors du rayon n'a pas bouge, il est en " + elsewhere.position());
            if (fallen.position().distanceTo(target) < 0.01) {
                helper.assertTrue(fallen.getDeltaMovement().equals(Vec3.ZERO), "sans elan");
                cleanUp.run();
                helper.succeed();
            } else if (ticks[0] >= 2 * 20 + 5) {
                throw new GameTestAssertException("l'objet n'est pas au point de retour " + target + " apres " + ticks[0] + " ticks ; hauteurs : " + trace);
            }
        }));
    }

    /**
     * Un objet tombe a 20 blocs de l'axe (hors du rayon de 16 de l'arene, mais dans la portee du retour des joueurs, 24) et 20 blocs sous
     * le sol revient au point de retour : un joueur tue au bord de l'arene ne perd pas ses objets dans le vide. Les chunks jusqu'a l'objet
     * sont forces (il est hors de la boite du test) ; le point de retour est degage comme dans {@link #fallenItemReturns}.
     */
    @GameTest(template = "empty7", batch = "guard_items_edge", timeoutTicks = 100)
    public static void fallenItemReturnsFromArenaEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DyingStar star = StarTestKit.star(helper);
        BossTestKit.forceChunks(level, star.home(), 2, true);
        Vec3 edge = new Vec3(star.home().getX() + 20.5, star.arenaFloorY() - 20, star.home().getZ() + 0.5);
        ItemEntity fallen = new ItemEntity(level, edge.x, edge.y, edge.z, new ItemStack(Items.DIAMOND));
        BlockPos land = star.returnPoint();
        List<BlockPos> room = List.of(land, land.above());
        List<BlockState> before = room.stream().map(level::getBlockState).toList();
        Runnable cleanUp = () -> {
            fallen.discard();
            star.discard();
            for (int i = 0; i < room.size(); i++) {
                level.setBlock(room.get(i), before.get(i), 2);
            }
            BossTestKit.forceChunks(level, star.home(), 2, false);
        };
        for (BlockPos pos : room) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        fallen.setNoGravity(true);
        fallen.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(fallen);
        Vec3 target = Vec3.atBottomCenterOf(land);
        int[] ticks = {0};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            ticks[0]++;
            if (fallen.position().distanceTo(target) < 0.01) {
                helper.assertTrue(fallen.getDeltaMovement().equals(Vec3.ZERO), "sans elan");
                cleanUp.run();
                helper.succeed();
            } else if (ticks[0] >= 2 * 20 + 5) {
                throw new GameTestAssertException("l'objet tombe a 20 blocs de l'axe n'est pas revenu en " + target + " apres " + ticks[0]
                        + " ticks, il est en " + fallen.position());
            }
        }));
    }

    /**
     * Un objet pose sur une ile 60 blocs sous le sol de l'arene, dans son rayon (une base, une ferme, une tremie), ne bouge pas : seuls
     * reviennent les objets qui tombent. L'Etoile est posee tres haut au-dessus du test pour que l'ile tienne au-dessus du bas du monde ;
     * les chunks sont forces pour que l'objet tique et se pose.
     */
    @GameTest(template = "empty7", batch = "guard_items_rest", timeoutTicks = 100)
    public static void restingItemBelowArenaStays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DyingStar star = helper.spawn(PikoEntities.DYING_STAR.get(), StarTestKit.BOSS.above(180));
        BossTestKit.forceChunks(level, star.home(), 1, true);
        BlockPos island = new BlockPos(star.home().getX() + 5, star.arenaFloorY() - 61, star.home().getZ());
        BlockState was = level.getBlockState(island);
        level.setBlock(island, Blocks.STONE.defaultBlockState(), 2);
        Vec3 top = Vec3.atBottomCenterOf(island.above());
        ItemEntity resting = new ItemEntity(level, top.x, top.y, top.z, new ItemStack(Items.DIAMOND));
        resting.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(resting);
        Runnable cleanUp = () -> {
            resting.discard();
            star.discard();
            level.setBlock(island, was, 2);
            BossTestKit.forceChunks(level, star.home(), 1, false);
        };
        Vec3[] settled = new Vec3[1];
        helper.runAfterDelay(5, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(level.getEntity(star.getUUID()) == star, "le niveau suit l'Etoile");
            helper.assertTrue(resting.onGround(), "l'objet repose sur son ile, il est en " + resting.position());
            settled[0] = resting.position();
        }));
        helper.runAfterDelay(2 * 20 + 5, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(resting.position().distanceTo(settled[0]) < 0.01,
                    "l'objet pose 60 blocs sous l'arene n'a pas bouge : il etait en " + settled[0] + ", il est en " + resting.position());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** L'Archonte ne garde pas son arene : on construit a 3 blocs d'elle. */
    @GameTest(template = "empty7")
    public static void oldBossesDoNotGuard(GameTestHelper helper) {
        Archon archon = archon(helper);
        BlockPos near = archon.home().offset(3, 0, 0);
        helper.assertFalse(ArenaGuard.guarded(helper.getLevel(), near), "l'Archonte ne garde rien");
        boolean[] result = attempt(helper.getLevel(), near, survivor(helper, "garde_archonte"));
        helper.assertFalse(result[0] || result[1], "construire a 3 blocs de l'Archonte est permis");
        helper.succeed();
    }

    /** Les 8 evenements sonores du Devoreur et sa musique existent dans le registre. */
    @GameTest(template = "empty7")
    public static void devourerSoundsRegistered(GameTestHelper helper) {
        for (String name : new String[] {"suction", "beam", "memory", "eater", "singularity", "erode", "exhaust", "death"}) {
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "star_devourer_" + name)),
                    "evenement sonore absent : piko:star_devourer_" + name);
        }
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "music_star_devourer")),
                "evenement sonore absent : piko:music_star_devourer");
        helper.succeed();
    }
}
