package fr.piko.tool;

import fr.piko.Piko;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Blocks;

/**
 * Les caracteristiques d'un outil Piko viennent de son niveau : on les ecrit dans les composants vanilla
 * (outil, durabilite, attributs). Vanilla gere ensuite le minage, l'usure et les degats.
 */
public final class ToolStats {
    public static final ResourceLocation REACH_ID = Piko.id("reach");
    /** Modificateur de degats de Coupe-Monde, ajoute a la lecture des attributs ({@link InfusionEffects#onAttributes}). */
    public static final ResourceLocation WORLD_CLEAVER_ID = Piko.id("world_cleaver");

    private ToolStats() {}

    /** Degats affiches de l'epee en abyssium, poing compris (suggestion n° 14). */
    public static final float ABYSSIUM_SWORD_DAMAGE = 50f;

    /**
     * Le modificateur de base des degats d'attaque d'un outil de cette sorte a ce palier (sans le poing, que l'infobulle ajoute) : 3 pour
     * l'epee plus le bonus du palier, sauf l'epee en abyssium, qui porte 49 (50 affiches).
     */
    public static float attackDamage(ToolKind kind, ToolTier tier) {
        if (kind == ToolKind.SWORD && tier == ToolTier.ABYSSIUM) {
            return ABYSSIUM_SWORD_DAMAGE - 1;
        }
        return kind.baseDamage() + tier.attackBonus();
    }

    /**
     * Remet a jour un outil forge avec des valeurs plus anciennes que celles de son palier (degats de base ou durabilite maximale) : le palier
     * est reapplique, en gardant l'usure relative, les impregnations et la portee. Vrai s'il a fallu le refaire. Un outil sans palier (neuf de
     * l'etabli) ou d'un palier inconnu (garde tel quel) n'est pas touche.
     */
    public static boolean refresh(ItemStack stack) {
        if (!stack.has(PikoDataComponents.TOOL_TIER.get()) || !(stack.getItem() instanceof PikoToolItem tool) || knownTier(stack) == null) {
            return false;
        }
        ToolKind kind = tool.kind();
        ToolTier tier = tier(stack);
        double stored = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                .filter(entry -> entry.attribute().is(Attributes.ATTACK_DAMAGE) && entry.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
        if (stack.getMaxDamage() == tier.durability() * kind.durabilityFactor() && stored == attackDamage(kind, tier)) {
            return false;
        }
        apply(stack, tier, PikoToolItem.infusions(stack).reach());
        return true;
    }

    /** Un outil Piko neuf du niveau donne, avec ces impregnations. */
    public static ItemStack create(net.minecraft.world.item.Item tool, ToolTier tier, Infusion... infusions) {
        ItemStack stack = new ItemStack(tool);
        stack.set(fr.piko.registry.PikoDataComponents.INFUSIONS.get(), Infusions.of(infusions));
        apply(stack, tier, stack.get(fr.piko.registry.PikoDataComponents.INFUSIONS.get()).reach());
        return stack;
    }

    /** Un outil Piko neuf du niveau donne, avec ces impregnations (celles d'addon comprises). */
    public static ItemStack create(net.minecraft.world.item.Item tool, ToolTier tier, Infusions infusions) {
        ItemStack stack = new ItemStack(tool);
        stack.set(fr.piko.registry.PikoDataComponents.INFUSIONS.get(), infusions);
        apply(stack, tier, infusions.reach());
        return stack;
    }

    /** Le palier de l'objet ; un objet sans palier, ou d'un palier inconnu, se comporte en stellarite. */
    public static ToolTier tier(ItemStack stack) {
        ToolTier tier = knownTier(stack);
        return tier != null ? tier : ToolTier.STELLARITE;
    }

    /** Le palier de l'objet, ou null si son identifiant est inconnu (garde tel quel : on n'y touche pas). Sans palier : stellarite. */
    @javax.annotation.Nullable
    public static ToolTier knownTier(ItemStack stack) {
        net.minecraft.resources.ResourceLocation key = stack.get(PikoDataComponents.TOOL_TIER.get());
        return key == null ? ToolTier.STELLARITE : ToolTier.byKey(key);
    }

    /** La propriete de rendu piko:tier des modeles d'objet : le rang du palier / 10. */
    public static float renderTier(ItemStack stack) {
        return tier(stack).ordinal() / 10f;
    }

    /** Applique un niveau en gardant la proportion de durabilite restante ; {@code reach} : portee en plus. */
    public static void apply(ItemStack stack, ToolTier tier, double reach) {
        ToolKind kind = ((PikoToolItem) stack.getItem()).kind();
        int oldMax = stack.getMaxDamage();
        int oldDamage = stack.getDamageValue();
        int max = tier.durability() * kind.durabilityFactor();
        stack.set(PikoDataComponents.TOOL_TIER.get(), tier.key());
        stack.set(DataComponents.TOOL, tool(kind, tier));
        stack.set(DataComponents.MAX_DAMAGE, max);
        stack.set(DataComponents.DAMAGE, oldMax > 0 ? Math.min(max - 1, Math.round((float) oldDamage * max / oldMax)) : 0);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes(kind, tier, reach));
    }

    /** Proprietes de l'objet neuf (niveau stellarite, fabrique a l'etabli). */
    public static Item.Properties defaults(ToolKind kind) {
        ToolTier tier = ToolTier.STELLARITE;
        return new Item.Properties().durability(tier.durability() * kind.durabilityFactor())
                .component(DataComponents.TOOL, tool(kind, tier)).attributes(attributes(kind, tier, 0));
    }

    static Tool tool(ToolKind kind, ToolTier tier) {
        if (kind.mineable() == null) {
            return new Tool(List.of(Tool.Rule.minesAndDrops(List.of(Blocks.COBWEB), 15f),
                    Tool.Rule.overrideSpeed(BlockTags.SWORD_EFFICIENT, 1.5f)), 1f, 2);
        }
        return new Tool(List.of(Tool.Rule.deniesDrops(tier.incorrectBlocks()), Tool.Rule.minesAndDrops(kind.mineable(), tier.speed())), 1f, 1);
    }

    static ItemAttributeModifiers attributes(ToolKind kind, ToolTier tier, double reach) {
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, attackDamage(kind, tier),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, kind.attackSpeed(),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        if (reach > 0) {
            builder.add(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(REACH_ID, reach, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        return builder.build();
    }
}
