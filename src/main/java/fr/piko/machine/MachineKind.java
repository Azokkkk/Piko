package fr.piko.machine;

import fr.piko.api.machine.MachineTier;

import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.MachineType;
import fr.piko.api.machine.TierMode;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;

/**
 * Une machine de traitement, vue par Piko : son {@link MachineType} (registre piko:machine_type) et les calculs de cases et d'ecran qui en
 * decoulent. Slots : entrees [0..inputs-1], sortie, amelioration vitesse, amelioration efficacite, ejection, capacite ; pour une machine a
 * colonnes, puis les entrees et la sortie des traitements 2 a 7, reservees des la pose (toujours apres les cases d'avant : une sauvegarde
 * d'avant les paliers se relit sans rien deplacer). Sans genre de recette : four electrique (recettes de cuisson vanilla).
 */
public final class MachineKind {
    /** Une vue par type, construite au premier usage (les registres sont alors figes). */
    private static final Map<ResourceKey<MachineType>, MachineKind> KINDS = new ConcurrentHashMap<>();

    /** Ecran d'une machine a paliers : colonnes entre la jauge d'energie et les cartes (x 22 a 150), entrees en haut, sortie en bas. */
    private static final int COLUMNS_LEFT = 22, COLUMNS_RIGHT = 150, COLUMN_PITCH = 26, COLUMN_INPUT_Y = 17, COLUMN_OUTPUT_Y = 53;

    private final ResourceKey<MachineType> key;
    private final MachineType type;
    private final int inputs;
    private final MachineLayout layout;
    private final Map<MachineTier, MachineLayout> tierLayouts = new EnumMap<>(MachineTier.class);

    private MachineKind(ResourceKey<MachineType> key, MachineType type) {
        this.key = key;
        this.type = type;
        this.inputs = type.inputs();
        this.layout = buildLayout();
        for (MachineTier tier : MachineTier.values()) {
            tierLayouts.put(tier, columns() && tier != MachineTier.BASE ? buildColumns(tier.processes()) : layout);
        }
    }

    /** La vue d'un type de machine enregistre. */
    public static MachineKind of(ResourceKey<MachineType> key) {
        return KINDS.computeIfAbsent(key, k -> new MachineKind(k, PikoRegistries.MACHINE_TYPES.getOrThrow(k)));
    }

    /** La vue d'un type de machine enregistre (une constante de {@link PikoMachineTypes}, par exemple). */
    public static MachineKind of(Holder<MachineType> type) {
        return of(type.unwrapKey().orElseThrow(() -> new IllegalArgumentException("type de machine hors registre : " + type)));
    }

    /** Toutes les machines de traitement du registre, dans l'ordre de leur identifiant numerique (Piko d'abord, dans son ordre). */
    public static List<MachineKind> all() {
        List<MachineKind> all = new ArrayList<>();
        for (MachineType type : PikoRegistries.MACHINE_TYPES) {
            all.add(of(PikoRegistries.MACHINE_TYPES.getResourceKey(type).orElseThrow()));
        }
        return all;
    }

    private MachineLayout buildLayout() {
        List<SlotSpec> slots = new ArrayList<>();
        int firstX = switch (inputs) {
            case 1 -> 56;
            case 2 -> 38;
            default -> 26;
        };
        for (int i = 0; i < inputs; i++) {
            slots.add(SlotSpec.input(i, firstX + i * 18, 35));
        }
        slots.add(SlotSpec.output(outputSlot(), 116, 35));
        slots.add(SlotSpec.upgrade(speedSlot(), MachineLayout.UPGRADE_X, MachineLayout.SPEED_UPGRADE_Y));
        slots.add(SlotSpec.upgrade(efficiencySlot(), MachineLayout.UPGRADE_X, MachineLayout.EFFICIENCY_UPGRADE_Y));
        slots.add(SlotSpec.upgrade(ejectSlot(), MachineLayout.UPGRADE_X, MachineLayout.EJECT_UPGRADE_Y));
        slots.add(SlotSpec.upgrade(capacitySlot(), MachineLayout.UPGRADE_X, MachineLayout.CAPACITY_UPGRADE_Y));
        int arrowX = inputs >= 3 ? 86 : 80;
        return new MachineLayout(List.copyOf(slots), MachineLayout.Progress.ARROW, arrowX, 35, false);
    }

