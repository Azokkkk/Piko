package fr.piko.test;

import fr.piko.api.PikoRegistries;
import fr.piko.api.autocraft.MachineAccess;
import fr.piko.api.autocraft.MachineAdapter;
import fr.piko.api.autocraft.PatternItem;
import fr.piko.api.autocraft.PatternStack;
import fr.piko.api.autocraft.PatternType;
import fr.piko.api.autocraft.PikoPattern;
import fr.piko.api.storage.DiskType;
import fr.piko.api.storage.PikoDiskItem;
import fr.piko.api.storage.ResourceKind;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Le contenu d'essai des GameTests de l'API, comme un addon l'enregistrerait : dans l'espace de noms {@code piko_test}, et seulement si la
 * propriete systeme {@code piko.testContent} est vraie (le serveur de GameTests la pose, ni le jeu ni la generation de donnees).
 */
public final class PikoTestContent {
    public static final boolean ENABLED = Boolean.getBoolean("piko.testContent");
    public static final String NAMESPACE = "piko_test";

    public static final DeferredRegister<MachineAdapter> ADAPTERS = DeferredRegister.create(PikoRegistries.MACHINE_ADAPTER_KEY, NAMESPACE);

    /** Une cible ({@code minecraft:target}) est une machine dont les objets sont ceux du bloc juste au-dessus. */
    public static final DeferredHolder<MachineAdapter, MachineAdapter> TARGET_REDIRECT = ADAPTERS.register("target_redirect",
            () -> (level, pos, touched) -> level.getBlockState(pos).is(Blocks.TARGET)
                    ? new MachineAccess(level.getCapability(Capabilities.ItemHandler.BLOCK, pos.above(), Direction.DOWN), null, null)
                    : null);

