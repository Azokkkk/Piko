package fr.piko.test;

import fr.piko.Piko;
import fr.piko.armor.NovaArmorEffects;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.registry.PikoEntities;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.registry.PikoItems;
import fr.piko.pikocat.PikoCat;
import fr.piko.pikocat.PikoCatShoulder;
import fr.piko.registry.PikoDataComponents;
import fr.piko.stellaria.AstrolabeItem;
import fr.piko.stellaria.boss.archon.Archon;
import fr.piko.tool.Infusions;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lot A8 : un rappel d'addon qui leve une exception ne sort pas de Piko. Le rappel suivant tourne, et le point d'appel prend son
 * repli (contenu fautif : {@link PikoTestFaults}).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AddonFaultGameTests {
    /** Le tick d'une amelioration fautive n'empeche pas celui du noeud papillon, enregistre apres elle. */
    @GameTest(template = "empty")
    public static void faultyCatUpgradeDoesNotStopTheNext(GameTestHelper helper) {
        PikoCat cat = helper.spawn(PikoEntities.PIKOCAT.get(), new BlockPos(1, 2, 1));
        cat.addTag(PikoTestFaults.TAG);
        cat.tickAddonUpgrades();
        helper.assertTrue(Integer.valueOf(0).equals(PikoTestContent.TEST_BOW_TIE_TICKS.get(cat.getUUID())), "le noeud recoit 0 : "
                + PikoTestContent.TEST_BOW_TIE_TICKS.get(cat.getUUID()));
        helper.succeed();
    }

    /** Sur l'epaule aussi : le shoulderTick fautif n'empeche pas celui du noeud papillon. */
    @GameTest(template = "empty")
    public static void faultyShoulderUpgradeDoesNotStopTheNext(GameTestHelper helper) {
        ServerPlayer owner = PikoCatTravelGameTests.owner(helper, "pc_epaule_fautive");
        owner.addTag(PikoTestFaults.TAG);
        PikoCatShoulder.tick(owner, 20);
        helper.assertTrue(Integer.valueOf(0).equals(PikoTestContent.TEST_BOW_TIE_SHOULDER.get(owner.getUUID())), "le noeud recoit 0 : "
                + PikoTestContent.TEST_BOW_TIE_SHOULDER.get(owner.getUUID()));
        helper.succeed();
    }

    /** Le tick d'un module Nova fautif n'empeche pas celui du module de vol, enregistre apres lui. */
    @GameTest(template = "empty")
    public static void faultyNovaModuleDoesNotStopTheNext(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.addTag(PikoTestFaults.TAG);
        NovaArmorEffects.tickArmor(player);
        helper.assertTrue(Integer.valueOf(0).equals(PikoTestContent.TEST_GLIDE_TICKS.get(player.getUUID())), "le vol recoit 0 : "
                + PikoTestContent.TEST_GLIDE_TICKS.get(player.getUUID()));
        helper.succeed();
    }

    /** Un drawing fautif vaut vrai, le defaut de l'API : le module installe paie son cout (1 FE/t). */
    @GameTest(template = "empty")
    public static void faultyNovaDrawingStillPays(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.addTag(PikoTestFaults.TAG);
        ItemStack boots = new ItemStack(PikoItems.NOVA_BOOTS.get());
        boots.set(PikoDataComponents.MODULES.get(), NovaModules.EMPTY.withLevel(PikoTestFaults.FAULTY_MODULE.getId(), 1));
        NovaEnergy.add(boots, 100_000);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        int before = NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET));
        NovaArmorEffects.tickArmor(player);
        int drained = before - NovaEnergy.get(player.getItemBySlot(EquipmentSlot.FEET));
        helper.assertTrue(drained == NovaArmorEffects.PERIOD, "energie tiree : " + drained);
        helper.succeed();
    }

    /** Une impregnation fautive, avant test_glow sur l'outil, n'empeche pas son modificateur de degats. */
    @GameTest(template = "empty")
    public static void faultyInfusionDoesNotStopTheNext(GameTestHelper helper) {
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM,
                Infusions.EMPTY.with(PikoTestFaults.FAULTY_INFUSION.getId()).with(PikoTestContent.TEST_GLOW.getId()));
        ResourceLocation glow = ResourceLocation.fromNamespaceAndPath(PikoTestContent.NAMESPACE, "glow");
        helper.assertTrue(pickaxe.getAttributeModifiers().modifiers().stream().anyMatch(entry -> entry.modifier().id().equals(glow)),
                "le modificateur de test_glow est la");
        helper.succeed();
    }

    /** Un chauffage de forge fautif compte 0 ; le chauffage d'essai compte toujours 2. */
    @GameTest(template = "empty")
    public static void faultyForgeHeaterCountsZero(GameTestHelper helper) {
        BlockPos faulty = new BlockPos(1, 1, 1);
        BlockPos good = new BlockPos(2, 1, 1);
        helper.setBlock(faulty, PikoTestFaults.FAULTY_HEATER.get());
        helper.setBlock(good, PikoTestContent.TEST_HEATER.get());
        long fromFaulty = ForgeControllerBlockEntity.blockHeaters(helper.getLevel(), helper.absolutePos(faulty));
        long fromGood = ForgeControllerBlockEntity.blockHeaters(helper.getLevel(), helper.absolutePos(good));
        helper.assertTrue(fromFaulty == 0 && fromGood == 2, "fautif " + fromFaulty + ", essai " + fromGood);
        helper.succeed();
    }

    /** Un point vise fautif rend la position trouvee, telle quelle. */
    @GameTest(template = "empty")
    public static void faultyAstrolabeAimKeepsTheFoundPosition(GameTestHelper helper) {
        BlockPos located = new BlockPos(160, 64, -320);
        BlockPos aimed = AstrolabeItem.aim(helper.getLevel(), PikoTestFaults.FAULTY_TARGET, located);
        helper.assertTrue(located.equals(aimed), "la position trouvee : " + aimed);
        helper.succeed();
    }

    /** Un modificateur de butin fautif : ce joueur ne recoit rien de la table, un autre recoit sa part. */
    @GameTest(template = "empty")
    public static void faultyBossRollGivesNothingFromTheTable(GameTestHelper helper) {
        TestPlayer faulty = new TestPlayer(helper.getLevel(), "boss_fautif");
        faulty.addTag(PikoTestFaults.TAG);
        TestPlayer other = new TestPlayer(helper.getLevel(), "boss_voisin");
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        List<ItemStack> lost = archon.rollRewards(faulty);
        List<ItemStack> kept = archon.rollRewards(other);
        helper.assertTrue(lost.isEmpty(), "rien pour le joueur au tirage fautif : " + lost);
        helper.assertTrue(kept.stream().anyMatch(stack -> stack.is(PikoItems.ARCHON_HALO.get())), "un halo pour l'autre : " + kept);
        helper.succeed();
    }

    /** Un adaptateur de machine dont une dependance facultative manque (NoClassDefFoundError) est ignore ; le suivant sert. */
    @GameTest(template = "empty")
    public static void adapterMissingADependencyIsIgnored(GameTestHelper helper) {
        fr.piko.api.autocraft.MachineAdapter absent = new fr.piko.api.autocraft.MachineAdapter() {
            @Override
            public fr.piko.api.autocraft.MachineAccess access(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.core.Direction touched) {
                throw new NoClassDefFoundError("mekanism/api/Absent");
            }

            @Override
            public int priority() {
                throw new NoClassDefFoundError("mekanism/api/Absent");
            }
        };
        fr.piko.api.autocraft.MachineAdapter none = (level, pos, touched) -> null;
        var access = fr.piko.storage.craft.MachineAdapters.access(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)),
                net.minecraft.core.Direction.NORTH, List.of(absent, none));
        helper.assertTrue(access == null, "aucun acces, sans erreur");
        helper.succeed();
    }
}
