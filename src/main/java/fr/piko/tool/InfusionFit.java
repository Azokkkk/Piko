package fr.piko.tool;

import fr.piko.api.infusion.InfusionTarget;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Ce que vise une impregnation : les outils prennent les leurs, chaque sorte d'outil et chaque piece d'armure stellaire la sienne, et
 * « tout » va sur les outils comme sur l'armure stellaire.
 */
public final class InfusionFit {
    private InfusionFit() {}

    public static boolean fits(InfusionTarget target, ItemStack stack) {
        Item item = stack.getItem();
        return switch (target) {
            case TOOL -> item instanceof PikoToolItem;
            case ALL -> item instanceof UpgradableGear;
            case SWORD -> kind(item) == ToolKind.SWORD;
            case AXE -> kind(item) == ToolKind.AXE;
            case PICKAXE -> kind(item) == ToolKind.PICKAXE;
            case SHOVEL -> kind(item) == ToolKind.SHOVEL;
            case HEAD -> piece(item, EquipmentSlot.HEAD);
            case CHEST -> piece(item, EquipmentSlot.CHEST);
            case LEGS -> piece(item, EquipmentSlot.LEGS);
            case FEET -> piece(item, EquipmentSlot.FEET);
        };
    }

    private static ToolKind kind(Item item) {
        return item instanceof PikoToolItem tool ? tool.kind() : null;
    }

    private static boolean piece(Item item, EquipmentSlot slot) {
        return item instanceof UpgradableGear && item instanceof ArmorItem armor && armor.getEquipmentSlot() == slot;
    }
}
