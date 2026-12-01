package fr.piko.test;

import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.forge.InductionHeaterBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les sources de chaleur de la forge (piko:forge_heat_source) : la chaleur de Piko ne change pas, un addon ajoute ses blocs et ses liquides. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForgeHeatGameTests {
    private ForgeHeatGameTests() {}

    private static final BlockPos CONTROLLER = new BlockPos(3, 2, 1);

    /**
     * Forge d'un etage : sol 3x3 en y 1 (les {@code heaters} premieres cases sont le bloc {@code heater}, le reste en briques), murs en y 2,
     * controleur (3,2,1). Les chauffages a induction sont remplis d'energie si {@code powered}.
     */
    private static ForgeControllerBlockEntity forge(GameTestHelper helper, Block heater, int heaters, boolean powered) {
        int placed = 0;
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                BlockPos pos = new BlockPos(x, 1, z);
                helper.setBlock(pos, placed++ < heaters ? heater : PikoBlocks.FORGE_BRICKS.get());
                if (powered && helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof InductionHeaterBlockEntity induction) {
                    induction.getEnergy().setStored(20_000);
                }
            }
        }
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                if ((x == 1 || x == 5) != (z == 1 || z == 5)) {
                    helper.setBlock(new BlockPos(x, 2, z), PikoBlocks.FORGE_BRICKS.get());
                }
            }
        }
        helper.setBlock(CONTROLLER, PikoBlocks.FORGE_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(CONTROLLER);
    }

    private static int amount(ForgeControllerBlockEntity forge, net.minecraft.world.level.material.Fluid fluid) {
        return forge.fluids().stream().filter(stack -> stack.getFluid().isSame(fluid)).mapToInt(FluidStack::getAmount).sum();
    }

    /** La forge vise {@code target}, puis brule exactement {@code perTick} mB par tick du liquide lu par {@code amount} pendant 10 ticks. */
    private static void expect(GameTestHelper helper, ForgeControllerBlockEntity forge, int target, IntSupplier amount, int perTick) {
        int[] before = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(forge.targetTemperature() == target, "cible " + target + " : " + forge.targetTemperature()))
                .thenExecute(() -> before[0] = amount.getAsInt())
                .thenIdle(10)
                .thenExecute(() -> {
                    int burnt = before[0] - amount.getAsInt();
                    helper.assertTrue(burnt == 10 * perTick, perTick + " mB/t : " + burnt + " mB en 10 ticks");
                    helper.assertTrue(forge.targetTemperature() == target, "cible toujours " + target + " : " + forge.targetTemperature());
                })
                .thenSucceed();
    }

    private static net.minecraft.world.level.material.Fluid piko(PikoFluid fluid) {
        return PikoFluids.get(fluid).source().get();
    }

    /** Un chauffage alimente : 1 000 degres. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void pikoHeatOneHeater(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoBlocks.INDUCTION_HEATER.get(), 1, true);
        expect(helper, forge, 1000, () -> 0, 0);
    }

    /** Cinq chauffages alimentes : 2 600, ramenes a 2 400 degres. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void pikoHeatFiveHeaters(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoBlocks.INDUCTION_HEATER.get(), 5, true);
        expect(helper, forge, 2400, () -> 0, 0);
    }

    /** De l'hydrogene seul (chauffage sans energie) : un chauffage, 4 mB/t. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void pikoHeatHydrogen(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoBlocks.INDUCTION_HEATER.get(), 1, false);
        forge.addFluid(PikoFluids.get(PikoFluid.HYDROGEN).stack(2_000));
        expect(helper, forge, 1000, () -> amount(forge, piko(PikoFluid.HYDROGEN)), 4);
    }

    /** Un chauffage et du plasma : +800 degres, 1 mB/t. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void pikoHeatPlasma(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoBlocks.INDUCTION_HEATER.get(), 1, true);
        forge.addFluid(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(500));
        expect(helper, forge, 1800, () -> amount(forge, piko(PikoFluid.STELLAR_PLASMA)), 1);
    }

    /** Un chauffage et de l'oxygene : +300 degres, 2 mB/t. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void pikoHeatOxygen(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoBlocks.INDUCTION_HEATER.get(), 1, true);
        forge.addFluid(PikoFluids.get(PikoFluid.OXYGEN).stack(1_000));
        expect(helper, forge, 1300, () -> amount(forge, piko(PikoFluid.OXYGEN)), 2);
    }

    /** Le chauffage d'essai d'un addon vaut deux chauffages : la forge se forme sans chauffage a induction et vise 1 400 degres. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void addonHeatBlockCountsAsHeaters(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoTestContent.TEST_HEATER.get(), 1, false);
        expect(helper, forge, 1400, () -> 0, 0);
    }

    /** Le gaz de chauffe d'essai attise sans chauffer seul : il reste intact sans chauffage, puis brule (1 mB/t, +100) quand le chauffage a l'energie. */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void addonHeatFluidNeedsAHeater(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = forge(helper, PikoBlocks.INDUCTION_HEATER.get(), 1, false);
        forge.addFluid(new FluidStack(PikoTestContent.TEST_HEAT_GAS.get(), 1_000));
        int[] before = new int[1];
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(amount(forge, PikoTestContent.TEST_HEAT_GAS.get()) == 1_000, "intact sans chauffage : "
                            + amount(forge, PikoTestContent.TEST_HEAT_GAS.get()));
                    helper.assertTrue(forge.targetTemperature() == ForgeControllerBlockEntity.AMBIENT, "froide : " + forge.targetTemperature());
                    InductionHeaterBlockEntity heater = helper.getBlockEntity(new BlockPos(2, 1, 2));
                    heater.getEnergy().setStored(20_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(forge.targetTemperature() == 1100, "1 000 + 100 : " + forge.targetTemperature()))
                .thenExecute(() -> before[0] = amount(forge, PikoTestContent.TEST_HEAT_GAS.get()))
                .thenIdle(10)
                .thenExecute(() -> helper.assertTrue(before[0] - amount(forge, PikoTestContent.TEST_HEAT_GAS.get()) == 10, "1 mB/t : "
                        + (before[0] - amount(forge, PikoTestContent.TEST_HEAT_GAS.get()))))
                .thenSucceed();
    }
}
