package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.boss.PikoBossRewards;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.boss.archon.Archon;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les recompenses des boss tirees de leurs tables de butin (piko:boss_rewards/*), completees par les modificateurs des addons. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class BossRewardGameTests {
    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static List<ItemStack> pikoOnly(List<ItemStack> stacks) {
        return stacks.stream().filter(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Piko.MOD_ID)).toList();
    }

    /** Les memes recompenses qu'avant : un halo et un trophee pour l'Archonte, un coeur du neant et un trophee pour le Leviathan. */
    @GameTest(template = "empty")
    public static void bossRewardTablesMatchTheOldRewards(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "boss_table");
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        VoidLeviathan leviathan = PikoEntities.VOID_LEVIATHAN.get().create(helper.getLevel());
        List<ItemStack> fromArchon = pikoOnly(archon.rollRewards(player));
        helper.assertTrue(fromArchon.size() == 2 && count(fromArchon, PikoItems.ARCHON_HALO.get()) == 1
                && count(fromArchon, PikoItems.ARCHON_TROPHY.get()) == 1, "Archonte : un halo et un trophee, pas " + fromArchon);
        List<ItemStack> fromLeviathan = leviathan.rollRewards(player);
        helper.assertTrue(fromLeviathan.size() == 3 && count(fromLeviathan, PikoItems.VOID_HEART.get()) == 1
                && count(fromLeviathan, PikoItems.LEVIATHAN_TROPHY.get()) == 1 && count(fromLeviathan, PikoItems.VOID_SCALE.get()) == 2,
                "Leviathan : un coeur, un trophee et deux ecailles, pas " + fromLeviathan);
        helper.assertTrue(archon.rewardTable().equals(PikoBossRewards.ARCHON) && leviathan.rewardTable().equals(PikoBossRewards.VOID_LEVIATHAN),
                "les tables de l'API");
        helper.succeed();
    }

    /** Un modificateur de butin global (celui du pack de test) ajoute une pomme doree aux recompenses de l'Archonte. */
    @GameTest(template = "empty")
    public static void lootModifierAddsToBossRewards(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "boss_modificateur");
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        List<ItemStack> rewards = archon.rollRewards(player);
        helper.assertTrue(count(rewards, Items.GOLDEN_APPLE) == 1, "une pomme doree ajoutee, pas " + rewards);
        helper.succeed();
    }

    /** Une table absente (retiree par un datapack) ne donne rien, sans erreur. */
    @GameTest(template = "empty")
    public static void missingRewardTableGivesNothing(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "boss_sans_table");
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        var absent = ResourceKey.create(Registries.LOOT_TABLE, Piko.id("boss_rewards/absente"));
        helper.assertTrue(StellariaBoss.roll(archon, absent, player).isEmpty(), "rien d'une table absente");
        helper.succeed();
    }

    /** Le tirage voit le joueur comme tireur direct, comme le butin d'un monstre qu'il a tue : une condition sur direct_attacker passe. */
    @GameTest(template = "empty")
    public static void rewardRollSeesTheDirectAttacker(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "boss_tireur");
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        var table = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("piko_test", "boss_direct_attacker"));
        List<ItemStack> rewards = StellariaBoss.roll(archon, table, player);
        helper.assertTrue(count(rewards, Items.DIAMOND) == 1, "un diamant pour le tireur direct, pas " + rewards);
        helper.succeed();
    }

    /** Le tirage compte la chance du joueur, comme le butin d'un monstre : un tirage bonus par point de chance. */
    @GameTest(template = "empty")
    public static void rewardRollUsesPlayerLuck(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper.getLevel(), "boss_chance");
        player.getAttribute(Attributes.LUCK).setBaseValue(1);
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        var table = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("piko_test", "boss_luck"));
        List<ItemStack> rewards = StellariaBoss.roll(archon, table, player);
        helper.assertTrue(count(rewards, Items.EMERALD) == 1, "une emeraude grace a la chance, pas " + rewards);
        helper.succeed();
    }
}