    public static final DeferredRegister<PatternType> PATTERN_TYPES = DeferredRegister.create(PikoRegistries.PATTERN_TYPE_KEY, NAMESPACE);
    public static final DeferredHolder<PatternType, PatternType> FIXED = PATTERN_TYPES.register("fixed", PatternType::new);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NAMESPACE);
    /** Un objet motif d'addon qui porte toujours « 1 minerai de fer -> 1 fer brut », du type {@link #FIXED}. */
    public static final DeferredItem<Item> FIXED_PATTERN = ITEMS.register("fixed_pattern", () -> new FixedPatternItem(new Item.Properties()));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NAMESPACE);
    /** Une piece de coque de reacteur d'essai : elle previent le reacteur a sa pose et a sa casse (fr.piko.api.reactor.PikoReactors). */
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_STABILIZER =
            BLOCKS.register("test_stabilizer", () -> new TestStabilizerBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()));
    /** Le chauffage d'essai d'un addon : un bloc du sol de la forge qui vaut deux chauffages, sans energie. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_HEATER =
            BLOCKS.registerSimpleBlock("test_heater", net.minecraft.world.level.block.state.BlockBehaviour.Properties.of());
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.BlockItem> TEST_HEATER_ITEM =
            ITEMS.registerSimpleBlockItem(TEST_HEATER);
    /** Le palier de cable d'essai piko_test:slow : 100 FE/t. */
    public static final DeferredRegister<fr.piko.api.energy.CableTier> CABLE_TIERS = DeferredRegister.create(PikoRegistries.CABLE_TIER_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.energy.CableTier, fr.piko.api.energy.CableTier> SLOW_CABLE =
            CABLE_TIERS.register("slow", () -> new fr.piko.api.energy.CableTier(100));
    /** Le cable d'un addon qui ne derive pas du cable de Piko : il implemente seulement fr.piko.api.energy.EnergyCable. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_CABLE =
            BLOCKS.register("test_cable", () -> new TestCableBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().noOcclusion()));
    /** Le cable lent d'un addon, fait par la fabrique de Piko : un CableBlock de palier piko_test:slow. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_SLOW_CABLE =
            BLOCKS.register("test_slow_cable", () -> fr.piko.api.energy.PikoEnergyBlocks.cable(SLOW_CABLE));
    /** Les paliers d'essai : batterie piko_test:small (1 000 FE, 2 FE/t), panneau piko_test:test (reserve 500, 7 FE/t), tuyau piko_test:wide. */
    public static final DeferredRegister<fr.piko.api.energy.BatteryTier> BATTERY_TIERS =
            DeferredRegister.create(PikoRegistries.BATTERY_TIER_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.energy.BatteryTier, fr.piko.api.energy.BatteryTier> SMALL_BATTERY =
            BATTERY_TIERS.register("small", () -> fr.piko.api.energy.BatteryTier.of(1_000));
    public static final DeferredRegister<fr.piko.api.energy.SolarTier> SOLAR_TIERS = DeferredRegister.create(PikoRegistries.SOLAR_TIER_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.energy.SolarTier, fr.piko.api.energy.SolarTier> TEST_SOLAR_TIER =
            SOLAR_TIERS.register("test", () -> new fr.piko.api.energy.SolarTier(500, () -> 7));
    public static final DeferredRegister<fr.piko.api.pipe.PipeTier> PIPE_TIERS = DeferredRegister.create(PikoRegistries.PIPE_TIER_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.pipe.PipeTier, fr.piko.api.pipe.PipeTier> WIDE_PIPE =
            PIPE_TIERS.register("wide", () -> new fr.piko.api.pipe.PipeTier(4, 0.2f, 123, 2_000));
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_BATTERY =
            BLOCKS.register("test_battery", () -> fr.piko.api.energy.PikoEnergyBlocks.battery(SMALL_BATTERY));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.BlockItem> TEST_BATTERY_ITEM =
            ITEMS.registerSimpleBlockItem(TEST_BATTERY, new Item.Properties().stacksTo(1));
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_SOLAR =
            BLOCKS.register("test_solar", () -> fr.piko.api.energy.PikoEnergyBlocks.solarPanel(TEST_SOLAR_TIER));
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_ITEM_PIPE =
            BLOCKS.register("test_item_pipe", () -> fr.piko.api.energy.PikoEnergyBlocks.itemPipe(WIDE_PIPE));
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_FLUID_PIPE =
            BLOCKS.register("test_fluid_pipe", () -> fr.piko.api.energy.PikoEnergyBlocks.fluidPipe(WIDE_PIPE));
    /** Le bac d'essai des cartes de vitesse ({@link TestBin}) : une case, des milliers d'objets, une pile par prise. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block> TEST_BIN =
            BLOCKS.registerSimpleBlock("test_bin", net.minecraft.world.level.block.state.BlockBehaviour.Properties.of());
    public static final DeferredRegister<fr.piko.api.forge.ForgeHeatSource> FORGE_HEAT_SOURCES =
            DeferredRegister.create(PikoRegistries.FORGE_HEAT_SOURCE_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.forge.ForgeHeatSource, fr.piko.api.forge.ForgeHeatSource> TEST_HEATER_SOURCE =
            FORGE_HEAT_SOURCES.register("test_heater", () -> new fr.piko.api.forge.ForgeHeatSource.Block(TEST_HEATER, (level, pos) -> 2));
    /** Le gaz de chauffe d'essai attise la forge : 1 mB/t, +100 degres, seulement avec un chauffage. */
    public static final DeferredHolder<fr.piko.api.forge.ForgeHeatSource, fr.piko.api.forge.ForgeHeatSource> TEST_GAS_SOURCE =
            FORGE_HEAT_SOURCES.register("test_heat_gas", () -> new fr.piko.api.forge.ForgeHeatSource.Fluid(PikoTestContent.TEST_HEAT_GAS, 1, 0, 100));
    public static final DeferredRegister<fr.piko.api.reactor.ReactorModifier> REACTOR_MODIFIERS =
            DeferredRegister.create(PikoRegistries.REACTOR_MODIFIER_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.reactor.ReactorModifier, fr.piko.api.reactor.ReactorModifier> TEST_STABILIZER_MODIFIER =
            REACTOR_MODIFIERS.register("test_stabilizer", () -> new fr.piko.api.reactor.ReactorModifier(TEST_STABILIZER));

    private static final class TestStabilizerBlock extends net.minecraft.world.level.block.Block {
        TestStabilizerBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected void onPlace(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
                net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState oldState, boolean moved) {
            super.onPlace(state, level, pos, oldState, moved);
            fr.piko.api.reactor.PikoReactors.hullChanged(level, pos, oldState, state);
        }

        @Override
        protected void onRemove(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
                net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState newState, boolean moved) {
            super.onRemove(state, level, pos, newState, moved);
            fr.piko.api.reactor.PikoReactors.hullChanged(level, pos, state, newState);
        }
    }

    /** Une valeur d'ecran d'essai que l'evenement du reacteur pose (la stabilite d'un addon). */
    public static final DeferredRegister<fr.piko.api.menu.GuiValueType> GUI_VALUES = DeferredRegister.create(PikoRegistries.GUI_VALUE_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.menu.GuiValueType, fr.piko.api.menu.GuiValueType> STABILITY =
            GUI_VALUES.register("stability", fr.piko.api.menu.GuiValueType::new);

    /**
     * Les ecouteurs d'essai du reacteur, par position absolue du controleur : chaque GameTest pose le sien pour son reacteur (sa position
     * lui est propre pendant la partie d'essai), sans gener les autres tests qui tournent en meme temps.
     */
    public static final java.util.Map<net.minecraft.core.BlockPos, java.util.function.Consumer<fr.piko.api.reactor.ReactorTickEvent>> REACTOR_TICKS =
            new java.util.concurrent.ConcurrentHashMap<>();
    public static final java.util.Map<net.minecraft.core.BlockPos, java.util.function.Consumer<fr.piko.api.reactor.ReactorButtonEvent>> REACTOR_BUTTONS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Une cellule de reacteur d'essai : energie x4, vapeur x1, duree x0,5. */
    public static final DeferredItem<Item> TEST_CELL = ITEMS.registerSimpleItem("test_cell");
    public static final DeferredRegister<fr.piko.api.reactor.ReactorFuel> REACTOR_FUELS =
            DeferredRegister.create(PikoRegistries.REACTOR_FUEL_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.reactor.ReactorFuel, fr.piko.api.reactor.ReactorFuel> TEST_CELL_FUEL =
            REACTOR_FUELS.register("test_cell", () -> new fr.piko.api.reactor.ReactorFuel(TEST_CELL, 4, 1, 0.5));

    private static final class FixedPatternItem extends Item implements PatternItem {
        FixedPatternItem(Properties properties) {
            super(properties);
        }

        @Override
        public PikoPattern pattern(ItemStack stack) {
            return new PikoPattern() {
                @Override
                public PatternType type() {
                    return FIXED.get();
                }

                @Override
                public List<PatternStack> inputs() {
                    return List.of(new PatternStack.Item(new ItemStack(Items.IRON_ORE), 1));
                }

                @Override
                public List<PatternStack> outputs() {
                    return List.of(new PatternStack.Item(new ItemStack(Items.RAW_IRON), 1));
                }
            };
        }
    }

    public static final DeferredRegister<ResourceKind<?>> RESOURCE_KINDS = DeferredRegister.create(PikoRegistries.RESOURCE_KIND_KEY, NAMESPACE);
    /** Un type de ressource d'essai : des mots. */
    // son codec refuse les mots en « ! » : pour essayer une valeur qui ne s'ecrit pas
    public static final DeferredHolder<ResourceKind<?>, ResourceKind<String>> WORD = RESOURCE_KINDS.register("word", () -> new ResourceKind<>(
            com.mojang.serialization.Codec.STRING.validate(word -> word.startsWith("!")
                    ? com.mojang.serialization.DataResult.error(() -> "mot refuse : " + word)
                    : com.mojang.serialization.DataResult.success(word)),
            net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8) {
        @Override
        public net.minecraft.network.chat.Component name(String value) {
            return net.minecraft.network.chat.Component.literal(value);
        }

        @Override
        public ItemStack icon(String value) {
            return new ItemStack(Items.PAPER);
        }
    });

    public static final DeferredRegister<DiskType<?>> DISK_TYPES = DeferredRegister.create(PikoRegistries.DISK_TYPE_KEY, NAMESPACE);
    /** Un disque de mots ; il refuse le mot vide. */
    public static final DeferredHolder<DiskType<?>, DiskType<String>> WORD_DISK_TYPE = DISK_TYPES.register("word_disk", () -> new DiskType<>(WORD) {
        @Override
        public boolean accepts(String value) {
            return !value.isEmpty();
        }
    });
    /** Le disque de mots, d'une capacite de 100. */
    public static final DeferredItem<Item> WORD_DISK = ITEMS.register("word_disk", () -> new WordDiskItem(new Item.Properties().stacksTo(1)));

    private static final class WordDiskItem extends Item implements PikoDiskItem {
        WordDiskItem(Properties properties) {
            super(properties);
        }

        @Override
        public DiskType<?> diskType() {
            return WORD_DISK_TYPE.get();
        }

        @Override
        public long capacity(ItemStack stack) {
            return 100;
        }
    }

    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, NAMESPACE);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NAMESPACE);
    /** Un gaz d'addon : la carte du pack piko_test_pack le dit gaz. */
    public static final DeferredHolder<Fluid, FlowingFluid> TEST_GAS = fluid("test_gas", -1000);
    /** Un metal d'addon en fusion : la carte du pack piko_test_pack le coule en emeraude avec le moule a lingot. */
    public static final DeferredHolder<Fluid, FlowingFluid> TEST_METAL = fluid("test_metal", 3000);
    /** Un gaz qui attise la forge (source de chaleur d'essai) ; a part du gaz d'essai, que l'alliage d'essai consomme. */
    public static final DeferredHolder<Fluid, FlowingFluid> TEST_HEAT_GAS = fluid("test_heat_gas", -1000);

    /** Un liquide sans seau ni bloc : son type, sa source et son ecoulement. */
    @SuppressWarnings("unchecked")
    private static DeferredHolder<Fluid, FlowingFluid> fluid(String id, int density) {
        DeferredHolder<FluidType, FluidType> type = FLUID_TYPES.register(id, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid_type." + NAMESPACE + "." + id).density(density)));
        DeferredHolder<Fluid, FlowingFluid>[] source = new DeferredHolder[1];
        DeferredHolder<Fluid, FlowingFluid>[] flowing = new DeferredHolder[1];
        java.util.function.Supplier<BaseFlowingFluid.Properties> properties = () -> new BaseFlowingFluid.Properties(type, source[0], flowing[0]);
        source[0] = FLUIDS.register(id, () -> new BaseFlowingFluid.Source(properties.get()));
        flowing[0] = FLUIDS.register("flowing_" + id, () -> new BaseFlowingFluid.Flowing(properties.get()));
        return source[0];
    }

    /** Le pack de donnees d'essai (caracteristiques des liquides d'essai), toujours actif sur le serveur de GameTests. */
    private static void addTestPack(AddPackFindersEvent event) {
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath(fr.piko.Piko.MOD_ID, "piko_test_pack"), PackType.SERVER_DATA,
                Component.literal("Piko test"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    /** Impregnations et combinaison d'essai : une a catalyseur (sac d'encre luisante), une a l'eau, et leur combinaison avec Echo. */
    public static final DeferredRegister<fr.piko.api.infusion.InfusionType> INFUSIONS =
            DeferredRegister.create(fr.piko.api.PikoRegistries.INFUSION_KEY, NAMESPACE);
    public static final DeferredRegister<fr.piko.api.infusion.InfusionCombo> INFUSION_COMBOS =
            DeferredRegister.create(fr.piko.api.PikoRegistries.INFUSION_COMBO_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.infusion.InfusionType, fr.piko.api.infusion.InfusionType> TEST_GLOW =
            INFUSIONS.register("test_glow", () -> fr.piko.api.infusion.InfusionType.withCatalyst(0xFF7FFFD4,
                    fr.piko.api.infusion.InfusionTarget.TOOL, () -> net.minecraft.world.item.Items.GLOW_INK_SAC)
                    .enchant(net.minecraft.world.item.enchantment.Enchantments.LOOTING, 1)
                    .effect(new fr.piko.api.infusion.InfusionEffect() {
                        @Override
                        public void attributes(net.neoforged.neoforge.event.ItemAttributeModifierEvent event) {
                            event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, "glow"), 2,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
                        }
                    }));
    public static final DeferredHolder<fr.piko.api.infusion.InfusionType, fr.piko.api.infusion.InfusionType> TEST_WET =
            INFUSIONS.register("test_wet", () -> fr.piko.api.infusion.InfusionType.withFluid(0xFF3F76E4,
                    fr.piko.api.infusion.InfusionTarget.ALL, () -> net.minecraft.world.level.material.Fluids.WATER, 100));
    public static final DeferredHolder<fr.piko.api.infusion.InfusionCombo, fr.piko.api.infusion.InfusionCombo> TEST_PAIR =
            INFUSION_COMBOS.register("test_pair", () -> new fr.piko.api.infusion.InfusionCombo(TEST_GLOW.getId(), fr.piko.Piko.id("echo"),
                    new fr.piko.api.infusion.InfusionEffect() {
                        @Override
                        public void attributes(net.neoforged.neoforge.event.ItemAttributeModifierEvent event) {
                            event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, "pair"), 1,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
                        }
                    }));

    /** Combinaison d'essai dont la seconde moitie (piko_test:absent) n'est jamais enregistree : elle doit rester inerte. */
    public static final DeferredHolder<fr.piko.api.infusion.InfusionCombo, fr.piko.api.infusion.InfusionCombo> TEST_GHOST_PAIR =
            INFUSION_COMBOS.register("test_ghost_pair", () -> new fr.piko.api.infusion.InfusionCombo(fr.piko.Piko.id("echo"),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, "absent"),
                    new fr.piko.api.infusion.InfusionEffect() {
                        @Override
                        public void attributes(net.neoforged.neoforge.event.ItemAttributeModifierEvent event) {
                            event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, "ghost"), 1,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
                        }
                    }));

    /** Module Nova d'essai : bottes, niveau 2, 3 FE/t par niveau ; son rappel tick note le niveau recu par joueur. */
    public static final DeferredItem<Item> TEST_MODULE = ITEMS.registerSimpleItem("test_module");
    public static final DeferredItem<Item> BOW_TIE_SMALL = ITEMS.registerSimpleItem("bow_tie_small");
    public static final DeferredItem<Item> BOW_TIE_LARGE = ITEMS.registerSimpleItem("bow_tie_large");
    /** Ce que le rappel tick du noeud a recu en dernier, par chat. */
    public static final java.util.Map<java.util.UUID, Integer> TEST_BOW_TIE_TICKS = new java.util.concurrent.ConcurrentHashMap<>();
    /** Ce que le rappel shoulderTick du noeud a recu en dernier, par maitre. */
    public static final java.util.Map<java.util.UUID, Integer> TEST_BOW_TIE_SHOULDER = new java.util.concurrent.ConcurrentHashMap<>();
    public static final DeferredRegister<fr.piko.api.pikocat.PikoCatUpgrade> PIKOCAT_UPGRADES =
            DeferredRegister.create(PikoRegistries.PIKOCAT_UPGRADE_KEY, NAMESPACE);
    /** Un noeud papillon a deux niveaux (petit, grand). */
    public static final DeferredHolder<fr.piko.api.pikocat.PikoCatUpgrade, fr.piko.api.pikocat.PikoCatUpgrade> TEST_BOW_TIE =
            PIKOCAT_UPGRADES.register("bow_tie", () -> new fr.piko.api.pikocat.PikoCatUpgrade(java.util.List.of(BOW_TIE_SMALL, BOW_TIE_LARGE),
                    new fr.piko.api.pikocat.PikoCatUpgradeEffect() {
                        @Override
                        public void tick(net.minecraft.world.entity.TamableAnimal cat, int level) {
                            TEST_BOW_TIE_TICKS.put(cat.getUUID(), level);
                        }

                        @Override
                        public void shoulderTick(net.minecraft.world.entity.player.Player owner, int level) {
                            TEST_BOW_TIE_SHOULDER.put(owner.getUUID(), level);
                        }
                    }));

    public static final DeferredRegister<fr.piko.api.stellaria.AstrolabeTarget> ASTROLABE_TARGETS =
            DeferredRegister.create(PikoRegistries.ASTROLABE_TARGET_KEY, NAMESPACE);
    /** Une cible d'addon sans dimension : le village des plaines, cherche partout. */
    public static final DeferredHolder<fr.piko.api.stellaria.AstrolabeTarget, fr.piko.api.stellaria.AstrolabeTarget> TEST_VILLAGE =
            ASTROLABE_TARGETS.register("village", () -> new fr.piko.api.stellaria.AstrolabeTarget(
                    net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_PLAINS, 8, null, fr.piko.api.stellaria.AstrolabeAim.NONE));

    public static final java.util.Map<java.util.UUID, Integer> TEST_GLIDE_TICKS = new java.util.concurrent.ConcurrentHashMap<>();
    public static final DeferredRegister<fr.piko.api.nova.NovaModule> NOVA_MODULES =
            DeferredRegister.create(fr.piko.api.PikoRegistries.NOVA_MODULE_KEY, NAMESPACE);
    public static final DeferredHolder<fr.piko.api.nova.NovaModule, fr.piko.api.nova.NovaModule> TEST_GLIDE = NOVA_MODULES.register("test_glide",
            () -> new fr.piko.api.nova.NovaModule(net.minecraft.world.entity.EquipmentSlot.FEET, 2, 3, true, 0xFF7FD4FF, TEST_MODULE,
                    new fr.piko.api.nova.NovaModuleEffect() {
                        @Override
                        public void tick(net.minecraft.world.entity.player.Player player, int level) {
                            TEST_GLIDE_TICKS.put(player.getUUID(), level);
                        }
                    }));

    private PikoTestContent() {}

    public static void register(IEventBus modBus) {
        if (ENABLED) {
            // avant le reste : ses rappels fautifs passent avant leurs voisins
            PikoTestFaults.register(modBus);
            ADAPTERS.register(modBus);
            PATTERN_TYPES.register(modBus);
            ITEMS.register(modBus);
            RESOURCE_KINDS.register(modBus);
            DISK_TYPES.register(modBus);
            REACTOR_FUELS.register(modBus);
            BLOCKS.register(modBus);
            REACTOR_MODIFIERS.register(modBus);
            FORGE_HEAT_SOURCES.register(modBus);
            GUI_VALUES.register(modBus);
            CABLE_TIERS.register(modBus);
            BATTERY_TIERS.register(modBus);
            SOLAR_TIERS.register(modBus);
            PIPE_TIERS.register(modBus);
            INFUSIONS.register(modBus);
            INFUSION_COMBOS.register(modBus);
            NOVA_MODULES.register(modBus);
            ASTROLABE_TARGETS.register(modBus);
            PIKOCAT_UPGRADES.register(modBus);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((fr.piko.api.reactor.ReactorTickEvent event) -> {
                var listener = REACTOR_TICKS.get(event.view().pos());
                if (listener != null) {
                    listener.accept(event);
                }
            });
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((fr.piko.api.reactor.ReactorButtonEvent event) -> {
                var listener = REACTOR_BUTTONS.get(event.view().pos());
                if (listener != null) {
                    listener.accept(event);
                }
            });
            FLUID_TYPES.register(modBus);
            FLUIDS.register(modBus);
            modBus.addListener(PikoTestContent::addTestPack);
            modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> event.registerBlock(
                    Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> TestBin.at(pos), TEST_BIN.get()));
        }
    }
}
