package fr.piko.api.menu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * La base du menu d'une machine, celle du menu des machines de Piko : les cases de la machine d'abord ({@link #addMachineSlot}), puis
 * l'inventaire du joueur ({@link #addPlayerInventory}), les valeurs d'ecran synchronisees, le Maj-clic, les pages et les boutons.
 * <p>
 * L'addon enregistre son propre {@link MenuType} (par {@code IMenuTypeExtension.create}) dont la fabrique cote client lit le bloc-entite par
 * {@link #hostAt} : le bloc ouvre le menu par {@code player.openMenu(provider, pos)}, qui envoie la position.
 */
public abstract class PikoMenu extends AbstractContainerMenu {
    /** Le joueur doit rester a 8 blocs (64 au carre) du centre de la machine. */
    private static final double MAX_DISTANCE_SQR = 64.0;

    private final BlockEntity host;
    private final GuiValueData values;
    private final List<SlotSpec> machineSlots = new ArrayList<>();
    private boolean playerInventoryAdded;
    /** La page que l'ecran montre (a partir de 1), pour les cases rangees par pages ; seul l'ecran la change, le serveur n'en a pas l'usage. */
    private int page = 1;
    /** Le moins de pages que l'ecran montre : ses onglets, meme ceux dont la page n'a aucune case. */
    private int minPages;

    protected PikoMenu(MenuType<?> type, int containerId, BlockEntity host, GuiValueData values) {
        super(type, containerId);
        this.host = host;
        this.values = values;
        addDataSlots(values);
    }

    /**
     * Le bloc-entite a la position que {@code player.openMenu(provider, pos)} a ecrite, s'il est de ce type ; sinon
     * {@link IllegalStateException} (le bloc a change entre l'ouverture et l'arrivee du paquet).
     */
    public static <T> T hostAt(Inventory inventory, RegistryFriendlyByteBuf buf, Class<T> type) {
        var pos = buf.readBlockPos();
        var blockEntity = inventory.player.level().getBlockEntity(pos);
        if (!type.isInstance(blockEntity)) {
            throw new IllegalStateException("Pas de " + type.getSimpleName() + " en " + pos.toShortString());
        }
        return type.cast(blockEntity);
    }

    /** Le bloc-entite de la machine. */
    public BlockEntity blockEntity() {
        return host;
    }

    /** Une valeur d'ecran : lue chez la machine cote serveur, la derniere recue cote client ; 0 pour une valeur que la machine ne connait pas. */
    public int value(Holder<GuiValueType> value) {
        return values.value(value);
    }

    /**
     * Ajoute une case de la machine, a sa place dans l'ecran (une case de sortie pour {@link SlotSpec.Role#OUTPUT}). Toutes les cases de la
     * machine viennent avant l'inventaire du joueur : le Maj-clic s'appuie sur cet ordre.
     */
    protected Slot addMachineSlot(IItemHandler items, SlotSpec spec) {
        if (playerInventoryAdded) {
            throw new IllegalStateException("les cases de la machine viennent avant l'inventaire du joueur");
        }
        machineSlots.add(spec);
        return addSlot(spec.role() == SlotSpec.Role.OUTPUT ? new PikoSlot.Output(this, items, spec, this::page)
                : new PikoSlot(items, spec, this::page));
    }

    /** Le nombre de cases de la machine (les premieres du menu). */
    public int machineSlotCount() {
        return machineSlots.size();
    }

    /** Les cases de la machine, dans l'ordre du menu. */
    public List<SlotSpec> machineSlots() {
        return Collections.unmodifiableList(machineSlots);
    }

    /** L'inventaire du joueur a sa place habituelle (x 8, y 84), descendu de {@code offsetY} pixels, et sa barre (y 142). */
    protected void addPlayerInventory(Inventory inventory, int offsetY) {
        playerInventoryAdded = true;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + offsetY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142 + offsetY));
        }
    }

    /** La page montree, de 1 a {@link #pages()} ou a {@link #setMinPages} (1 pour un ecran sans pages). */
    public int page() {
        return page;
    }

    /** Montre la page {@code page} : seules ses cases (et celles sans page) se voient et se cliquent. Ramenee dans [1, pages]. */
    public void setPage(int page) {
        this.page = Math.max(1, Math.min(Math.max(Math.max(1, minPages), pages()), page));
    }

    /** L'ecran montre au moins {@code pages} pages (un onglet par page), meme si certaines n'ont aucune case : {@code PikoScreen.setTabs}. */
    public void setMinPages(int pages) {
        this.minPages = Math.max(0, pages);
    }

    /** Le nombre de pages : la plus haute page des cases de la machine, 0 sans page. */
    protected int pages() {
        return machineSlots.stream().mapToInt(SlotSpec::page).max().orElse(0);
    }

    /** Le joueur vient de prendre {@code stack} dans une case de sortie (cote serveur et client). Rien par defaut. */
    protected void outputTaken(Player player, ItemStack stack) {}

    /** Les boutons de l'ecran vont a la machine si elle en a ({@link MenuButtonHost}) ; sinon aucun identifiant n'existe. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        return host instanceof MenuButtonHost buttons && buttons.menuButton(player, id);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < machineSlotCount()) {
            if (!moveItemStackTo(stack, machineSlotCount(), slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveToMachine(stack)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    /**
     * Vers les cases de la machine : celles des ameliorations d'abord (une carte ne doit pas finir dans une case qui prend tout), puis toutes,
     * dans l'ordre. Vrai si quelque chose a bouge.
     */
    protected boolean moveToMachine(ItemStack stack) {
        boolean moved = false;
        for (int i = 0; i < machineSlotCount() && !stack.isEmpty(); i++) {
            if (machineSlots.get(i).role() == SlotSpec.Role.UPGRADE) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        if (!stack.isEmpty()) {
            moved |= moveItemStackTo(stack, 0, machineSlotCount(), false);
        }
        return moved;
    }

    @Override
    public boolean stillValid(Player player) {
        return !host.isRemoved() && player.distanceToSqr(Vec3.atCenterOf(host.getBlockPos())) <= MAX_DISTANCE_SQR && stillMatches();
    }

    /** Une condition de plus pour garder l'ecran ouvert (la disposition de la machine n'a pas change, par exemple). Vrai par defaut. */
    protected boolean stillMatches() {
        return true;
    }
}
