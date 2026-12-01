package fr.piko.armor;

import fr.piko.tool.InfusionEffects;
import fr.piko.tool.InfusionEnchantments;
import fr.piko.Piko;
import fr.piko.registry.PikoArmorMaterials;
import fr.piko.tool.Combo;
import fr.piko.tool.Devouring;
import fr.piko.tool.Infusion;
import fr.piko.tool.Infusions;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import fr.piko.tool.UpgradableGear;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

/**
 * Piece d'armure stellaire : un seul objet par piece, dont le palier (stellarite -> astralium) est un composant, comme les outils Piko.
 * Elle monte a l'autel d'impregnation (metal fondu ou 3 lingots) et prend les impregnations de sa piece, plus Trempe et Echo.
 */
public class StellarArmorItem extends ArmorItem implements UpgradableGear {
    public StellarArmorItem(Type type) {
        super(PikoArmorMaterials.STELLAR, type, new Item.Properties().durability(StellarArmorStats.durability(type, ToolTier.STELLARITE)));
    }

    @Override
    public void applyTier(ItemStack stack, ToolTier tier) {
        StellarArmorStats.apply(stack, tier);
    }

    /** Les impregnations « enchantement » (Bulle, Braise, Plume, Trempe) : leurs niveaux sont dans le registre. Devoree, aucune. */
    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return Math.max(super.getEnchantmentLevel(stack, enchantment), InfusionEnchantments.level(Devouring.effective(stack), enchantment));
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        return InfusionEnchantments.withInfusions(super.getAllEnchantments(stack, lookup), Devouring.effective(stack), lookup);
    }

    /**
     * Incassable (Trempe + Echo) : la piece s'arrete a 1 point de durabilite. Devoree, Incassable s'eteint (elle s'use), mais elle s'arrete
     * encore a 1 point ({@link Devouring#wear}).
     */
    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) {
        if (Devouring.effective(stack).active(Combo.UNBREAKABLE)) {
            return Math.max(0, Math.min(amount, stack.getMaxDamage() - 1 - stack.getDamageValue()));
        }
        return Devouring.wear(stack, amount);
    }

    /**
     * Une fois par seconde, une piece forgee avec des valeurs plus anciennes que celles de son palier se remet a jour ; Echo la repare
     * de 1 point toutes les 5 secondes, portee ou dans l'inventaire. Une devoration passee s'efface (cote serveur) ; devoree, la piece ne fait
     * jouer ni Echo ni les effets d'addon.
     */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide) {
            Devouring.clearIfExpired(stack, level.getGameTime());
        }
        if (!level.isClientSide && level.getGameTime() % 20 == 0) {
            StellarArmorStats.refresh(stack);
        }
        Infusions infusions = Devouring.effective(stack);
        if (!level.isClientSide && stack.isDamaged() && level.getGameTime() % 100 == 0 && infusions.has(Infusion.ECHO)) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
        InfusionEffects.each(infusions, "inventoryTick", effect -> effect.inventoryTick(stack, level, entity, slot, selected));
    }

    /** Une texture par palier. */
    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return Piko.id("textures/models/armor/stellar_" + ToolStats.tier(stack).id() + "_layer_" + (innerModel ? 2 : 1) + ".png");
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(), Component.translatable(ToolStats.tier(stack).translationKey()));
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ToolStats.tier(stack).repairItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ToolTier tier = ToolStats.tier(stack);
        tooltip.add(Component.translatable("tooltip.piko.tool.tier", tier.ordinal() + 1, ToolTier.values().length)
                .withStyle(style -> style.withColor(tier.color())));
        Infusions infusions = PikoToolItem.infusions(stack);
        tooltip.add(Component.translatable("tooltip.piko.tool.slots", infusions.size(), tier.infusionSlots()).withStyle(ChatFormatting.DARK_GRAY));
        // la liste gardee, grisee si la piece est devoree
        fr.piko.tool.InfusionTooltips.append(infusions, tooltip, Devouring.isDevoured(stack));
        if (tier == ToolTier.ABYSSIUM) {
            tooltip.add(Component.translatable("tooltip.piko.armor.abyssal_guard", Math.round(AbyssalGuard.ATTACK_RATIO * 100),
                    Math.round(AbyssalGuard.MAGIC_RATIO * 100)).withStyle(style -> style.withColor(tier.color())));
        }
    }
}
