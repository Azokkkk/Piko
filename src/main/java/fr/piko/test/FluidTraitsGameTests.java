package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.fluid.FluidTraits;
import fr.piko.chem.ElectrolyzerBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.CastingTableBlockEntity;
import fr.piko.forge.ForgeRecipes;
import fr.piko.menu.GuiValue;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.SideMode;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** La carte de donnees piko:fluid_traits : les liquides de Piko, ceux d'un addon (contenu d'essai), les gaz, le moulage et les jauges. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class FluidTraitsGameTests {
    /** La datagen donne a chaque liquide de Piko les caracteristiques de son enumeration. */
    @GameTest(template = "empty")
    public static void pikoFluidsHaveTheirTraits(GameTestHelper helper) {
        for (PikoFluid fluid : PikoFluid.values()) {
            FluidTraits traits = FluidTraits.of(PikoFluids.get(fluid).source().get());
            helper.assertTrue(traits != null, "la carte connait " + fluid.id());
            helper.assertTrue(fluid.traits().equals(traits), "la carte de " + fluid.id() + " suit l'enumeration : " + traits);
        }
        helper.succeed();
    }

    /** Un liquide qui coule a les caracteristiques de sa source. */
    @GameTest(template = "empty")
    public static void flowingHydrogenIsAGas(GameTestHelper helper) {
        helper.assertTrue(PikoFluids.isGas(new FluidStack(PikoFluids.get(PikoFluid.HYDROGEN).flowing().get(), 1)), "l'hydrogene qui coule est un gaz");
        helper.assertTrue(FluidTraits.of(PikoFluids.get(PikoFluid.HYDROGEN).flowing().get()) != null, "la carte lit la source");
        helper.assertFalse(PikoFluids.isGas(new FluidStack(Fluids.WATER, 1)), "l'eau n'est pas un gaz");
        helper.succeed();
    }

    private static final BlockPos LEFT = new BlockPos(0, 1, 1);
    private static final BlockPos MIDDLE = new BlockPos(1, 1, 1);
    private static final BlockPos RIGHT = new BlockPos(2, 1, 1);

    private static FluidStack testGas(int amount) {
        return new FluidStack(PikoTestContent.TEST_GAS.get(), amount);
    }

    private static FluidStack testMetal(int amount) {
        return new FluidStack(PikoTestContent.TEST_METAL.get(), amount);
    }

    /** Bonbonne de gaz d'addon -> tuyau a gaz (extraction) -> bonbonne vide. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void addonGasGoesThroughGasPipe(GameTestHelper helper) {
        helper.setBlock(LEFT, PikoBlocks.GAS_TANK.get());
        helper.setBlock(RIGHT, PikoBlocks.GAS_TANK.get());
        TankBlockEntity source = helper.getBlockEntity(LEFT);
        TankBlockEntity target = helper.getBlockEntity(RIGHT);
        helper.assertTrue(source.tank().fill(testGas(5_000), IFluidHandler.FluidAction.EXECUTE) == 5_000, "la bonbonne prend le gaz d'addon");
        helper.setBlock(MIDDLE, PikoBlocks.COPPER_GAS_PIPE.get());
        PipeBlock pipe = (PipeBlock) PikoBlocks.COPPER_GAS_PIPE.get();
        pipe.refresh(helper.getLevel(), helper.absolutePos(MIDDLE));
        pipe.setMode(helper.getLevel(), helper.absolutePos(MIDDLE), Direction.WEST, SideMode.EXTRACT);
        helper.succeedWhen(() -> helper.assertTrue(target.tank().getFluid().is(PikoTestContent.TEST_GAS.get())
                && target.tank().getFluidAmount() > 500, "le gaz d'addon passe d'une bonbonne a l'autre"));
    }

    /** Un reservoir de liquide refuse le gaz d'addon. */
    @GameTest(template = "empty")
    public static void addonGasStaysOutOfLiquidTank(GameTestHelper helper) {
        helper.setBlock(LEFT, PikoBlocks.TANK.get());
        TankBlockEntity liquid = helper.getBlockEntity(LEFT);
        helper.assertTrue(liquid.tank().fill(testGas(1_000), IFluidHandler.FluidAction.SIMULATE) == 0, "le reservoir refuse le gaz d'addon");
        helper.assertTrue(liquid.tank().fill(testMetal(1_000), IFluidHandler.FluidAction.SIMULATE) == 1_000, "il prend le metal d'addon");
        helper.succeed();
    }

    /** Le metal d'addon se coule en son lingot (une emeraude) avec le moule a lingot. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void addonMetalIsCast(GameTestHelper helper) {
        helper.setBlock(MIDDLE, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(MIDDLE);
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.INGOT_MOLD.get()));
        helper.assertTrue(table.tank().fill(testMetal(ForgeRecipes.INGOT), IFluidHandler.FluidAction.EXECUTE) == ForgeRecipes.INGOT,
                "la table prend un lingot de metal d'addon");
        helper.succeedWhen(() -> {
            helper.assertTrue(table.output().is(Items.EMERALD), "une emeraude coule");
            helper.assertTrue(table.tank().isEmpty(), "le metal est consomme");
        });
    }

    /** Sans moulage dans ses caracteristiques (ni recette), le gaz d'addon n'entre pas dans la table, meme avec le moule a lingot. */
    @GameTest(template = "empty")
    public static void addonGasIsNotCast(GameTestHelper helper) {
        helper.setBlock(MIDDLE, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(MIDDLE);
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.INGOT_MOLD.get()));
        helper.assertTrue(table.tank().fill(testGas(ForgeRecipes.INGOT), IFluidHandler.FluidAction.EXECUTE) == 0, "pas de gaz a couler");
        helper.succeed();
    }

    /** La jauge de la table de moulage transmet le metal d'addon par son identifiant de registre. */
    @GameTest(template = "empty")
    public static void addonMetalShowsInTheGauge(GameTestHelper helper) {
        helper.setBlock(MIDDLE, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(MIDDLE);
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.INGOT_MOLD.get()));
        table.tank().fill(testMetal(ForgeRecipes.INGOT), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(GuiValue.fluidOf(table.guiValue(GuiValue.FLUID_KIND)) == PikoTestContent.TEST_METAL.get(), "la jauge montre le metal d'addon");
        helper.succeed();
    }

    /** Un electrolyseur vide montre toujours l'eau, l'hydrogene et l'oxygene dans ses trois jauges. */
    @GameTest(template = "empty")
    public static void electrolyzerGaugesKeepTheirGases(GameTestHelper helper) {
        helper.setBlock(MIDDLE, PikoBlocks.ELECTROLYZER.get());
        ElectrolyzerBlockEntity electrolyzer = helper.getBlockEntity(MIDDLE);
        helper.assertTrue(GuiValue.fluidOf(electrolyzer.guiValue(GuiValue.FLUID_KIND)) == Fluids.WATER, "jauge d'eau");
        helper.assertTrue(GuiValue.fluidOf(electrolyzer.guiValue(GuiValue.FLUID2_KIND)) == PikoFluids.get(PikoFluid.HYDROGEN).source().get(),
                "jauge d'hydrogene");
        helper.assertTrue(GuiValue.fluidOf(electrolyzer.guiValue(GuiValue.FLUID3_KIND)) == PikoFluids.get(PikoFluid.OXYGEN).source().get(),
                "jauge d'oxygene");
        helper.succeed();
    }
}
