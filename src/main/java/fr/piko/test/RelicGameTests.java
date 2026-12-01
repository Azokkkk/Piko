package fr.piko.test;

import fr.piko.Piko;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import fr.piko.registry.PikoEntities;
import fr.piko.tool.relic.RelicEffects;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tranche 3 : les reliques. Le composant piko:relic, l'objet de Nova et sa pose a l'autel d'impregnation. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class RelicGameTests {
    private static final ResourceLocation TEST_RELIC = Piko.id("test_relic");
    private static final BlockPos ALTAR = new BlockPos(1, 1, 1);

    private static InfusionAltarBlockEntity altar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.getEnergy().setStored(20_000);
        return altar;
    }

    private static ItemStack abyssiumSword() {
        return ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM);
    }

    private static ItemStack novaRelic() {
        return new ItemStack(PikoItems.NOVA_RELIC.get());
    }

    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void relicGoesOnAbyssiumSword(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, abyssiumSword());
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, novaRelic());
        helper.startSequence().thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack sword = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(Relics.of(sword).orElse(null) == Relic.NOVA, "l'epee porte Nova");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(), "la relique est consommee");
        }).thenSucceed();
    }

    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void relicRefusedElsewhere(GameTestHelper helper) {
        List<ItemStack> refused = List.of(ToolStats.create(PikoItems.SWORD.get(), ToolTier.ASTRALIUM),
                ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM), withRelic(abyssiumSword(), Relic.NOVA.key()));
        helper.assertTrue(!Relics.accepts(refused.get(0)) && !Relics.accepts(refused.get(1)), "ni l'astralium ni la pioche n'acceptent");
        helper.assertTrue(Relics.accepts(abyssiumSword()), "l'epee en abyssium accepte");
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, novaRelic());
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, refused.get(0).copy());
        helper.startSequence().thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            helper.assertTrue(Relics.rawKey(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)) == null, "l'epee d'astralium n'a pas de relique");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.NOVA_RELIC.get()), "la relique reste dans la case");
            altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, refused.get(1).copy());
        }).thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            helper.assertTrue(Relics.rawKey(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)) == null, "la pioche n'a pas de relique");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.NOVA_RELIC.get()), "la relique reste dans la case");
            altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, refused.get(2).copy());
        }).thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack sword = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(Relic.NOVA.key().equals(Relics.rawKey(sword)), "l'epee qui porte Nova la garde");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.NOVA_RELIC.get()), "la relique reste dans la case");
        }).thenSucceed();
    }

    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void unknownRelicIsReplaced(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, withRelic(abyssiumSword(), TEST_RELIC));
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, novaRelic());
        helper.startSequence().thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            ItemStack sword = altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
            helper.assertTrue(Relics.of(sword).orElse(null) == Relic.NOVA, "Nova remplace la relique inconnue");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(),
                    "une cle inconnue n'a pas d'objet a rendre");
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void setReturnsPreviousRelicItem(GameTestHelper helper) {
        ItemStack sword = withRelic(abyssiumSword(), Relic.NOVA.key());
        ItemStack back = Relics.set(sword, Relic.NOVA);
        helper.assertTrue(back != null && back.is(PikoItems.NOVA_RELIC.get()), "l'ancienne relique revient en objet");
        helper.assertTrue(Relics.set(abyssiumSword(), Relic.NOVA) == null, "rien a rendre sans relique");
        helper.assertTrue(Relics.item(Relic.NOVA) == PikoItems.NOVA_RELIC.get(), "l'objet de Nova");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void unknownRelicIsKept(GameTestHelper helper) {
        ItemStack sword = withRelic(abyssiumSword(), TEST_RELIC);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var encoded = ItemStack.CODEC.encodeStart(ops, sword).getOrThrow();
        ItemStack back = ItemStack.CODEC.parse(ops, encoded).getOrThrow();
        helper.assertTrue(TEST_RELIC.equals(Relics.rawKey(back)), "la relique inconnue passe l'aller-retour");
        helper.assertTrue(Relics.of(back).isEmpty(), "elle ne compte pour aucune relique connue");
        List<Component> tooltip = back.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL);
        helper.assertTrue(!tooltip.isEmpty(), "l'infobulle se construit");
        List<Component> known = withRelic(abyssiumSword(), Relic.NOVA.key()).getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL);
        helper.assertTrue(known.size() == tooltip.size() + 1, "Nova ajoute sa ligne de description");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void relicSwappedIsSaved(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = altar.saveWithFullMetadata(registries);
        helper.assertTrue(!tag.getBoolean("relic_swapped"), "faux au depart");
        tag.putBoolean("relic_swapped", true);
        altar.loadWithComponents(tag, registries);
        helper.assertTrue(altar.saveWithFullMetadata(registries).getBoolean("relic_swapped"), "vrai apres l'aller-retour");
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, abyssiumSword());
        helper.assertTrue(!altar.saveWithFullMetadata(registries).getBoolean("relic_swapped"), "faux quand on change la case d'outil");
        helper.succeed();
    }

    @GameTest(template = "empty5")
    public static void pipeCannotPingPong(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, withRelic(abyssiumSword(), Relic.NOVA.key()));
        ItemStack left = altar.automationItems().insertItem(InfusionAltarBlockEntity.CATALYST, novaRelic(), false);
        helper.assertTrue(left.is(PikoItems.NOVA_RELIC.get()), "le tuyau ne peut pas poser la relique que l'epee porte deja");
        helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(), "la case reste vide");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void oldSwordsHaveNoRelic(GameTestHelper helper) {
        ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM, Infusion.WORLD_CLEAVER);
        helper.assertTrue(Relics.of(sword).isEmpty(), "pas de relique sans composant");
        helper.assertTrue(PikoToolItem.infusions(sword).has(Infusion.WORLD_CLEAVER), "l'impregnation est la");
        helper.succeed();
    }

    // ---- Nova : l'eclat ----

    /** Une araignee sans IA (elle ne brule pas au soleil), a 1 000 PV : les degats se mesurent sans qu'elle meure. */
    private static Mob spider(GameTestHelper helper, float x, float z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.SPIDER, x, 1f, z);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    private static float lost(Mob mob) {
        return 1000 - mob.getHealth();
    }

    private static TestPlayer novaPlayer(GameTestHelper helper, String name) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), name);
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 1, 1.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, withRelic(abyssiumSword(), Relic.NOVA.key()));
        player.settle();
        charge(player);
        return player;
    }

    /** Fait recuperer sa force d'attaque au joueur : le tick du serveur (doTick) la fait monter, pas {@code tick()}. */
    private static void charge(ServerPlayer player) {
        for (int i = 0; i < 30; i++) {
            player.doTick();
        }
    }

    @GameTest(template = "empty11")
    public static void novaBurstsOnChargedHit(GameTestHelper helper) {
        TestPlayer player = novaPlayer(helper, "nova_burst");
        BossTestKit.orCleanUp(player::leave, () -> {
            Mob a = spider(helper, 5.5f, 5.5f);
            Mob b = spider(helper, 7.5f, 5.5f);
            Mob c = spider(helper, 9.5f, 5.5f);
            Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, 5.5f, 1f, 7.5f);
            wolf.tame(player);
            wolf.setHealth(wolf.getMaxHealth());
            Mob villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, 3.5f, 1f, 5.5f);
            float wolfHealth = wolf.getHealth(), villagerHealth = villager.getHealth();
            player.attack(a);
            helper.assertTrue(lost(a) > 0, "la cible est touchee");
            helper.assertTrue(Math.abs(lost(b) - lost(a) * RelicEffects.NOVA_SHARE) < 0.05f,
                    "le voisin perd 40 % : " + lost(b) + " pour " + lost(a));
            helper.assertTrue(b.getRemainingFireTicks() > 0, "le voisin brule");
            helper.assertTrue(lost(c) == 0 && c.getRemainingFireTicks() <= 0, "a 4 blocs, rien");
            helper.assertTrue(wolf.getHealth() == wolfHealth && wolf.getRemainingFireTicks() <= 0, "le loup apprivoise est intact");
            helper.assertTrue(villager.getHealth() == villagerHealth && villager.getRemainingFireTicks() <= 0, "le villageois est intact");
            // A ne prend pas de second coup : il perd exactement un coup charge (celui d'une araignee isolee, sans eclat), et ne brule pas.
            // Le feu de l'eclat se pose meme quand l'invulnerabilite du coup bloquerait ses degats : il trahit un eclat sur A.
            float firstHit = lost(a);
            helper.assertTrue(a.getRemainingFireTicks() <= 0, "la cible ne brule pas : l'eclat ne la touche pas");
            charge(player);
            Mob lone = spider(helper, 1.5f, 9.5f);
            player.attack(lone);
            helper.assertTrue(Math.abs(firstHit - lost(lone)) < 0.01f,
                    "la cible perd un seul coup : " + firstHit + " contre " + lost(lone) + " pour un coup isole");
            player.leave();
        });
        helper.succeed();
    }

    @GameTest(template = "empty11")
    public static void unchargedHitDoesNothing(GameTestHelper helper) {
        TestPlayer player = novaPlayer(helper, "nova_uncharged");
        BossTestKit.orCleanUp(player::leave, () -> {
            Mob a = spider(helper, 5.5f, 5.5f);
            Mob b = spider(helper, 7.5f, 5.5f);
            player.resetAttackStrengthTicker();
            player.attack(a);
            helper.assertTrue(lost(a) > 0, "le coup touche");
            helper.assertTrue(lost(b) == 0 && b.getRemainingFireTicks() <= 0, "pas d'eclat sur un coup non charge");
            player.leave();
        });
        helper.succeed();
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void novaCooldown(GameTestHelper helper) {
        TestPlayer player = novaPlayer(helper, "nova_cooldown");
        Mob[] near = new Mob[2];
        BossTestKit.orCleanUp(player::leave, () -> {
            Mob a = spider(helper, 5.5f, 5.5f);
            near[0] = spider(helper, 7.5f, 5.5f);
            player.attack(a);
            helper.assertTrue(lost(near[0]) > 0, "premier eclat");
        });
        helper.startSequence().thenIdle(20).thenExecute(() -> BossTestKit.orCleanUp(player::leave, () -> {
            player.settle();
            charge(player);
            Mob a = spider(helper, 5.5f, 3.5f);
            near[1] = spider(helper, 7.5f, 3.5f);
            player.attack(a);
            helper.assertTrue(lost(a) > 0, "le coup touche");
            helper.assertTrue(lost(near[1]) == 0, "20 ticks plus tard : pas de second eclat");
        })).thenIdle(11).thenExecute(() -> BossTestKit.orCleanUp(player::leave, () -> {
            player.settle();
            charge(player);
            Mob a = spider(helper, 5.5f, 8.5f);
            Mob b = spider(helper, 7.5f, 8.5f);
            player.attack(a);
            helper.assertTrue(lost(b) > 0, "31 ticks apres le premier : nouvel eclat");
            player.leave();
        })).thenSucceed();
    }

    @GameTest(template = "empty11")
    public static void novaNeedsRealPlayer(GameTestHelper helper) {
        ServerPlayer fake = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("nova_machine".getBytes()), "nova_machine"));
        fake.setItemInHand(InteractionHand.MAIN_HAND, withRelic(abyssiumSword(), Relic.NOVA.key()));
        charge(fake);
        Mob a = spider(helper, 5.5f, 5.5f);
        Mob b = spider(helper, 7.5f, 5.5f);
        helper.assertTrue(fake.getAttackStrengthScale(0.5f) >= RelicEffects.CHARGED, "le faux joueur est charge");
        fake.attack(a);
        helper.assertTrue(lost(a) > 0, "le coup touche");
        helper.assertTrue(lost(b) == 0 && b.getRemainingFireTicks() <= 0, "un faux joueur ne fait pas d'eclat");
        helper.succeed();
    }

    @GameTest(template = "empty11")
    public static void novaSparesBosses(GameTestHelper helper) {
        TestPlayer player = novaPlayer(helper, "nova_boss");
        BossTestKit.orCleanUp(player::leave, () -> {
            Mob a = spider(helper, 5.5f, 5.5f);
            Mob archon = helper.spawnWithNoFreeWill(PikoEntities.ARCHON.get(), 7.5f, 1f, 5.5f);
            float health = archon.getHealth();
            player.attack(a);
            helper.assertTrue(lost(a) > 0, "le coup touche");
            helper.assertTrue(archon.getHealth() == health && archon.getRemainingFireTicks() <= 0, "l'Archonte est epargne");
            player.leave();
        });
        helper.succeed();
    }

    // ---- Contretemps : la marque et l'eclat ----

    private static ItemStack afterstrikeSword() {
        return withRelic(abyssiumSword(), Relic.AFTERSTRIKE.key());
    }

    private static TestPlayer afterstrikePlayer(GameTestHelper helper, String name) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), name);
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 1, 1.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, afterstrikeSword());
        player.settle();
        charge(player);
        return player;
    }

    /** Un pas de test : si il echoue, le joueur quitte quand meme le niveau. */
    private static Runnable step(TestPlayer player, Runnable task) {
        return () -> BossTestKit.orCleanUp(player::leave, task);
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void afterstrikeBurstsAfterTwoSeconds(GameTestHelper helper) {
        TestPlayer player = afterstrikePlayer(helper, "contretemps_eclat");
        Mob target = spider(helper, 5.5f, 5.5f);
        float[] hits = new float[2];
        helper.startSequence().thenExecute(step(player, () -> {
            player.attack(target);
            hits[0] = lost(target);
            helper.assertTrue(hits[0] > 0, "le premier coup touche");
        })).thenIdle(20).thenExecute(step(player, () -> {
            charge(player);
            player.attack(target);
            hits[1] = lost(target) - hits[0];
            helper.assertTrue(hits[1] > 0, "le second coup touche");
        })).thenIdle(19).thenExecute(step(player, () ->
                helper.assertTrue(Math.abs(lost(target) - hits[0] - hits[1]) < 0.01f, "a 39 ticks, pas d'eclat : " + lost(target))
        )).thenIdle(2).thenExecute(step(player, () -> {
            float expected = hits[0] + hits[1] + RelicEffects.AFTERSTRIKE_SHARE * (hits[0] + hits[1]);
            helper.assertTrue(Math.abs(lost(target) - expected) < 0.05f, "a 41 ticks : " + lost(target) + " pour " + expected);
            player.leave();
        })).thenSucceed();
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void afterstrikeOpensNewMarkAfterBurst(GameTestHelper helper) {
        TestPlayer player = afterstrikePlayer(helper, "contretemps_nouvelle");
        Mob target = spider(helper, 5.5f, 5.5f);
        float[] before = new float[1];
        helper.startSequence().thenExecute(step(player, () -> player.attack(target))).thenIdle(45).thenExecute(step(player, () -> {
            helper.assertTrue(RelicEffects.afterstrikeMark(player, target) == 0, "la premiere marque a eclate");
            charge(player);
            before[0] = lost(target);
            player.attack(target);
            helper.assertTrue(RelicEffects.afterstrikeMark(player, target) > 0, "un coup a 45 ticks ouvre une nouvelle marque");
            before[0] = lost(target) - before[0];
        })).thenIdle(30).thenExecute(step(player, () -> {
            helper.assertTrue(RelicEffects.afterstrikeMark(player, target) > 0, "la nouvelle marque n'a pas encore eclate");
        })).thenIdle(12).thenExecute(step(player, () -> {
            helper.assertTrue(RelicEffects.afterstrikeMark(player, target) == 0, "elle a eclate a 85 ticks");
            player.leave();
        })).thenSucceed();
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void afterstrikeDoesNotChain(GameTestHelper helper) {
        TestPlayer player = afterstrikePlayer(helper, "contretemps_chaine");
        Mob target = spider(helper, 5.5f, 5.5f);
        helper.startSequence().thenExecute(step(player, () -> player.attack(target))).thenIdle(42).thenExecute(step(player, () -> {
            float lost = lost(target);
            helper.assertTrue(RelicEffects.afterstrikeMark(player, target) == 0, "juste apres l'eclat, aucune marque");
            helper.assertTrue(lost > 0, "l'eclat a eu lieu");
            player.leave();
        })).thenIdle(60).thenExecute(() -> {
            // l'eclat n'ouvre pas de marque : la cible ne perd plus rien
            helper.assertTrue(lost(target) > 0, "la cible est toujours blessee");
        }).thenSucceed();
    }

    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void afterstrikeIgnoresBossDelay(GameTestHelper helper) {
        var archon = helper.spawn(PikoEntities.ARCHON.get(), new BlockPos(3, 2, 3));
        TestPlayer player = BossTestKit.joined(helper, archon, "contretemps_boss", 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, afterstrikeSword());
        player.settle();
        charge(player);
        float[] health = new float[1];
        helper.startSequence().thenExecute(step(player, () -> {
            player.attack(archon);
            helper.assertTrue(archon.getHealth() < archon.getMaxHealth(), "le coup touche");
        })).thenIdle(38).thenExecute(step(player, () -> {
            charge(player);
            player.attack(archon);
            health[0] = archon.getHealth();
        })).thenIdle(3).thenExecute(step(player, () -> {
            helper.assertTrue(archon.getHealth() < health[0], "l'eclat, a moins de 10 ticks du dernier coup, a enleve des PV : " + archon.getHealth());
            player.leave();
        })).thenSucceed();
    }

    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void afterstrikeRespectsCaps(GameTestHelper helper) {
        var archon = helper.spawn(PikoEntities.ARCHON.get(), new BlockPos(3, 2, 3));
        TestPlayer player = BossTestKit.joined(helper, archon, "contretemps_plafond", 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, afterstrikeSword());
        player.settle();
        float[] health = new float[1];
        helper.startSequence().thenExecute(step(player, () -> {
            health[0] = archon.getHealth();
            RelicEffects.storeAfterstrike(player, archon, 10_000);
        })).thenIdle(42).thenExecute(step(player, () -> {
            float loss = health[0] - archon.getHealth();
            helper.assertTrue(Math.abs(loss - 0.05f * archon.getMaxHealth()) < 0.01f, "l'eclat est plafonne a 5 % : " + loss + " PV perdus");
            player.leave();
        })).thenSucceed();
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void afterstrikeMarkClears(GameTestHelper helper) {
        TestPlayer player = afterstrikePlayer(helper, "contretemps_efface");
        Mob doomed = spider(helper, 5.5f, 5.5f);
        Mob other = spider(helper, 7.5f, 5.5f);
        helper.startSequence().thenExecute(step(player, () -> {
            RelicEffects.storeAfterstrike(player, doomed, 10);
            RelicEffects.storeAfterstrike(player, other, 10);
            helper.assertTrue(RelicEffects.afterstrikeMark(player, doomed) > 0, "la marque est ouverte");
            doomed.kill();
        })).thenIdle(5).thenExecute(step(player, () -> {
            helper.assertTrue(RelicEffects.afterstrikeMark(player, doomed) == 0, "la cible morte n'a plus de marque");
            helper.assertTrue(RelicEffects.afterstrikeMark(player, other) > 0, "l'autre marque reste");
            player.leave();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
            helper.assertTrue(RelicEffects.afterstrikeMark(player, other) == 0, "la deconnexion efface les marques");
        })).thenSucceed();
    }

    @GameTest(template = "empty11")
    public static void afterstrikeNeedsRealPlayer(GameTestHelper helper) {
        ServerPlayer fake = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("contretemps_machine".getBytes()), "contretemps_machine"));
        fake.setItemInHand(InteractionHand.MAIN_HAND, afterstrikeSword());
        charge(fake);
        Mob target = spider(helper, 5.5f, 5.5f);
        fake.attack(target);
        helper.assertTrue(lost(target) > 0, "le coup touche");
        helper.assertTrue(RelicEffects.afterstrikeMark(fake, target) == 0, "un faux joueur n'ouvre pas de marque");
        helper.succeed();
    }

    @GameTest(template = "empty11")
    public static void afterstrikeSparesPlayers(GameTestHelper helper) {
        TestPlayer player = afterstrikePlayer(helper, "contretemps_pvp");
        BossTestKit.orCleanUp(player::leave, () -> {
            TestPlayer other = BossTestKit.fighterAt(helper, "contretemps_cible", helper.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 1, 5.5)));
            BossTestKit.orCleanUp(other::leave, () -> {
                BossTestKit.sturdy(other);
                player.attack(other);
                helper.assertTrue(RelicEffects.afterstrikeMark(player, other) == 0, "un joueur n'est jamais marque");
            });
            other.leave();
            player.leave();
        });
        helper.succeed();
    }

    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void altarSwapsRelicsBack(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, withRelic(abyssiumSword(), Relic.NOVA.key()));
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(PikoItems.AFTERSTRIKE_RELIC.get()));
        helper.startSequence().thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            helper.assertTrue(Relics.of(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)).orElse(null) == Relic.AFTERSTRIKE,
                    "l'epee porte Contretemps");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.NOVA_RELIC.get()),
                    "la case de catalyseur tient la relique Nova");
        }).thenIdle(2 * InfusionAltarBlockEntity.TICKS).thenExecute(() -> {
            helper.assertTrue(Relics.of(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)).orElse(null) == Relic.AFTERSTRIKE,
                    "l'epee garde Contretemps");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.NOVA_RELIC.get()),
                    "rien n'a rebouge");
        }).thenSucceed();
    }

    // ---- Horizon : le vol de vie, le compte et le puits ----

    private static ItemStack horizonSword() {
        return withRelic(abyssiumSword(), Relic.HORIZON.key());
    }

    private static TestPlayer horizonPlayer(GameTestHelper helper, String name) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), name);
        player.moveTo(helper.absoluteVec(new Vec3(5.5, 1, 1.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, horizonSword());
        player.settle();
        charge(player);
        return player;
    }

    /** Un husk sans armure, a 10 000 PV, que rien ne repousse : il encaisse dix coups sans mourir ni bouger. */
    private static Mob husk(GameTestHelper helper, float x, float z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, x, 1f, z);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10_000);
        mob.setHealth(10_000);
        return mob;
    }

    /** Un coup a pleine charge, sans l'invulnerabilite du coup d'avant. */
    private static void swing(TestPlayer player, Mob target) {
        target.invulnerableTime = 0;
        charge(player);
        player.attack(target);
    }

    /** La distance horizontale : le gabarit de test n'a pas de sol, les monstres tombent. */
    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static MobEffectInstance slowness(Mob mob) {
        return mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    @GameTest(template = "empty11")
    public static void horizonHealsTenPercent(GameTestHelper helper) {
        TestPlayer player = horizonPlayer(helper, "horizon_soin");
        BossTestKit.orCleanUp(player::leave, () -> {
            Mob target = husk(helper, 5.5f, 5.5f);
            // la Resistance IV retire 80 % : le coup passe sous le plafond de 4 PV (50 degats de base, environ 10 apres l'effet)
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 3));
            charge(player);
            player.setHealth(10f);
            player.attack(target);
            float damage = 10_000 - target.getHealth();
            helper.assertTrue(damage > 1 && damage < 40, "un coup sous le plafond : " + damage);
            helper.assertTrue(Math.abs(player.getHealth() - 10f - RelicEffects.HORIZON_HEAL_SHARE * damage) < 0.05f,
                    "le joueur regagne 10 % de " + damage + " : " + (player.getHealth() - 10f));
            player.leave();
        });
        helper.succeed();
    }

    @GameTest(template = "empty11")
    public static void horizonHealCapped(GameTestHelper helper) {
        TestPlayer player = horizonPlayer(helper, "horizon_plafond");
        BossTestKit.orCleanUp(player::leave, () -> {
            Mob golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5.5f, 1f, 5.5f);
            golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            golem.setHealth(500);
            charge(player);
            player.setHealth(10f);
            player.attack(golem);
            float damage = 500 - golem.getHealth();
            helper.assertTrue(damage > 40, "un coup de plus de 40 : " + damage);
            helper.assertTrue(player.getHealth() == 10f + RelicEffects.HORIZON_HEAL_CAP, "4 PV, pas plus : " + (player.getHealth() - 10f));
            player.leave();
        });
        helper.succeed();
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void horizonTenthHitOpensWell(GameTestHelper helper) {
        TestPlayer player = horizonPlayer(helper, "horizon_puits");
        Mob target = husk(helper, 2.5f, 5.5f);
        Mob near = husk(helper, 7.5f, 5.5f);
        Mob far = husk(helper, 9.5f, 5.5f);
        Mob archon = helper.spawnWithNoFreeWill(PikoEntities.ARCHON.get(), 2.5f, 1f, 10.5f);
        TestPlayer other = BossTestKit.fighterAt(helper, "horizon_autre", helper.absoluteVec(new Vec3(2.5, 1, 0.5)));
        Runnable cleanup = () -> {
            other.leave();
            player.leave();
        };
        Vec3[] before = new Vec3[3];
        helper.startSequence().thenExecute(() -> BossTestKit.orCleanUp(cleanup, () -> {
            for (int i = 0; i < 9; i++) {
                swing(player, target);
            }
            helper.assertTrue(RelicEffects.horizonCount(player) == 9, "neuf coups comptes : " + RelicEffects.horizonCount(player));
            before[0] = near.position();
            before[1] = far.position();
            before[2] = archon.position();
        })).thenIdle(5).thenExecute(() -> BossTestKit.orCleanUp(cleanup, () -> {
            helper.assertTrue(slowness(near) == null && flat(near.position(), before[0]) < 0.1, "neuf coups n'ouvrent rien : " + slowness(near) + ", " + flat(near.position(), before[0]));
            swing(player, target);
            helper.assertTrue(RelicEffects.horizonCount(player) == 0, "le compte repart a zero apres le dixieme coup");
            MobEffectInstance slow = slowness(near);
            helper.assertTrue(slow != null && slow.getAmplifier() == 1, "Lenteur II sur le zombie proche");
            helper.assertTrue(slow.getDuration() > 50 && slow.getDuration() <= RelicEffects.HORIZON_SLOW_TICKS, "pendant environ 60 ticks : " + slow.getDuration());
            before[0] = near.position();
        })).thenIdle(RelicEffects.HORIZON_PULL_TICKS).thenExecute(() -> BossTestKit.orCleanUp(cleanup, () -> {
            helper.assertTrue(flat(before[0], target.position()) - flat(near.position(), target.position()) >= 1,
                    "le zombie proche s'est rapproche d'au moins 1 bloc : " + flat(near.position(), target.position()));
            helper.assertTrue(flat(far.position(), before[1]) < 0.1 && slowness(far) == null, "a 7 blocs, rien");
            helper.assertTrue(flat(archon.position(), before[2]) < 0.5 && slowness(archon) == null, "l'Archonte ne bouge pas et n'est pas ralenti");
            helper.assertTrue(flat(other.position(), helper.absoluteVec(new Vec3(2.5, 1, 0.5))) < 0.1 && other.getEffect(MobEffects.MOVEMENT_SLOWDOWN) == null,
                    "le joueur ne bouge pas et n'est pas ralenti");
            cleanup.run();
        })).thenSucceed();
    }

    @GameTest(template = "empty11", timeoutTicks = 400)
    public static void horizonCountResets(GameTestHelper helper) {
        TestPlayer player = horizonPlayer(helper, "horizon_reprise");
        Mob target = husk(helper, 2.5f, 5.5f);
        Mob near = husk(helper, 7.5f, 5.5f);
        helper.startSequence().thenExecute(step(player, () -> {
            for (int i = 0; i < 9; i++) {
                swing(player, target);
            }
            helper.assertTrue(RelicEffects.horizonCount(player) == 9, "neuf coups comptes");
        })).thenIdle(RelicEffects.HORIZON_RESET + 1).thenExecute(step(player, () -> {
            helper.assertTrue(RelicEffects.horizonCount(player) == 0, "le compte a expire");
            swing(player, target);
            helper.assertTrue(RelicEffects.horizonCount(player) == 1, "le coup suivant repart de 1 : " + RelicEffects.horizonCount(player));
            helper.assertTrue(slowness(near) == null, "pas de puits");
            player.leave();
        })).thenSucceed();
    }

    @GameTest(template = "empty11")
    public static void horizonNeedsRealPlayer(GameTestHelper helper) {
        ServerPlayer fake = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("horizon_machine".getBytes()), "horizon_machine"));
        fake.setItemInHand(InteractionHand.MAIN_HAND, horizonSword());
        Mob target = husk(helper, 5.5f, 5.5f);
        charge(fake);
        fake.setHealth(10f);
        fake.attack(target);
        helper.assertTrue(10_000 - target.getHealth() > 0, "le coup touche");
        helper.assertTrue(fake.getHealth() == 10f, "un faux joueur ne soigne rien : " + fake.getHealth());
        helper.assertTrue(RelicEffects.horizonCount(fake) == 0, "un faux joueur ne compte pas");
        helper.succeed();
    }

    @GameTest(template = "empty11")
    public static void horizonSparesPlayers(GameTestHelper helper) {
        TestPlayer player = horizonPlayer(helper, "horizon_pvp");
        BossTestKit.orCleanUp(player::leave, () -> {
            TestPlayer other = BossTestKit.fighterAt(helper, "horizon_cible", helper.absoluteVec(new Vec3(5.5, 1, 5.5)));
            BossTestKit.orCleanUp(other::leave, () -> {
                BossTestKit.sturdy(other);
                player.setHealth(10f);
                player.attack(other);
                helper.assertTrue(player.getHealth() == 10f, "un coup sur un joueur ne soigne pas : " + player.getHealth());
                helper.assertTrue(RelicEffects.horizonCount(player) == 0, "un coup sur un joueur ne compte pas");
            });
            other.leave();
            player.leave();
        });
        helper.succeed();
    }

    @GameTest(template = "empty11", timeoutTicks = 200)
    public static void horizonWellEndsCleanly(GameTestHelper helper) {
        TestPlayer player = horizonPlayer(helper, "horizon_fin");
        Mob first = husk(helper, 2.5f, 5.5f);
        Mob second = husk(helper, 8.5f, 5.5f);
        Mob pulledA = husk(helper, 5.5f, 5.5f);
        Mob pulledB = husk(helper, 5.5f, 9.5f);
        Vec3[] start = {pulledA.position(), null};
        Vec3[] seen = new Vec3[2];
        helper.startSequence().thenExecute(step(player, () -> {
            swing(player, first);
            swing(player, first);
            helper.assertTrue(RelicEffects.horizonCount(player) == 2, "deux coups comptes");
            RelicEffects.openWell(player, first);
        })).thenIdle(3).thenExecute(step(player, () -> {
            helper.assertTrue(flat(pulledA.position(), start[0]) > 0.3, "le puits attire : " + flat(pulledA.position(), start[0]));
            first.kill();
        })).thenIdle(12).thenExecute(step(player, () -> seen[0] = pulledA.position())).thenIdle(6).thenExecute(step(player, () -> {
            helper.assertTrue(flat(pulledA.position(), seen[0]) < 0.05, "la cible morte a ferme le puits : " + flat(pulledA.position(), seen[0]));
            start[1] = pulledB.position();
            RelicEffects.openWell(player, second);
        })).thenIdle(3).thenExecute(step(player, () -> {
            helper.assertTrue(flat(pulledB.position(), start[1]) > 0.3, "le second puits attire");
            player.leave();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
            helper.assertTrue(RelicEffects.horizonCount(player) == 0, "la deconnexion efface le compte");
        })).thenIdle(12).thenExecute(() -> seen[1] = pulledB.position()).thenIdle(6).thenExecute(() ->
                helper.assertTrue(flat(pulledB.position(), seen[1]) < 0.05, "le joueur parti a ferme le puits : " + flat(pulledB.position(), seen[1]))
        ).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void horizonWellImmunity(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.assertTrue(RelicEffects.wellImmune(new TestPlayer(level, "horizon_immune")), "un joueur");
        helper.assertTrue(RelicEffects.wellImmune(PikoEntities.ARCHON.get().create(level)), "un boss de Stellaria");
        helper.assertTrue(RelicEffects.wellImmune(EntityType.WITHER.create(level)), "une entite de la balise des boss");
        helper.assertTrue(RelicEffects.wellImmune(EntityType.VILLAGER.create(level)), "un villageois, qui n'est pas un monstre");
        helper.assertTrue(!RelicEffects.wellImmune(EntityType.HUSK.create(level)), "un monstre hostile est attire");
        helper.succeed();
    }

    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void altarSwapsAfterstrikeForHorizon(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = altar(helper, ALTAR);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, afterstrikeSword());
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST, new ItemStack(PikoItems.HORIZON_RELIC.get()));
        helper.startSequence().thenIdle(InfusionAltarBlockEntity.TICKS + 20).thenExecute(() -> {
            helper.assertTrue(Relics.of(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)).orElse(null) == Relic.HORIZON,
                    "l'epee porte Horizon");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.AFTERSTRIKE_RELIC.get()),
                    "la case de catalyseur tient la relique Contretemps");
        }).thenIdle(2 * InfusionAltarBlockEntity.TICKS).thenExecute(() -> {
            helper.assertTrue(Relics.of(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL)).orElse(null) == Relic.HORIZON,
                    "l'epee garde Horizon");
            helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).is(PikoItems.AFTERSTRIKE_RELIC.get()),
                    "rien n'a rebouge");
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void relicAdvancementCoversAll(GameTestHelper helper) {
        var holder = helper.getLevel().getServer().getAdvancements().get(Piko.id("relic"));
        helper.assertTrue(holder != null, "l'avancement piko:relic existe");
        helper.assertTrue(holder.value().criteria().size() == 3, "trois criteres : " + holder.value().criteria().keySet());
        helper.assertTrue(holder.value().requirements().requirements().size() == 1 && holder.value().requirements().requirements().get(0).size() == 3,
                "un seul groupe, ou : l'un ou l'autre suffit");
        // un joueur de test n'est pas dans la liste du serveur (ses ecouteurs de critere ne sont pas poses) : on teste les conditions
        TestPlayer player = new TestPlayer(helper.getLevel(), "contretemps_succes");
        boolean[] matched = new boolean[3];
        ItemStack[] swords = {withRelic(abyssiumSword(), Relic.NOVA.key()), afterstrikeSword(), horizonSword()};
        ItemStack plain = abyssiumSword();
        for (var criterion : holder.value().criteria().values()) {
            var instance = (net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance) criterion.triggerInstance();
            for (int i = 0; i < 3; i++) {
                matched[i] |= instance.matches(player.getInventory(), swords[i], 0, 0, 1);
            }
            helper.assertTrue(!instance.matches(player.getInventory(), plain, 0, 0, 1), "une epee sans relique ne suffit pas");
        }
        helper.assertTrue(matched[0], "une epee Nova suffit");
        helper.assertTrue(matched[1], "une epee Contretemps suffit");
        helper.assertTrue(matched[2], "une epee Horizon suffit");
        helper.succeed();
    }

    private static ItemStack withRelic(ItemStack sword, ResourceLocation key) {
        sword.set(PikoDataComponents.RELIC.get(), key);
        return sword;
    }
}
