package fr.piko.machine;

import fr.piko.api.machine.MachineTier;

import fr.piko.api.machine.UpgradeType;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

/**
 * Les cases d'une machine de traitement sauvegardees par section nommee, et non plus par rang :
 * <pre>{v:1, inputs:[{Slot:i, ...pile}], output:{...}, upgrades:{"piko:speed":{...}}, processes:[{p:1..6, inputs:[...], output:{...}}],
 * unknown:{...}}</pre>
 * Une pile vide n'est pas ecrite. Une carte est rangee sous l'identifiant du type de sa case. {@code unknown} garde en NBT brut ce que
 * cette machine ne sait pas placer (une carte ou une section d'un addon retire, une pile hors de ses cases) et le reecrit tel quel.
 * Une sauvegarde sans {@code v} est l'ancien format positionnel d'ItemStackHandler, relu par la table figee {@link #legacyIndex}.
 */
public final class MachineSlotSections {
    public static final int VERSION = 1;
    private static final Set<String> KNOWN = Set.of("v", "inputs", "output", "upgrades", "processes", "unknown");

    /** Les cases relues, a la taille de la machine, et ce qui n'a pas pu y etre range. */
    public record Loaded(NonNullList<ItemStack> stacks, CompoundTag unknown) {}

    private MachineSlotSections() {}

    /** Les sections de {@code stacks} (les cases de {@code kind}, dans leur ordre), plus {@code unknown} reecrit tel quel. */
    public static CompoundTag write(MachineKind kind, List<ItemStack> stacks, CompoundTag unknown, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("v", VERSION);
        writeProcess(tag, kind, 0, stacks, registries);
        CompoundTag upgrades = new CompoundTag();
        for (int slot : cardSlots(kind)) {
            ItemStack stack = stacks.get(slot);
            if (!stack.isEmpty()) {
                upgrades.put(cardOf(kind, slot).location().toString(), stack.save(registries));
            }
        }
        if (!upgrades.isEmpty()) {
            tag.put("upgrades", upgrades);
        }
        if (kind.columns()) {
            ListTag processes = new ListTag();
            for (int process = 1; process < MachineTier.MAX_PROCESSES; process++) {
                CompoundTag entry = new CompoundTag();
                writeProcess(entry, kind, process, stacks, registries);
                if (!entry.isEmpty()) {
                    entry.putInt("p", process);
                    processes.add(entry);
                }
            }
            if (!processes.isEmpty()) {
                tag.put("processes", processes);
            }
        }
        if (!unknown.isEmpty()) {
            tag.put("unknown", unknown.copy());
        }
        return tag;
    }

