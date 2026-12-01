package fr.piko.menu;

import fr.piko.api.menu.SlotSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Description de l'ecran d'une machine : slots, indicateur de progression, jauge de fluide et jauge de sortie.
 * Un seul menu et un seul ecran servent toutes les machines Piko.
 */
public record MachineLayout(List<SlotSpec> slots, Progress progress, int progressX, int progressY, boolean fluidGauge, boolean energyBar,
                            boolean outputGauge, boolean thirdGauge) {
    public MachineLayout(List<SlotSpec> slots, Progress progress, int progressX, int progressY, boolean fluidGauge, boolean energyBar,
                         boolean outputGauge) {
        this(slots, progress, progressX, progressY, fluidGauge, energyBar, outputGauge, false);
    }

    public MachineLayout(List<SlotSpec> slots, Progress progress, int progressX, int progressY, boolean fluidGauge, boolean energyBar) {
        this(slots, progress, progressX, progressY, fluidGauge, energyBar, false);
    }

    public MachineLayout(List<SlotSpec> slots, Progress progress, int progressX, int progressY, boolean fluidGauge) {
        this(slots, progress, progressX, progressY, fluidGauge, true);
    }

    /** COLUMNS : une fleche vers le bas sous chaque entree, pour les traitements d'une machine a paliers. */
    public enum Progress { NONE, ARROW, FLAME, COLUMNS }

    public static MachineLayout energyOnly() {
        return new MachineLayout(List.of(), Progress.NONE, 0, 0, false);
    }

    /** Une grille de cases {@code cols} x {@code rows}, au pas de {@value #SLOT_PITCH} px, rangee ligne par ligne ; son premier index est {@code firstIndex}. */
    public static List<SlotSpec> grid(int firstIndex, int cols, int rows, int x, int y, SlotSpec.Role role) {
        List<SlotSpec> slots = new ArrayList<>(cols * rows);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                slots.add(new SlotSpec(firstIndex + row * cols + col, x + col * SLOT_PITCH, y + row * SLOT_PITCH, role));
            }
        }
        return slots;
    }

    /**
     * Les chevauchements de cet ecran, un texte par couple : deux cases (de {@value #SLOT_SIZE} x {@value #SLOT_SIZE} px) qui se recouvrent, ou une
     * case sur la jauge d'energie quand elle est dessinee. Deux cases de pages differentes ne comptent pas. Vide si tout est bien place ; un test
     * le verifie pour chaque hote.
     */
    public List<String> overlaps() {
        List<String> found = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            SlotSpec a = slots.get(i);
            for (int j = i + 1; j < slots.size(); j++) {
                SlotSpec b = slots.get(j);
                // deux pages differentes ne se montrent jamais ensemble
                if (a.page() != 0 && b.page() != 0 && a.page() != b.page()) {
                    continue;
                }
                if (intersect(a.x(), a.y(), SLOT_SIZE, SLOT_SIZE, b.x(), b.y(), SLOT_SIZE, SLOT_SIZE)) {
                    found.add("cases " + a.index() + " et " + b.index());
                }
            }
            if (energyBar && intersect(a.x(), a.y(), SLOT_SIZE, SLOT_SIZE, ENERGY_BAR_X, ENERGY_BAR_Y, ENERGY_BAR_W, ENERGY_BAR_H)) {
                found.add("case " + a.index() + " et jauge d'energie");
            }
        }
        return found;
    }

    /** Le nombre de pages de cet ecran : la plus haute page de ses cases, 0 s'il n'en a pas. */
    public int pages() {
        return slots.stream().mapToInt(SlotSpec::page).max().orElse(0);
    }

    private static boolean intersect(int ax, int ay, int aw, int ah, int bx, int by, int bw, int bh) {
        return ax < bx + bw && bx < ax + aw && ay < by + bh && by < ay + ah;
    }

    /** Cote d'une case, et pas entre deux cases d'une grille. */
    public static final int SLOT_SIZE = 16;
    public static final int SLOT_PITCH = 18;
    /** La jauge d'energie, a gauche de l'ecran. */
    public static final int ENERGY_BAR_X = 8, ENERGY_BAR_Y = 17, ENERGY_BAR_W = 12, ENERGY_BAR_H = 52;

    /** La colonne des cartes, celle de l'API ({@link SlotSpec#UPGRADE_X}...). */
    public static final int UPGRADE_X = SlotSpec.UPGRADE_X;
    public static final int SPEED_UPGRADE_Y = SlotSpec.SPEED_UPGRADE_Y;
    public static final int EFFICIENCY_UPGRADE_Y = SlotSpec.EFFICIENCY_UPGRADE_Y;
    public static final int EJECT_UPGRADE_Y = SlotSpec.EJECT_UPGRADE_Y;
    public static final int CAPACITY_UPGRADE_Y = SlotSpec.CAPACITY_UPGRADE_Y;
}
