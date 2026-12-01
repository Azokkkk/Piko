package fr.piko.block;

import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * La face par laquelle pousse un bloc qui sert tous ses voisins par defaut (fournisseur de motifs, drain de forge) : {@code null} pour
 * toutes les faces, sinon une seule, choisie a la cle ou a l'ecran. D'apres le fournisseur de motifs d'AE2 (PatternProviderBlock.setSide,
 * LGPL, reecrit) : par defaut il pousse partout, et un coup de cle le fixe sur une face.
 */
public final class PushSides {
    private PushSides() {}

    /**
     * Un coup de cle sur la face {@code clicked} du bloc. Toutes les faces : il ne pousse plus que vers le bloc d'en face, derriere lui (la
     * face opposee a celle qu'on touche, cachee d'ordinaire par la machine). Deja fixe sur ce bloc d'en face : vers la face touchee. Deja
     * fixe sur la face touchee : de nouveau toutes les faces. Fixe sur un autre axe : vers le bloc d'en face. Les trois premiers cas sont
     * ceux d'AE2 ; pour le dernier, AE2 fait tourner la face autour de l'axe touche, ce qu'on devine mal.
     */
    @Nullable
    public static Direction wrench(@Nullable Direction current, Direction clicked) {
        if (current == clicked.getOpposite()) {
            return clicked;
        }
        if (current == clicked) {
            return null;
        }
        return clicked.getOpposite();
    }

    /** Le bouton de l'ecran : toutes, bas, haut, nord, sud, ouest, est, puis de nouveau toutes. */
    @Nullable
    public static Direction next(@Nullable Direction current) {
        return byId(id(current) + 1);
    }

    /** L'identifiant d'une valeur d'ecran : 0 pour toutes les faces, 1 a 6 pour bas, haut, nord, sud, ouest, est. */
    public static int id(@Nullable Direction side) {
        return side == null ? 0 : side.get3DDataValue() + 1;
    }

    /** L'inverse de {@link #id} ; tout identifiant hors de [1, 6] donne toutes les faces. */
    @Nullable
    public static Direction byId(int id) {
        return id >= 1 && id <= 6 ? Direction.from3DDataValue(id - 1) : null;
    }

    /** « toutes les faces » ou le nom de la face (« nord »), pour l'ecran et le message de la cle. */
    public static Component name(@Nullable Direction side) {
        return side == null ? Component.translatable("message.piko.push.all") : Component.translatable("message.piko.side." + side.getName());
    }

    /** Le message de la cle : « Pousse vers : toutes les faces » ou « Pousse vers : nord seulement ». */
    public static Component message(@Nullable Direction side) {
        return side == null ? Component.translatable("message.piko.push", name(null))
                : Component.translatable("message.piko.push.only", name(side));
    }
}
