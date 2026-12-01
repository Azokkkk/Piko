package fr.pikofarm.test;

import fr.piko.api.storage.NetworkStorage;
import fr.piko.api.storage.StackKey;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.logic.FactoryShape;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.factory.FactoryCatalysts;
import fr.pikofarm.machine.factory.UniversalFactoryBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchTree;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** L'usine universelle : sa forme de 5 x 5 x 5, ses consignes tenues par le reseau, ce qui la fait attendre. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryGameTests {
    static final BlockPos CENTER = new BlockPos(3, 3, 3);
    static final BlockPos CONTROLLER = new BlockPos(3, 3, 1);
    // contre le cable du reseau de la chambre (0, 2, 2) : le lecteur de disques et le serveur d'ADN
    private static final BlockPos DRIVE = new BlockPos(0, 2, 1);
    private static final BlockPos SERVER = new BlockPos(0, 2, 3);
    private static final ResourceLocation IRON = PikoFarm.id("iron");

    private FactoryGameTests() {}

    /** Le cube : coeurs stellaires aux coins et aux aretes, boitiers aux faces (une vitre a l'est), le controleur au nord. */
    static UniversalFactoryBlockEntity build(GameTestHelper helper) {
        for (BlockPos pos : FactoryShape.positions(CENTER)) {
            BlockState state = switch (FactoryShape.role(CENTER, pos)) {
                case CORE -> FarmBlocks.STELLAR_MACHINE_CORE.get().defaultBlockState();
                case FACE -> FarmBlocks.UNIVERSAL_FACTORY_CASING.get().defaultBlockState();
                default -> Blocks.AIR.defaultBlockState();
            };
            helper.setBlock(pos, state);
        }
        helper.setBlock(CENTER.east(2), FarmBlocks.CONTAINMENT_GLASS.get());
        helper.setBlock(CONTROLLER, FarmBlocks.UNIVERSAL_FACTORY.get().defaultBlockState().setValue(FusionChamberBlock.FACING, Direction.NORTH));
        return (UniversalFactoryBlockEntity) helper.getBlockEntity(CONTROLLER);
    }

    /** L'usine et son reseau : ordinateur central, recherche, lecteur de disques, serveur d'ADN au fer ; son energie pleine a chaque tick. */
    static UniversalFactoryBlockEntity factory(GameTestHelper helper, boolean pikoTechnology) {
        UniversalFactoryBlockEntity factory = build(helper);
        if (pikoTechnology) {
            FusionGameTests.network(helper, ResearchTree.PIKO_TECHNOLOGY);
        } else {
            FusionGameTests.network(helper);
        }
        FarmTestNetworks.addDrive(helper, DRIVE);
        DnaServerGameTests.server(helper, SERVER, true, new Dna(IRON, 60));
        helper.onEachTick(() -> factory.getEnergy().setStored(factory.getEnergy().getMaxEnergyStored()));
        return factory;
    }

    private static NetworkStorage network(GameTestHelper helper) {
        return helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(FusionGameTests.NET_CABLE));
    }

    private static long count(GameTestHelper helper, ItemStack stack) {
        NetworkStorage network = network(helper);
        return network == null ? -1 : network.counts().getOrDefault(new StackKey(stack), 0L);
    }

    private static ItemStack iron() {
        return ResourceCatalog.get().product(IRON);
    }

    private static ItemStack matter() {
        return new ItemStack(FarmItems.RAW_MATTER.get());
    }

    /** Dans le reseau : de la matiere brute, un catalyseur de carbone neuf, du fer. */
    private static void stock(GameTestHelper helper, int matter, int iron) {
        NetworkStorage network = network(helper);
        helper.assertTrue(network != null && network.isActive(), "le reseau est actif");
        if (matter > 0) {
            network.insert(matter().copyWithCount(matter), false);
        }
        network.insert(new ItemStack(FarmItems.CARBON_CATALYST.get()), false);
        if (iron > 0) {
            network.insert(iron().copyWithCount(iron), false);
        }
    }

    /** La consigne {@code order} : la fiole de fer en filtre, et {@code target} reglee par le bouton +1 du joueur. */
    private static void order(GameTestHelper helper, UniversalFactoryBlockEntity factory, int order, int target) {
        factory.items().setStackInSlot(order, FusionGameTests.vial("iron", 60));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < target; i++) {
            helper.assertTrue(factory.menuButton(player, UniversalFactoryBlockEntity.button(order, 1)), "le bouton +1");
        }
    }

    /** le premier defaut se nomme, coeur, face ou dedans ; le cube complet se forme. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void factoryNamesItsFirstDefect(GameTestHelper helper) {
        UniversalFactoryBlockEntity factory = build(helper);
        BlockPos corner = new BlockPos(1, 1, 1), face = new BlockPos(1, 3, 3);
        helper.setBlock(corner, Blocks.AIR);
        ChamberGameTests.defect(helper, factory, "gui.pikofarm.chamber.defect.core", corner);
        helper.setBlock(corner, FarmBlocks.STELLAR_MACHINE_CORE.get());
        helper.setBlock(face, Blocks.STONE);
        ChamberGameTests.defect(helper, factory, "gui.pikofarm.factory.defect.face", face);
        helper.setBlock(face, FarmBlocks.UNIVERSAL_FACTORY_CASING.get());
        helper.setBlock(CENTER, Blocks.STONE);
        ChamberGameTests.defect(helper, factory, "gui.pikofarm.factory.defect.inside", CENTER);
        helper.setBlock(CENTER, Blocks.AIR);
        helper.assertTrue(factory.validate().isEmpty() && factory.formed(), "le cube complet se forme");
        helper.succeed();
    }

    /** consigne de 10 fers, le reseau en a 8 ; l'usine en fait 2 (2 matieres chacun) puis s'arrete, sans jamais depasser. */
    @GameTest(template = "empty7", timeoutTicks = 700)
    public static void factoryKeepsIronStocked(GameTestHelper helper) {
        UniversalFactoryBlockEntity factory = factory(helper, true);
        long[] reached = {-1};
        helper.runAtTickTime(10, () -> {
            stock(helper, 16, 8);
            order(helper, factory, 0, 10);
        });
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick <= 10) {
                return;
            }
            long iron = count(helper, iron());
            helper.assertTrue(iron <= 10, "jamais plus que la consigne : " + iron);
            if (iron == 10 && reached[0] < 0) {
                reached[0] = tick;
            }
            if (reached[0] >= 0 && tick >= reached[0] + 150) {
                helper.assertValueEqual(count(helper, matter()), 12L, "2 matieres par fer");
                helper.assertValueEqual(factory.orderStatus(0), UniversalFactoryBlockEntity.ORDER_REACHED, "la consigne est atteinte");
                helper.succeed();
            }
        });
    }

    /** Review Focus 3 : sans matiere, rien n'est pris (ni fer fait, ni catalyseur entame) ; la consigne attend et dit pourquoi. */
    @GameTest(template = "empty7", timeoutTicks = 400)
    public static void factoryOrderWaitsForMatter(GameTestHelper helper) {
        UniversalFactoryBlockEntity factory = factory(helper, true);
        helper.runAtTickTime(10, () -> {
            stock(helper, 0, 8);
            order(helper, factory, 0, 10);
        });
        helper.runAtTickTime(250, () -> {
            helper.assertValueEqual(factory.orderStatus(0), UniversalFactoryBlockEntity.ORDER_NO_MATTER, "matiere manquante");
            helper.assertValueEqual(count(helper, iron()), 8L, "rien n'est fait");
            helper.assertValueEqual(count(helper, new ItemStack(FarmItems.CARBON_CATALYST.get())), 1L, "le catalyseur n'est pas entame");
            helper.succeed();
        });
    }

    /** sans la Technologie Piko, l'usine attend et le dit ; rien n'est fait. */
    @GameTest(template = "empty7", timeoutTicks = 400)
    public static void factoryNeedsPikoTechnology(GameTestHelper helper) {
        UniversalFactoryBlockEntity factory = factory(helper, false);
        helper.runAtTickTime(10, () -> {
            stock(helper, 16, 8);
            order(helper, factory, 0, 10);
        });
        helper.runAtTickTime(250, () -> {
            helper.assertValueEqual(factory.state(), UniversalFactoryBlockEntity.STATE_RESEARCH, "la Technologie Piko manque");
            helper.assertValueEqual(count(helper, iron()), 8L, "rien n'est fait");
            helper.succeed();
        });
    }

    /** Formee, l'usine prend son energie par sa coque (boitier, vitre, coeur) ; defaite, plus rien. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void factoryShellTakesEnergy(GameTestHelper helper) {
        UniversalFactoryBlockEntity factory = build(helper);
        helper.assertTrue(factory.validate().isEmpty(), "formee");
        for (BlockPos shell : List.of(new BlockPos(1, 3, 3), CENTER.east(2), new BlockPos(1, 1, 1))) {
            IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(shell), Direction.WEST);
            helper.assertTrue(energy != null && energy.receiveEnergy(1000, false) == 1000, "la coque prend l'energie en " + shell);
        }
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
        factory.validate();
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(new BlockPos(1, 3, 3)),
                Direction.WEST) == null, "defaite, plus rien");
        helper.succeed();
    }

    /** Un catalyseur use de {@code damage} points. */
    private static ItemStack worn(Item item, int damage) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    private static int mostWorn(FactoryCatalysts catalysts, Item item) {
        return catalysts.mostWorn(item).map(ItemStack::getDamageValue).orElse(-1);
    }

    /** Revue finale : les catalyseurs se lisent une fois par relecture, dans le compte du reseau ; le plus use d'abord, a jour apres chaque usage. */
    @GameTest(template = "empty")
    public static void catalystTableKeepsTheMostWornFirst(GameTestHelper helper) {
        Item stellar = FarmItems.STELLAR_CATALYST.get();
        Map<StackKey, Long> stock = new HashMap<>(Map.of(new StackKey(new ItemStack(stellar)), 3L, new StackKey(worn(stellar, 5)), 1L,
                new StackKey(worn(stellar, 15)), 1L, new StackKey(new ItemStack(Items.DIAMOND)), 64L));
        FactoryCatalysts catalysts = new FactoryCatalysts(stock);
        helper.assertValueEqual(mostWorn(catalysts, stellar), 15, "le plus use d'abord");
        helper.assertValueEqual(catalysts.mostWorn(stellar).orElseThrow().getCount(), 1, "un exemplaire");
        helper.assertTrue(catalysts.mostWorn(FarmItems.QUANTUM_CATALYST.get()).isEmpty(), "aucun catalyseur quantique");
        // le 15 casse a l'usage (16 usages) : le suivant est le 5, qui revient a 6
        catalysts.used(worn(stellar, 15), ItemStack.EMPTY);
        helper.assertValueEqual(mostWorn(catalysts, stellar), 5, "puis le 5");
        catalysts.used(worn(stellar, 5), worn(stellar, 6));
        helper.assertValueEqual(mostWorn(catalysts, stellar), 6, "le 5 use devient 6");
        // les trois neufs restent entiers tant qu'un use reste
        catalysts.used(worn(stellar, 6), ItemStack.EMPTY);
        helper.assertValueEqual(mostWorn(catalysts, stellar), 0, "les neufs en dernier");
        for (int i = 0; i < 3; i++) {
            catalysts.used(new ItemStack(stellar), ItemStack.EMPTY);
        }
        helper.assertTrue(catalysts.mostWorn(stellar).isEmpty(), "plus aucun catalyseur stellaire");
        helper.succeed();
    }
}
