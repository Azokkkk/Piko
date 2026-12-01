package fr.piko.tool;

import fr.piko.energy.EnergyItems;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Outil Piko : un seul objet par sorte d'outil, dont le niveau (stellarite -> astralium) est un composant.
 * Nom, couleur, vitesse, durabilite et emplacements d'impregnation suivent le niveau.
 */
public class PikoToolItem extends Item implements UpgradableGear {
    private final ToolKind kind;

    public PikoToolItem(ToolKind kind) {
        super(ToolStats.defaults(kind));
        this.kind = kind;
    }

    public ToolKind kind() {
        return kind;
    }

    @Override
    public void applyTier(ItemStack stack, ToolTier tier) {
        ToolStats.apply(stack, tier, infusions(stack).reach());
    }

    /**
     * Impregnations d'un outil ou d'une piece d'armure stellaire : la liste gardee, devoree ou non. Ce qui fait jouer une impregnation lit
     * {@link Devouring#effective} ; l'autel, les statistiques ecrites, l'API et la capacite d'energie lisent celle-ci.
     */
    public static Infusions infusions(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.INFUSIONS.get(), Infusions.EMPTY);
    }

    public static int energy(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0);
    }

    /**
     * Les impregnations « enchantement » (Celerite, Fortune nebulaire, Toucher delicat, Trempe, Moisson…) : leurs niveaux sont dans le registre.
     * Devore, l'outil n'a plus que ses vrais enchantements.
     */
    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return Math.max(super.getEnchantmentLevel(stack, enchantment), InfusionEnchantments.level(Devouring.effective(stack), enchantment));
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        return InfusionEnchantments.withInfusions(super.getAllEnchantments(stack, lookup), Devouring.effective(stack), lookup);
    }

    /**
     * Surcharge : l'energie paie l'usure ; Incassable : l'outil s'arrete a 1 point de durabilite. Devore, ces protections s'eteignent (il
     * s'use, la Surcharge garde son energie), mais il s'arrete encore a 1 point si elles l'auraient protege ({@link Devouring#wear}).
     */
    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) {
        Infusions infusions = Devouring.effective(stack);
        if (infusions.has(Infusion.OVERCHARGE) && energy(stack) >= Infusion.OVERCHARGE_COST * amount) {
            stack.set(PikoDataComponents.ENERGY.get(), energy(stack) - Infusion.OVERCHARGE_COST * amount);
            return 0;
        }
        if (infusions.active(Combo.UNBREAKABLE)) {
            return Math.max(0, Math.min(amount, stack.getMaxDamage() - 1 - stack.getDamageValue()));
        }
        return Devouring.wear(stack, amount);
    }

    /**
     * Une fois par seconde, un outil forge avec des valeurs plus anciennes que celles de son palier se remet a jour (l'epee en abyssium
     * passee a 50) ; Echo : se repare de 1 point toutes les 5 secondes. Une devoration passee s'efface (cote serveur : le client recoit
     * l'objet sans elle) ; devore, l'outil ne fait jouer ni Echo ni les effets d'addon.
     */
    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        if (!level.isClientSide) {
            Devouring.clearIfExpired(stack, level.getGameTime());
        }
        if (!level.isClientSide && level.getGameTime() % 20 == 0) {
            ToolStats.refresh(stack);
        }
        Infusions infusions = Devouring.effective(stack);
        if (!level.isClientSide && stack.isDamaged() && level.getGameTime() % 100 == 0 && infusions.has(Infusion.ECHO)) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
        InfusionEffects.each(infusions, "inventoryTick", effect -> effect.inventoryTick(stack, level, entity, slot, selected));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.piko." + kind.id(), Component.translatable(ToolStats.tier(stack).translationKey()));
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ToolStats.tier(stack).repairItem());
    }

    @Override
    public int getEnchantmentValue() {
        return 14;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(kind == ToolKind.SWORD ? 1 : 2, attacker, EquipmentSlot.MAINHAND);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return kind != ToolKind.SWORD || !player.isCreative();
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return switch (kind) {
            case PICKAXE, HAMMER -> ItemAbilities.DEFAULT_PICKAXE_ACTIONS.contains(ability);
            case AXE -> ItemAbilities.DEFAULT_AXE_ACTIONS.contains(ability);
            case SHOVEL, EXCAVATOR -> ItemAbilities.DEFAULT_SHOVEL_ACTIONS.contains(ability);
            case SWORD -> ItemAbilities.DEFAULT_SWORD_ACTIONS.contains(ability);
        };
    }

    /** Hache : ecorcer / gratter / decirer ; pelle et excavatrice : faire un chemin. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        List<ItemAbility> abilities = switch (kind) {
            case AXE -> List.of(ItemAbilities.AXE_STRIP, ItemAbilities.AXE_SCRAPE, ItemAbilities.AXE_WAX_OFF);
            case SHOVEL, EXCAVATOR -> List.of(ItemAbilities.SHOVEL_FLATTEN);
            default -> List.of();
        };
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (ItemAbility ability : abilities) {
            BlockState modified = level.getBlockState(pos).getToolModifiedState(context, ability, false);
            if (modified != null) {
                level.playSound(context.getPlayer(), pos, kind == ToolKind.AXE ? SoundEvents.AXE_STRIP : SoundEvents.SHOVEL_FLATTEN,
                        SoundSource.BLOCKS, 1f, 1f);
                if (!level.isClientSide) {
                    level.setBlock(pos, modified, Block.UPDATE_ALL_IMMEDIATE);
                    if (context.getPlayer() != null) {
                        context.getItemInHand().hurtAndBreak(1, context.getPlayer(), LivingEntity.getSlotForHand(context.getHand()));
                    }
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }

    /**
     * Niveau, zone et impregnations. Pas la ligne d'energie : {@code PikoTooltips} l'ajoute a tout objet Piko qui a la capacite d'energie
     * (l'outil l'a avec la surcharge), la redire ici la montrait deux fois. Devore, il garde ses cases et la liste de ses impregnations, grisee.
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ToolTier tier = ToolStats.tier(stack);
        tooltip.add(Component.translatable("tooltip.piko.tool.tier", tier.ordinal() + 1, ToolTier.values().length)
                .withStyle(style -> style.withColor(tier.color())));
        if (kind.area() > 1) {
            tooltip.add(Component.translatable("tooltip.piko.tool.area").withStyle(ChatFormatting.GRAY));
        }
        Infusions infusions = infusions(stack);
        tooltip.add(Component.translatable("tooltip.piko.tool.slots", infusions.size(), tier.infusionSlots()).withStyle(ChatFormatting.DARK_GRAY));
        InfusionTooltips.append(infusions, tooltip, Devouring.isDevoured(stack));
        appendRelic(stack, tooltip);
    }

    /** La relique de l'epee : son nom a sa couleur et ce qu'elle fait ; une relique inconnue en gris, sans planter. */
    private static void appendRelic(ItemStack stack, List<Component> tooltip) {
        net.minecraft.resources.ResourceLocation key = fr.piko.tool.relic.Relics.rawKey(stack);
        if (key == null) {
            return;
        }
        fr.piko.tool.relic.Relic relic = fr.piko.tool.relic.Relic.byKey(key).orElse(null);
        if (relic == null) {
            tooltip.add(Component.translatable("tooltip.piko.relic.unknown", key.toString()).withStyle(ChatFormatting.GRAY));
            return;
        }
        String id = relic.key().getPath();
        tooltip.add(Component.translatable("tooltip.piko.relic", Component.translatable("relic.piko." + id))
                .withStyle(style -> style.withColor(relic.color() & 0xFFFFFF)));
        tooltip.add(Component.translatable("relic.piko." + id + ".desc").withStyle(ChatFormatting.GRAY));
    }

    /** Une recharge ne change que l'energie : ni l'animation de la main ni le minage en cours ne repartent ({@link EnergyItems}). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean changed) {
        return changed || !EnergyItems.onlyEnergyChanged(from, to);
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack from, ItemStack to) {
        return !EnergyItems.onlyEnergyChanged(from, to);
    }
}
