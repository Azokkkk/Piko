package fr.piko.pikocat;

import fr.piko.registry.PikoItems;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Une amelioration a poser sur son PikoCat (clic droit sur le chat, objet en main). */
public class PikoCatUpgradeItem extends Item {
    private final PikoCatUpgrades.Slot slot;
    private final int level;

    public PikoCatUpgradeItem(PikoCatUpgrades.Slot slot, int level, Properties properties) {
        super(properties.stacksTo(1));
        this.slot = slot;
        this.level = level;
    }

    public PikoCatUpgrades.Slot slot() {
        return slot;
    }

    public int level() {
        return level;
    }

    /** L'objet qui donne ce niveau a cet emplacement, ou EMPTY pour 0. */
    public static ItemStack stackOf(PikoCatUpgrades.Slot slot, int level) {
        if (level <= 0) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(switch (slot) {
            case CLAWS -> PikoItems.pikocatClaws(level);
            case COLLAR -> PikoItems.PIKOCAT_COLLAR.get();
            case BELL -> PikoItems.PIKOCAT_BELL.get();
            case GOGGLES -> PikoItems.PIKOCAT_GOGGLES.get();
            case PADS -> PikoItems.PIKOCAT_PADS.get();
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = "tooltip.piko.pikocat_upgrade." + slot.name().toLowerCase(Locale.ROOT);
        Component line = slot == PikoCatUpgrades.Slot.CLAWS
                ? Component.translatable(key, (int) PikoCatUpgrades.CLAW_DAMAGE[level])
                : Component.translatable(key);
        tooltip.add(line.copy().withStyle(ChatFormatting.GRAY));
    }
}
