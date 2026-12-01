package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.advancement.PikoAdvancements;
import fr.piko.stellaria.StellariaAdvancements;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les progres accordes par le code, dans tout espace de noms (fr.piko.api.advancement.PikoAdvancements). */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AdvancementApiGameTests {
    private static final ResourceLocation BY_CODE = ResourceLocation.fromNamespaceAndPath(PikoTestContent.NAMESPACE, "test_by_code");

    /** Un progres d'addon accroche a l'arbre de Piko s'accorde par son identifiant. */
    @GameTest(template = "empty")
    public static void addonAdvancementIsAwarded(GameTestHelper helper) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), "progres_addon");
        try {
            var holder = helper.getLevel().getServer().getAdvancements().get(BY_CODE);
            helper.assertTrue(holder != null, "le pack de test a charge " + BY_CODE);
            helper.assertTrue(holder.value().parent().orElseThrow().equals(PikoAdvancements.ROOT), "accroche a la racine de Piko");
            helper.assertFalse(PikoAdvancements.has(player, BY_CODE), "pas encore");
            PikoAdvancements.award(player, BY_CODE);
            helper.assertTrue(PikoAdvancements.has(player, BY_CODE), "accorde par le code");
        } finally {
            player.leave();
        }
        helper.succeed();
    }

    /** Un identifiant inconnu est ignore sans bruit, et has le dit absent. */
    @GameTest(template = "empty")
    public static void unknownAdvancementIsIgnored(GameTestHelper helper) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), "progres_inconnu");
        try {
            ResourceLocation absent = ResourceLocation.fromNamespaceAndPath("monaddon", "absent");
            PikoAdvancements.award(player, absent);
            helper.assertFalse(PikoAdvancements.has(player, absent), "un progres inconnu n'est jamais acquis");
        } finally {
            player.leave();
        }
        helper.succeed();
    }

    /** Les progres de Piko passent par l'API : StellariaAdvancements et PikoAdvancements disent la meme chose. */
    @GameTest(template = "empty")
    public static void pikoAdvancementsStillAwarded(GameTestHelper helper) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), "progres_piko");
        try {
            StellariaAdvancements.award(player, "vault");
            helper.assertTrue(PikoAdvancements.has(player, Piko.id("vault")), "piko:vault accorde");
            helper.assertTrue(StellariaAdvancements.has(player, "vault"), "et lu par l'ancien chemin");
        } finally {
            player.leave();
        }
        helper.succeed();
    }
}
