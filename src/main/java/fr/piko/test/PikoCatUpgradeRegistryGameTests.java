package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.pikocat.PikoCatUpgrade;
import fr.piko.pikocat.AddonUpgrades;
import fr.piko.pikocat.PikoCat;
import fr.piko.pikocat.PikoCatShoulder;
import fr.piko.pikocat.PikoCatUpgrades;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les ameliorations du PikoCat par le registre piko:pikocat_upgrade : anciens chats, ameliorations d'addon, ameliorations inconnues. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PikoCatUpgradeRegistryGameTests {
    private static final ResourceLocation CAPE = ResourceLocation.fromNamespaceAndPath("monaddon", "cape");

    private static ResourceLocation bowTie() {
        return PikoTestContent.TEST_BOW_TIE.getId();
    }

    private static PikoCat reload(GameTestHelper helper, CompoundTag tag) {
        PikoCat copy = PikoEntities.PIKOCAT.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "le PikoCat se cree");
        copy.load(tag);
        return copy;
    }

    private static CompoundTag saved(PikoCat cat) {
        CompoundTag tag = new CompoundTag();
        cat.saveWithoutId(tag);
        return tag;
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static void click(ServerPlayer player, PikoCat cat, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(cat, InteractionHand.MAIN_HAND);
    }

    /** Les cinq emplacements de Piko sont dans le registre, et chaque objet de Piko y retrouve son niveau. */
    @GameTest(template = "empty")
    public static void pikoUpgradesAreRegistered(GameTestHelper helper) {
        for (String name : new String[] {"claws", "collar", "bell", "goggles", "pads"}) {
            helper.assertTrue(PikoRegistries.PIKOCAT_UPGRADES.containsKey(Piko.id(name)), "piko:" + name + " enregistre");
        }
        helper.assertTrue(PikoRegistries.PIKOCAT_UPGRADES.get(Piko.id("claws")).maxLevel() == PikoCatUpgrades.MAX_CLAWS, "griffes : 5 niveaux");
        for (int level = 1; level <= PikoCatUpgrades.MAX_CLAWS; level++) {
            var found = PikoCatUpgrade.forItem(new ItemStack(PikoItems.pikocatClaws(level))).orElseThrow();
            helper.assertTrue(found.upgrade().is(Piko.id("claws")) && found.level() == level, "griffes " + level);
        }
        var collar = PikoCatUpgrade.forItem(new ItemStack(PikoItems.PIKOCAT_COLLAR.get())).orElseThrow();
        helper.assertTrue(collar.upgrade().is(Piko.id("collar")) && collar.level() == 1, "collier : niveau 1");
        helper.assertTrue(PikoCatUpgrade.forItem(new ItemStack(PikoItems.STELLAR_KIBBLE.get())).isEmpty(), "les croquettes ne sont pas une amelioration");
        helper.succeed();
    }

    /** Un chat d'avant le lot se relit et se reecrit a l'identique : memes cles, memes PV, memes degats. */
    @GameTest(template = "empty")
    public static void oldPikoCatIsUnchanged(GameTestHelper helper) {
        PikoCat cat = helper.spawn(PikoEntities.PIKOCAT.get(), new net.minecraft.core.BlockPos(1, 2, 1));
        cat.setUpgrades(new PikoCatUpgrades(3, true, false, true, false));
        CompoundTag before = saved(cat).getCompound("upgrades");
        helper.assertTrue(before.getAllKeys().equals(Set.of("claws", "collar", "bell", "goggles", "pads")), "les cles de toujours : " + before.getAllKeys());
        PikoCat back = reload(helper, saved(cat));
        helper.assertTrue(saved(back).getCompound("upgrades").equals(before), "reecrit a l'identique : " + saved(back).getCompound("upgrades"));
        helper.assertTrue(back.upgrades().equals(cat.upgrades()) && back.addonUpgrades().isEmpty(), "memes ameliorations, aucune d'addon");
        helper.assertTrue(back.getMaxHealth() == PikoCat.BASE_HEALTH + PikoCat.COLLAR_HEALTH, "PV du collier");
        helper.assertTrue(back.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == PikoCatUpgrades.CLAW_DAMAGE[3], "degats des griffes");
        helper.succeed();
    }

    /** Une amelioration d'addon se pose, se remplace (l'ancien objet revient) et revient a la cle a molette. */
    @GameTest(template = "empty")
    public static void addonUpgradeInstallsAndReturns(GameTestHelper helper) {
        ServerPlayer owner = PikoCatTravelGameTests.owner(helper, "pc_noeud");
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, PikoCatTravelGameTests.FEET);
        click(owner, cat, new ItemStack(PikoTestContent.BOW_TIE_SMALL.get()));
        helper.assertTrue(cat.addonUpgrades().level(bowTie()) == 1, "niveau 1 pose");
        helper.assertTrue(count(owner, PikoTestContent.BOW_TIE_SMALL.get()) == 0, "l'objet est consomme");
        click(owner, cat, new ItemStack(PikoTestContent.BOW_TIE_LARGE.get()));
        helper.assertTrue(cat.addonUpgrades().level(bowTie()) == 2, "niveau 2 pose");
        helper.assertTrue(count(owner, PikoTestContent.BOW_TIE_SMALL.get()) == 1, "le petit noeud revient");
        click(owner, cat, new ItemStack(PikoItems.WRENCH.get()));
        helper.assertTrue(cat.addonUpgrades().level(bowTie()) == 0, "la cle retire le noeud");
        helper.assertTrue(count(owner, PikoTestContent.BOW_TIE_LARGE.get()) == 1, "le grand noeud revient");
        helper.succeed();
    }

    /** Le rappel tick recoit le niveau pose, puis 0 une fois l'amelioration retiree. */
    @GameTest(template = "empty")
    public static void addonUpgradeTicks(GameTestHelper helper) {
        PikoCat cat = helper.spawn(PikoEntities.PIKOCAT.get(), new net.minecraft.core.BlockPos(1, 2, 1));
        UUID id = cat.getUUID();
        cat.setAddonUpgrades(AddonUpgrades.EMPTY.with(bowTie(), 2));
        cat.tickAddonUpgrades();
        helper.assertTrue(PikoTestContent.TEST_BOW_TIE_TICKS.get(id) == 2, "tick recoit 2 : " + PikoTestContent.TEST_BOW_TIE_TICKS.get(id));
        cat.setAddonUpgrades(AddonUpgrades.EMPTY);
        cat.tickAddonUpgrades();
        helper.assertTrue(PikoTestContent.TEST_BOW_TIE_TICKS.get(id) == 0, "puis 0");
        helper.succeed();
    }

    /** Sur l'epaule, shoulderTick recoit le niveau ; le chat qui redescend l'a encore. */
    @GameTest(template = "empty")
    public static void addonUpgradeSurvivesShoulder(GameTestHelper helper) {
        ServerPlayer owner = PikoCatTravelGameTests.owner(helper, "pc_noeud_epaule");
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, PikoCatTravelGameTests.FEET);
        UUID id = cat.getUUID();
        cat.setAddonUpgrades(AddonUpgrades.EMPTY.with(bowTie(), 1));
        helper.assertTrue(PikoCatShoulder.mount(cat, owner), "il monte");
        PikoCatShoulder.tick(owner, 20);
        helper.assertTrue(PikoTestContent.TEST_BOW_TIE_SHOULDER.get(owner.getUUID()) == 1, "shoulderTick recoit 1");
        helper.assertTrue(PikoCatShoulder.dismount(owner), "il descend");
        PikoCat back = PikoCatTravelGameTests.loaded(helper, id);
        helper.assertTrue(back != null && back.addonUpgrades().level(bowTie()) == 1, "le noeud est encore la");
        PikoCatShoulder.tick(owner, 40);
        helper.assertTrue(PikoTestContent.TEST_BOW_TIE_SHOULDER.get(owner.getUUID()) == 0, "sans chat sur l'epaule : 0");
        helper.succeed();
    }

    /** Un niveau plus haut que le maximum actuel (l'addon en a retire) : le remplacement rend l'objet du maximum, tick recoit le maximum. */
    @GameTest(template = "empty")
    public static void loweredMaxLevelStillReturnsAnItem(GameTestHelper helper) {
        ServerPlayer owner = PikoCatTravelGameTests.owner(helper, "pc_noeud_trop_haut");
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, PikoCatTravelGameTests.FEET);
        cat.setAddonUpgrades(AddonUpgrades.EMPTY.with(bowTie(), 5));
        cat.tickAddonUpgrades();
        helper.assertTrue(PikoTestContent.TEST_BOW_TIE_TICKS.get(cat.getUUID()) == 2, "tick recoit le maximum : " + PikoTestContent.TEST_BOW_TIE_TICKS.get(cat.getUUID()));
        click(owner, cat, new ItemStack(PikoTestContent.BOW_TIE_SMALL.get()));
        helper.assertTrue(cat.addonUpgrades().level(bowTie()) == 1, "le petit noeud est pose");
        helper.assertTrue(count(owner, PikoTestContent.BOW_TIE_LARGE.get()) == 1, "l'objet du maximum revient");
        helper.succeed();
    }

    /** Une amelioration d'addon retire reste sur le chat, se reecrit telle quelle, et la cle a molette ne la perd pas. */
    @GameTest(template = "empty")
    public static void unknownUpgradeIsKept(GameTestHelper helper) {
        ServerPlayer owner = PikoCatTravelGameTests.owner(helper, "pc_cape");
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, PikoCatTravelGameTests.FEET);
        CompoundTag tag = saved(cat);
        CompoundTag upgrades = new PikoCatUpgrades(2, false, false, false, false).save();
        upgrades.putInt(CAPE.toString(), 1);
        tag.put("upgrades", upgrades);
        cat.load(tag);
        helper.assertTrue(saved(cat).getCompound("upgrades").getInt("monaddon:cape") == 1, "la cape est gardee");
        helper.assertTrue(cat.addonUpgrades().unknown().contains(CAPE), "et reconnue comme inconnue");
        click(owner, cat, new ItemStack(PikoItems.WRENCH.get()));
        helper.assertTrue(cat.upgrades().claws() == 0 && count(owner, PikoItems.pikocatClaws(2)) == 1, "les griffes reviennent");
        helper.assertTrue(saved(cat).getCompound("upgrades").getInt("monaddon:cape") == 1, "la cape reste sur le chat");
        helper.succeed();
    }
}
