package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.datagen.FarmResources;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public class ResourceGameTests {
    private static ItemStack piko(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", path)));
    }

    /** Une matiere dont aucun mod ne donne les objets (l'etain sans mod qui l'ajoute) : pas de barriere, ni produite ni analysee. */
    @GameTest(template = "empty")
    public static void missingMaterialIsNotABarrier(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        for (ResourceLocation id : catalog.ids()) {
            helper.assertFalse(catalog.product(id).is(Items.BARRIER), "la matiere " + id + " ne produit pas de barriere");
        }
        helper.assertValueEqual(catalog.forItem(new ItemStack(Items.BARRIER)), Optional.empty(), "la barriere ne s'analyse pas");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ironIsRankOne(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        for (ItemStack stack : new ItemStack[] {new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_ORE), new ItemStack(Items.RAW_IRON),
                piko("iron_dust")}) {
            helper.assertTrue(catalog.forItem(stack).equals(Optional.of(PikoFarm.id("iron"))), stack + " doit etre du fer, obtenu "
                    + catalog.forItem(stack));
        }
        ResourceDefinition iron = catalog.definition(PikoFarm.id("iron")).orElseThrow();
        helper.assertTrue(iron.rank() == 1 && iron.stability() == 95 && iron.matter() == 2, "fer : " + iron);
        helper.assertTrue(catalog.product(PikoFarm.id("iron")).is(Items.IRON_INGOT), "le fer produit des lingots");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void diamondIsRankTwo(GameTestHelper helper) {
        ResourceDefinition diamond = ResourceCatalog.get().definition(PikoFarm.id("diamond")).orElseThrow();
        helper.assertTrue(diamond.rank() == 2 && diamond.stability() == 70, "diamant : " + diamond);
        helper.assertTrue(ResourceCatalog.get().forItem(new ItemStack(Items.DIAMOND_ORE)).equals(Optional.of(PikoFarm.id("diamond"))),
                "le minerai de diamant s'analyse");
        helper.succeed();
    }

    /** L'etoile du Nether et le crane de wither squelette se copient au rang III, au catalyseur du Nether. */
    @GameTest(template = "empty")
    public static void netherStarAndWitherSkullAreRankThree(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        rankThree(helper, catalog, new ItemStack(Items.NETHER_STAR), "nether_star", 25, 24);
        rankThree(helper, catalog, new ItemStack(Items.WITHER_SKELETON_SKULL), "wither_skeleton_skull", 50, 8);
        helper.succeed();
    }

    private static void rankThree(GameTestHelper helper, ResourceCatalog catalog, ItemStack stack, String name, int stability, int matter) {
        ResourceLocation id = PikoFarm.id(name);
        helper.assertTrue(catalog.forItem(stack).equals(Optional.of(id)), stack + " doit s'analyser en " + id + ", obtenu " + catalog.forItem(stack));
        ResourceDefinition definition = catalog.definition(id).orElse(null);
        helper.assertTrue(definition != null && definition.rank() == 3 && definition.stability() == stability && definition.matter() == matter
                && definition.catalyst().equals(FarmResources.NETHER), name + " : " + definition);
        helper.assertTrue(catalog.product(id).is(stack.getItem()), name + " produit " + stack.getItem());
    }

    @GameTest(template = "empty")
    public static void bossItemsAreNotReplicable(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        helper.assertTrue(catalog.forItem(new ItemStack(Items.DRAGON_EGG)).isEmpty(), "l'oeuf du dragon ne se copie pas");
        helper.assertTrue(catalog.forItem(piko("abyssium_ingot")).isEmpty(), "l'abyssium ne se copie pas");
        helper.assertTrue(catalog.forItem(piko("ardent_celestium_ingot")).isEmpty(), "le celestium ardent ne se copie pas");
        // le celestium a sa graine et son abeille sur un serveur ; il se copie au rang III, pas en definition
        // automatique du rang I
        ResourceDefinition celestium = catalog.definition(PikoFarm.id("celestium")).orElse(null);
        helper.assertTrue(celestium != null && celestium.rank() == 3 && celestium.stability() == 40, "celestium : " + celestium);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void steelIsAnAlloy(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        helper.assertTrue(catalog.forItem(piko("steel_ingot")).equals(Optional.of(PikoFarm.id("steel"))), "lingot d'acier de Piko");
        ResourceDefinition steel = catalog.definition(PikoFarm.id("steel")).orElseThrow();
        helper.assertTrue(steel.alloy() && steel.rank() == 1 && steel.stability() == 90, "acier : " + steel);
        helper.succeed();
    }
}
