package fr.piko.test;

import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.menu.GuiValue;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.AstrolabeItem;
import fr.piko.stellaria.PikoAstrolabeTarget;
import fr.piko.stellaria.StellarPortalControllerBlockEntity;
import fr.piko.stellaria.StellarPortalShape;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.StellariaEvents;
import fr.piko.stellaria.StellariaStructures;
import fr.piko.stellaria.TeleporterBlockEntity;
import fr.piko.stellaria.entity.Meteorite;
import fr.piko.stellaria.entity.StellarGuardian;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Portail stellaire, Stellaria (iles, gravite, vide), teleporteurs et creatures. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellariaGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(3, 1, 3);

    /** Anneau de 5 x 5 le long de l'axe X, controleur face au nord au milieu du bas. */
    private static StellarPortalControllerBlockEntity ring(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, PikoBlocks.STELLAR_PORTAL_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        for (BlockPos pos : StellarPortalShape.frame(helper.absolutePos(CONTROLLER), Direction.Axis.X)) {
            helper.getLevel().setBlockAndUpdate(pos, PikoBlocks.STELLAR_PORTAL_FRAME.get().defaultBlockState());
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    /** Cadre complet et 1 MFE : l'ouverture se remplit de portail et le cout est preleve. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void portalOpensWithEnergy(GameTestHelper helper) {
        StellarPortalControllerBlockEntity controller = ring(helper);
        controller.getEnergy().setStored(StellarPortalControllerBlockEntity.CAPACITY);
        helper.succeedWhen(() -> {
            helper.assertTrue(controller.isOpen(), "le portail s'ouvre");
            helper.assertBlockPresent(PikoBlocks.STELLAR_PORTAL.get(), CONTROLLER.above(2));
            helper.assertBlockPresent(PikoBlocks.STELLAR_PORTAL.get(), CONTROLLER.above(3).east());
            helper.assertTrue(controller.getEnergy().getEnergyStored()
                    <= StellarPortalControllerBlockEntity.CAPACITY - StellarPortalControllerBlockEntity.OPEN_COST, "ouverture payee");
        });
    }

    /**
     * Sans le million de FE, le portail reste ferme et l'ecran le dit. Le controleur ne regarde son cadre qu'une fois sur vingt ticks, a un
     * tick qui depend de sa position : le test attend que l'ecran dise « il faut de l'energie » (attente bornee par le delai du test), puis
     * verifie que le portail est reste ferme. Un delai fixe se trompait quand le premier passage tombait tard.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void portalNeedsEnergy(GameTestHelper helper) {
        StellarPortalControllerBlockEntity controller = ring(helper);
        controller.getEnergy().setStored(500_000);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(controller.guiValue(GuiValue.STATUS) == StellarPortalControllerBlockEntity.STATUS_ENERGY,
                "etat : il faut de l'energie (etat " + controller.guiValue(GuiValue.STATUS) + ")")).thenExecute(() -> {
                    helper.assertFalse(controller.isOpen(), "pas assez d'energie : ferme");
                    helper.assertBlockNotPresent(PikoBlocks.STELLAR_PORTAL.get(), CONTROLLER.above(2));
                }).thenSucceed();
    }

    /** Un cadre casse : la surface du portail disparait et le controleur se referme. */
    @GameTest(template = "empty7", timeoutTicks = 160)
    public static void portalClosesWhenFrameBreaks(GameTestHelper helper) {
        StellarPortalControllerBlockEntity controller = ring(helper);
        controller.getEnergy().setStored(StellarPortalControllerBlockEntity.CAPACITY);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(controller.isOpen(), "ouvert"))
                .thenExecute(() -> helper.setBlock(CONTROLLER.offset(-2, 2, 0), Blocks.AIR))
                .thenWaitUntil(() -> {
                    helper.assertFalse(controller.isOpen(), "referme");
                    helper.assertBlockNotPresent(PikoBlocks.STELLAR_PORTAL.get(), CONTROLLER.above(2));
                })
                .thenSucceed();
    }

    /**
     * Premier passage : une plateforme d'arrivee avec son portail apparait au-dessus des memes coordonnees (Y 100),
     * les deux controleurs sont relies et le retour ramene devant le portail de depart. Le serveur de test n'a pas
     * Stellaria : la destination est ici le monde de test lui-meme.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void crossingBuildsArrivalPlatform(GameTestHelper helper) {
        StellarPortalControllerBlockEntity controller = ring(helper);
        controller.getEnergy().setStored(StellarPortalControllerBlockEntity.CAPACITY);
        BlockPos home = helper.absolutePos(CONTROLLER);
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(controller.isOpen(), "ouvert"))
                .thenExecute(() -> {
                    ServerPlayer player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                    int before = controller.getEnergy().getEnergyStored();
                    DimensionTransition there = controller.travel(level, level, player);
                    helper.assertTrue(there != null, "une destination");
                    BlockPos arrival = controller.link().pos();
                    helper.assertTrue(arrival.getX() == home.getX() && arrival.getZ() == home.getZ() && arrival.getY() >= Stellaria.ARRIVAL_Y,
                            "arrivee au-dessus des memes coordonnees : " + arrival);
                    helper.assertTrue(level.getBlockEntity(arrival) instanceof StellarPortalControllerBlockEntity,
                            "controleur d'arrivee construit en " + arrival);
                    StellarPortalControllerBlockEntity other = (StellarPortalControllerBlockEntity) level.getBlockEntity(arrival);
                    helper.assertTrue(other.isOpen(), "le portail d'arrivee est ouvert");
                    helper.assertTrue(level.getBlockState(BlockPos.containing(there.pos()).below()).isSolid(), "on arrive sur la plateforme");
                    helper.assertTrue(home.equals(other.link().pos()), "liens dans les deux sens");
                    helper.assertTrue(controller.getEnergy().getEnergyStored() == before - StellarPortalControllerBlockEntity.CROSS_COST,
                            "le passage coute 25 kFE");
                    helper.assertTrue(player.getPersistentData().contains(StellarPortalControllerBlockEntity.ARRIVAL_TAG), "point d'arrivee retenu");
                    other.getEnergy().setStored(StellarPortalControllerBlockEntity.CAPACITY);
                    DimensionTransition back = other.travel(level, level, player);
                    helper.assertTrue(back != null && BlockPos.containing(back.pos()).equals(home.above().north(2)),
                            "retour devant le portail de depart");
                    // Ne laisse rien au-dessus des autres tests
                    for (BlockPos pos : BlockPos.betweenClosed(arrival.offset(-4, -3, -4), arrival.offset(4, 6, 4))) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                })
                .thenSucceed();
    }

    /** Le relief de Stellaria (routeur « iles flottantes ») : de la matiere, mais surtout du vide entre les iles. */
    @GameTest(template = "empty")
    public static void stellariaNoiseMakesIslands(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.registryOrThrow(net.minecraft.core.registries.Registries.NOISE_SETTINGS).get(Stellaria.NOISE);
        helper.assertTrue(settings != null, "reglages de bruit de Stellaria charges");
        helper.assertTrue(registries.registryOrThrow(net.minecraft.core.registries.Registries.DIMENSION_TYPE).containsKey(Stellaria.TYPE),
                "type de dimension charge");
        helper.assertTrue(settings.defaultBlock().is(PikoBlocks.ASTRAL_STONE.get()), "pierre astrale par defaut");
        var random = net.minecraft.world.level.levelgen.RandomState.create(settings,
                registries.lookupOrThrow(net.minecraft.core.registries.Registries.NOISE), 12345L);
        var density = random.router().finalDensity();
        int solid = 0, total = 0;
        for (int x = -256; x < 256; x += 8) {
            for (int z = -256; z < 256; z += 8) {
                for (int y = 0; y < 256; y += 4) {
                    total++;
                    if (density.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z)) > 0) {
                        solid++;
                    }
                }
            }
        }
        double ratio = solid / (double) total;
        helper.assertTrue(ratio > 0.01 && ratio < 0.4, "part de matiere : " + ratio);
        helper.succeed();
    }

    /** Gravite presque divisee par deux, et rendue en quittant Stellaria. */
    @GameTest(template = "empty")
    public static void lowGravityInStellaria(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        helper.assertFalse(StellariaEvents.hasLowGravity(pig), "gravite normale hors de Stellaria");
        StellariaEvents.applyGravity(pig, true);
        helper.assertTrue(Math.abs(pig.getAttributeValue(Attributes.GRAVITY) - 0.08 * (1 + StellariaEvents.GRAVITY_FACTOR)) < 1e-6,
                "gravite : " + pig.getAttributeValue(Attributes.GRAVITY));
        StellariaEvents.applyGravity(pig, false);
        helper.assertTrue(Math.abs(pig.getAttributeValue(Attributes.GRAVITY) - 0.08) < 1e-6, "gravite rendue");
        helper.succeed();
    }

    /** Tomber dans le vide : retour au point d'arrivee, sur un sol (pose s'il manque), en chute ralentie. */
    @GameTest(template = "empty")
    public static void starsCatchFallingPlayer(GameTestHelper helper) {
        ServerPlayer player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos arrival = helper.absolutePos(new BlockPos(1, 2, 1));
        player.getPersistentData().putLong(StellarPortalControllerBlockEntity.ARRIVAL_TAG, arrival.asLong());
        helper.assertTrue(StellariaEvents.rescuePoint(player).equals(arrival), "point de retour : l'arrivee");
        StellariaEvents.rescue(player);
        helper.assertBlockPresent(PikoBlocks.ASTRAL_BRICKS.get(), new BlockPos(1, 1, 1));
        helper.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "chute ralentie");
        helper.succeed();
    }

    private static InteractionResult useCard(GameTestHelper helper, Player player, BlockPos relative) {
        BlockPos pos = helper.absolutePos(relative);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    /** La carte relie deux teleporteurs dans les deux sens ; elle refuse une autre dimension sans navigation. */
    @GameTest(template = "empty5")
    public static void teleportCardLinksBothWays(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 3);
        helper.setBlock(a, PikoBlocks.TELEPORTER.get());
        helper.setBlock(b, PikoBlocks.TELEPORTER.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack card = new ItemStack(PikoItems.TELEPORT_CARD.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        useCard(helper, player, a);
        helper.assertTrue(card.has(PikoDataComponents.TELEPORT_LINK.get()), "premier teleporteur enregistre");
        useCard(helper, player, b);
        TeleporterBlockEntity ta = helper.getBlockEntity(a), tb = helper.getBlockEntity(b);
        helper.assertTrue(ta.link() != null && ta.link().pos().equals(helper.absolutePos(b)), "A -> B");
        helper.assertTrue(tb.link() != null && tb.link().pos().equals(helper.absolutePos(a)), "B -> A");
        helper.assertFalse(card.has(PikoDataComponents.TELEPORT_LINK.get()), "carte videe");
        card.set(PikoDataComponents.TELEPORT_LINK.get(), GlobalPos.of(Stellaria.LEVEL, BlockPos.ZERO));
        helper.assertTrue(useCard(helper, player, a) == InteractionResult.FAIL, "autre dimension : il faut la carte de navigation");
        helper.succeed();
    }

    /** Debout 1,5 s sur un teleporteur relie (ici un cochon) : arrivee sur l'autre, cout preleve, pas de rebond. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void teleporterMovesPlayer(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(5, 1, 5);
        helper.setBlock(a, PikoBlocks.TELEPORTER.get());
        helper.setBlock(b, PikoBlocks.TELEPORTER.get());
        TeleporterBlockEntity ta = helper.getBlockEntity(a), tb = helper.getBlockEntity(b);
        ServerLevel level = helper.getLevel();
        ta.link(GlobalPos.of(level.dimension(), helper.absolutePos(b)));
        tb.link(GlobalPos.of(level.dimension(), helper.absolutePos(a)));
        ta.getEnergy().setStored(TeleporterBlockEntity.CAPACITY);
        tb.getEnergy().setStored(TeleporterBlockEntity.CAPACITY);
        int cost = ta.cost();
        helper.assertTrue(cost == TeleporterBlockEntity.BASE_COST + TeleporterBlockEntity.COST_PER_BLOCK * 6, "cout : " + cost);
        Pig pig = helper.spawn(EntityType.PIG, a.above());
        pig.setNoAi(true);
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.blockPosition().equals(helper.absolutePos(b).above()), "arrive sur B : " + pig.blockPosition());
            helper.assertTrue(ta.getEnergy().getEnergyStored() == TeleporterBlockEntity.CAPACITY - cost, "cout preleve sur A");
            helper.assertTrue(tb.getEnergy().getEnergyStored() == TeleporterBlockEntity.CAPACITY, "B n'a pas renvoye le joueur");
        });
    }

    /** L'autel ne repond pas hors de Stellaria : le cristal reste dans la main, pas de Gardien. */
    @GameTest(template = "empty")
    public static void altarOnlyWorksInStellaria(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.STELLAR_ALTAR.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack crystal = new ItemStack(PikoItems.SUMMONING_CRYSTAL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, crystal);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemInteractionResult result = helper.getLevel().getBlockState(pos).useItemOn(crystal, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(result == ItemInteractionResult.FAIL, "refuse hors de Stellaria");
        helper.assertTrue(crystal.getCount() == 1, "cristal garde");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(StellarGuardian.class, new AABB(pos).inflate(16)).isEmpty(), "pas de Gardien");
        helper.succeed();
    }

    /** Sous la moitie de sa vie, le Gardien s'enrage. */
    @GameTest(template = "empty7", timeoutTicks = 60)
    public static void guardianEnragesAtHalfHealth(GameTestHelper helper) {
        StellarGuardian guardian = helper.spawn(PikoEntities.STELLAR_GUARDIAN.get(), new BlockPos(3, 3, 3));
        helper.assertFalse(guardian.isEnraged(), "calme au depart");
        guardian.setHealth(guardian.getMaxHealth() * 0.45f);
        helper.succeedWhen(() -> helper.assertTrue(guardian.isEnraged(), "enrage"));
    }

    /** 500 PV, comme le Warden : 300 degats (toute la vie du Wither) ne suffisent pas a l'abattre. */
    @GameTest(template = "empty7")
    public static void guardianSurvivesWitherWorthOfDamage(GameTestHelper helper) {
        StellarGuardian guardian = helper.spawn(PikoEntities.STELLAR_GUARDIAN.get(), new BlockPos(3, 3, 3));
        guardian.hurt(helper.getLevel().damageSources().magic(), 300);
        helper.assertTrue(guardian.isAlive() && guardian.getHealth() == 200, "il reste 200 PV au Gardien (" + guardian.getHealth() + ")");
        helper.succeed();
    }

    /** Une meteorite moyenne se divise en petites meteorites. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void meteoriteSplits(GameTestHelper helper) {
        Meteorite meteorite = helper.spawn(PikoEntities.METEORITE.get(), new BlockPos(2, 2, 2));
        meteorite.setSize(2, true);
        meteorite.kill();
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12);
        helper.succeedWhen(() -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(Meteorite.class, area,
                m -> m.isAlive() && m.isTiny()).size() >= 2, "au moins 2 petites meteorites"));
    }

    /** Accroupi, chaque clic droit passe a la cible suivante (sanctuaire, Abime, puis la suivante du registre), le composant suit, sans delai de recharge. */
    @GameTest(template = "empty")
    public static void astrolabeCyclesTargets(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "astrolabe_cible");
        player.setShiftKeyDown(true);
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, astrolabe);
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.SANCTUARY.key()), "il vise d'abord le sanctuaire");
        helper.assertTrue(astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "le clic accroupi est pris");
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.ABYSS.key()), "premier clic : l'Abime");
        helper.assertTrue(PikoAstrolabeTarget.ABYSS.key().equals(astrolabe.get(PikoDataComponents.ASTROLABE_TARGET.get())), "le composant suit");
        helper.assertFalse(player.getCooldowns().isOnCooldown(astrolabe.getItem()), "pas de delai de recharge");
        astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        ResourceLocation third = fr.piko.api.PikoRegistries.ASTROLABE_TARGETS.holders().skip(2).findFirst()
                .map(h -> h.key().location()).orElse(PikoAstrolabeTarget.SANCTUARY.key());
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(third), "second clic : la cible suivante du registre (le sanctuaire sans addon)");
        helper.assertFalse(player.getCooldowns().isOnCooldown(astrolabe.getItem()), "toujours pas de delai de recharge");
        helper.succeed();
    }

    /** Sans composant, l'astrolabe vise le sanctuaire ; un nom que le mod ne connait plus est garde (l'objet ne se perd pas). */
    @GameTest(template = "empty")
    public static void astrolabeWithoutComponentAimsAtSanctuary(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack plain = new ItemStack(PikoItems.ASTROLABE.get());
        helper.assertTrue(AstrolabeItem.target(plain).equals(PikoAstrolabeTarget.SANCTUARY.key()), "sans composant : le sanctuaire");
        CompoundTag unknown = (CompoundTag) plain.save(registries);
        CompoundTag components = new CompoundTag();
        components.put("piko:astrolabe_target", StringTag.valueOf("cible_disparue"));
        unknown.put("components", components);
        var parsed = ItemStack.parse(registries, unknown);
        helper.assertTrue(parsed.isPresent(), "un nom inconnu ne fait pas perdre l'objet");
        helper.assertTrue(AstrolabeItem.target(parsed.get()).equals(Piko.id("cible_disparue")), "nom inconnu : garde tel quel");
        helper.succeed();
    }

    /** Chaque cible est cherchee aussi loin : le rayon (en cases de placement) fois l'ecart des cases donne la meme portee, a une case pres. */
    @GameTest(template = "empty")
    public static void astrolabeReachesAsFarForEveryTarget(GameTestHelper helper) {
        var sets = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        int abyssSpacing = spacing(sets.getOrThrow(StellariaStructures.ABYSS_SET).placement());
        int sanctuary = PikoAstrolabeTarget.SANCTUARY.searchRadius() * spacing(sets.getOrThrow(StellariaStructures.SANCTUARY_SET).placement());
        int abyss = PikoAstrolabeTarget.ABYSS.searchRadius() * abyssSpacing;
        helper.assertTrue(Math.abs(sanctuary - abyss) < abyssSpacing, "meme portee : " + sanctuary + " troncons pour le sanctuaire, " + abyss + " pour l'Abime");
        helper.succeed();
    }

    private static int spacing(StructurePlacement placement) {
        return ((RandomSpreadStructurePlacement) placement).spacing();
    }

    /** La cible choisie est gardee par la sauvegarde et envoyee au client. */
    @GameTest(template = "empty")
    public static void astrolabeTargetIsSavedAndSynced(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        astrolabe.set(PikoDataComponents.ASTROLABE_TARGET.get(), PikoAstrolabeTarget.ABYSS.key());
        var saved = ItemStack.parse(registries, astrolabe.save(registries));
        helper.assertTrue(saved.isPresent() && AstrolabeItem.target(saved.get()).equals(PikoAstrolabeTarget.ABYSS.key()), "la sauvegarde garde l'Abime");
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        ItemStack.STREAM_CODEC.encode(buffer, astrolabe);
        helper.assertTrue(AstrolabeItem.target(ItemStack.STREAM_CODEC.decode(buffer)).equals(PikoAstrolabeTarget.ABYSS.key()), "le reseau garde l'Abime");
        helper.succeed();
    }
}
