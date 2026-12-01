package fr.piko.test;

import com.mojang.serialization.MapCodec;
import fr.piko.api.PikoRegistries;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Contenu d'essai des rappels d'addon qui levent une exception, pour verifier que Piko les isole. Ceux qui tournent pour
 * tout le monde (PikoCat, Nova, butin des boss) ne levent que sur une entite qui a l'etiquette {@link #TAG} ; l'impregnation, le
 * chauffage et la cible ne servent que dans leurs tests. Enregistre avant {@link PikoTestContent} : ses entrees passent avant les
 * voisines (noeud papillon, module de vol), et un rappel fautif ne doit pas empecher le suivant.
 */
public final class PikoTestFaults {
    public static final String NAMESPACE = PikoTestContent.NAMESPACE;
    /** L'etiquette d'entite qui fait lever les rappels fautifs. */
    public static final String TAG = "piko_test_faulty";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NAMESPACE);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NAMESPACE);
    public static final DeferredRegister<fr.piko.api.pikocat.PikoCatUpgrade> PIKOCAT_UPGRADES =
            DeferredRegister.create(PikoRegistries.PIKOCAT_UPGRADE_KEY, NAMESPACE);
    public static final DeferredRegister<fr.piko.api.nova.NovaModule> NOVA_MODULES =
            DeferredRegister.create(PikoRegistries.NOVA_MODULE_KEY, NAMESPACE);
    public static final DeferredRegister<fr.piko.api.infusion.InfusionType> INFUSIONS =
            DeferredRegister.create(PikoRegistries.INFUSION_KEY, NAMESPACE);
    public static final DeferredRegister<fr.piko.api.forge.ForgeHeatSource> FORGE_HEAT_SOURCES =
            DeferredRegister.create(PikoRegistries.FORGE_HEAT_SOURCE_KEY, NAMESPACE);
    public static final DeferredRegister<fr.piko.api.stellaria.AstrolabeTarget> ASTROLABE_TARGETS =
            DeferredRegister.create(PikoRegistries.ASTROLABE_TARGET_KEY, NAMESPACE);
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, NAMESPACE);

    public static final DeferredItem<Item> FAULTY_COLLAR = ITEMS.registerSimpleItem("faulty_collar");
    public static final DeferredItem<Item> FAULTY_MODULE_ITEM = ITEMS.registerSimpleItem("faulty_module");
    public static final DeferredBlock<Block> FAULTY_HEATER = BLOCKS.registerSimpleBlock("faulty_heater", BlockBehaviour.Properties.of());

    /** Une amelioration du PikoCat dont tick et shoulderTick levent sur une entite etiquetee. */
    public static final DeferredHolder<fr.piko.api.pikocat.PikoCatUpgrade, fr.piko.api.pikocat.PikoCatUpgrade> FAULTY_CAT_UPGRADE =
            PIKOCAT_UPGRADES.register("faulty_collar", () -> new fr.piko.api.pikocat.PikoCatUpgrade(List.of(FAULTY_COLLAR),
                    new fr.piko.api.pikocat.PikoCatUpgradeEffect() {
                        @Override
                        public void tick(TamableAnimal cat, int level) {
                            fail(cat);
                        }

                        @Override
                        public void shoulderTick(Player owner, int level) {
                            fail(owner);
                        }
                    }));

    /** Un module Nova de bottes (1 niveau, 1 FE/t) dont drawing et tick levent sur un joueur etiquete. */
    public static final DeferredHolder<fr.piko.api.nova.NovaModule, fr.piko.api.nova.NovaModule> FAULTY_MODULE =
            NOVA_MODULES.register("faulty_module", () -> new fr.piko.api.nova.NovaModule(EquipmentSlot.FEET, 1, 1, true, 0xFFFF4040,
                    FAULTY_MODULE_ITEM, new fr.piko.api.nova.NovaModuleEffect() {
                        @Override
                        public boolean drawing(Player player) {
                            fail(player);
                            return true;
                        }

                        @Override
                        public void tick(Player player, int level) {
                            fail(player);
                        }
                    }));

    /** Une impregnation dont les rappels attributes et inventoryTick levent toujours. */
    public static final DeferredHolder<fr.piko.api.infusion.InfusionType, fr.piko.api.infusion.InfusionType> FAULTY_INFUSION =
            INFUSIONS.register("test_faulty", () -> fr.piko.api.infusion.InfusionType.withCatalyst(0xFFFF4040,
                    fr.piko.api.infusion.InfusionTarget.TOOL, () -> net.minecraft.world.item.Items.REDSTONE)
                    .effect(new fr.piko.api.infusion.InfusionEffect() {
                        @Override
                        public void attributes(net.neoforged.neoforge.event.ItemAttributeModifierEvent event) {
                            throw new IllegalStateException("piko_test faulty");
                        }

                        @Override
                        public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, Entity holder, int slot, boolean selected) {
                            throw new IllegalStateException("piko_test faulty");
                        }
                    }));

    /** Un chauffage de forge dont le compte leve toujours. */
    public static final DeferredHolder<fr.piko.api.forge.ForgeHeatSource, fr.piko.api.forge.ForgeHeatSource> FAULTY_HEATER_SOURCE =
            FORGE_HEAT_SOURCES.register("faulty_heater", () -> new fr.piko.api.forge.ForgeHeatSource.Block(FAULTY_HEATER,
                    (ServerLevel level, BlockPos pos) -> {
                        throw new IllegalStateException("piko_test faulty");
                    }));

    /** Une cible d'astrolabe dont le point vise leve toujours. */
    public static final DeferredHolder<fr.piko.api.stellaria.AstrolabeTarget, fr.piko.api.stellaria.AstrolabeTarget> FAULTY_TARGET =
            ASTROLABE_TARGETS.register("faulty_village", () -> new fr.piko.api.stellaria.AstrolabeTarget(BuiltinStructures.VILLAGE_PLAINS, 8, null,
                    (level, located) -> {
                        throw new IllegalStateException("piko_test faulty");
                    }));

    /** Le modificateur de butin piko_test:faulty, branche sur les recompenses de l'Archonte : leve pour un joueur etiquete. */
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<FaultyLootModifier>> FAULTY_LOOT =
            LOOT_MODIFIERS.register("faulty", () -> FaultyLootModifier.CODEC);

    private PikoTestFaults() {}

    private static void fail(Entity entity) {
        if (entity.getTags().contains(TAG)) {
            throw new IllegalStateException("piko_test faulty");
        }
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        PIKOCAT_UPGRADES.register(modBus);
        NOVA_MODULES.register(modBus);
        INFUSIONS.register(modBus);
        FORGE_HEAT_SOURCES.register(modBus);
        ASTROLABE_TARGETS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
    }

    public static final class FaultyLootModifier extends LootModifier {
        public static final MapCodec<FaultyLootModifier> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(
                instance -> codecStart(instance).apply(instance, FaultyLootModifier::new));

        public FaultyLootModifier(LootItemCondition[] conditions) {
            super(conditions);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            Entity player = context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER);
            if (player != null) {
                fail(player);
            }
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}
