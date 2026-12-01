package fr.pikofarm.dna;

import fr.pikofarm.registry.FarmComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Un disque ADN : il se pose dans le serveur ADN et garde ses signatures dans son composant, meme hors du serveur. */
public final class DnaDiskItem extends Item {
    private static final int SHOWN = 5;
    private final int capacity;

    public DnaDiskItem(int capacity, Properties properties) {
        super(properties.stacksTo(1));
        this.capacity = capacity;
    }

    public int capacity() {
        return capacity;
    }

    public static DnaDiskContents contents(ItemStack stack) {
        DnaDiskContents contents = stack.get(FarmComponents.DNA_DISK.get());
        return contents == null ? DnaDiskContents.EMPTY : contents;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        List<Dna> entries = contents(stack).entries();
        lines.add(Component.translatable("item.pikofarm.dna_disk.used", entries.size(), capacity).withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < Math.min(SHOWN, entries.size()); i++) {
            lines.add(Component.literal(" · ").append(DnaVialItem.info(entries.get(i))).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (entries.size() > SHOWN) {
            lines.add(Component.translatable("item.pikofarm.dna_disk.more", entries.size() - SHOWN).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
