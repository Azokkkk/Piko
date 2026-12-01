package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.AstrolabeItem;
import fr.piko.stellaria.PikoAstrolabeTarget;
import fr.piko.stellaria.StellariaStructures;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les cibles de l'astrolabe par le registre piko:astrolabe_target : anciens astrolabes, cibles d'addon, cibles inconnues. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AstrolabeTargetGameTests {
    private static final ResourceLocation TOUR = ResourceLocation.fromNamespaceAndPath("monaddon", "tour");

    private static ItemStack parsed(GameTestHelper helper, String target) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = (CompoundTag) new ItemStack(PikoItems.ASTROLABE.get()).save(registries);
        CompoundTag components = new CompoundTag();
        components.put("piko:astrolabe_target", StringTag.valueOf(target));
        tag.put("components", components);
        return ItemStack.parse(registries, tag).orElseThrow();
    }

    private static Tag savedTarget(GameTestHelper helper, ItemStack stack) {
        return ((CompoundTag) stack.save(helper.getLevel().registryAccess())).getCompound("components").get("piko:astrolabe_target");
    }

    /** Les noms d'avant le lot se relisent et se reecrivent tels quels. */
    @GameTest(template = "empty")
    public static void oldAstrolabeIsUnchanged(GameTestHelper helper) {
        ItemStack sanctuary = parsed(helper, "sanctuary");
        ItemStack abyss = parsed(helper, "abyss");
        helper.assertTrue(AstrolabeItem.target(sanctuary).equals(PikoAstrolabeTarget.SANCTUARY.key()), "sanctuary : le sanctuaire");
        helper.assertTrue(AstrolabeItem.target(abyss).equals(PikoAstrolabeTarget.ABYSS.key()), "abyss : l'Abime");
        helper.assertTrue(StringTag.valueOf("sanctuary").equals(savedTarget(helper, sanctuary)), "reecrit sanctuary : " + savedTarget(helper, sanctuary));
        helper.assertTrue(StringTag.valueOf("abyss").equals(savedTarget(helper, abyss)), "reecrit abyss : " + savedTarget(helper, abyss));
        helper.assertTrue(AstrolabeItem.target(new ItemStack(PikoItems.ASTROLABE.get())).equals(PikoAstrolabeTarget.SANCTUARY.key()),
                "sans composant : le sanctuaire");
        helper.succeed();
    }

    /** Une cible d'addon retiree reste dans le composant ; l'astrolabe ne cherche rien, et accroupi il revient a la premiere cible connue. */
    @GameTest(template = "empty")
    public static void unknownTargetIsKept(GameTestHelper helper) {
        ItemStack astrolabe = parsed(helper, TOUR.toString());
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(TOUR), "la cible inconnue est gardee : " + AstrolabeItem.target(astrolabe));
        helper.assertTrue(StringTag.valueOf("monaddon:tour").equals(savedTarget(helper, astrolabe)), "et reecrite sans changement");
        TestPlayer player = new TestPlayer(helper.getLevel(), "astrolabe_inconnu");
        player.setItemInHand(InteractionHand.MAIN_HAND, astrolabe);
        helper.assertFalse(astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "une cible inconnue ne cherche rien");
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(TOUR), "la recherche ne la change pas");
        player.setShiftKeyDown(true);
        astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.SANCTUARY.key()), "accroupi : la premiere cible connue");
        helper.succeed();
    }

    /** Le cycle suit l'ordre du registre : sanctuaire, Abime, puis les cibles d'addon, et revient au debut. */
    @GameTest(template = "empty")
    public static void cycleIncludesAddonTargets(GameTestHelper helper) {
        List<ResourceLocation> ids = PikoRegistries.ASTROLABE_TARGETS.holders().map(h -> h.key().location()).toList();
        helper.assertTrue(ids.size() >= 3 && ids.get(0).equals(PikoAstrolabeTarget.SANCTUARY.key()) && ids.get(1).equals(PikoAstrolabeTarget.ABYSS.key())
                && ids.contains(PikoTestContent.TEST_VILLAGE.getId()), "ordre du registre : " + ids);
        TestPlayer player = new TestPlayer(helper.getLevel(), "astrolabe_cycle");
        player.setShiftKeyDown(true);
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, astrolabe);
        for (int i = 1; i <= ids.size(); i++) {
            astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            ResourceLocation expected = ids.get(i % ids.size());
            helper.assertTrue(AstrolabeItem.target(astrolabe).equals(expected), "clic " + i + " : " + expected + ", pas " + AstrolabeItem.target(astrolabe));
        }
        helper.succeed();
    }

    /**
     * Apres l'Abime vient la Couronne celeste, puis le Cadran, puis le Puits (ajoutes a la fin de l'enum : les anciens astrolabes
     * gardent leur cible), puis on revient au sanctuaire.
     */
    @GameTest(template = "empty")
    public static void cycleReachesWell(GameTestHelper helper) {
        helper.assertTrue(PikoAstrolabeTarget.CROWN.key().equals(Piko.id("celestial_crown")), "la cible s'appelle piko:celestial_crown");
        helper.assertTrue(PikoAstrolabeTarget.DIAL.key().equals(Piko.id("star_dial")), "la cible s'appelle piko:star_dial");
        helper.assertTrue(PikoAstrolabeTarget.WELL.key().equals(Piko.id("gravity_well")), "la cible s'appelle piko:gravity_well");
        helper.assertTrue(PikoAstrolabeTarget.values()[PikoAstrolabeTarget.values().length - 1] == PikoAstrolabeTarget.WELL, "le Puits est le dernier de l'enum");
        helper.assertTrue(PikoAstrolabeTarget.values()[PikoAstrolabeTarget.values().length - 2] == PikoAstrolabeTarget.DIAL, "le Cadran le precede");
        helper.assertTrue(PikoAstrolabeTarget.values()[PikoAstrolabeTarget.values().length - 3] == PikoAstrolabeTarget.CROWN, "puis la Couronne");
        helper.assertTrue(PikoAstrolabeTarget.WELL.searchRadius() == 9 && PikoAstrolabeTarget.WELL.structure().equals(StellariaStructures.GRAVITY_WELL),
                "le Puits cherche sur 9 cases de sa structure");
        helper.assertTrue(PikoAstrolabeTarget.WELL.toTarget() != null, "et se range dans le registre");
        TestPlayer player = new TestPlayer(helper.getLevel(), "astrolabe_well");
        player.setShiftKeyDown(true);
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        astrolabe.set(PikoDataComponents.ASTROLABE_TARGET.get(), PikoAstrolabeTarget.ABYSS.key());
        player.setItemInHand(InteractionHand.MAIN_HAND, astrolabe);
        astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.CROWN.key()),
                "apres l'Abime, la Couronne : " + AstrolabeItem.target(astrolabe));
        astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.DIAL.key()),
                "apres la Couronne, le Cadran : " + AstrolabeItem.target(astrolabe));
        astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.WELL.key()),
                "apres le Cadran, le Puits : " + AstrolabeItem.target(astrolabe));
        int ids = (int) PikoRegistries.ASTROLABE_TARGETS.holders().count();
        for (int i = 0; i < ids && !AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.SANCTUARY.key()); i++) {
            astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            ResourceLocation now = AstrolabeItem.target(astrolabe);
            helper.assertTrue(now.equals(PikoAstrolabeTarget.SANCTUARY.key()) || !now.getNamespace().equals(Piko.MOD_ID),
                    "apres le Puits, seules les cibles d'addon passent avant le sanctuaire : " + now);
        }
        helper.assertTrue(AstrolabeItem.target(astrolabe).equals(PikoAstrolabeTarget.SANCTUARY.key()), "on revient au sanctuaire");
        helper.assertTrue(AstrolabeItem.displayName(PikoAstrolabeTarget.CROWN.key()).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents name
                        && name.getKey().equals("astrolabe.piko.target.celestial_crown"),
                "le nom passe par la cle de traduction astrolabe.piko.target.celestial_crown");
        helper.assertTrue(AstrolabeItem.displayName(PikoAstrolabeTarget.DIAL.key()).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents dial
                        && dial.getKey().equals("astrolabe.piko.target.star_dial"),
                "le nom passe par la cle de traduction astrolabe.piko.target.star_dial");
        helper.assertTrue(AstrolabeItem.displayName(PikoAstrolabeTarget.WELL.key()).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents well
                        && well.getKey().equals("astrolabe.piko.target.gravity_well"),
                "le nom passe par la cle de traduction astrolabe.piko.target.gravity_well");
        helper.succeed();
    }

    /** Une cible sans dimension se lit partout ; celles de Piko seulement dans Stellaria. */
    @GameTest(template = "empty")
    public static void addonTargetReadsAnySky(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.assertFalse(AstrolabeItem.readsSkyHere(PikoRegistries.ASTROLABE_TARGETS.getHolder(PikoAstrolabeTarget.SANCTUARY.key()).orElseThrow(), level),
                "le sanctuaire ne se lit pas hors de Stellaria");
        helper.assertTrue(AstrolabeItem.readsSkyHere(PikoTestContent.TEST_VILLAGE, level), "la cible d'addon sans dimension se lit ici");
        helper.succeed();
    }

    /** Le composant est un identifiant, envoye au client sans perte. */
    @GameTest(template = "empty")
    public static void addonTargetIsSaved(GameTestHelper helper) {
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        astrolabe.set(PikoDataComponents.ASTROLABE_TARGET.get(), PikoTestContent.TEST_VILLAGE.getId());
        helper.assertTrue(StringTag.valueOf("piko_test:village").equals(savedTarget(helper, astrolabe)), "ecrite en entier");
        helper.succeed();
    }

    /** Un astrolabe qui vise le Puits, sauve puis relu, vise toujours le Puits (sans espace de noms, comme les autres cibles de Piko) ; celui qui visait le Cadran aussi. */
    @GameTest(template = "empty")
    public static void wellTargetIsSaved(GameTestHelper helper) {
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        astrolabe.set(PikoDataComponents.ASTROLABE_TARGET.get(), PikoAstrolabeTarget.WELL.key());
        helper.assertTrue(StringTag.valueOf("gravity_well").equals(savedTarget(helper, astrolabe)), "ecrite comme les autres cibles de Piko : " + savedTarget(helper, astrolabe));
        ItemStack reread = parsed(helper, "gravity_well");
        helper.assertTrue(AstrolabeItem.target(reread).equals(PikoAstrolabeTarget.WELL.key()), "relue : le Puits");
        helper.assertTrue(StringTag.valueOf("gravity_well").equals(savedTarget(helper, reread)), "et reecrite sans changement");
        helper.assertTrue(AstrolabeItem.target(parsed(helper, "piko:gravity_well")).equals(PikoAstrolabeTarget.WELL.key()), "le nom en entier se lit aussi");
        ItemStack dial = parsed(helper, "star_dial");
        helper.assertTrue(AstrolabeItem.target(dial).equals(PikoAstrolabeTarget.DIAL.key()) && StringTag.valueOf("star_dial").equals(savedTarget(helper, dial)),
                "celui qui visait le Cadran le vise encore");
        helper.succeed();
    }
}
