package fr.piko.test;

import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.StarTestKit.BOSS;
import static fr.piko.test.StarTestKit.build;
import static fr.piko.test.StarTestKit.center;
import static fr.piko.test.StarTestKit.clear;
import static fr.piko.test.StarTestKit.star;

import fr.piko.Piko;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.StellariaAdvancements;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.boss.star.CrownSummon;
import fr.piko.stellaria.boss.star.DyingStar;
import fr.piko.stellaria.boss.star.StarKeyItem;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * L'Etoile mourante : ses valeurs, sa derive, la cle des astres qui l'invoque sur le socle de la Couronne, sa recompense (le trophee, la
 * relique Nova) et ses progres. Le niveau de test n'est pas Stellaria : on pose la Couronne par sa fonction de pose, tres haut au-dessus
 * du test, et on dit {@code inStellaria} a la cle. Chaque test qui pose la Couronne ou fait naitre une Etoile a son propre {@code batch}.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class DyingStarGameTests {
    /** 3 000 PV, armure 16, craint pas le feu, sans gravite ni collision ; ses points d'attache ; et sa phase, envoyee et sauvee. */
    @GameTest(template = "empty7", batch = "star_stats")
    public static void starHasItsStats(GameTestHelper helper) {
        DyingStar star = star(helper);
        try {
            helper.assertTrue(star.getMaxHealth() == 3000 && star.getHealth() == 3000, "3 000 PV, pas " + star.getHealth() + " sur " + star.getMaxHealth());
            helper.assertTrue(star.getArmorValue() == 16, "armure 16, pas " + star.getArmorValue());
            helper.assertTrue(star.getAttributeValue(Attributes.FOLLOW_RANGE) == 48 && star.getAttributeValue(Attributes.FLYING_SPEED) == 0.3,
                    "portee de suivi 48, vitesse de vol 0,3");
            helper.assertTrue(star.fireImmune(), "il resiste au feu");
            helper.assertTrue(star.isNoGravity() && star.noPhysics, "sans gravite ni collision");
            helper.assertFalse(star.isPushable(), "rien ne le pousse");
            helper.assertTrue(star.getBbWidth() == 4.5f && star.getBbHeight() == 4.5f, "4,5 blocs de cote : " + star.getBbWidth() + " x " + star.getBbHeight());
            BlockPos home = star.home();
            helper.assertTrue(star.center().equals(home.below(DyingStar.HOME_HEIGHT)) && DyingStar.HOME_HEIGHT == 4, "le centre est 4 blocs sous son point d'attache");
            helper.assertTrue(star.arenaFloorY() == star.center().getY(), "le sol de l'arene est le dessus de l'anneau : " + star.arenaFloorY());
            helper.assertTrue(star.returnPoint().equals(CrownLayout.returnPoint(star.center())), "le point de retour est celui de la Couronne");
            helper.assertTrue(DyingStar.ARENA_RADIUS == 16 && DyingStar.REWARD_XP == 1000, "rayon 16 et 1 000 XP");
            helper.assertTrue(star.music() == PikoSounds.MUSIC_DYING_STAR, "sa musique");
            helper.assertTrue(star.rewardTable().equals(fr.piko.api.boss.PikoBossRewards.DYING_STAR), "sa table de recompense");
            helper.assertTrue(star.phase() == DyingStar.Phase.BURNING, "elle commence en phase BURNING, pas " + star.phase());
            star.setPhase(DyingStar.Phase.SUPERNOVA);
            CompoundTag saved = star.saveWithoutId(new CompoundTag());
            helper.assertTrue("supernova".equals(saved.getString("phase")), "la phase est sauvee en minuscules : " + saved.getString("phase"));
            DyingStar copy = PikoEntities.DYING_STAR.get().create(helper.getLevel());
            copy.load(saved);
            helper.assertTrue(copy.phase() == DyingStar.Phase.SUPERNOVA, "la phase relue : " + copy.phase());
            helper.assertTrue(copy.home().equals(home), "le point d'attache est relu");
        } finally {
            star.discard();
        }
        helper.succeed();
    }

    /** Un clic droit de {@code player} sur {@code pos}, la cle en main (au nombre de {@code count}), comme dans le jeu : le niveau de test n'est pas Stellaria. */
    private static UseOnContext keyContext(ServerPlayer player, BlockPos pos, int count) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.STAR_KEY.get(), count));
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static List<DyingStar> starsAround(ServerLevel level, BlockPos socle) {
        return level.getEntitiesOfClass(DyingStar.class, new AABB(socle).inflate(CrownSummon.ALREADY_RANGE));
    }

    /** Hors de Stellaria (le niveau de test ne l'est pas), la cle reste dans la main et rien ne surgit. */
    @GameTest(template = "empty", batch = "star_key")
    public static void starKeyRefusedOutsideStellaria(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = CrownLayout.socle(center);
        build(level, center);
        TestPlayer player = new TestPlayer(level, "etoile_cle_ciel");
        helper.assertTrue(CrownSummon.checkArena(level, socle), "la Couronne posee : une arene valide");
        CrownSummon.Refusal refusal = CrownSummon.check(level, player, socle);
        UseOnContext context = keyContext(player, socle, 1);
        InteractionResult result = StarKeyItem.invoke(context, false);
        boolean kept = player.getMainHandItem().is(PikoItems.STAR_KEY.get()) && player.getMainHandItem().getCount() == 1;
        boolean quiet = starsAround(level, socle).isEmpty();
        clear(level, center);
        helper.assertTrue(refusal == CrownSummon.Refusal.NOT_STELLARIA, "hors de Stellaria : refus NOT_STELLARIA, pas " + refusal);
        helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
        helper.assertTrue(kept, "la cle reste, pas " + player.getMainHandItem());
        helper.assertTrue(quiet, "aucune Etoile ne surgit");
        helper.assertTrue(CrownSummon.Refusal.NOT_ARENA.key().equals("message.piko.boss.dying_star.not_arena"), "la cle du message : " + CrownSummon.Refusal.NOT_ARENA.key());
        helper.succeed();
    }

    /** Une machine (faux joueur) ne reveille rien, meme sur une Couronne parfaite : refus MACHINE, la cle reste. */
    @GameTest(template = "empty", batch = "star_key")
    public static void starKeyRefusedForMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = CrownLayout.socle(center);
        build(level, center);
        ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "etoile_cle_machine", GameType.SURVIVAL);
        CrownSummon.Refusal refusal = CrownSummon.check(level, machine, socle, true);
        InteractionResult result = StarKeyItem.invoke(keyContext(machine, socle, 1), true);
        boolean kept = machine.getMainHandItem().is(PikoItems.STAR_KEY.get()) && machine.getMainHandItem().getCount() == 1;
        boolean quiet = starsAround(level, socle).isEmpty();
        clear(level, center);
        helper.assertTrue(refusal == CrownSummon.Refusal.MACHINE, "une machine : refus MACHINE, pas " + refusal);
        helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
        helper.assertTrue(kept, "la cle reste, pas " + machine.getMainHandItem());
        helper.assertTrue(quiet, "aucune Etoile ne surgit");
        helper.succeed();
    }

    /** Un socle seul n'est pas une Couronne : il lui faut son sol et ses quatre piliers (sans celui de l'ouest, plus d'arene). */
    @GameTest(template = "empty", batch = "star_arena")
    public static void socleNeedsItsPillars(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = CrownLayout.socle(center);
        build(level, center);
        boolean whole = CrownSummon.checkArena(level, socle);
        BlockPos west = CrownLayout.pillars(center).get(3);
        BlockState pillar = level.getBlockState(west);
        level.setBlock(west, Blocks.AIR.defaultBlockState(), 3);
        boolean withoutWest = CrownSummon.checkArena(level, socle);
        level.setBlock(west, pillar, 3);
        boolean restored = CrownSummon.checkArena(level, socle);
        level.setBlock(socle.below(), Blocks.AIR.defaultBlockState(), 3);
        boolean withoutFloor = CrownSummon.checkArena(level, socle);
        level.setBlock(socle.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(socle, Blocks.STONE.defaultBlockState(), 3);
        boolean withoutSocle = CrownSummon.checkArena(level, socle);
        clear(level, center);
        helper.assertTrue(whole, "la Couronne entiere est une arene");
        helper.assertFalse(withoutWest, "sans le pilier ouest : pas une arene");
        helper.assertTrue(restored, "le pilier revenu : une arene");
        helper.assertFalse(withoutFloor, "sans sol sous le socle : pas une arene");
        helper.assertFalse(withoutSocle, "sans le socle (de la pierre) : pas une arene");
        helper.succeed();
    }

    /** Le clic jusqu'au bout, comme dans Stellaria : l'Etoile surgit a 4 blocs au-dessus du centre, chez elle, au plein de ses PV, et la cle se consomme (une sur deux). */
    @GameTest(template = "empty", batch = "star_summon", timeoutTicks = 60)
    public static void starKeySummonsAndIsConsumed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = CrownLayout.socle(center);
        build(level, center);
        try {
            TestPlayer player = new TestPlayer(level, "etoile_cle_clic");
            // les chunks a 48 blocs du socle ne sont pas tous charges ici : on dit que leurs entites le sont (le vrai test a son propre test)
            CrownSummon.Refusal refusal = CrownSummon.check(level, player, socle, true, chunk -> true);
            InteractionResult result = StarKeyItem.invoke(keyContext(player, socle, 2), true, chunk -> true);
            List<DyingStar> risen = starsAround(level, socle);
            boolean oneRisen = risen.size() == 1 && risen.get(0).isAlive();
            DyingStar star = oneRisen ? risen.get(0) : null;
            Vec3 expected = Vec3.atBottomCenterOf(center.above(DyingStar.HOME_HEIGHT));
            Vec3 where = star == null ? Vec3.ZERO : star.position();
            BlockPos home = star == null ? BlockPos.ZERO : star.home();
            BlockPos starCenter = star == null ? BlockPos.ZERO : star.center();
            float health = star == null ? 0 : star.getHealth();
            float maxHealth = star == null ? 0 : star.getMaxHealth();
            helper.assertTrue(refusal == null, "une Couronne valide, un vrai joueur, aucune Etoile : rien ne s'y oppose, pas " + refusal);
            helper.assertTrue(result == InteractionResult.CONSUME, "le clic est accepte, pas " + result);
            helper.assertTrue(oneRisen, "une Etoile, et une seule, surgit : " + risen.size());
            helper.assertTrue(where.distanceTo(expected) < 0.01, "elle surgit a centre + (0, 4, 0) : " + expected + ", pas " + where);
            helper.assertTrue(home.equals(center.above(4)) && starCenter.equals(center), "chez elle 4 blocs au-dessus du centre : " + home);
            helper.assertTrue(health == 3000 && maxHealth == 3000, "3 000 PV sur 3 000 pour un joueur seul, pas " + health + " sur " + maxHealth);
            helper.assertTrue(player.getMainHandItem().is(PikoItems.STAR_KEY.get()) && player.getMainHandItem().getCount() == 1,
                    "une cle sur deux est consommee, pas " + player.getMainHandItem());
        } finally {
            starsAround(level, socle).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /** Tant qu'une Etoile vit a 48 blocs du socle, une seconde cle est refusee : ALREADY, et la cle reste. */
    @GameTest(template = "empty", batch = "star_summon", timeoutTicks = 60)
    public static void secondKeyRefusedWhileAlive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = CrownLayout.socle(center);
        build(level, center);
        TestPlayer player = new TestPlayer(level, "etoile_cle_deux");
        DyingStar star = CrownSummon.summon(level, socle);
        try {
            CrownSummon.Refusal refusal = CrownSummon.check(level, player, socle, true, chunk -> true);
            InteractionResult result = StarKeyItem.invoke(keyContext(player, socle, 1), true, chunk -> true);
            boolean kept = player.getMainHandItem().getCount() == 1;
            helper.assertTrue(refusal == CrownSummon.Refusal.ALREADY, "une Etoile vivante : refus ALREADY, pas " + refusal);
            helper.assertTrue(result == InteractionResult.FAIL && kept, "le clic est refuse et la cle reste : " + result);
        } finally {
            star.discard();
            clear(level, center);
        }
        helper.succeed();
    }

    /**
     * Elle derive 200 ticks sans attaque : toujours a 16 blocs ou moins du centre, entre 3 et 6 blocs au-dessus du sol de l'arene
     * (mesure aux pieds), et elle bouge vraiment. Les chunks autour sont forces : un chunk que le niveau n'anime pas la figerait.
     */
    @GameTest(template = "empty7", batch = "star_drift", timeoutTicks = 260)
    public static void starDriftStaysInArena(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        DyingStar star = star(helper);
        Vec3 center = Vec3.atBottomCenterOf(star.center());
        double floor = star.arenaFloorY();
        double[] farthest = {0}, lowest = {Double.MAX_VALUE}, highest = {-Double.MAX_VALUE}, travelled = {0};
        Vec3[] last = {star.position()};
        helper.onEachTick(() -> {
            Vec3 now = star.position();
            travelled[0] += now.distanceTo(last[0]);
            last[0] = now;
            farthest[0] = Math.max(farthest[0], Math.sqrt(now.subtract(center).multiply(1, 0, 1).lengthSqr()));
            lowest[0] = Math.min(lowest[0], now.y - floor);
            highest[0] = Math.max(highest[0], now.y - floor);
        });
        helper.runAtTickTime(200, () -> {
            boolean alive = star.isAlive();
            star.discard();
            forceChunks(level, spot, 1, false);
            helper.assertTrue(alive, "elle vit toujours");
            helper.assertTrue(travelled[0] > 10, "elle derive, parcouru " + travelled[0]);
            helper.assertTrue(farthest[0] <= DyingStar.MAX_DRIFT, "a plus de 16 blocs du centre : " + farthest[0]);
            helper.assertTrue(lowest[0] >= DyingStar.MIN_HEIGHT - 0.01, "plus bas que 3 blocs au-dessus du sol : " + lowest[0]);
            helper.assertTrue(highest[0] <= DyingStar.MAX_HEIGHT + 0.01, "plus haut que 6 blocs au-dessus du sol : " + highest[0]);
            helper.succeed();
        });
    }

    /** La recette sans forme : 4 lingots d'abyssium, un noyau du gardien, un halo de l'Archonte et un coeur du neant donnent une cle des astres. */
    @GameTest(template = "empty", batch = "star_recipe")
    public static void starKeyRecipe(GameTestHelper helper) {
        ItemStack abyssium = new ItemStack(PikoItems.ABYSSIUM_INGOT.get());
        ItemStack core = new ItemStack(PikoItems.GUARDIAN_CORE.get());
        ItemStack halo = new ItemStack(PikoItems.ARCHON_HALO.get());
        ItemStack heart = new ItemStack(PikoItems.VOID_HEART.get());
        var level = helper.getLevel();
        CraftingInput full = CraftingInput.of(3, 3, List.of(abyssium, core, abyssium, halo, abyssium, heart, abyssium, ItemStack.EMPTY, ItemStack.EMPTY));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, full, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("star_key")), "la recette piko:star_key : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(full, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.STAR_KEY.get()) && result.getCount() == 1, "une cle des astres : " + result);
        CraftingInput three = CraftingInput.of(3, 3, List.of(abyssium, core, abyssium, halo, abyssium, heart, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, three, level).filter(r -> r.id().equals(Piko.id("star_key"))).isEmpty(),
                "trois lingots d'abyssium ne suffisent pas");
        CraftingInput noHeart = CraftingInput.of(3, 3, List.of(abyssium, core, abyssium, halo, abyssium, ItemStack.EMPTY, abyssium, ItemStack.EMPTY, ItemStack.EMPTY));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, noHeart, level).filter(r -> r.id().equals(Piko.id("star_key"))).isEmpty(),
                "sans le coeur du neant, pas de cle");
        helper.assertTrue(new ItemStack(PikoItems.STAR_KEY.get()).getMaxStackSize() == 16, "elle s'empile par 16");
        helper.succeed();
    }

    private static int count(List<ItemStack> stacks, net.minecraft.world.item.Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * Sa recompense : un trophee, et la relique Nova a la premiere victoire (sans le progres piko:dying_star) puis une fois sur cinq. La
     * relique se tire avant que le progres soit accorde (butin, XP, puis progres).
     */
    @GameTest(template = "empty", batch = "star_rewards")
    public static void firstVictoryGivesRelic(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DyingStar star = PikoEntities.DYING_STAR.get().create(level);
        TestPlayer player = new TestPlayer(level, "etoile_premiere");
        helper.assertFalse(StellariaAdvancements.has(player, "dying_star"), "pas encore de progres");
        List<ItemStack> first = star.rollRewards(player);
        helper.assertTrue(count(first, PikoItems.DYING_STAR_TROPHY.get()) == 1, "un trophee de l'Etoile : " + first);
        helper.assertTrue(count(first, PikoItems.NOVA_RELIC.get()) == 1, "la relique Nova a la premiere victoire : " + first);
        helper.assertTrue(first.stream().filter(stack -> stack.is(PikoItems.NOVA_RELIC.get())).allMatch(stack -> Relics.item(Relic.NOVA) == stack.getItem()),
                "c'est l'objet de la relique Nova");
        // meme avec un tirage perdant, la premiere victoire donne la relique ; ensuite, il faut le tirage
        helper.assertTrue(count(star.withRelic(List.of(), player, PikoItems.NOVA_RELIC.get(), 0.99f), PikoItems.NOVA_RELIC.get()) == 1, "premiere victoire : relique sure");
        StellariaAdvancements.award(player, "dying_star");
        helper.assertTrue(StellariaAdvancements.has(player, "dying_star"), "le progres est accorde");
        helper.assertTrue(count(star.withRelic(List.of(), player, PikoItems.NOVA_RELIC.get(), 0.19f), PikoItems.NOVA_RELIC.get()) == 1, "ensuite, un tirage a 0,19 la donne");
        helper.assertTrue(count(star.withRelic(List.of(), player, PikoItems.NOVA_RELIC.get(), 0.21f), PikoItems.NOVA_RELIC.get()) == 0, "ensuite, un tirage a 0,21 ne la donne pas");
        List<ItemStack> later = star.withRelic(List.of(new ItemStack(PikoItems.DYING_STAR_TROPHY.get())), player, PikoItems.NOVA_RELIC.get(), 0.5f);
        helper.assertTrue(later.size() == 1 && later.get(0).is(PikoItems.DYING_STAR_TROPHY.get()), "le reste du butin est rendu tel quel : " + later);
        helper.assertTrue(StellariaBoss.relicDrops(false, 0.19f), "un tirage de 0,19 donne la relique");
        helper.assertFalse(StellariaBoss.relicDrops(false, 0.21f), "un tirage de 0,21 ne la donne pas");
        helper.assertTrue(StellariaBoss.relicDrops(true, 0.99f), "la premiere victoire la donne toujours");
        helper.assertTrue(StellariaBoss.RELIC_CHANCE == 0.2f, "une chance sur cinq");
        helper.succeed();
    }

    /** L'Etoile laisse aussi deux cendres de naine blanche, en plus du trophee et de la relique (premiere victoire). */
    @GameTest(template = "empty", batch = "star_rewards")
    public static void starGivesTwoAshes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DyingStar star = PikoEntities.DYING_STAR.get().create(level);
        List<ItemStack> rewards = star.rollRewards(new TestPlayer(level, "cendre"));
        helper.assertTrue(count(rewards, PikoItems.DYING_STAR_TROPHY.get()) == 1, "un trophee : " + rewards);
        helper.assertTrue(count(rewards, PikoItems.WHITE_DWARF_ASH.get()) == 2, "deux cendres de naine blanche : " + rewards);
        helper.assertTrue(count(rewards, PikoItems.NOVA_RELIC.get()) == 1, "la relique Nova a la premiere victoire : " + rewards);
        helper.succeed();
    }

    /** Les deux progres sont charges : piko:dying_star (fils de piko:abyssium) et piko:relic (fils de piko:dying_star). */
    @GameTest(template = "empty", batch = "star_rewards")
    public static void starAdvancementsAreLoaded(GameTestHelper helper) {
        var advancements = helper.getLevel().getServer().getAdvancements();
        AdvancementHolder star = advancements.get(Piko.id("dying_star"));
        AdvancementHolder relic = advancements.get(Piko.id("relic"));
        helper.assertTrue(star != null, "le serveur a charge piko:dying_star");
        helper.assertTrue(relic != null, "le serveur a charge piko:relic");
        helper.assertTrue(star.value().parent().map(Piko.id("abyssium")::equals).orElse(false), "piko:dying_star a pour parent piko:abyssium : " + star.value().parent());
        helper.assertTrue(relic.value().parent().map(Piko.id("dying_star")::equals).orElse(false), "piko:relic a pour parent piko:dying_star : " + relic.value().parent());
        // la relique se gagne en posant Nova sur une epee : l'objet porte le composant piko:relic
        ItemStack sword = new ItemStack(PikoItems.SWORD.get());
        sword.set(PikoDataComponents.RELIC.get(), Relic.NOVA.key());
        helper.assertTrue(relic.value().criteria().keySet().stream().anyMatch(name -> name.startsWith("item_")), "un critere sur l'epee portant la relique : " + relic.value().criteria().keySet());
        helper.succeed();
    }
}
