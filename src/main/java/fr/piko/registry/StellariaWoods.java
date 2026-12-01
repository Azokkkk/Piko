package fr.piko.registry;

import fr.piko.stellaria.FruitLeavesBlock;
import fr.piko.stellaria.StellariaFeatures;
import fr.piko.stellaria.StellariaSaplingBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Les bois des nouveaux biomes de Stellaria : chacun a sa buche, ses planches, ses feuilles, sa pousse, son escalier et sa dalle.
 * La generation de donnees parcourt {@link #ALL} (modeles, butins, etiquettes, recettes). Les blocs vont dans {@link PikoBlocks#BLOCKS},
 * leurs objets dans {@link PikoItems#ITEMS} : {@link #init(IEventBus)} force le chargement de cette classe avant l'enregistrement.
 */
public final class StellariaWoods {
    private StellariaWoods() {}

    /**
     * Un bois. Feuilles et pousse vont ensemble : toutes deux presentes, ou toutes deux nulles (le bois calcine, qui ne se replante pas).
     * Les objets portent le nom de leur bloc ({@code block.get().asItem()}).
     */
    public record WoodSet(String name, DeferredBlock<RotatedPillarBlock> log, DeferredBlock<Block> planks,
                          @Nullable DeferredBlock<? extends LeavesBlock> leaves, @Nullable DeferredBlock<? extends SaplingBlock> sapling,
                          DeferredBlock<StairBlock> stairs, DeferredBlock<SlabBlock> slab) {
        public WoodSet {
            if ((leaves == null) != (sapling == null)) {
                throw new IllegalArgumentException(name + " : des feuilles sans pousse, ou une pousse sans feuilles");
            }
        }

        /** Les blocs du bois qui existent, dans l'ordre buche, planches, feuilles, pousse, escalier, dalle. */
        public List<DeferredBlock<? extends Block>> blocks() {
            List<DeferredBlock<? extends Block>> blocks = new ArrayList<>(List.of(log, planks));
            if (leaves != null) {
                blocks.add(leaves);
                blocks.add(sapling);
            }
            blocks.add(stairs);
            blocks.add(slab);
            return blocks;
        }
    }

    // Saule lunaire : tronc argente, feuillage lilas pale (sans lumiere), dans les Jardins lunaires
    public static final WoodSet MOONWILLOW = wood("moonwillow", MapColor.COLOR_LIGHT_GRAY, LeavesBlock::new,
            properties -> new SaplingBlock(StellariaFeatures.MOONWILLOW_GROWER, properties));

    // Nebulier : tronc 2 x 2 violet sombre comme le chene noir, couronne rose et violette (lumiere 4), dans le Bois de nebuleuse ;
    // sa pousse ne donne un arbre que par 4 en carre
    public static final WoodSet NEBULWOOD = wood("nebulwood", MapColor.COLOR_PURPLE, properties -> new LeavesBlock(properties.lightLevel(state -> 4)),
            properties -> new SaplingBlock(StellariaFeatures.NEBULWOOD_GROWER, properties));

    // Arbre solaire : petit et rond, tronc dore, feuillage dore dont certaines feuilles portent un fruit solaire (sans lumiere), dans les Vergers solaires
    public static final WoodSet SUNWOOD = wood("sunwood", MapColor.GOLD, FruitLeavesBlock::new,
            properties -> new SaplingBlock(StellariaFeatures.SUNWOOD_GROWER, properties));

    // Bois d'ombre : tronc noir veine de cyan (la buche eclaire faiblement), feuillage violet tres sombre, dans le Taillis du neant
    public static final WoodSet SHADEWOOD = wood("shadewood", MapColor.COLOR_BLACK, log -> log.lightLevel(state -> 3), LeavesBlock::new,
            properties -> new SaplingBlock(StellariaFeatures.SHADEWOOD_GROWER, properties));

    // Pin givre : silhouette de sapin, aiguilles givrees, dans les Glaces d'etoile ; sa pousse tient aussi sur la neige d'etoile
    public static final WoodSet FROSTPINE = wood("frostpine", MapColor.ICE, LeavesBlock::new,
            properties -> new StellariaSaplingBlock(StellariaFeatures.FROSTPINE_GROWER, properties, PikoTags.Blocks.FROSTPINE_SOIL));

    // Bois calcine : des arbres morts de la Lande cendree, sans feuilles ni pousse (il ne se replante pas)
    public static final WoodSet CHARWOOD = wood("charwood", MapColor.COLOR_GRAY, null, null);

    public static final List<WoodSet> ALL = List.of(MOONWILLOW, NEBULWOOD, SUNWOOD, SHADEWOOD, FROSTPINE, CHARWOOD);

    /**
     * Declare un bois et ses objets. Buche et planches copient le chene avec la couleur de carte du bois ; {@code leaves} recoit les
     * proprietes des feuilles de chene (a la couleur du bois), {@code sapling} celles de la pousse de chene. Les deux a {@code null} :
     * un bois sans feuilles ni pousse.
     */
    private static WoodSet wood(String name, MapColor color, @Nullable Function<BlockBehaviour.Properties, ? extends LeavesBlock> leaves,
                                @Nullable Function<BlockBehaviour.Properties, ? extends SaplingBlock> sapling) {
        return wood(name, color, UnaryOperator.identity(), leaves, sapling);
    }

    /** Comme ci-dessus, avec {@code logProperties} qui ajuste les proprietes de la buche seule (par exemple sa lumiere). */
    private static WoodSet wood(String name, MapColor color, UnaryOperator<BlockBehaviour.Properties> logProperties,
                                @Nullable Function<BlockBehaviour.Properties, ? extends LeavesBlock> leaves,
                                @Nullable Function<BlockBehaviour.Properties, ? extends SaplingBlock> sapling) {
        DeferredBlock<RotatedPillarBlock> log = PikoBlocks.BLOCKS.registerBlock(name + "_log", RotatedPillarBlock::new,
                logProperties.apply(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG).mapColor(color)));
        DeferredBlock<Block> planks = PikoBlocks.BLOCKS.registerSimpleBlock(name + "_planks",
                BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).mapColor(color));
        DeferredBlock<? extends LeavesBlock> leavesBlock = leaves == null ? null : PikoBlocks.BLOCKS.registerBlock(name + "_leaves", leaves,
                BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(color));
        DeferredBlock<? extends SaplingBlock> saplingBlock = sapling == null ? null : PikoBlocks.BLOCKS.registerBlock(name + "_sapling", sapling,
                BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING));
        DeferredBlock<StairBlock> stairs = PikoBlocks.BLOCKS.register(name + "_stairs",
                () -> new StairBlock(planks.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(planks.get())));
        DeferredBlock<SlabBlock> slab = PikoBlocks.BLOCKS.register(name + "_slab",
                () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(planks.get())));
        WoodSet wood = new WoodSet(name, log, planks, leavesBlock, saplingBlock, stairs, slab);
        wood.blocks().forEach(PikoItems.ITEMS::registerSimpleBlockItem);
        return wood;
    }

    /**
     * Charge la classe, donc declare les bois, avant l'enregistrement ; au demarrage commun, rend les bois inflammables
     * ({@link #registerFlammability()}).
     */
    public static void init(IEventBus modBus) {
        modBus.addListener(StellariaWoods::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(StellariaWoods::registerFlammability);
    }

    /**
     * Les bois brulent comme le chene : buche 5/5, planches, escalier et dalle 5/20, feuilles 30/60 (propagation/combustion du feu).
     * La pousse ne brule pas, comme les pousses de Minecraft.
     */
    static void registerFlammability() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        for (WoodSet wood : ALL) {
            fire.setFlammable(wood.log().get(), 5, 5);
            fire.setFlammable(wood.planks().get(), 5, 20);
            fire.setFlammable(wood.stairs().get(), 5, 20);
            fire.setFlammable(wood.slab().get(), 5, 20);
            if (wood.leaves() != null) {
                fire.setFlammable(wood.leaves().get(), 30, 60);
            }
        }
    }
}
