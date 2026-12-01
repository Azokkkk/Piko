package fr.piko.test;

import fr.piko.Piko;
import fr.piko.compat.create.CreateCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests de la compat Create. Aucune classe Create n'est importee ici : sans Create, chaque test reussit
 * immediatement (ce qui verifie au passage que le mod tourne sans Create).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class CreateCompatGameTests {
    private static BlockState block(String id, Direction facing) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState().setValue(BlockStateProperties.FACING, facing);
    }

    @GameTest(template = "empty")
    public static void dynamoMakesEnergyFromRotation(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        BlockPos motor = new BlockPos(0, 1, 1);
        BlockPos dynamo = new BlockPos(1, 1, 1);
        helper.setBlock(motor, block("create:creative_motor", Direction.EAST));
        helper.setBlock(dynamo, block("piko:kinetic_dynamo", Direction.WEST));
        helper.succeedWhen(() -> {
            IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(dynamo), Direction.UP);
            helper.assertTrue(energy != null, "la dynamo expose de l'energie");
            helper.assertTrue(energy.getEnergyStored() > 0, "la dynamo doit produire avec un moteur creatif");
        });
    }

    @GameTest(template = "empty")
    public static void electricMotorSpinsWithEnergy(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        BlockPos battery = new BlockPos(0, 1, 1);
        BlockPos motor = new BlockPos(1, 1, 1);
        BlockPos shaft = new BlockPos(2, 1, 1);
        helper.setBlock(battery, block("piko:basic_battery", Direction.EAST));
        helper.setBlock(motor, block("piko:electric_motor", Direction.EAST));
        helper.setBlock(shaft, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:shaft")).defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        IEnergyStorage stored = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(battery), null);
        stored.receiveEnergy(100_000, false);
        helper.succeedWhen(() -> {
            float speed = helper.getBlockEntity(shaft).saveWithoutMetadata(helper.getLevel().registryAccess()).getFloat("Speed");
            helper.assertTrue(Math.abs(speed) == 128f, "l'arbre doit tourner a 128 tr/min, vitesse = " + speed);
        });
    }
}
