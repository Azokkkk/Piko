package fr.piko.armor;

import fr.piko.Piko;
import fr.piko.registry.PikoDamageTypes;
import fr.piko.registry.PikoSounds;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Garde de l'abime : les quatre pieces stellaires au palier 8 (abyssium) absorbent les degats avant l'armure, pour passer la MekaSuit
 * chargee (100 % du decor, 90 % des coups, 50 % de la magie avec son module). La garde prend tout le decor ({@link PikoDamageTypes#ABYSSAL_GUARD_FULL}),
 * 92 % des coups et 60 % de la magie ; rien de ce qui contourne l'invulnerabilite ou l'armure (vide, faim, noyade).
 * Elle se paie un point par point absorbe, partage entre les quatre pieces : en durabilite pour une piece stellaire, en energie pour une
 * piece Nova d'abyssium (2 000 FE le point, le tarif du bouclier energetique). Les deux se melangent. Une piece qui ne peut plus
 * payer un point (stellaire a son dernier point, Nova sous 2 000 FE) eteint la garde jusqu'a la reparation ou la recharge.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class AbyssalGuard {
    public static final float ATTACK_RATIO = 0.92f;
    public static final float MAGIC_RATIO = 0.6f;
    /** Ce que paie une piece Nova d'abyssium par point de sa part : le tarif du bouclier energetique. */
    public static final int NOVA_FE_PER_POINT = NovaArmorEffects.SHIELD_FE_PER_DAMAGE;

    public enum State { NONE, WORN_OUT, ACTIVE }

    private AbyssalGuard() {}

    /**
     * NONE sans une piece d'abyssium a chaque place (stellaire au niveau 8 ou Nova d'abyssium de cette case), WORN_OUT si l'une ne peut
     * plus payer un point, sinon ACTIVE.
     */
    public static State state(Player player) {
        boolean wornOut = false;
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!abyssal(stack, slot)) {
                return State.NONE;
            }
            if (payable(stack) < 1) {
                wornOut = true;
            }
        }
        return wornOut ? State.WORN_OUT : State.ACTIVE;
    }

    /** La piece stellaire au niveau 8 ou la piece Nova d'abyssium de cette case. */
    private static boolean abyssal(ItemStack stack, EquipmentSlot slot) {
        if (stack.getItem() instanceof StellarArmorItem piece) {
            return piece.getEquipmentSlot() == slot && ToolStats.tier(stack) == ToolTier.ABYSSIUM;
        }
        return stack.getItem() instanceof NovaArmorItem piece && piece.getEquipmentSlot() == slot && NovaArmorItem.isAbyssal(stack);
    }

    /**
     * Les points de part que cette piece peut encore payer : ses points restants moins le dernier pour une piece stellaire, son energie
     * divisee par {@link #NOVA_FE_PER_POINT} pour une piece Nova.
     */
    public static float payable(ItemStack stack) {
        if (stack.getItem() instanceof NovaArmorItem) {
            return NovaEnergy.get(stack) / (float) NOVA_FE_PER_POINT;
        }
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue() - 1);
    }

    /** La part des degats que la garde absorbe, selon leur sorte. */
    public static float ratio(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return 0;
        }
        if (source.is(PikoDamageTypes.ABYSSAL_GUARD_FULL)) {
            return 1;
        }
        if (source.is(PikoDamageTypes.ABYSSAL_GUARD_MAGIC)) {
            return MAGIC_RATIO;
        }
        if (source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return 0;
        }
        return ATTACK_RATIO;
    }

    /** Ce que l'armure peut encore payer : quatre fois la plus petite part payable (l'usure se partage en quatre). */
    public static float capacity(Player player) {
        float least = Float.MAX_VALUE;
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            least = Math.min(least, payable(player.getItemBySlot(slot)));
        }
        return Math.max(0, least) * NovaArmorEffects.ARMOR_SLOTS.size();
    }

    /** Ce que la garde absorbe de ces degats (0 si elle est eteinte), en usant l'armure d'autant ; jamais plus que {@link #capacity}. */
    public static float absorb(Player player, DamageSource source, float amount) {
        if (!(amount > 0) || state(player) != State.ACTIVE) {
            return 0;
        }
        float absorbed = Math.min(amount * ratio(source), capacity(player));
        if (absorbed > 0) {
            wear(player, absorbed);
        }
        return absorbed;
    }

    /**
     * Un quart de l'absorbe par piece. Une piece stellaire le paie en durabilite : la fraction est tiree au hasard, pour qu'un point de
     * feu n'use pas quatre points, et elle garde toujours son dernier point (la garde s'eteint au lieu de la casser). Une piece Nova le
     * paie en energie, au FE pres. En creatif, rien n'est paye.
     */
    private static void wear(Player player, float absorbed) {
        float share = absorbed / NovaArmorEffects.ARMOR_SLOTS.size();
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof NovaArmorItem) {
                if (!player.hasInfiniteMaterials()) {
                    // au FE superieur, sans payer un FE de plus pour une poussiere de calcul flottant (2,3 points : 4 600 FE, pas 4 601)
                    NovaEnergy.tryDrain(stack, Math.min(NovaEnergy.get(stack), (int) Math.ceil(share * NOVA_FE_PER_POINT - 1e-3f)));
                }
                continue;
            }
            int points = (int) share;
            if (player.getRandom().nextFloat() < share - points) {
                points++;
            }
            points = Math.min(points, stack.getMaxDamage() - stack.getDamageValue() - 1);
            if (points > 0) {
                stack.hurtAndBreak(points, player, slot);
            }
        }
    }

    /**
     * Apres les autres mods (priorite basse), et avant le bouclier et l'invulnerabilite qui suit un coup, que Minecraft regarde
     * ensuite ({@link DamageWindow}) : la garde laisse un coup pare au bouclier, et pendant l'invulnerabilite, elle n'absorbe que ce
     * qui depasse le plus gros coup brut recu. Un coup absorbe en entier est annule : la garde pose l'invulnerabilite qu'aurait posee le
     * coup, pour que la lave (un coup par tick) ne se paie qu'une fois toutes les 10 ticks.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        DamageWindow.restore(event, player);
        DamageSource source = event.getSource();
        float amount = event.getAmount();
        float ratio = ratio(source);
        if (ratio <= 0 || !(amount > 0)) {
            return;
        }
        float above = DamageWindow.above(player, source, amount);
        if (!(above > 0)) {
            return;
        }
        State state = state(player);
        if (state == State.WORN_OUT) {
            player.displayClientMessage(Component.translatable("message.piko.abyssal_guard.worn_out").withStyle(ChatFormatting.RED), true);
        }
        if (state != State.ACTIVE) {
            return;
        }
        float absorbed = Math.min(above * ratio, capacity(player));
        if (!(absorbed > 0)) {
            return;
        }
        wear(player, absorbed);
        if (absorbed >= above) {
            DamageWindow.cancel(event, player, amount);
            return;
        }
        float passed = amount - absorbed;
        event.setAmount(passed);
        DamageWindow.landed(event, player, amount, passed);
        player.level().playSound(null, player.blockPosition(), PikoSounds.SHIELD_HIT.get(), SoundSource.PLAYERS, 0.8f, 0.6f);
    }
}
