package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lot 5 : ce que font Mystical Agriculture et Productive Bees devient copiable, lu dans les recettes du serveur. Sans le mod, le test
 * verifie qu'aucune matiere de ferme n'apparait ; les modes {@code -Ppiko.mystical=true} et {@code -Ppiko.productivebees=true} le font
 * jouer.
 */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarmSourceGameTests {
    private FarmSourceGameTests() {}

    private static boolean loaded(String mod) {
        return ModList.get().isLoaded(mod);
    }

    @GameTest(template = "empty")
    public static void mysticalOakLog(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        ResourceLocation oak = PikoFarm.id("minecraft/oak_log");
        if (!loaded("mysticalagriculture")) {
            helper.assertTrue(catalog.definition(oak).isEmpty(), "sans Mystical, pas de buche copiable");
            helper.succeed();
            return;
        }
        ResourceDefinition log = catalog.definition(oak).orElse(null);
        helper.assertTrue(log != null, "la buche de chene de Mystical est copiable, " + catalog.ids().size() + " matieres");
        helper.assertValueEqual(log.rank(), 1, "rang de la buche (culture du palier 1)");
        // 16 buches pour 3 essences
        helper.assertValueEqual(log.count(), 5, "buches par cycle");
        helper.assertValueEqual(catalog.forItem(new ItemStack(Items.OAK_LOG)).orElse(null), oak, "la buche s'analyse");
        // le fer de Mystical reste celui de PikoFarm
        helper.assertTrue(catalog.definition(PikoFarm.id("minecraft/iron_ingot")).isEmpty(), "pas de second fer");
        helper.assertTrue(catalog.definition(PikoFarm.id("iron")).isPresent(), "le fer de PikoFarm");
        // un seau est un liquide : jamais une matiere
        helper.assertTrue(catalog.definition(PikoFarm.id("minecraft/water_bucket")).isEmpty(), "pas de seau d'eau");
        // le crane de wither squelette (essence et crane vierge), d'une culture du palier 5 : desormais, sa definition fixe (aux
        // valeurs du palier 5) le prend, et la recette de Mystical n'en fait pas un second
        helper.assertTrue(catalog.definition(PikoFarm.id("minecraft/wither_skeleton_skull")).isEmpty(), "pas de second crane");
        ResourceDefinition skull = catalog.definition(PikoFarm.id("wither_skeleton_skull")).orElse(null);
        helper.assertTrue(skull != null && skull.rank() == 3 && skull.stability() == 50 && skull.matter() == 8,
                "crane de wither squelette : " + skull);
        helper.assertValueEqual(catalog.forItem(new ItemStack(Items.WITHER_SKELETON_SKULL)).orElse(null), PikoFarm.id("wither_skeleton_skull"),
                "le crane s'analyse");
        // l'essence de supremium eveille (l'autel d'eveil) est une essence de palier, au-dessus du supremium : rang III par les abeilles
        Integer awakened = fr.pikofarm.compat.mystical.MysticalOutputs.tierEssences().get(net.minecraft.core.registries.BuiltInRegistries.ITEM
                .get(ResourceLocation.fromNamespaceAndPath("mysticalagriculture", "awakened_supremium_essence")));
        helper.assertTrue(awakened != null && awakened > 5, "palier de l'essence de supremium eveille : " + awakened);
        // ni outil ni essence de palier
        helper.assertTrue(catalog.ids().stream().noneMatch(id -> id.getPath().startsWith("mysticalagriculture/") && (id.getPath().endsWith("_sword")
                || id.getPath().endsWith("_essence"))), "pas d'outil ni d'essence de Mystical");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void beeOutputs(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        long bees = catalog.ids().stream().filter(id -> id.getPath().startsWith("productivebees/")).count();
        if (!loaded("productivebees")) {
            helper.assertValueEqual(bees, 0L, "sans Productive Bees, rien de ses abeilles");
            helper.succeed();
            return;
        }
        ResourceLocation wax = PikoFarm.id("productivebees/wax");
        ResourceDefinition definition = catalog.definition(wax).orElse(null);
        helper.assertTrue(definition != null, "la cire des abeilles est copiable, " + bees + " matieres de Productive Bees");
        helper.assertValueEqual(definition.rank(), 2, "rang d'un objet des abeilles seules");
        helper.assertValueEqual(definition.count(), 1, "un objet par cycle");
        // les rayons ne sont jamais des matieres : ils s'analysent par le pont
        helper.assertTrue(catalog.ids().stream().noneMatch(id -> id.getPath().startsWith("productivebees/") && id.getPath().contains("honeycomb")),
                "pas de rayon parmi les matieres");
        // le rayon de l'abeille de fer : sa centrifugeuse donne du fer brut, une forme du fer
        helper.assertValueEqual(catalog.combResource(ResourceLocation.fromNamespaceAndPath("productivebees", "iron")).orElse(null),
                PikoFarm.id("iron"), "le rayon de fer designe le fer");
        helper.succeed();
    }
}
