package fr.piko.armor;

import fr.piko.energy.EnergyHelper;
import fr.piko.energy.EnergyItems;
import fr.piko.registry.PikoArmorMaterials;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

/** Piece de l'armure Nova : stocke 1 MFE et recoit des modules a la Station de Modification. */
public class NovaArmorItem extends ArmorItem {
    public NovaArmorItem(Type type, Properties properties) {
        super(PikoArmorMaterials.NOVA, type, properties.stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                .component(PikoDataComponents.MODULES.get(), NovaModules.EMPTY));
    }

    /** Vrai pour une piece montee a l'abyssium a l'etabli (avec la piece stellaire d'abyssium de sa case). */
    public static boolean isAbyssal(ItemStack stack) {
        return stack.getItem() instanceof NovaArmorItem && stack.has(PikoDataComponents.ABYSSAL.get());
    }

    /** Texture du modele 3D, commune aux 4 pieces. */
    @Override
    public net.minecraft.resources.ResourceLocation getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity,
                                                                    net.minecraft.world.entity.EquipmentSlot slot,
                                                                    net.minecraft.world.item.ArmorMaterial.Layer layer, boolean innerModel) {
        return fr.piko.Piko.id("textures/models/armor/nova_armor.png");
    }

    /**
     * Une piece d'abyssium vaut la piece stellaire au niveau 8 (protection, robustesse, recul, memes identifiants de modificateurs) ;
     * les valeurs se calculent a partir du marqueur, rien n'est ecrit dans la piece. Sans lui, celles du materiau Nova.
     */
    @Override
    public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        if (isAbyssal(stack)) {
            return StellarArmorStats.attributes(getType(), fr.piko.tool.ToolTier.ABYSSIUM, fr.piko.tool.Infusions.EMPTY);
        }
        return super.getDefaultAttributeModifiers(stack);
    }

    /** « Casque Nova d'abyssium »... pour une piece montee a l'abyssium. */
    @Override
    public Component getName(ItemStack stack) {
        return isAbyssal(stack) ? Component.translatable(getDescriptionId() + ".abyssal") : super.getName(stack);
    }

    public static NovaModules modules(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.MODULES.get(), NovaModules.EMPTY);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * NovaEnergy.get(stack) / NovaEnergy.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.5f + 0.25f * (1f - (float) NovaEnergy.get(stack) / NovaEnergy.CAPACITY), 0.8f, 1f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        NovaModules modules = modules(stack);
        var known = modules.installedModules();
        List<String> unknown = modules.unknown();
        if (known.isEmpty() && unknown.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.piko.no_modules").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.piko.modules").withStyle(ChatFormatting.LIGHT_PURPLE));
            for (var holder : known) {
                net.minecraft.resources.ResourceLocation id = holder.unwrapKey().orElseThrow().location();
                Component name = Component.translatable(fr.piko.api.nova.NovaModule.translationKey(id));
                Component line = holder.value().maxLevel() > 1
                        ? Component.translatable("tooltip.piko.module_level", name, modules.level(id))
                        : name;
                tooltip.add(Component.literal(" • ").append(line)
                        .withStyle(modules.enabled(id) ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
            }
            for (String key : unknown) {
                net.minecraft.resources.ResourceLocation id = NovaModules.id(key);
                tooltip.add(Component.literal(" • ").append(Component.translatable("tooltip.piko.unknown_module", id == null ? key : id.getNamespace()))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        if (isAbyssal(stack)) {
            tooltip.add(Component.translatable("tooltip.piko.armor.abyssal_guard.energy", Math.round(AbyssalGuard.ATTACK_RATIO * 100),
                    Math.round(AbyssalGuard.MAGIC_RATIO * 100)).withStyle(style -> style.withColor(fr.piko.tool.ToolTier.ABYSSIUM.color())));
        }
    }

    /** Affichage de l'energie dans les infobulles de l'armure. */
    public static String energyText(ItemStack stack) {
        return EnergyHelper.format(NovaEnergy.get(stack)) + " / " + EnergyHelper.format(NovaEnergy.CAPACITY);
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