    private static void writeProcess(CompoundTag tag, MachineKind kind, int process, List<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag inputs = new ListTag();
        for (int i = 0; i < kind.inputs(); i++) {
            ItemStack stack = stacks.get(kind.processInput(process, i));
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                inputs.add(stack.save(registries, entry));
            }
        }
        if (!inputs.isEmpty()) {
            tag.put("inputs", inputs);
        }
        ItemStack output = stacks.get(kind.processOutput(process));
        if (!output.isEmpty()) {
            tag.put("output", output.save(registries));
        }
    }

    /** Relit les cases d'une machine, dans le format a sections ou dans l'ancien format positionnel. */
    public static Loaded read(MachineKind kind, CompoundTag tag, HolderLookup.Provider registries) {
        NonNullList<ItemStack> stacks = NonNullList.withSize(kind.slotCount(), ItemStack.EMPTY);
        CompoundTag unknown = new CompoundTag();
        if (!tag.contains("v")) {
            readLegacy(kind, tag, stacks, unknown, registries);
            return new Loaded(stacks, unknown);
        }
        if (tag.contains("unknown", Tag.TAG_COMPOUND)) {
            unknown = tag.getCompound("unknown").copy();
        }
        readProcess(kind, 0, tag, stacks, unknown, registries);
        CompoundTag upgrades = tag.getCompound("upgrades");
        for (String id : upgrades.getAllKeys()) {
            int slot = cardSlot(kind, id);
            if (slot >= 0) {
                stacks.set(slot, ItemStack.parseOptional(registries, upgrades.getCompound(id)));
            } else {
                child(unknown, "upgrades").put(id, upgrades.get(id).copy());
            }
        }
        // une carte gardee dans unknown parce que son type manquait retrouve sa case quand le type revient (l'addon est reinstalle)
        if (unknown.get("upgrades") instanceof CompoundTag kept) {
            for (String id : java.util.List.copyOf(kept.getAllKeys())) {
                int slot = cardSlot(kind, id);
                if (slot >= 0 && stacks.get(slot).isEmpty()) {
                    stacks.set(slot, ItemStack.parseOptional(registries, kept.getCompound(id)));
                    kept.remove(id);
                }
            }
            if (kept.isEmpty()) {
                unknown.remove("upgrades");
            }
        }
        ListTag processes = tag.getList("processes", Tag.TAG_COMPOUND);
        for (int i = 0; i < processes.size(); i++) {
            CompoundTag entry = processes.getCompound(i);
            int process = entry.getInt("p");
            if (kind.columns() && process >= 1 && process < MachineTier.MAX_PROCESSES) {
                readProcess(kind, process, entry, stacks, unknown, registries);
            } else {
                overflow(unknown, entry);
            }
        }
        for (String key : tag.getAllKeys()) {
            if (!KNOWN.contains(key)) {
                unknown.put(key, tag.get(key).copy());
            }
        }
        return new Loaded(stacks, unknown);
    }

    private static void readProcess(MachineKind kind, int process, CompoundTag tag, NonNullList<ItemStack> stacks, CompoundTag unknown,
            HolderLookup.Provider registries) {
        ListTag inputs = tag.getList("inputs", Tag.TAG_COMPOUND);
        for (int i = 0; i < inputs.size(); i++) {
            CompoundTag entry = inputs.getCompound(i);
            int input = entry.getByte("Slot") & 255;
            if (input < kind.inputs()) {
                stacks.set(kind.processInput(process, input), ItemStack.parseOptional(registries, entry));
            } else {
                overflow(unknown, entry);
            }
        }
        if (tag.contains("output", Tag.TAG_COMPOUND)) {
            stacks.set(kind.processOutput(process), ItemStack.parseOptional(registries, tag.getCompound("output")));
        }
    }

    /** L'ancien format : {Items:[{Slot:n, ...}], Size:n}, aux rangs d'avant ce lot, relus par la table figee. */
    private static void readLegacy(MachineKind kind, CompoundTag tag, NonNullList<ItemStack> stacks, CompoundTag unknown,
            HolderLookup.Provider registries) {
        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            int slot = legacyIndex(kind.inputs(), kind.columns(), entry.getInt("Slot"));
            if (slot >= 0) {
                int target = place(kind, slot);
                if (target >= 0) {
                    stacks.set(target, ItemStack.parseOptional(registries, entry));
                    continue;
                }
            }
            overflow(unknown, entry);
        }
    }

    /**
     * La table positionnelle d'avant le format a sections, figee : ne jamais la modifier, meme si les cases changent. Elle donne la place
     * logique d'un rang ancien, codee {@code process * 8 + role} (role 0..2 : entree, 3 : sortie, 4..7 : cartes vitesse, efficacite,
     * ejection, capacite), ou -1 si le rang n'existait pas.
     */
    static int legacyIndex(int inputs, boolean columns, int slot) {
        if (slot < 0) {
            return -1;
        }
        if (slot < inputs) {
            return slot;
        }
        if (slot == inputs) {
            return 3;
        }
        if (slot <= inputs + 4) {
            return 4 + (slot - inputs - 1);
        }
        if (!columns) {
            return -1;
        }
        int rest = slot - (inputs + 5);
        int process = rest / (inputs + 1) + 1;
        int role = rest % (inputs + 1);
        if (process >= 7) {
            return -1;
        }
        return process * 8 + (role < inputs ? role : 3);
    }

    /** La case actuelle d'une place logique de {@link #legacyIndex}, ou -1. */
    private static int place(MachineKind kind, int logical) {
        int process = logical / 8;
        int role = logical % 8;
        if (process > 0 && !kind.columns()) {
            return -1;
        }
        if (role < 3) {
            return role < kind.inputs() ? kind.processInput(process, role) : -1;
        }
        if (role == 3) {
            return kind.processOutput(process);
        }
        if (process > 0) {
            return -1;
        }
        return cardSlots(kind)[role - 4];
    }

    private static int[] cardSlots(MachineKind kind) {
        return new int[] {kind.speedSlot(), kind.efficiencySlot(), kind.ejectSlot(), kind.capacitySlot()};
    }

    private static ResourceKey<UpgradeType> cardOf(MachineKind kind, int slot) {
        if (slot == kind.speedSlot()) {
            return PikoUpgradeTypes.SPEED.getKey();
        }
        if (slot == kind.efficiencySlot()) {
            return PikoUpgradeTypes.EFFICIENCY.getKey();
        }
        if (slot == kind.ejectSlot()) {
            return PikoUpgradeTypes.EJECT.getKey();
        }
        return PikoUpgradeTypes.CAPACITY.getKey();
    }

    private static int cardSlot(MachineKind kind, String id) {
        for (int slot : cardSlots(kind)) {
            if (cardOf(kind, slot).location().toString().equals(id)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Les piles que {@code unknown} garde sans case : celles de {@code overflow} (seules, ou dans un traitement entier) et les cartes
     * d'un type inconnu. La machine les lache quand on la casse. Une pile dont l'objet n'existe plus (mod retire) ne se lit pas et
     * n'est pas rendue, comme dans un coffre.
     */
    public static List<ItemStack> unplaced(CompoundTag unknown, HolderLookup.Provider registries) {
        List<ItemStack> stacks = new java.util.ArrayList<>();
        if (unknown.get("overflow") instanceof ListTag overflow) {
            for (int i = 0; i < overflow.size(); i++) {
                CompoundTag entry = overflow.getCompound(i);
                if (entry.contains("id")) {
                    addParsed(stacks, entry, registries);
                } else {
                    ListTag inputs = entry.getList("inputs", Tag.TAG_COMPOUND);
                    for (int j = 0; j < inputs.size(); j++) {
                        addParsed(stacks, inputs.getCompound(j), registries);
                    }
                    if (entry.contains("output", Tag.TAG_COMPOUND)) {
                        addParsed(stacks, entry.getCompound("output"), registries);
                    }
                }
            }
        }
        if (unknown.get("upgrades") instanceof CompoundTag cards) {
            for (String id : cards.getAllKeys()) {
                addParsed(stacks, cards.getCompound(id), registries);
            }
        }
        return stacks;
    }

    private static void addParsed(List<ItemStack> stacks, CompoundTag tag, HolderLookup.Provider registries) {
        ItemStack stack = ItemStack.parseOptional(registries, tag);
        if (!stack.isEmpty()) {
            stacks.add(stack);
        }
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        if (!parent.contains(key, Tag.TAG_COMPOUND)) {
            parent.put(key, new CompoundTag());
        }
        return parent.getCompound(key);
    }

    /** Une pile que la machine ne sait pas placer : gardee telle quelle, jamais perdue. */
    private static void overflow(CompoundTag unknown, CompoundTag entry) {
        ListTag list = unknown.get("overflow") instanceof ListTag existing ? existing : new ListTag();
        list.add(entry.copy());
        unknown.put("overflow", list);
    }
}
