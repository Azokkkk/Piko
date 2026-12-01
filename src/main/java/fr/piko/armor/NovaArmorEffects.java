package fr.piko.armor;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.nova.NovaModule;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import fr.piko.Piko;
import fr.piko.registry.PikoSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Fait fonctionner les modules de l'armure Nova (cote serveur). Les modules continus sont evalues
 * toutes les {@link #PERIOD} ticks et payent leur energie pour toute la periode d'un coup.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class NovaArmorEffects {
    public static final int PERIOD = 5;
    public static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    public static final int SOLAR_FE_PER_TICK = 25;
    public static final int SHIELD_FE_PER_DAMAGE = 2_000;
    public static final int FALL_FE_PER_BLOCK = 80;
    public static final double MAGNET_RANGE = 8.0;

    private static final ResourceLocation SPEED = Piko.id("nova_speed");
    private static final ResourceLocation JUMP = Piko.id("nova_jump");
    private static final ResourceLocation SAFE_FALL = Piko.id("nova_safe_fall");
    private static final ResourceLocation STEP = Piko.id("nova_step");
    private static final ResourceLocation FLIGHT = Piko.id("nova_flight");
    private static final float NORMAL_FLY_SPEED = 0.05f;
    private static final float THRUST_FLY_SPEED = 0.1f;

    private NovaArmorEffects() {}

    /** La piece d'armure Nova portee dans ce slot, ou un ItemStack vide. */
    public static ItemStack nova(Player player, EquipmentSlot slot) {
        ItemStack stack = player.getItemBySlot(slot);
        return stack.getItem() instanceof NovaArmorItem ? stack : ItemStack.EMPTY;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.tickCount % PERIOD != 0) {
            return;
        }
        tickArmor(player);
    }

    /**
     * Un tour de l'armure portee (toutes les {@link #PERIOD} ticks, cote serveur) : chaque module installe, connu, actif et sur la bonne
     * piece paie son energie (cout du registre) puis tourne ; les modules inconnus ne tournent pas. Ensuite les effets de Piko, puis
     * le rappel tick de chaque module d'addon avec son niveau qui tourne (0 sinon).
     */
    public static void tickArmor(Player player) {
        Map<ResourceLocation, Integer> running = new HashMap<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = nova(player, slot);
            int protection = 0;
            if (!stack.isEmpty()) {
                NovaModules modules = NovaArmorItem.modules(stack);
                if (modules.enabled(ModuleType.SOLAR_CHARGE) && player.level().isDay() && player.level().canSeeSky(player.blockPosition().above())) {
                    NovaEnergy.add(stack, SOLAR_FE_PER_TICK * PERIOD);
                }
                for (Holder<NovaModule> holder : modules.installedModules()) {
                    ResourceLocation id = holder.unwrapKey().orElseThrow().location();
                    NovaModule module = holder.value();
                    if (!modules.enabled(id) || !module.fits(slot)) {
                        continue;
                    }
                    int level = modules.level(id);
                    // un drawing d'addon qui leve vaut vrai, le defaut de l'API : le module paie son cout
                    int cost = fr.piko.addon.AddonCalls.get(module.effect(), "drawing", () -> module.costPerTick(player, level),
                            module.displayCost(level)) * PERIOD;
                    boolean paid = cost > 0 ? NovaEnergy.tryDrain(stack, cost) : NovaEnergy.get(stack) > 0;
                    if (paid) {
                        running.merge(id, level, Integer::sum);
                        if (id.equals(ModuleType.PROTECTION.key())) {
                            protection = level;
                        }
                    }
                }
            }
            applyProtection(player, slot, protection);
        }
        apply(player, running);
        PikoRegistries.NOVA_MODULES.holders().forEach(holder -> {
            ResourceLocation id = holder.key().location();
            if (!id.getNamespace().equals(Piko.MOD_ID)) {
                var effect = holder.value().effect();
                fr.piko.addon.AddonCalls.run(effect, "tick", () -> effect.tick(player, running.getOrDefault(id, 0)));
            }
        });
    }

    private static void apply(Player player, Map<ResourceLocation, Integer> running) {
        int nightVision = running.getOrDefault(ModuleType.NIGHT_VISION.key(), 0);
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        if (nightVision > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
        } else if (current != null && current.isAmbient() && current.getDuration() <= 300) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
        if (running.containsKey(ModuleType.WATER_BREATHING.key()) && player.isUnderWater()) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 40, 0, true, false, true));
        }

        int speed = running.getOrDefault(ModuleType.SPEED.key(), 0);
        modifier(player, Attributes.MOVEMENT_SPEED, SPEED, 0.25 * speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, speed > 0);
        int jump = running.getOrDefault(ModuleType.JUMP_BOOST.key(), 0);
        modifier(player, Attributes.JUMP_STRENGTH, JUMP, 0.12 * jump, AttributeModifier.Operation.ADD_VALUE, jump > 0);
        modifier(player, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL, 1.5 * jump, AttributeModifier.Operation.ADD_VALUE, jump > 0);
        modifier(player, Attributes.STEP_HEIGHT, STEP, 0.6, AttributeModifier.Operation.ADD_VALUE, running.containsKey(ModuleType.STEP_ASSIST.key()));
        modifier(player, NeoForgeMod.CREATIVE_FLIGHT, FLIGHT, 1.0, AttributeModifier.Operation.ADD_VALUE, running.containsKey(ModuleType.FLIGHT.key()));
        // Propulseur : avec le Vol, vitesse x2 en brulant l'hydrogene d'une bonbonne de l'inventaire (1 mB par tick de vol)
        boolean thrust = running.containsKey(ModuleType.THRUSTER.key()) && running.containsKey(ModuleType.FLIGHT.key())
                && player.getAbilities().flying && burnHydrogen(player, PERIOD);
        // On ne touche a la vitesse de vol que pour le propulseur : pendant la poussee, puis pour revenir a la normale.
        // Une autre vitesse (reglee par un autre mod) n'est jamais modifiee.
        float flySpeed = player.getAbilities().getFlyingSpeed();
        if (thrust ? flySpeed != THRUST_FLY_SPEED : flySpeed == THRUST_FLY_SPEED) {
            player.getAbilities().setFlyingSpeed(thrust ? THRUST_FLY_SPEED : NORMAL_FLY_SPEED);
            player.onUpdateAbilities();
        }

        if (running.containsKey(ModuleType.HUNGERLESS_SPRINT.key()) && player.isSprinting()) {
            player.getFoodData().setExhaustion(0);
        }
        if (running.containsKey(ModuleType.MAGNET.key())) {
            pullItems(player);
        }
    }

    /** Retire {@code amount} mB d'hydrogene d'une bonbonne portee ; faux s'il n'y en a pas assez. */
    private static boolean burnHydrogen(Player player, int amount) {
        net.neoforged.neoforge.fluids.FluidStack wanted = fr.piko.registry.PikoFluids.get(fr.piko.fluid.PikoFluid.HYDROGEN).stack(amount);
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.is(fr.piko.registry.PikoItems.GAS_TANK.get())) {
                continue;
            }
            var handler = stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
            if (handler != null && handler.drain(wanted, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE).getAmount() == amount) {
                handler.drain(wanted, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                return true;
            }
        }
        return false;
    }

    /**
     * Protection renforcee : de la robustesse seulement. L'armure Nova vaut deja la netherite (20 points) ; quelques points
     * d'armure de plus l'envoyaient au plafond du jeu (80 % des degats retires a chaque coup).
     */
    private static void applyProtection(Player player, EquipmentSlot slot, int level) {
        ResourceLocation toughness = Piko.id("nova_toughness_" + slot.getName());
        modifier(player, Attributes.ARMOR_TOUGHNESS, toughness, level, AttributeModifier.Operation.ADD_VALUE, level > 0);
    }

    private static void modifier(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount,
                                 AttributeModifier.Operation operation, boolean active) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (active) {
            AttributeModifier existing = instance.getModifier(id);
            if (existing == null || existing.amount() != amount) {
                instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
            }
        } else if (instance.getModifier(id) != null) {
            instance.removeModifier(id);
            if (attribute == NeoForgeMod.CREATIVE_FLIGHT && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }

    private static void pullItems(Player player) {
        Vec3 target = player.position().add(0, 0.6, 0);
        var box = player.getBoundingBox().inflate(MAGNET_RANGE);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, box, entity -> !entity.hasPickUpDelay())) {
            item.setDeltaMovement(target.subtract(item.position()).normalize().scale(0.45));
        }
        for (ExperienceOrb orb : player.level().getEntitiesOfClass(ExperienceOrb.class, box)) {
            orb.setDeltaMovement(target.subtract(orb.position()).normalize().scale(0.45));
        }
    }

    /**
     * Bouclier energetique, devant l'armure : absorbe un sixieme des degats par niveau (la moitie au niveau 3), a 2 000 FE
     * le point. A 75 % pour 400 FE le point, il rendait le porteur presque invincible. Il passe en dernier, apres la Garde de l'abime,
     * et prend ce qu'elle laisse. Il n'absorbe et ne paie que ce que Minecraft laisserait passer ({@link DamageWindow#above}) :
     * rien pour un coup pare au bouclier, et pendant l'invulnerabilite qui suit un coup, seulement ce qui depasse le plus gros coup brut recu.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        DamageWindow.restore(event, player);
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        ItemStack chest = nova(player, EquipmentSlot.CHEST);
        NovaModules modules = NovaArmorItem.modules(chest);
        if (chest.isEmpty() || !modules.enabled(ModuleType.ENERGY_SHIELD)) {
            return;
        }
        float amount = event.getAmount();
        float absorbed = DamageWindow.above(player, event.getSource(), amount) * Math.min(3, modules.level(ModuleType.ENERGY_SHIELD)) / 6f;
        if (!(absorbed > 0)) {
            return;
        }
        // au FE superieur, sans payer un FE de plus pour une poussiere de calcul flottant
        int cost = (int) Math.ceil(absorbed * SHIELD_FE_PER_DAMAGE - 1e-3f);
        if (NovaEnergy.tryDrain(chest, cost)) {
            event.setAmount(amount - absorbed);
            DamageWindow.landed(event, player, amount, amount - absorbed);
            player.level().playSound(null, player.blockPosition(), PikoSounds.SHIELD_HIT.get(), SoundSource.PLAYERS, 0.8f, 1.0f);
        }
    }

    /** Anti-chute : annule les degats de chute si les bottes ont assez d'energie. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getDistance() <= 3) {
            return;
        }
        ItemStack boots = nova(player, EquipmentSlot.FEET);
        if (!boots.isEmpty() && NovaArmorItem.modules(boots).enabled(ModuleType.FALL_PROTECTION)
                && NovaEnergy.tryDrain(boots, (int) Math.ceil(event.getDistance()) * FALL_FE_PER_BLOCK)) {
            event.setDamageMultiplier(0);
        }
    }
}
