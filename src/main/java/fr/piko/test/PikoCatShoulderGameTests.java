package fr.piko.test;

import fr.piko.Piko;
import fr.piko.network.PikoCatShoulderPayload;
import fr.piko.pikocat.PikoCat;
import fr.piko.pikocat.PikoCatRecord;
import fr.piko.pikocat.PikoCatShoulder;
import fr.piko.pikocat.PikoCatState;
import fr.piko.pikocat.PikoCatUpgrades;
import fr.piko.registry.PikoEntities;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.mojang.authlib.GameProfile;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** PikoCat sur l'epaule : monter, descendre, effets (lunettes, clochette, coussinets) et resume envoye aux clients. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PikoCatShoulderGameTests {
    private static final BlockPos FEET = PikoCatTravelGameTests.FEET;

    private static ServerPlayer owner(GameTestHelper helper, String name) {
        return PikoCatTravelGameTests.owner(helper, name);
    }

    /** Un chat a ce maitre, avec ces ameliorations, monte sur son epaule. */
    private static PikoCat mounted(GameTestHelper helper, ServerPlayer owner, PikoCatUpgrades upgrades) {
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, FEET);
        cat.setUpgrades(upgrades);
        helper.assertTrue(PikoCatShoulder.mount(cat, owner), "le chat monte sur l'epaule");
        return cat;
    }

    private static PikoCatRecord recordOf(GameTestHelper helper, ServerPlayer owner) {
        return PikoCatTravelGameTests.recordOf(helper, owner);
    }

    /**
     * Carry On prend les animaux au meme geste que l'epaule (accroupi + clic droit main vide) et passe avant le chat : le PikoCat est dans
     * le tag que Carry On exclut toujours ({@code #carryon:entity_blacklist}, relu a chaque chargement des tags), et dans le tag commun des
     * entites a ne pas capturer.
     */
    @GameTest(template = "empty")
    public static void carryOnCannotPickUpThePikoCat(GameTestHelper helper) {
        for (String tag : List.of("carryon:entity_blacklist", "c:capturing_not_supported")) {
            helper.assertTrue(PikoEntities.PIKOCAT.get().is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(tag))), "le PikoCat est dans #" + tag);
        }
        helper.succeed();
    }

    /** Il monte : retire du monde, fiche sur l'epaule avec tout son NBT. */
    @GameTest(template = "empty")
    public static void mountRemovesCatAndStores(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_monte");
        PikoCat cat = mounted(helper, owner, PikoCatUpgrades.EMPTY);
        PikoCatRecord record = recordOf(helper, owner);
        helper.assertTrue(cat.isRemoved() && record.state() == PikoCatState.SHOULDER && record.stored() != null, "sur l'epaule, pas " + record);
        helper.succeed();
    }

    /** Il descend a l'identique : meme UUID, memes PV et ameliorations, fiche dans le monde. */
    @GameTest(template = "empty")
    public static void dismountRestoresCat(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_descend");
        PikoCatUpgrades upgrades = new PikoCatUpgrades(3, false, true, false, true);
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, FEET);
        cat.setUpgrades(upgrades);
        cat.setHealth(11);
        UUID id = cat.getUUID();
        helper.assertTrue(PikoCatShoulder.mount(cat, owner), "il monte");
        helper.assertTrue(PikoCatShoulder.dismount(owner), "il descend");
        PikoCat back = PikoCatTravelGameTests.loaded(helper, id);
        helper.assertTrue(back != null && back.getHealth() == 11 && back.upgrades().equals(upgrades), "a l'identique");
        helper.assertTrue(recordOf(helper, owner).state() == PikoCatState.WORLD, "la fiche repasse dans le monde");
        helper.succeed();
    }

    /** Maitre emmure : il reste sur l'epaule. */
    @GameTest(template = "empty5")
    public static void dismountWithoutRoomKeepsShoulder(GameTestHelper helper) {
        ServerPlayer owner = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "pc_coince"));
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, new BlockPos(2, 4, 2));
        helper.assertTrue(PikoCatShoulder.mount(cat, owner), "il monte");
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 4, 2, 4)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        owner.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
        owner.moveTo(at.x, at.y, at.z);
        helper.assertTrue(!PikoCatShoulder.dismount(owner), "pas de place pour descendre");
        helper.assertTrue(recordOf(helper, owner).state() == PikoCatState.SHOULDER, "il reste sur l'epaule");
        helper.succeed();
    }

    /** Accroupi, main vide, clic droit : il monte. */
    @GameTest(template = "empty")
    public static void sneakClickMounts(GameTestHelper helper) {
        ServerPlayer owner = new TestPlayer(helper.getLevel(), "pc_accroupi");
        PikoCatTravelGameTests.stand(helper, owner, FEET);
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, FEET);
        owner.setShiftKeyDown(true);
        cat.interact(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(recordOf(helper, owner).state() == PikoCatState.SHOULDER, "il est monte");
        helper.succeed();
    }

    /** Une machine accroupie, main vide, ne fait pas monter le chat sur l'epaule. */
    @GameTest(template = "empty")
    public static void machineCannotMount(GameTestHelper helper) {
        ServerPlayer machine = owner(helper, "pc_machine");
        PikoCat cat = PikoCatTravelGameTests.cat(helper, machine, FEET);
        machine.setShiftKeyDown(true);
        cat.interact(machine, InteractionHand.MAIN_HAND);
        helper.assertTrue(!cat.isRemoved() && recordOf(helper, machine).state() == PikoCatState.WORLD, "il reste par terre");
        cat.discard();
        helper.succeed();
    }

    /** Les lunettes sur l'epaule : vision nocturne, assez longue pour ne pas clignoter. */
    @GameTest(template = "empty")
    public static void shoulderGogglesGiveNightVision(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_lunettes");
        mounted(helper, owner, new PikoCatUpgrades(0, false, false, true, false));
        PikoCatShoulder.tick(owner, 100);
        MobEffectInstance vision = owner.getEffect(MobEffects.NIGHT_VISION);
        helper.assertTrue(vision != null && vision.getDuration() >= 300, "vision nocturne d'au moins 300 ticks, pas " + vision);
        helper.succeed();
    }

    /** La clochette trouve le minerai le plus proche (a 5 blocs plutot qu'a 7). */
    @GameTest(template = "empty")
    public static void shoulderBellFindsNearestOre(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_clochette");
        // Loin au-dessus du test : aucun autre bloc autour
        BlockPos center = new BlockPos(1, 120, 1);
        BlockPos near = center.east(5);
        BlockPos far = center.offset(6, 3, 2);
        helper.setBlock(near, Blocks.IRON_ORE);
        helper.setBlock(far, Blocks.IRON_ORE);
        BlockPos found = PikoCatShoulder.nearestOre(helper.getLevel(), helper.absolutePos(center), PikoCatShoulder.BELL_RADIUS);
        helper.setBlock(near, Blocks.AIR);
        helper.setBlock(far, Blocks.AIR);
        helper.assertTrue(helper.absolutePos(near).equals(found), "le minerai a 5 blocs, pas " + found);
        mounted(helper, owner, new PikoCatUpgrades(0, false, true, false, false));
        PikoCatShoulder.tick(owner, 200);
        helper.succeed();
    }

    /** Les coussinets divisent les degats de chute par deux, seulement quand le chat est sur l'epaule. */
    @GameTest(template = "empty")
    public static void padsHalveFallDamage(GameTestHelper helper) {
        ServerPlayer withPads = owner(helper, "pc_coussinets");
        mounted(helper, withPads, new PikoCatUpgrades(0, false, false, false, true));
        helper.assertTrue(PikoCatShoulder.fallMultiplier(withPads) == 0.5f, "moitie des degats avec les coussinets");
        ServerPlayer without = owner(helper, "pc_sans");
        mounted(helper, without, PikoCatUpgrades.EMPTY);
        helper.assertTrue(PikoCatShoulder.fallMultiplier(without) == 1f, "degats entiers sans coussinets");
        ServerPlayer ground = owner(helper, "pc_au_sol");
        PikoCatTravelGameTests.cat(helper, ground, FEET).setUpgrades(new PikoCatUpgrades(0, false, false, false, true));
        helper.assertTrue(PikoCatShoulder.fallMultiplier(ground) == 1f, "degats entiers si le chat est au sol");
        helper.succeed();
    }

    /** Endormi sur l'epaule, il ne donne rien, et son sommeil s'ecoule. */
    @GameTest(template = "empty")
    public static void sleepingCatHasNoEffect(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_dodo");
        mounted(helper, owner, new PikoCatUpgrades(0, false, false, true, false));
        recordOf(helper, owner).stored().putInt("KnockoutTicks", 40);
        PikoCatShoulder.tick(owner, 100);
        helper.assertTrue(owner.getEffect(MobEffects.NIGHT_VISION) == null, "pas de vision nocturne");
        int left = recordOf(helper, owner).stored().getInt("KnockoutTicks");
        helper.assertTrue(left == 20, "le sommeil passe a 20, pas " + left);
        helper.succeed();
    }

    /** Les clients ne recoivent qu'un resume : present, couleur, ameliorations, endormi. */
    @GameTest(template = "empty")
    public static void payloadSummarizesShoulderCat(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, "pc_resume");
        PikoCatUpgrades upgrades = new PikoCatUpgrades(2, true, false, true, false);
        PikoCat cat = PikoCatTravelGameTests.cat(helper, owner, FEET);
        cat.setColor(DyeColor.RED);
        cat.setUpgrades(upgrades);
        helper.assertTrue(PikoCatShoulder.mount(cat, owner), "il monte");
        PikoCatShoulderPayload payload = PikoCatShoulderPayload.of(owner);
        helper.assertTrue(payload.present() && payload.playerId() == owner.getId(), "present, pour ce joueur");
        helper.assertTrue(payload.color() == DyeColor.RED && payload.upgrades().equals(upgrades) && !payload.sleeping(),
                "rouge, ses ameliorations, eveille ; pas " + payload);
        helper.succeed();
    }
}
