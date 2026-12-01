package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.stellaria.boss.archon.Archon;
import fr.piko.stellaria.boss.archon.PrayerOrb;
import fr.piko.stellaria.boss.leviathan.AbyssCrystal;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import fr.piko.stellaria.entity.Meteorite;
import fr.piko.stellaria.entity.StarBolt;
import fr.piko.stellaria.entity.StarJellyfish;
import fr.piko.stellaria.entity.StellarGuardian;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Creatures de Stellaria. */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Piko.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<StarJellyfish>> STAR_JELLYFISH = ENTITIES.register("star_jellyfish",
            () -> EntityType.Builder.of(StarJellyfish::new, MobCategory.AMBIENT).sized(0.8f, 1.1f).clientTrackingRange(8)
                    .build(Piko.id("star_jellyfish").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Meteorite>> METEORITE = ENTITIES.register("meteorite",
            () -> EntityType.Builder.of(Meteorite::new, MobCategory.MONSTER).sized(0.52f, 0.52f).eyeHeight(0.325f)
                    .spawnDimensionsScale(4).clientTrackingRange(10).build(Piko.id("meteorite").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<StellarGuardian>> STELLAR_GUARDIAN = ENTITIES.register("stellar_guardian",
            () -> EntityType.Builder.of(StellarGuardian::new, MobCategory.MONSTER).sized(1.8f, 2.4f).fireImmune().clientTrackingRange(10)
                    .build(Piko.id("stellar_guardian").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<Archon>> ARCHON = ENTITIES.register("archon",
            () -> EntityType.Builder.of(Archon::new, MobCategory.MONSTER).sized(1.2f, 2.6f).fireImmune().clientTrackingRange(10)
                    .build(Piko.id("archon").toString()));
    /** Le Leviathan du neant, 2 x 2 pour sa tete : ses anneaux sont des parties, plus petites, qui ne comptent pas ici. */
    public static final DeferredHolder<EntityType<?>, EntityType<VoidLeviathan>> VOID_LEVIATHAN = ENTITIES.register("void_leviathan",
            () -> EntityType.Builder.of(VoidLeviathan::new, MobCategory.MONSTER).sized(2f, 2f).clientTrackingRange(10)
                    .build(Piko.id("void_leviathan").toString()));
    /** L'Etoile mourante, 4,5 x 4,5 : une boule de feu qui flotte au-dessus de la Couronne celeste. */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.star.DyingStar>> DYING_STAR = ENTITIES.register("dying_star",
            () -> EntityType.Builder.of(fr.piko.stellaria.boss.star.DyingStar::new, MobCategory.MONSTER).sized(4.5f, 4.5f).fireImmune()
                    .clientTrackingRange(10).build(Piko.id("dying_star").toString()));
    /** La naine blanche de l'Etoile : une petite etoile de 0,9 bloc, qui ne craint pas le feu. */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.star.WhiteDwarf>> WHITE_DWARF = ENTITIES.register("white_dwarf",
            () -> EntityType.Builder.of(fr.piko.stellaria.boss.star.WhiteDwarf::new, MobCategory.MONSTER).sized(0.9f, 0.9f).fireImmune()
                    .clientTrackingRange(10).build(Piko.id("white_dwarf").toString()));
    /**
     * Le Chronarque, 2,6 x 2,2 : l'horloger du Cadran des astres, une araignee horlogere (la boite couvre son boitier, ses pattes en
     * sortent ; ses yeux sont a la hauteur de ses rubis), qui ne craint pas le feu.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.chronarch.Chronarch>> CHRONARCH = ENTITIES.register(
            "chronarch", () -> EntityType.Builder.of(fr.piko.stellaria.boss.chronarch.Chronarch::new, MobCategory.MONSTER).sized(2.6f, 2.2f)
                    .eyeHeight(0.65f).fireImmune().clientTrackingRange(10).build(Piko.id("chronarch").toString()));
    /**
     * Une aiguille du Chronarque, 0,5 x 0,5 : un repere au centre du Cadran que le client fait tourner d'apres l'angle envoye. Elle ne
     * bouge pas, n'est jamais sauvee, et n'a pas de table de butin (MISC).
     */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.chronarch.DialHand>> DIAL_HAND = ENTITIES.register(
            "dial_hand", () -> EntityType.Builder.<fr.piko.stellaria.boss.chronarch.DialHand>of(fr.piko.stellaria.boss.chronarch.DialHand::new,
                    MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(10).updateInterval(1).build(Piko.id("dial_hand").toString()));
    /**
     * Un sablier du rembobinage, 1 x 2 : pose sur un socle du Cadran pendant la canalisation du Chronarque, on le brise en trois coups. Il ne
     * bouge pas, n'est jamais sauve, et n'a pas de table de butin (MISC).
     */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.chronarch.Hourglass>> HOURGLASS = ENTITIES.register(
            "hourglass", () -> EntityType.Builder.<fr.piko.stellaria.boss.chronarch.Hourglass>of(fr.piko.stellaria.boss.chronarch.Hourglass::new,
                    MobCategory.MISC).sized(1.0f, 2.0f).clientTrackingRange(10).build(Piko.id("hourglass").toString()));
    /**
     * Un echo du Chronarque, 0,6 x 1,8 comme un joueur : la copie fantome d'un joueur qui rejoue son trajet. Sans IA, il n'est jamais sauve et
     * n'a pas de table de butin (MISC), mais c'est une creature : ses attributs sont enregistres plus bas. Sa position part a chaque tick : il
     * rejoue un trajet point par point.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.chronarch.ChronoEcho>> ECHO = ENTITIES.register(
            "echo", () -> EntityType.Builder.<fr.piko.stellaria.boss.chronarch.ChronoEcho>of(fr.piko.stellaria.boss.chronarch.ChronoEcho::new,
                    MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).updateInterval(1).build(Piko.id("echo").toString()));
    /**
     * Le Devoreur d'etoiles, 6 x 6 : le trou noir du Puits, qui flotte au-dessus de l'horizon (ses yeux au milieu de sa boite) et ne craint
     * pas le feu.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.devourer.StarDevourer>> STAR_DEVOURER = ENTITIES.register(
            "star_devourer", () -> EntityType.Builder.of(fr.piko.stellaria.boss.devourer.StarDevourer::new, MobCategory.MONSTER).sized(6f, 6f)
                    .eyeHeight(3f).fireImmune().clientTrackingRange(10).build(Piko.id("star_devourer").toString()));
    /**
     * Un mangeur du vide, 0,75 x 0,75 : une aide du Devoreur en derniere phase, qui vole vers un joueur et s'accroche a son dos. Il n'est
     * jamais sauve ; sa table de butin est vide. Accroche, il est repose a chaque tick au dos de sa proie : sa position part a chaque tick,
     * comme celle de l'aiguille et de l'echo (sinon il saccade derriere un joueur qui bouge).
     */
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.boss.devourer.VoidEater>> VOID_EATER = ENTITIES.register(
            "void_eater", () -> EntityType.Builder.of(fr.piko.stellaria.boss.devourer.VoidEater::new, MobCategory.MONSTER).sized(0.75f, 0.75f)
                    .clientTrackingRange(10).updateInterval(1).build(Piko.id("void_eater").toString()));
    /**
     * Le cristal de l'abime du Leviathan, 2 x 2 comme celui de l'End : il ne bouge pas (pas de mise a jour de sa position), a un rayon
     * qui rejoint le Leviathan, et ne craint pas le feu.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssCrystal>> ABYSS_CRYSTAL = ENTITIES.register("abyss_crystal",
            () -> EntityType.Builder.<AbyssCrystal>of(AbyssCrystal::new, MobCategory.MISC).sized(2f, 2f).fireImmune().clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE).build(Piko.id("abyss_crystal").toString()));
    /** L'orbe de priere de l'Archonte : elle suit sa cible, met a jour sa course souvent (toutes les 2 ticks). */
    public static final DeferredHolder<EntityType<?>, EntityType<PrayerOrb>> PRAYER_ORB = ENTITIES.register("prayer_orb",
            () -> EntityType.Builder.<PrayerOrb>of(PrayerOrb::new, MobCategory.MISC).sized(0.6f, 0.6f).clientTrackingRange(4).updateInterval(2)
                    .build(Piko.id("prayer_orb").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<StarBolt>> STAR_BOLT = ENTITIES.register("star_bolt",
            () -> EntityType.Builder.<StarBolt>of(StarBolt::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(4).updateInterval(10)
                    .build(Piko.id("star_bolt").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.entity.StellarSentinel>> SENTINEL = ENTITIES.register(
            "stellar_sentinel", () -> EntityType.Builder.of(fr.piko.stellaria.entity.StellarSentinel::new, MobCategory.MONSTER).sized(0.8f, 1.2f)
                    .clientTrackingRange(8).build(Piko.id("stellar_sentinel").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.entity.SkyWhale>> SKY_WHALE = ENTITIES.register("sky_whale",
            () -> EntityType.Builder.of(fr.piko.stellaria.entity.SkyWhale::new, MobCategory.AMBIENT).sized(4f, 3f).clientTrackingRange(16)
                    .build(Piko.id("sky_whale").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.entity.MoonRabbit>> MOON_RABBIT = ENTITIES.register("moon_rabbit",
            () -> EntityType.Builder.of(fr.piko.stellaria.entity.MoonRabbit::new, MobCategory.CREATURE).sized(0.4f, 0.5f).clientTrackingRange(8)
                    .build(Piko.id("moon_rabbit").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.stellaria.entity.StellarMerchant>> STELLAR_MERCHANT = ENTITIES.register(
            "stellar_merchant", () -> EntityType.Builder.of(fr.piko.stellaria.entity.StellarMerchant::new, MobCategory.CREATURE).sized(0.6f, 1.95f)
                    .eyeHeight(1.62f).clientTrackingRange(10).build(Piko.id("stellar_merchant").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<fr.piko.pikocat.PikoCat>> PIKOCAT = ENTITIES.register("pikocat",
            () -> EntityType.Builder.of(fr.piko.pikocat.PikoCat::new, MobCategory.CREATURE).sized(0.5f, 0.6f).clientTrackingRange(10)
                    .build(Piko.id("pikocat").toString()));

    private PikoEntities() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(STAR_JELLYFISH.get(), StarJellyfish.createAttributes().build());
        event.put(METEORITE.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes().build());
        event.put(STELLAR_GUARDIAN.get(), StellarGuardian.createAttributes().build());
        event.put(ARCHON.get(), Archon.createAttributes().build());
        event.put(VOID_LEVIATHAN.get(), VoidLeviathan.createAttributes().build());
        event.put(DYING_STAR.get(), fr.piko.stellaria.boss.star.DyingStar.createAttributes().build());
        event.put(WHITE_DWARF.get(), fr.piko.stellaria.boss.star.WhiteDwarf.createAttributes().build());
        event.put(CHRONARCH.get(), fr.piko.stellaria.boss.chronarch.Chronarch.createAttributes().build());
        event.put(STAR_DEVOURER.get(), fr.piko.stellaria.boss.devourer.StarDevourer.createAttributes().build());
        event.put(VOID_EATER.get(), fr.piko.stellaria.boss.devourer.VoidEater.createAttributes().build());
        event.put(ECHO.get(), Mob.createMobAttributes().build());
        event.put(SENTINEL.get(), fr.piko.stellaria.entity.StellarSentinel.createAttributes().build());
        event.put(SKY_WHALE.get(), fr.piko.stellaria.entity.SkyWhale.createAttributes().build());
        event.put(MOON_RABBIT.get(), net.minecraft.world.entity.animal.Rabbit.createAttributes().build());
        event.put(PIKOCAT.get(), fr.piko.pikocat.PikoCat.createAttributes().build());
        event.put(STELLAR_MERCHANT.get(),Mob.createMobAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.5).build());
        StellariaCreatures.attributes(event);
        StellariaMonsters.attributes(event);
    }

    @SubscribeEvent
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(STAR_JELLYFISH.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mob::checkMobSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(METEORITE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Meteorite::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SENTINEL.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                fr.piko.stellaria.entity.StellarSentinel::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(MOON_RABBIT.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                fr.piko.stellaria.entity.MoonRabbit::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        StellariaCreatures.spawnPlacements(event);
        StellariaMonsters.spawnPlacements(event);
    }
}
