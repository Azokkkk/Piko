package fr.piko.registry;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import fr.piko.Piko;
import fr.piko.stellaria.StarEggItem;
import fr.piko.stellaria.StarMilkBucketItem;
import fr.piko.stellaria.entity.AstralChicken;
import fr.piko.stellaria.entity.Cloudfish;
import fr.piko.stellaria.entity.CometCow;
import fr.piko.stellaria.entity.NebulaSheep;
import fr.piko.stellaria.entity.ThrownStarEgg;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Les creatures de Stellaria et ce qu'elles donnent : {@link #init()} force le chargement de cette classe avant l'enregistrement, pour
 * que ses objets rejoignent {@link PikoItems#ITEMS}. Le lot 2 y range aussi les entites, leurs oeufs et leurs objets.
 * La saturation est le modificateur de NeoForge : la saturation donnee vaut faim x modificateur x 2, donc 0,8 est le steak vanilla.
 */
public final class StellariaCreatures {
    private StellariaCreatures() {}

    public static final DeferredItem<Item> NEBULA_MUTTON = food("nebula_mutton", 2, 0.3f);
    public static final DeferredItem<Item> COOKED_NEBULA_MUTTON = food("cooked_nebula_mutton", 7, 0.8f);
    public static final DeferredItem<Item> COMET_STEAK = food("comet_steak", 3, 0.3f);
    public static final DeferredItem<Item> COOKED_COMET_STEAK = food("cooked_comet_steak", 9, 0.8f);
    /** Crue, l'aile astrale ne donne pas de Faim, contrairement au poulet cru. */
    public static final DeferredItem<Item> ASTRAL_WING = food("astral_wing", 2, 0.3f);
    public static final DeferredItem<Item> COOKED_ASTRAL_WING = food("cooked_astral_wing", 7, 0.6f);
    public static final DeferredItem<Item> CLOUDFISH = food("cloudfish", 2, 0.1f);
    /** Le poisson des nues cuit allege : Chute lente pendant 10 s. */
    public static final DeferredItem<Item> COOKED_CLOUDFISH = PikoItems.ITEMS.register("cooked_cloudfish",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8f)
                    .effect(() -> new MobEffectInstance(MobEffects.SLOW_FALLING, 200), 1f).build())));

    /** Un mouton de la taille du mouton vanilla. */
    public static final DeferredHolder<EntityType<?>, EntityType<NebulaSheep>> NEBULA_SHEEP = PikoEntities.ENTITIES.register("nebula_sheep",
            () -> EntityType.Builder.of(NebulaSheep::new, MobCategory.CREATURE).sized(0.9f, 1.3f).eyeHeight(1.235f).passengerAttachments(1.2375f)
                    .clientTrackingRange(10).build(Piko.id("nebula_sheep").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> NEBULA_SHEEP_SPAWN_EGG = PikoItems.ITEMS.register("nebula_sheep_spawn_egg",
            () -> new DeferredSpawnEggItem(NEBULA_SHEEP, 0x6E4C9C, 0x7FE8D8, new Item.Properties()));

    /** Une vache de la taille de la vache vanilla. */
    public static final DeferredHolder<EntityType<?>, EntityType<CometCow>> COMET_COW = PikoEntities.ENTITIES.register("comet_cow",
            () -> EntityType.Builder.of(CometCow::new, MobCategory.CREATURE).sized(0.9f, 1.4f).eyeHeight(1.3f).passengerAttachments(1.36875f)
                    .clientTrackingRange(10).build(Piko.id("comet_cow").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> COMET_COW_SPAWN_EGG = PikoItems.ITEMS.register("comet_cow_spawn_egg",
            () -> new DeferredSpawnEggItem(COMET_COW, 0x2C3A78, 0xFFB84A, new Item.Properties()));
    /** Le lait de la vache-comete : comme le seau de lait (pile de 1, le seau reste a la fabrication), avec un peu de Chute lente. */
    public static final DeferredItem<StarMilkBucketItem> STAR_MILK_BUCKET = PikoItems.ITEMS.register("star_milk_bucket",
            () -> new StarMilkBucketItem(new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    /** Une poule de la taille de la poule vanilla. */
    public static final DeferredHolder<EntityType<?>, EntityType<AstralChicken>> ASTRAL_CHICKEN = PikoEntities.ENTITIES.register("astral_chicken",
            () -> EntityType.Builder.of(AstralChicken::new, MobCategory.CREATURE).sized(0.4f, 0.7f).eyeHeight(0.644f)
                    .passengerAttachments(new Vec3(0.0, 0.7, -0.1)).clientTrackingRange(10).build(Piko.id("astral_chicken").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> ASTRAL_CHICKEN_SPAWN_EGG = PikoItems.ITEMS.register("astral_chicken_spawn_egg",
            () -> new DeferredSpawnEggItem(ASTRAL_CHICKEN, 0xC8761E, 0x7A3CC8, new Item.Properties()));
    /** L'oeuf que pond la poule astrale : il se lance comme l'oeuf et peut faire eclore des poussins astraux. */
    public static final DeferredItem<StarEggItem> STAR_EGG = PikoItems.ITEMS.register("star_egg",
            () -> new StarEggItem(new Item.Properties().stacksTo(16)));
    /** L'oeuf d'etoile en vol, de la taille de l'oeuf lance vanilla. */
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownStarEgg>> STAR_EGG_ENTITY = PikoEntities.ENTITIES.register("star_egg",
            () -> EntityType.Builder.<ThrownStarEgg>of(ThrownStarEgg::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(4)
                    .updateInterval(10).build(Piko.id("star_egg").toString()));

    /** Un poisson qui nage dans l'air : 0,5 x 0,35, plus petit que la morue. */
    public static final DeferredHolder<EntityType<?>, EntityType<Cloudfish>> CLOUDFISH_ENTITY = PikoEntities.ENTITIES.register("cloudfish",
            () -> EntityType.Builder.of(Cloudfish::new, MobCategory.AMBIENT).sized(0.5f, 0.35f).clientTrackingRange(8)
                    .build(Piko.id("cloudfish").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> CLOUDFISH_SPAWN_EGG = PikoItems.ITEMS.register("cloudfish_spawn_egg",
            () -> new DeferredSpawnEggItem(CLOUDFISH_ENTITY, 0x2A9A9A, 0xF0806E, new Item.Properties()));

    /** Appele par {@link PikoEntities#attributes} : les attributs des creatures de ce lot. */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(NEBULA_SHEEP.get(), Sheep.createAttributes().build());
        event.put(COMET_COW.get(), Cow.createAttributes().build());
        event.put(ASTRAL_CHICKEN.get(), Chicken.createAttributes().build());
        event.put(CLOUDFISH_ENTITY.get(), Cloudfish.createAttributes().build());
    }

    /** Appele par {@link PikoEntities#spawnPlacements} : les animaux sur l'herbe (etiquette des animaux), en pleine lumiere ; le poisson dans l'air. */
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(NEBULA_SHEEP.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(COMET_COW.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ASTRAL_CHICKEN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // Dans l'air : pas de sol a exiger sous lui (c'est la regle du poisson qui veut une ile a portee)
        event.register(CLOUDFISH_ENTITY.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Cloudfish::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** Appele au demarrage commun (voir {@code Piko}) : un distributeur lance l'oeuf d'etoile comme un projectile. */
    public static void registerDispenserBehaviors() {
        DispenserBlock.registerProjectileBehavior(STAR_EGG.get());
    }

    private static DeferredItem<Item> food(String name, int nutrition, float saturationModifier) {
        return PikoItems.ITEMS.register(name, () -> new Item(new Item.Properties().food(
                new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturationModifier).build())));
    }

    /** Vide : sa seule tache est de charger la classe, donc de declarer les objets, avant l'enregistrement. */
    public static void init() {}
}
