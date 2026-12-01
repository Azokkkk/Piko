package fr.piko.client.screen;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * La mise en page du panneau des extensions d'addon de l'ecran du reacteur : un panneau a droite de l'ecran ({@link #GAP} pixels plus loin),
 * ou les extensions visibles s'empilent de haut en bas, {@link #GAP} pixels entre elles et {@link #PAD} pixels de marge. Sans calcul de
 * Minecraft : les tests la verifient sans jeu.
 */
public final class ReactorPanelLayout {
    /** L'ecart entre l'ecran et le panneau, et entre deux extensions. */
    public static final int GAP = 4;
    /** La marge interieure du panneau. */
    public static final int PAD = 4;

    private ReactorPanelLayout() {}

    /** Le coin haut gauche de chaque extension, dans l'ordre de {@code sizes} (largeur, hauteur) ; vide sans extension. */
    public static List<int[]> place(List<int[]> sizes, int left, int top, int imageWidth) {
        List<int[]> placed = new ArrayList<>(sizes.size());
        int x = left + imageWidth + GAP + PAD;
        int y = top + PAD;
        for (int[] size : sizes) {
            placed.add(new int[] {x, y});
            y += size[1] + GAP;
        }
        return placed;
    }

    /** Le panneau (x, y, largeur, hauteur) qui entoure les extensions ; null sans extension. */
    public static int @Nullable [] panel(List<int[]> sizes, int left, int top, int imageWidth) {
        if (sizes.isEmpty()) {
            return null;
        }
        int width = 0;
        int height = GAP * (sizes.size() - 1);
        for (int[] size : sizes) {
            width = Math.max(width, size[0]);
            height += size[1];
        }
        return new int[] {left + imageWidth + GAP, top, width + 2 * PAD, height + 2 * PAD};
    }
}
