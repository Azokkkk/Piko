package fr.piko.registry;

import fr.piko.forge.ForgeMenu;
import fr.piko.Piko;
import fr.piko.armor.ModificationStationMenu;
import fr.piko.crafting.EngineeringTableMenu;
import fr.piko.menu.MachineMenu;
import fr.piko.storage.TerminalMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Piko.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<MachineMenu>> MACHINE =
            MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<ModificationStationMenu>> MODIFICATION_STATION =
            MENUS.register("modification_station", () -> IMenuTypeExtension.create(ModificationStationMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL =
            MENUS.register("terminal", () -> IMenuTypeExtension.create(TerminalMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.CraftingTerminalMenu>> CRAFTING_TERMINAL =
            MENUS.register("crafting_terminal", () -> IMenuTypeExtension.create(fr.piko.storage.CraftingTerminalMenu::fromNetwork));
    /** Le terminal de fabrication sans fil : le meme ecran que le bloc, sa grille rangee dans l'objet tenu. */
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.WirelessCraftingTerminalMenu>> WIRELESS_CRAFTING_TERMINAL =
            MENUS.register("wireless_crafting_terminal", () -> IMenuTypeExtension.create(fr.piko.storage.WirelessCraftingTerminalMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.filter.PikoFilterMenu>> PIPE_FILTER =
            MENUS.register("pipe_filter", () -> IMenuTypeExtension.create(fr.piko.filter.PikoFilterMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.InventoryInterfaceMenu>> INVENTORY_INTERFACE =
            MENUS.register("inventory_interface", () -> IMenuTypeExtension.create(fr.piko.storage.InventoryInterfaceMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.BulkDiskMenu>> BULK_DISK =
            MENUS.register("bulk_disk", () -> IMenuTypeExtension.create(fr.piko.storage.BulkDiskMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.PatternEncoderMenu>> PATTERN_ENCODER =
            MENUS.register("pattern_encoder", () -> IMenuTypeExtension.create(fr.piko.storage.PatternEncoderMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.StockKeeperMenu>> STOCK_KEEPER =
            MENUS.register("stock_keeper", () -> IMenuTypeExtension.create(fr.piko.storage.StockKeeperMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<fr.piko.storage.PatternAccessMenu>> PATTERN_ACCESS =
            MENUS.register("pattern_access", () -> IMenuTypeExtension.create(fr.piko.storage.PatternAccessMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<ForgeMenu>> FORGE =
            MENUS.register("forge", () -> IMenuTypeExtension.create(ForgeMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<EngineeringTableMenu>> ENGINEERING_TABLE =
            MENUS.register("engineering_table", () -> IMenuTypeExtension.create(EngineeringTableMenu::fromNetwork));

    private PikoMenus() {}
}
