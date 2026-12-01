package fr.piko.armor;

import fr.piko.api.PikoRegistries;
import fr.piko.api.nova.NovaModule;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoMenus;
import fr.piko.registry.PikoSounds;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Installe et retire les modules d'une piece d'armure Nova (boutons via clickMenuButton). */
public class ModificationStationMenu extends AbstractContainerMenu {
    public static final int ARMOR_SLOT = 0;
    public static final int MODULE_SLOT = 1;
    public static final int BUTTON_INSTALL = 0;
    public static final int BUTTON_REMOVE = 100;

    private final ModificationStationBlockEntity station;

    public ModificationStationMenu(int containerId, Inventory inventory, ModificationStationBlockEntity station) {
        super(PikoMenus.MODIFICATION_STATION.get(), containerId);
        this.station = station;
        addSlot(new SlotItemHandler(station.items(), ARMOR_SLOT, 26, 30));
        addSlot(new SlotItemHandler(station.items(), MODULE_SLOT, 26, 74));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 118 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 176));
        }
    }

    public static ModificationStationMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof ModificationStationBlockEntity station) {
            return new ModificationStationMenu(containerId, inventory, station);
        }
        throw new IllegalStateException("Pas de Station de Modification a cette position");
    }

    public ItemStack armor() {
        return slots.get(ARMOR_SLOT).getItem();
    }

    public ItemStack module() {
        return slots.get(MODULE_SLOT).getItem();
    }

    @Nullable
    public static EquipmentSlot armorSlot(ItemStack armor) {
        return armor.getItem() instanceof ArmorItem item ? item.getEquipmentSlot() : null;
    }

    /** Pourquoi le module ne peut pas etre installe (cle de traduction), ou null si c'est possible. */
    @Nullable
    public String installProblem() {
        ItemStack armor = armor();
        if (!(armor.getItem() instanceof NovaArmorItem)) {
            return "gui.piko.station.need_armor";
        }
        Holder<NovaModule> holder = NovaModule.forItem(module()).orElse(null);
        if (holder == null) {
            return "gui.piko.station.need_module";
        }
        if (!holder.value().fits(armorSlot(armor))) {
            return "gui.piko.station.wrong_piece";
        }
        if (NovaArmorItem.modules(armor).level(id(holder)) >= holder.value().maxLevel()) {
            return "gui.piko.station.max_level";
        }
        return null;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_INSTALL) {
            return install(player);
        }
        // bouton de retrait : l'identifiant numerique du module dans le registre synchronise (le meme des deux cotes)
        Holder<NovaModule> module = id >= BUTTON_REMOVE ? PikoRegistries.NOVA_MODULES.getHolder(id - BUTTON_REMOVE).orElse(null) : null;
        return module != null && remove(player, module);
    }

    private boolean install(Player player) {
        if (installProblem() != null) {
            return false;
        }
        ItemStack armor = armor();
        ResourceLocation type = id(NovaModule.forItem(module()).orElseThrow());
        NovaModules modules = NovaArmorItem.modules(armor);
        armor.set(PikoDataComponents.MODULES.get(), modules.withLevel(type, modules.level(type) + 1));
        station.items().extractItem(MODULE_SLOT, 1, false);
        station.setChanged();
        player.level().playSound(null, station.getBlockPos(), PikoSounds.MODULE_INSTALL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
        return true;
    }

    /** Le bouton de retrait de ce module. */
    public static int removeButton(Holder<NovaModule> module) {
        return BUTTON_REMOVE + PikoRegistries.NOVA_MODULES.getId(module.value());
    }

    private static ResourceLocation id(Holder<NovaModule> module) {
        return module.unwrapKey().orElseThrow().location();
    }

    private boolean remove(Player player, Holder<NovaModule> module) {
        ResourceLocation type = id(module);
        ItemStack armor = armor();
        NovaModules modules = NovaArmorItem.modules(armor);
        if (!(armor.getItem() instanceof NovaArmorItem) || !modules.installed(type)) {
            return false;
        }
        armor.set(PikoDataComponents.MODULES.get(), modules.withLevel(type, modules.level(type) - 1));
        station.setChanged();
        ItemStack returned = new ItemStack(module.value().item().get());
        if (!player.getInventory().add(returned)) {
            player.drop(returned, false);
        }
        player.level().playSound(null, station.getBlockPos(), PikoSounds.MODULE_TOGGLE.get(), SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 2, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return !station.isRemoved() && player.distanceToSqr(Vec3.atCenterOf(station.getBlockPos())) <= 64.0;
    }
}
