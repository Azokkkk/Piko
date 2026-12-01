package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ResourceGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    @GameTest(template = "empty")
    public static void oreDropsRawStellarite(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.STELLARITE_ORE.get());
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(CENTER), helper.getLevel(),
                helper.absolutePos(CENTER), null, null, new ItemStack(Items.IRON_PICKAXE));

        helper.assertTrue(drops.size() == 1, "1 objet attendu, obtenu " + drops);
        helper.assertTrue(drops.getFirst().is(PikoItems.RAW_STELLARITE.get()) && drops.getFirst().getCount() == 1,
                "1 Stellarite brute attendue, obtenu " + drops);
        helper.succeed();
    }
}
