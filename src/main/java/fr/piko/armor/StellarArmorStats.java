package fr.piko.armor;

import fr.piko.Piko;
import fr.piko.registry.PikoDataComponents;
import fr.piko.tool.Infusion;
import fr.piko.tool.Infusions;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Les valeurs de l'armure stellaire viennent de son palier, comme celles des outils : on les ecrit dans les composants vanilla
 * (durabilite, attributs, resistance au feu). Une piece sans composant de palier vaut la stellarite (le materiau {@code piko:stellar}).
 */
public final class StellarArmorStats {
    public static final ResourceLocation STRIDE_ID = Piko.id("stride");

    /**
     * Armure par palier : casque, plastron, jambieres, bottes. L'abyssium (palier 8) passe au-dessus de chaque armure du pack
     * (au mieux 7, 12, 10 et 8 par case au releve du 24 novembre 2026).
     */
    private static final int[][] DEFENSE = {{2, 6, 5, 2}, {3, 7, 5, 3}, {3, 8, 6, 3}, {3, 8, 6, 3}, {3, 9, 7, 3}, {4, 9, 7, 4}, {4, 10, 8, 4}, {8, 13, 11, 9}};
    private static final int[] TOUGHNESS = {0, 1, 2, 3, 4, 5, 5, 7};
    private static final double[] KNOCKBACK = {0, 0, 0, 0.1, 0.1, 0.15, 0.15, 0.25};
    /** Multiplicateur de la durabilite vanilla de chaque piece (11, 16, 15, 13). */
    private static final int[] DURABILITY = {20, 30, 40, 50, 75, 90, 110, 340};

    private StellarArmorStats() {}

    /** Une piece neuve du palier donne, avec ces impregnations. */
    public static ItemStack create(Item piece, ToolTier tier, Infusion... infusions) {
        return create(piece, tier, Infusions.of(infusions));
    }

    /** Une piece neuve du palier donne, avec ces impregnations (celles d'addon comprises). */
    public static ItemStack create(Item piece, ToolTier tier, Infusions infusions) {
        ItemStack stack = new ItemStack(piece);
        stack.set(PikoDataComponents.INFUSIONS.get(), infusions);
        apply(stack, tier);
        return stack;
    }

    public static int defense(ArmorItem.Type type, ToolTier tier) {
        return DEFENSE[tier.ordinal()][index(type)];
    }

    public static int toughness(ToolTier tier) {
        return TOUGHNESS[tier.ordinal()];
    }

    public static double knockback(ToolTier tier) {
        return KNOCKBACK[tier.ordinal()];
    }

    public static int durability(ArmorItem.Type type, ToolTier tier) {
        return type.getDurability(DURABILITY[tier.ordinal()]);
    }

    private static int index(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 0;
            case CHESTPLATE -> 1;
            case LEGGINGS -> 2;
            default -> 3;
        };
    }

    /** Remet a jour une piece forgee avec des valeurs plus anciennes que celles de son palier ; vrai si elle a change. */
    public static boolean refresh(ItemStack stack) {
        // un palier inconnu (garde tel quel) n'est pas remis a jour : ce serait le reecrire en stellarite
        if (!stack.has(PikoDataComponents.TOOL_TIER.get()) || !(stack.getItem() instanceof ArmorItem armor) || ToolStats.knownTier(stack) == null) {
            return false;
        }
        ToolTier tier = ToolStats.tier(stack);
        ArmorItem.Type type = armor.getType();
        ResourceLocation id = ResourceLocation.withDefaultNamespace("armor." + type.getName());
        double stored = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                .filter(entry -> entry.attribute().is(Attributes.ARMOR) && entry.modifier().id().equals(id))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
        if (stack.getMaxDamage() == durability(type, tier) && stored == defense(type, tier)) {
            return false;
        }
        apply(stack, tier);
        return true;
    }

    /** Applique un palier en gardant la proportion de durabilite restante et les impregnations (Elan ajoute de la vitesse). */
    public static void apply(ItemStack stack, ToolTier tier) {
        ArmorItem.Type type = ((ArmorItem) stack.getItem()).getType();
        int oldMax = stack.getMaxDamage();
        int oldDamage = stack.getDamageValue();
        int max = durability(type, tier);
        stack.set(PikoDataComponents.TOOL_TIER.get(), tier.key());
        stack.set(DataComponents.MAX_DAMAGE, max);
        stack.set(DataComponents.DAMAGE, oldMax > 0 ? Math.min(max - 1, Math.round((float) oldDamage * max / oldMax)) : 0);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes(type, tier, PikoToolItem.infusions(stack)));
        if (tier.ordinal() >= ToolTier.ORICHALCUM.ordinal()) {
            stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE);
        }
    }

    /** Memes identifiants que l'armure vanilla (armor.helmet...), pour que deux pieces de la meme case ne s'additionnent jamais. */
    static ItemAttributeModifiers attributes(ArmorItem.Type type, ToolTier tier, Infusions infusions) {
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(type.getSlot());
        ResourceLocation id = ResourceLocation.withDefaultNamespace("armor." + type.getName());
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(id, defense(type, tier), AttributeModifier.Operation.ADD_VALUE), group)
                .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, toughness(tier), AttributeModifier.Operation.ADD_VALUE), group);
        if (knockback(tier) > 0) {
            builder.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, knockback(tier), AttributeModifier.Operation.ADD_VALUE), group);
        }
        if (infusions.has(Infusion.STRIDE)) {
            builder.add(Attributes.MOVEMENT_SPEED, new AttributeModifier(STRIDE_ID, Infusion.STRIDE_SPEED,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE), group);
        }
        return builder.build();
    }
}
