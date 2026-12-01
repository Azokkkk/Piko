package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.stellaria.entity.FrostSpectre;
import fr.piko.stellaria.entity.ScoriaGolem;
import fr.piko.stellaria.entity.StellariaMonsterRules;
import fr.piko.stellaria.entity.ThrownFrostShard;
import fr.piko.stellaria.entity.VoidProwler;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Les monstres de Stellaria et leur butin : {@link #init()} force le chargement de cette classe avant l'enregistrement, pour que ses
 * objets et ses blocs rejoignent {@link PikoItems#ITEMS} et {@link PikoBlocks#BLOCKS}. Les monstres, leurs oeufs, leurs attributs et leurs regles d'apparition y sont aussi.
 */
public final class StellariaMonsters {
    private StellariaMonsters() {}

    /** Le butin du rodeur du neant : fabrique la lanterne du neant. */
    public static final DeferredItem<Item> SHADOW_SHARD = PikoItems.ITEMS.registerSimpleItem("shadow_shard");
    /** Le butin du spectre de givre : fabrique la glace d'etoile et le sorbet, et se lance. */
    public static final DeferredItem<Item> FROST_SHARD = PikoItems.ITEMS.registerSimpleItem("frost_shard");
    /** Le butin du golem de scorie : un combustible de 3 200 ticks (voir {@code StellariaFuels}). */
    public static final DeferredItem<Item> STAR_EMBER = PikoItems.ITEMS.registerSimpleItem("star_ember");

    /** Faim 4, saturation 0,6, Resistance au feu 60 s. Comme la soupe : pas rassasie, il ne se mange pas ; le bol revient, la pile est de 1. */
    public static final DeferredItem<Item> STELLAR_SORBET = PikoItems.ITEMS.register("stellar_sorbet",
            () -> new Item(new Item.Properties().stacksTo(1).craftRemainder(Items.BOWL).food(new FoodProperties.Builder().nutrition(4)
                    .saturationModifier(0.6f).usingConvertsTo(Items.BOWL)
                    .effect(() -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200), 1f).build())));

    /** Les objets que leur monstre ne donne pas encore : l'onglet creatif, JEI et l'etiquette c:hidden_from_recipe_viewers les cachent. Vide : chaque monstre est la. Un prochain monstre n'a qu'a y ranger son butin. */
    public static final java.util.List<DeferredItem<Item>> AWAITING_THEIR_MONSTER = java.util.List.of();

    /** Une lanterne vanilla (posee ou suspendue, dans l'eau aussi), avec une lumiere de 13 ; sans rapport avec la lanterne stellaire, un bloc plein. */
    public static final DeferredBlock<LanternBlock> VOID_LANTERN = PikoBlocks.BLOCKS.register("void_lantern",
            () -> new LanternBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN).lightLevel(state -> 13)));
    public static final DeferredItem<BlockItem> VOID_LANTERN_ITEM = PikoItems.ITEMS.registerSimpleBlockItem(VOID_LANTERN);

    /** Un felin de 0,9 x 0,9, a peine plus haut que l'ocelot : il apparait dans le taillis du vide. */
    public static final DeferredHolder<EntityType<?>, EntityType<VoidProwler>> VOID_PROWLER = PikoEntities.ENTITIES.register("void_prowler",
            () -> EntityType.Builder.of(VoidProwler::new, MobCategory.MONSTER).sized(0.9f, 0.9f).clientTrackingRange(8)
                    .build(Piko.id("void_prowler").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> VOID_PROWLER_SPAWN_EGG = PikoItems.ITEMS.register("void_prowler_spawn_egg",
            () -> new DeferredSpawnEggItem(VOID_PROWLER, 0x1C1230, 0x1FB4C2, new Item.Properties()));

    /** Un esprit de 0,7 x 1,6 qui vole au-dessus des friches de givre d'etoile. */
    public static final DeferredHolder<EntityType<?>, EntityType<FrostSpectre>> FROST_SPECTRE = PikoEntities.ENTITIES.register("frost_spectre",
            () -> EntityType.Builder.of(FrostSpectre::new, MobCategory.MONSTER).sized(0.7f, 1.6f).clientTrackingRange(8)
                    .build(Piko.id("frost_spectre").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> FROST_SPECTRE_SPAWN_EGG = PikoItems.ITEMS.register("frost_spectre_spawn_egg",
            () -> new DeferredSpawnEggItem(FROST_SPECTRE, 0x1E2470, 0x82DCCC, new Item.Properties()));
    /** L'eclat de givre lance par le spectre : le meme objet que le butin, sans gravite notable, qui ne se ramasse pas. */
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownFrostShard>> FROST_SHARD_ENTITY = PikoEntities.ENTITIES.register("frost_shard",
            () -> EntityType.Builder.<ThrownFrostShard>of(ThrownFrostShard::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(4)
                    .updateInterval(10).build(Piko.id("frost_shard").toString()));

    /** Une masse de 1,4 x 2,2 qui ne craint ni le feu ni la lave : elle apparait dans la lande cendree. */
    public static final DeferredHolder<EntityType<?>, EntityType<ScoriaGolem>> SCORIA_GOLEM = PikoEntities.ENTITIES.register("scoria_golem",
            () -> EntityType.Builder.of(ScoriaGolem::new, MobCategory.MONSTER).sized(1.4f, 2.2f).fireImmune().clientTrackingRange(8)
                    .build(Piko.id("scoria_golem").toString()));
    public static final DeferredItem<DeferredSpawnEggItem> SCORIA_GOLEM_SPAWN_EGG = PikoItems.ITEMS.register("scoria_golem_spawn_egg",
            () -> new DeferredSpawnEggItem(SCORIA_GOLEM, 0x3A2C28, 0xFF7A1E, new Item.Properties()));

    /** Appele par {@link PikoEntities#attributes} : les attributs des monstres de ce lot. */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(VOID_PROWLER.get(), VoidProwler.createAttributes().build());
        event.put(FROST_SPECTRE.get(), FrostSpectre.createAttributes().build());
        event.put(SCORIA_GOLEM.get(), ScoriaGolem.createAttributes().build());
    }

    /** Appele par {@link PikoEntities#spawnPlacements} : sur le sol naturel de Stellaria, en pleine lumiere, jamais en Paisible (voir {@link StellariaMonsterRules}). */
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(VOID_PROWLER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                StellariaMonsterRules::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FROST_SPECTRE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                StellariaMonsterRules::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SCORIA_GOLEM.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                StellariaMonsterRules::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** Vide : sa seule tache est de charger la classe, donc de declarer les objets, avant l'enregistrement. */
    public static void init() {}
}
