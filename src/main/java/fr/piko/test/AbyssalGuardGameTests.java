package fr.piko.test;

import fr.piko.Piko;
import fr.piko.armor.AbyssalGuard;
import fr.piko.armor.StellarArmorStats;
import fr.piko.registry.PikoItems;
import fr.piko.tool.Infusion;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Garde de l'abime : l'armure d'abyssium complete absorbe 92 % des coups, tous les degats du decor et 60 % de la magie, avant l'armure,
 * au prix d'autant de durabilite. Le faux joueur est invulnerable a {@code hurt} : les tests passent par l'evenement ou par
 * {@link AbyssalGuard#absorb}.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AbyssalGuardGameTests {
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** Un faux joueur vetu des quatre pieces stellaires du palier donne. */
    private static ServerPlayer wearing(GameTestHelper helper, String name, GameType mode, ToolTier tier) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, mode);
        dress(player, tier);
        return player;
    }

    /** Les quatre pieces stellaires du palier donne, sur ce joueur. */
    private static void dress(ServerPlayer player, ToolTier tier) {
        player.setItemSlot(EquipmentSlot.HEAD, StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), tier));
        player.setItemSlot(EquipmentSlot.CHEST, StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), tier));
        player.setItemSlot(EquipmentSlot.LEGS, StellarArmorStats.create(PikoItems.STELLAR_LEGGINGS.get(), tier));
        player.setItemSlot(EquipmentSlot.FEET, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), tier));
    }

    private static LivingIncomingDamageEvent hit(ServerPlayer player, DamageSource source, float amount) {
        LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(player, new DamageContainer(source, amount));
        AbyssalGuard.onIncomingDamage(event);
        return event;
    }

    private static int wear(ServerPlayer player) {
        return SLOTS.stream().mapToInt(slot -> player.getItemBySlot(slot).getDamageValue()).sum();
    }

    private static Zombie zombie(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
    }

    /** Ce que la garde absorbe, par sorte de degats : comme la MekaSuit, mais 92 % des coups au lieu de 90 % et 60 % de la magie au lieu de 50 %. */
    @GameTest(template = "empty5")
    public static void abyssalGuardRatios(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_ratios", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        var sources = player.damageSources();
        helper.assertTrue(AbyssalGuard.ratio(sources.mobAttack(zombie(helper))) == 0.92f, "92 % d'un coup de zombie");
        for (DamageSource full : List.of(sources.fall(), sources.lava(), sources.inFire(), sources.onFire(), sources.wither(), sources.inWall())) {
            helper.assertTrue(AbyssalGuard.ratio(full) == 1f, "tout " + full.getMsgId());
        }
        helper.assertTrue(AbyssalGuard.ratio(sources.magic()) == 0.6f, "60 % de la magie");
        helper.assertTrue(AbyssalGuard.ratio(sources.indirectMagic(player, null)) == 0.6f, "60 % de la magie indirecte");
        for (DamageSource none : List.of(sources.drown(), sources.starve(), sources.fellOutOfWorld(), sources.genericKill())) {
            helper.assertTrue(AbyssalGuard.ratio(none) == 0f, "rien contre " + none.getMsgId());
        }
        helper.succeed();
    }

    /** Un coup de zombie de 10 : il en passe 0,8 avant l'armure, l'evenement n'est pas annule. */
    @GameTest(template = "empty5")
    public static void abyssalGuardAbsorbsAttacks(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_coup", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        LivingIncomingDamageEvent event = hit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertFalse(event.isCanceled(), "un coup n'est pas annule");
        helper.assertTrue(Math.abs(event.getAmount() - 0.8f) < 1e-4, "il passe 0,8 : " + event.getAmount());
        helper.assertTrue(wear(player) >= 8 && wear(player) <= 12, "9,2 points d'usure en moyenne : " + wear(player));
        helper.succeed();
    }

    /** 8 de lave : tout est absorbe (l'evenement est annule) et chaque piece perd exactement 2 points. */
    @GameTest(template = "empty5")
    public static void abyssalGuardCancelsEnvironment(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_lave", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        LivingIncomingDamageEvent event = hit(player, player.damageSources().lava(), 8f);
        helper.assertTrue(event.isCanceled(), "la lave ne touche pas");
        for (EquipmentSlot slot : SLOTS) {
            helper.assertTrue(player.getItemBySlot(slot).getDamageValue() == 2, slot + " : 2 points d'usure, " + player.getItemBySlot(slot).getDamageValue());
        }
        helper.succeed();
    }

    /** Sans les quatre pieces d'abyssium, pas de garde : trois pieces, des bottes en aurorium, ou des bottes Nova. */
    @GameTest(template = "empty5")
    public static void abyssalGuardNeedsFullAbyssiumSet(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_incomplete", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.ACTIVE, "les quatre pieces : la garde est la");
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.NONE, "trois pieces : pas de garde");
        LivingIncomingDamageEvent event = hit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(event.getAmount() == 10f && !event.isCanceled(), "le coup passe en entier : " + event.getAmount());
        player.setItemSlot(EquipmentSlot.FEET, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.AURORIUM));
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.NONE, "des bottes en aurorium : pas de garde");
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(PikoItems.NOVA_BOOTS.get()));
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.NONE, "des bottes Nova : pas de garde");
        helper.succeed();
    }

    /** Un plastron Incassable a son dernier point eteint la garde : le coup passe en entier et le plastron ne casse pas. */
    @GameTest(template = "empty5")
    public static void abyssalGuardStopsAtLastPoint(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_usee", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        ItemStack chest = StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), ToolTier.ABYSSIUM, Infusion.TEMPER, Infusion.ECHO);
        chest.setDamageValue(chest.getMaxDamage() - 1);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.WORN_OUT, "un plastron a son dernier point : garde eteinte");
        LivingIncomingDamageEvent event = hit(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(event.getAmount() == 10f && !event.isCanceled(), "le coup passe en entier : " + event.getAmount());
        helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "le plastron ne casse pas");
        helper.succeed();
    }

    /** 400 coups de 1 point (le feu, par exemple) : l'usure totale reste proche de 400, jamais 4 points par coup. */
    @GameTest(template = "empty5")
    public static void abyssalGuardWearMatchesAbsorbed(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_usure", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        DamageSource fire = player.damageSources().onFire();
        for (int i = 0; i < 400; i++) {
            helper.assertTrue(AbyssalGuard.absorb(player, fire, 1f) == 1f, "le feu est absorbe en entier");
        }
        helper.assertTrue(wear(player) >= 300 && wear(player) <= 500, "environ 400 points d'usure : " + wear(player));
        helper.succeed();
    }

    /** En creatif, la garde absorbe et l'armure ne s'use pas. */
    @GameTest(template = "empty5")
    public static void abyssalGuardCostsNothingInCreative(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_creatif", GameType.CREATIVE, ToolTier.ABYSSIUM);
        float absorbed = AbyssalGuard.absorb(player, player.damageSources().mobAttack(zombie(helper)), 10f);
        helper.assertTrue(Math.abs(absorbed - 9.2f) < 1e-4, "9,2 absorbes : " + absorbed);
        helper.assertTrue(wear(player) == 0, "aucune usure en creatif : " + wear(player));
        helper.succeed();
    }

    /** L'infobulle d'une piece d'abyssium annonce la garde, avec ses chiffres ; celle d'une piece d'aurorium non. */
    @GameTest(template = "empty5")
    public static void abyssiumTooltipNamesTheGuard(GameTestHelper helper) {
        helper.assertTrue(guardLine(StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.ABYSSIUM)) != null, "l'abyssium annonce la garde");
        TranslatableContents line = guardLine(StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.ABYSSIUM));
        helper.assertTrue(List.of(line.getArgs()).equals(List.of(92, 60)), "92 % des coups, 60 % de la magie : " + List.of(line.getArgs()));
        helper.assertTrue(guardLine(StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), ToolTier.AURORIUM)) == null, "l'aurorium ne l'a pas");
        helper.succeed();
    }

    private static TranslatableContents guardLine(ItemStack stack) {
        List<Component> tooltip = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        return tooltip.stream().map(Component::getContents).filter(c -> c instanceof TranslatableContents t
                && t.getKey().equals("tooltip.piko.armor.abyssal_guard")).map(c -> (TranslatableContents) c).findFirst().orElse(null);
    }

    /**
     * Dans la lave (4 a chaque tick), un vrai joueur ne paie que les coups que Minecraft laisserait passer : un toutes les 10 ticks,
     * comme sans la garde. Le premier pose l'invulnerabilite que pose un coup recu ; les neuf suivants sont rejetes sans usure.
     */
    @GameTest(template = "empty5")
    public static void abyssalGuardKeepsTheCooldown(GameTestHelper helper) {
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_garde_delai", helper.absoluteVec(new Vec3(2.5, 1, 2.5)));
        dress(player, ToolTier.ABYSSIUM);
        DamageSource lava = player.damageSources().lava();
        helper.assertFalse(player.hurt(lava, 4f), "la lave ne touche pas");
        helper.assertTrue(wear(player) == 4, "un point par piece : " + wear(player));
        helper.assertTrue(player.invulnerableTime == 20, "l'invulnerabilite d'un coup recu : " + player.invulnerableTime);
        for (int tick = 1; tick < 10; tick++) {
            player.tick();
            player.hurt(lava, 4f);
        }
        helper.assertTrue(wear(player) == 4, "les coups rejetes par l'invulnerabilite ne coutent rien : " + wear(player));
        player.tick();
        player.hurt(lava, 4f);
        helper.assertTrue(wear(player) == 8, "10 ticks apres, le coup suivant se paie : " + wear(player));
        helper.assertTrue(player.getHealth() == 1000f, "aucun PV perdu : " + player.getHealth());
        helper.succeed();
    }

    /** Un coup pare au bouclier ne touche pas le joueur : la garde ne le paie pas. */
    @GameTest(template = "empty5")
    public static void abyssalGuardLetsTheShieldBlock(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        TestPlayer player = BossTestKit.sturdyAt(helper, "piko_garde_bouclier", helper.absoluteVec(new Vec3(2.5, 1, 0.5)));
        dress(player, ToolTier.ABYSSIUM);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 5; i++) {
            player.doTick();
        }
        Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1, 0.5));
        player.moveTo(spot.x, spot.y, spot.z, 0, 0);
        player.setYHeadRot(0);
        helper.assertTrue(player.isBlocking(), "le joueur pare");
        DamageSource attack = player.damageSources().mobAttack(zombie);
        helper.assertTrue(player.isDamageSourceBlocked(attack), "face au zombie, le bouclier pare son coup");
        player.hurt(attack, 10f);
        helper.assertTrue(wear(player) == 0, "le bouclier a pris le coup, l'armure ne s'use pas : " + wear(player));
        helper.succeed();
    }

    /**
     * Un casque a 2 points : la garde ne paie que ce que l'armure peut payer sans casser (4 points, un par piece). Le casque garde
     * son dernier point, la garde s'eteint, et le reste du coup de 100 passe.
     */
    @GameTest(template = "empty5")
    public static void abyssalGuardNeverBreaksAPiece(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_casse", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        helmet.setDamageValue(helmet.getMaxDamage() - 2);
        LivingIncomingDamageEvent event = hit(player, player.damageSources().mobAttack(zombie(helper)), 100f);
        ItemStack after = player.getItemBySlot(EquipmentSlot.HEAD);
        helper.assertFalse(after.isEmpty(), "le casque ne casse pas");
        helper.assertTrue(after.getMaxDamage() - after.getDamageValue() == 1, "il garde son dernier point : " + (after.getMaxDamage() - after.getDamageValue()));
        helper.assertTrue(Math.abs(event.getAmount() - 96f) < 1e-3, "la garde n'absorbe que 4, il passe 96 : " + event.getAmount());
        helper.assertTrue(AbyssalGuard.state(player) == AbyssalGuard.State.WORN_OUT, "la garde est eteinte");
        helper.succeed();
    }

    /** Des degats nuls ou negatifs (venus d'un autre mod) : rien d'absorbe, aucune usure. */
    @GameTest(template = "empty5")
    public static void abyssalGuardIgnoresZeroDamage(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "piko_garde_zero", GameType.SURVIVAL, ToolTier.ABYSSIUM);
        DamageSource attack = player.damageSources().mobAttack(zombie(helper));
        helper.assertTrue(AbyssalGuard.absorb(player, attack, 0f) == 0f, "rien sur 0");
        helper.assertTrue(AbyssalGuard.absorb(player, attack, -3f) == 0f, "rien sur -3");
        helper.assertTrue(wear(player) == 0, "aucune usure : " + wear(player));
        helper.succeed();
    }
}