    /**
     * Une colonne par traitement, centrees : les entrees en haut, l'une sous l'autre, la fleche, la sortie en bas ; au plus {@value #COLUMN_PITCH}
     * px d'une colonne a l'autre, moins quand elles sont sept. Les cartes restent a droite, comme au palier de base. Chaque entree en plus de la
     * premiere descend la sortie de {@value MachineLayout#SLOT_PITCH} px : l'ecran grandit d'autant ({@link #extraHeight}).
     */
    private MachineLayout buildColumns(int processes) {
        int last = COLUMNS_RIGHT - MachineLayout.SLOT_SIZE;
        int pitch = processes > 1 ? Math.min(COLUMN_PITCH, (last - COLUMNS_LEFT) / (processes - 1)) : 0;
        int span = (processes - 1) * pitch + MachineLayout.SLOT_SIZE;
        int left = COLUMNS_LEFT + (COLUMNS_RIGHT - COLUMNS_LEFT - span) / 2;
        List<SlotSpec> slots = new ArrayList<>();
        for (int process = 0; process < processes; process++) {
            int x = left + process * pitch;
            for (int i = 0; i < inputs; i++) {
                slots.add(SlotSpec.input(processInput(process, i), x, COLUMN_INPUT_Y + i * MachineLayout.SLOT_PITCH));
            }
            slots.add(SlotSpec.output(processOutput(process), x, COLUMN_OUTPUT_Y + (inputs - 1) * MachineLayout.SLOT_PITCH));
        }
        slots.add(SlotSpec.upgrade(speedSlot(), MachineLayout.UPGRADE_X, MachineLayout.SPEED_UPGRADE_Y));
        slots.add(SlotSpec.upgrade(efficiencySlot(), MachineLayout.UPGRADE_X, MachineLayout.EFFICIENCY_UPGRADE_Y));
        slots.add(SlotSpec.upgrade(ejectSlot(), MachineLayout.UPGRADE_X, MachineLayout.EJECT_UPGRADE_Y));
        slots.add(SlotSpec.upgrade(capacitySlot(), MachineLayout.UPGRADE_X, MachineLayout.CAPACITY_UPGRADE_Y));
        return new MachineLayout(List.copyOf(slots), MachineLayout.Progress.COLUMNS, 0, 0, false);
    }

    /** Le chemin de l'identifiant du type (crusher...), qui est aussi celui du bloc pour les machines de Piko. */
    public String id() {
        return key.location().getPath();
    }

    public ResourceKey<MachineType> key() {
        return key;
    }

    public MachineType type() {
        return type;
    }

    /** La cle de traduction du nom de la machine : celle de son bloc, au meme identifiant que le type. */
    public String translationKey() {
        return "block." + key.location().getNamespace() + "." + key.location().getPath();
    }

    public int inputs() {
        return inputs;
    }

    /** Le genre de recette travaille ; null pour le four electrique (recettes de cuisson vanilla). */
    @Nullable
    public MachineRecipeKind recipeKind() {
        return type.recipeKind().map(PikoRegistries.MACHINE_RECIPE_KINDS::getOrThrow).orElse(null);
    }

    public int baseEnergy() {
        return type.baseEnergy();
    }

    public int baseTicks() {
        return type.baseTicks();
    }

    public int outputSlot() {
        return inputs;
    }

    public int speedSlot() {
        return inputs + 1;
    }

    public int efficiencySlot() {
        return inputs + 2;
    }

    public int ejectSlot() {
        return inputs + 3;
    }

    public int capacitySlot() {
        return inputs + 4;
    }

    /** Vrai pour les machines qui acceptent les kits de palier : toutes les machines de traitement desormais. */
    public boolean tiered() {
        return true;
    }

    public TierMode tiers() {
        return type.tiers();
    }

    /** Vrai si un palier ajoute des traitements, en colonnes ; faux pour l'assembleur de circuits, ou il fait des lots. */
    public boolean columns() {
        return type.tiers() == TierMode.COLUMNS;
    }

    /** Vrai pour les machines a une entree a colonnes : seules elles ont la case Trier (une pile par case n'a pas de sens a deux entrees). */
    public boolean sorts() {
        return columns() && inputs == 1;
    }

    /** Premiere case du traitement {@code process} (1 a 6) : ses entrees, puis sa sortie, apres toutes les cases d'avant. */
    private int processStart(int process) {
        return inputs + 5 + (inputs + 1) * (process - 1);
    }

    /** Case d'entree du traitement {@code process} (0 : la case de toujours). */
    public int processInput(int process) {
        return processInput(process, 0);
    }

    /** Case de l'entree {@code input} du traitement {@code process} (0 : les entrees de toujours). */
    public int processInput(int process, int input) {
        return process == 0 ? input : processStart(process) + input;
    }

    /** Case de sortie du traitement {@code process} (0 : la sortie de toujours). */
    public int processOutput(int process) {
        return process == 0 ? outputSlot() : processStart(process) + inputs;
    }

    public int slotCount() {
        return inputs + 5 + (columns() ? (inputs + 1) * (MachineTier.MAX_PROCESSES - 1) : 0);
    }

    /** Pixels ajoutes a l'ecran d'un palier : une rangee par entree en plus de la premiere, pour que la fleche passe entre entrees et sortie. */
    public int extraHeight(MachineTier tier) {
        return columns() && tier != MachineTier.BASE ? (inputs - 1) * MachineLayout.SLOT_PITCH : 0;
    }

    /** L'ecran du palier de base. */
    public MachineLayout layout() {
        return layout;
    }

    /** L'ecran d'un palier : celui de base pour une machine sans paliers. */
    public MachineLayout layout(MachineTier tier) {
        return tierLayouts.get(tier);
    }

    @Override
    public String toString() {
        return key.location().toString();
    }
}
