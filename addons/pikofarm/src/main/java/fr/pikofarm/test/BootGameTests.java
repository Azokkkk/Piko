package fr.pikofarm.test;

import fr.piko.api.PikoApi;
import fr.pikofarm.PikoFarm;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public class BootGameTests {
    @GameTest(template = "empty")
    public static void pikoAndAddonAreLoaded(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("piko"), "Piko doit etre charge");
        helper.assertTrue(ModList.get().isLoaded(PikoFarm.MOD_ID), "PikoFarm doit etre charge");
        helper.assertTrue(PikoFarm.apiAtLeast(PikoApi.VERSION, PikoFarm.MIN_API), "API trop ancienne : " + PikoApi.VERSION);
        helper.succeed();
    }
}
