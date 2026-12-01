package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Piko.MOD_ID);

    /** Onglet unique : tout ce qui est enregistre dans PikoItems, et chaque outil Piko et piece d'armure stellaire a ses 8 niveaux. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.piko.main"))
            .icon(() -> new ItemStack(PikoItems.STELLARITE_INGOT.get()))
            .displayItems((params, output) -> PikoItems.ITEMS.getEntries().forEach(item -> {
                if (!shownInTab(item.get())) {
                    return;
                }
                if (item.get() instanceof PikoToolItem) {
                    for (ToolTier tier : ToolTier.values()) {
                        output.accept(ToolStats.create(item.get(), tier));
                    }
                } else if (item.get() instanceof fr.piko.armor.StellarArmorItem) {
                    for (ToolTier tier : ToolTier.values()) {
                        output.accept(fr.piko.armor.StellarArmorStats.create(item.get(), tier));
                    }
                } else {
                    output.accept(item.get());
                }
            }))
            .build());

    /** Si l'onglet Piko propose cet objet. */
    public static boolean shownInTab(net.minecraft.world.item.Item item) {
        if (item instanceof fr.piko.storage.ChemicalDiskItem && !fr.piko.compat.mekanism.MekanismCompat.isLoaded()) {
            return false; // sans Mekanism, le disque chimique ne fait rien : il n'est pas propose
        }
        if (item == PikoItems.STELLAR_SEED_BASE.get() && !fr.piko.compat.mystical.MysticalCompat.isLoaded()) {
            return false; // sans Mystical Agriculture, la graine stellaire de fabrication ne sert a rien
        }
        if (item == PikoItems.PRAYER_ORB.get()) {
            return false; // l'image de l'orbe de priere en vol, pas un objet a donner
        }
        // les objets dont le monstre n'est pas encore la (aucun pour l'instant)
        return StellariaMonsters.AWAITING_THEIR_MONSTER.stream().noneMatch(awaiting -> awaiting.get() == item);
    }

    /** Avec Mystical Agriculture, ses graines et essences des ressources de Piko suivent aussi dans l'onglet Piko (elles sont deja dans le sien). */
    public static void addMysticalCrops(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != MAIN.getKey() || !fr.piko.compat.mystical.MysticalCompat.isLoaded()) {
            return;
        }
        for (var crop : fr.piko.compat.mystical.PikoCrops.ALL) {
            for (String path : java.util.List.of(crop.seedsPath(), crop.essencePath())) {
                var item = fr.piko.compat.mystical.MysticalCompat.item(path);
                if (item != net.minecraft.world.item.Items.AIR) {
                    event.accept(item);
                }
            }
        }
    }

    private PikoCreativeTabs() {}
}
