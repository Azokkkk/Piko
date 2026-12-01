package fr.piko.registry;

import fr.piko.stellaria.AuroraVinesBlock;
import fr.piko.stellaria.MoonberryVinesBlock;
import fr.piko.stellaria.MoonberryVinesPlantBlock;
import fr.piko.stellaria.SoilBushBlock;
import fr.piko.stellaria.StarGrassBlock;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Sols et plantes des nouveaux biomes de Stellaria. Les blocs vont dans {@link PikoBlocks#BLOCKS}, leurs objets dans {@link PikoItems#ITEMS} :
 * {@link #init()} force le chargement de cette classe avant l'enregistrement.
 */
public final class StellariaBiomeBlocks {
    private StellariaBiomeBlocks() {}

    // Herbes : dessus colore, cote de pierre astrale ; elles redonnent de la pierre astrale (voir PikoBlockLoot)
    public static final DeferredBlock<Block> MOONLIT_GRASS = grass("moonlit_grass", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<Block> NEBULA_GRASS = grass("nebula_grass", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<Block> SUNLIT_GRASS = grass("sunlit_grass", MapColor.COLOR_ORANGE);

    // Terre du neant : l'herbe donne la terre
    public static final DeferredBlock<Block> VOID_GRASS = PikoBlocks.BLOCKS.registerSimpleBlock("void_grass",
            BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT).mapColor(MapColor.COLOR_BLACK).strength(0.6f).sound(SoundType.NYLIUM));
    public static final DeferredBlock<Block> VOID_SOIL = PikoBlocks.BLOCKS.registerSimpleBlock("void_soil",
            BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT).mapColor(MapColor.COLOR_BLACK).strength(0.5f));

    // Sable, neige et cendre sont de simples blocs : surtout pas de gravite, les iles flottent au-dessus du vide
    public static final DeferredBlock<Block> STAR_SAND = PikoBlocks.BLOCKS.registerSimpleBlock("star_sand",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5f).sound(SoundType.SAND));
    public static final DeferredBlock<Block> STAR_SNOW = PikoBlocks.BLOCKS.registerSimpleBlock("star_snow",
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.4f).sound(SoundType.SNOW));
    public static final DeferredBlock<Block> STAR_ASH = PikoBlocks.BLOCKS.registerSimpleBlock("star_ash",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.5f).sound(SoundType.SAND));
    // Glace d'etoile : glisse comme la glace compacte (0,98), ne fond pas (pas de ticks aleatoires), eclaire un peu
    public static final DeferredBlock<Block> STAR_ICE = PikoBlocks.BLOCKS.registerSimpleBlock("star_ice",
            BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE).mapColor(MapColor.ICE).friction(0.98f).lightLevel(state -> 3));
    public static final DeferredBlock<Block> SCORIA = PikoBlocks.BLOCKS.registerSimpleBlock("scoria",
            BlockBehaviour.Properties.ofFullCopy(Blocks.BASALT).mapColor(MapColor.COLOR_BROWN));
    // Braise d'astre : brule les marcheurs comme le magma
    public static final DeferredBlock<Block> EMBER_ASH = PikoBlocks.BLOCKS.register("ember_ash",
            () -> new MagmaBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.5f).sound(SoundType.SAND)
                    .lightLevel(state -> 6).randomTicks().emissiveRendering((s, l, p) -> true).hasPostProcess((s, l, p) -> true)));

    // Lunebaies : la liane pend des feuilles du saule lunaire ; ses baies eclairent comme les baies lumineuses
    public static final DeferredBlock<MoonberryVinesBlock> MOONBERRY_VINES = PikoBlocks.BLOCKS.register("moonberry_vines",
            () -> new MoonberryVinesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CAVE_VINES)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).lightLevel(StellariaBiomeBlocks::berriesLight)));
    public static final DeferredBlock<MoonberryVinesPlantBlock> MOONBERRY_VINES_PLANT = PikoBlocks.BLOCKS.register(
            "moonberry_vines_plant", () -> new MoonberryVinesPlantBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CAVE_VINES_PLANT)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).lightLevel(StellariaBiomeBlocks::berriesLight)));

    // Bois de nebuleuse : des lianes lumineuses sous la couronne du nebulier (meme classe que les vignes d'aurore, lumiere 10) et une
    // fougere basse (buisson remplacable, comme l'herbe d'etoiles)
    public static final DeferredBlock<AuroraVinesBlock> NEBULA_VINES = PikoBlocks.BLOCKS.register("nebula_vines",
            () -> new AuroraVinesBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollission().instabreak()
                    .sound(SoundType.CAVE_VINES).lightLevel(state -> 10).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<StarGrassBlock> NEBULA_FERN = PikoBlocks.BLOCKS.register("nebula_fern",
            () -> new StarGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.FERN).mapColor(MapColor.COLOR_PURPLE)));
    // Jardins lunaires : une herbe basse argentee (buisson remplacable, comme l'herbe d'etoiles)
    public static final DeferredBlock<StarGrassBlock> SILVERLEAF = PikoBlocks.BLOCKS.register("silverleaf",
            () -> new StarGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS).mapColor(MapColor.COLOR_LIGHT_GRAY)));

    // Vergers solaires : un petale-soleil (petite fleur qui rassasie un instant, sans lumiere) et le fruit solaire de l'arbre solaire
    public static final DeferredBlock<FlowerBlock> SUNPETAL = PikoBlocks.BLOCKS.register("sunpetal",
            () -> new FlowerBlock(MobEffects.SATURATION, 0.35f, BlockBehaviour.Properties.ofFullCopy(Blocks.DANDELION).mapColor(MapColor.COLOR_ORANGE)));

    // Biomes sombres : trois petites plantes basses, chacune sur son sol seulement. Le champignon d'ombre luit faiblement (lumiere 4) ;
    // fougere et brindille sont des buissons remplacables, sans lumiere
    public static final DeferredBlock<SoilBushBlock> SHADE_SHROOM = PikoBlocks.BLOCKS.register("shade_shroom",
            () -> new SoilBushBlock(List.of(VOID_GRASS.get(), VOID_SOIL.get()), BlockBehaviour.Properties.ofFullCopy(Blocks.FERN)
                    .mapColor(MapColor.COLOR_BLACK).lightLevel(state -> 4)));
    public static final DeferredBlock<SoilBushBlock> FROST_FERN = PikoBlocks.BLOCKS.register("frost_fern",
            () -> new SoilBushBlock(List.of(STAR_SNOW.get()), BlockBehaviour.Properties.ofFullCopy(Blocks.FERN).mapColor(MapColor.ICE)));
    public static final DeferredBlock<SoilBushBlock> CINDER_TWIG = PikoBlocks.BLOCKS.register("cinder_twig",
            () -> new SoilBushBlock(List.of(STAR_ASH.get()), BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BUSH).mapColor(MapColor.COLOR_GRAY)));

    // Recifs celestes : trois coraux en blocs simples (ils ne meurent pas hors de l'eau, ni escalier ni dalle) et l'anemone celeste,
    // une plante lumineuse (9) qui ne tient que sur le sable d'etoile
    public static final DeferredBlock<Block> SKY_CORAL_PINK = coral("sky_coral_pink", MapColor.COLOR_PINK);
    public static final DeferredBlock<Block> SKY_CORAL_TEAL = coral("sky_coral_teal", MapColor.WARPED_NYLIUM);
    public static final DeferredBlock<Block> SKY_CORAL_LILAC = coral("sky_coral_lilac", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<SoilBushBlock> SKY_ANEMONE = PikoBlocks.BLOCKS.register("sky_anemone",
            () -> new SoilBushBlock(List.of(STAR_SAND.get()), BlockBehaviour.Properties.ofFullCopy(Blocks.FERN)
                    .mapColor(MapColor.COLOR_CYAN).lightLevel(state -> 9)));

    public static final DeferredItem<BlockItem> MOONLIT_GRASS_ITEM = item(MOONLIT_GRASS);
    public static final DeferredItem<BlockItem> NEBULA_GRASS_ITEM = item(NEBULA_GRASS);
    public static final DeferredItem<BlockItem> SUNLIT_GRASS_ITEM = item(SUNLIT_GRASS);
    public static final DeferredItem<BlockItem> VOID_GRASS_ITEM = item(VOID_GRASS);
    public static final DeferredItem<BlockItem> VOID_SOIL_ITEM = item(VOID_SOIL);
    public static final DeferredItem<BlockItem> STAR_SAND_ITEM = item(STAR_SAND);
    public static final DeferredItem<BlockItem> STAR_SNOW_ITEM = item(STAR_SNOW);
    public static final DeferredItem<BlockItem> STAR_ASH_ITEM = item(STAR_ASH);
    public static final DeferredItem<BlockItem> STAR_ICE_ITEM = item(STAR_ICE);
    public static final DeferredItem<BlockItem> SCORIA_ITEM = item(SCORIA);
    public static final DeferredItem<BlockItem> EMBER_ASH_ITEM = item(EMBER_ASH);
    public static final DeferredItem<BlockItem> NEBULA_VINES_ITEM = item(NEBULA_VINES);
    public static final DeferredItem<BlockItem> NEBULA_FERN_ITEM = item(NEBULA_FERN);
    public static final DeferredItem<BlockItem> SILVERLEAF_ITEM = item(SILVERLEAF);
    public static final DeferredItem<BlockItem> SUNPETAL_ITEM = item(SUNPETAL);
    public static final DeferredItem<BlockItem> SHADE_SHROOM_ITEM = item(SHADE_SHROOM);
    public static final DeferredItem<BlockItem> FROST_FERN_ITEM = item(FROST_FERN);
    public static final DeferredItem<BlockItem> CINDER_TWIG_ITEM = item(CINDER_TWIG);
    public static final DeferredItem<BlockItem> SKY_CORAL_PINK_ITEM = item(SKY_CORAL_PINK);
    public static final DeferredItem<BlockItem> SKY_CORAL_TEAL_ITEM = item(SKY_CORAL_TEAL);
    public static final DeferredItem<BlockItem> SKY_CORAL_LILAC_ITEM = item(SKY_CORAL_LILAC);
    public static final DeferredItem<BlockItem> SKY_ANEMONE_ITEM = item(SKY_ANEMONE);
    /** Le fruit solaire : faim 5, saturation 0,8, Regeneration I pendant 5 s. */
    public static final DeferredItem<Item> SUNFRUIT = PikoItems.ITEMS.register("sunfruit",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.8f)
                    .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 100), 1).build())));
    /** Les lunebaies posent la liane sous un bloc, comme les baies lumineuses ; mangees vite, elles donnent 10 s de vision nocturne. */
    public static final DeferredItem<ItemNameBlockItem> MOONBERRIES = PikoItems.ITEMS.register("moonberries",
            () -> new ItemNameBlockItem(MOONBERRY_VINES.get(), new Item.Properties().food(new FoodProperties.Builder().nutrition(2)
                    .saturationModifier(0.4f).fast().effect(() -> new MobEffectInstance(MobEffects.NIGHT_VISION, 200), 1).build())));

    /** Les herbes de pierre astrale (dessus d'herbe, cote de pierre). */
    public static final List<DeferredBlock<Block>> STONE_GRASSES = List.of(MOONLIT_GRASS, NEBULA_GRASS, SUNLIT_GRASS);
    /** Les blocs qui se creusent a la pelle (les autres se minent a la pioche). */
    public static final List<DeferredBlock<Block>> SHOVEL_BLOCKS = List.of(VOID_GRASS, VOID_SOIL, STAR_SAND, STAR_SNOW, STAR_ASH, EMBER_ASH);

    private static DeferredBlock<Block> grass(String name, MapColor color) {
        return PikoBlocks.BLOCKS.registerSimpleBlock(name,
                BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).mapColor(color).strength(1.5f, 6f).sound(SoundType.NYLIUM));
    }

    /** Bloc de corail celeste : un bloc plein et dur, sans mort ni lumiere. */
    private static DeferredBlock<Block> coral(String name, MapColor color) {
        return PikoBlocks.BLOCKS.registerSimpleBlock(name,
                BlockBehaviour.Properties.of().mapColor(color).strength(1.5f, 6f).sound(SoundType.CORAL_BLOCK).requiresCorrectToolForDrops());
    }

    private static int berriesLight(BlockState state) {
        return state.getValue(MoonberryVinesBlock.BERRIES) ? 14 : 0;
    }

    private static DeferredItem<BlockItem> item(DeferredBlock<? extends Block> block) {
        return PikoItems.ITEMS.registerSimpleBlockItem(block);
    }

    /** Vide : sa seule tache est de charger la classe, donc de declarer les blocs, avant l'enregistrement. */
    public static void init() {}
}
