package fr.piko.api.reactor;

import fr.piko.api.menu.GuiValueType;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.Event;

/**
 * Un tick d'un Reacteur Stellaire forme, cote serveur seulement, sur le bus de NeoForge ({@code NeoForge.EVENT_BUS}). Il part apres le
 * chargement d'une cellule et avant l'ajout de l'energie : un addon y lit le reacteur ({@link #view()}), change la production de ce tick,
 * pose ses valeurs d'ecran, fait perdre la cellule en cours ou met le reacteur en pause. Rien ici ne casse de bloc ni ne blesse un
 * joueur : un serveur est multijoueur.
 */
public class ReactorTickEvent extends Event {
    private final ReactorView view;
    private long production;
    private final Map<ResourceKey<GuiValueType>, Integer> screen = new LinkedHashMap<>();
    private boolean cellLost;
    private int pause;

    /** Reserve a Piko, qui le poste. */
    public ReactorTickEvent(ReactorView view, long production) {
        this.view = view;
        this.production = production;
    }

    public ReactorView view() {
        return view;
    }

    /** Les FE de ce tick : la production de Piko quand une cellule brule, 0 sinon (la changer ne sert alors a rien). */
    public long production() {
        return production;
    }

    /**
     * Change les FE de ce tick. Piko les borne entre 0 et {@link Integer#MAX_VALUE}, puis la reserve prend ce qui y tient ; la cellule
     * s'use de la part prise (une production nulle use un tick entier).
     */
    public void setProduction(long production) {
        this.production = production;
    }

    /** La production bornee que Piko applique : entre 0 et {@link Integer#MAX_VALUE}. */
    public static int clamp(long production) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, production));
    }

    /**
     * Pose une valeur d'ecran d'addon (registre {@code piko:gui_value}) pour ce tick : l'ecran du reacteur la recoit avec les siennes. Les
     * valeurs d'un tick remplacent celles du tick precedent ; une valeur que personne ne pose vaut 0.
     */
    public void setScreenValue(Holder<GuiValueType> value, int amount) {
        screen.put(value.unwrapKey().orElseThrow(() -> new IllegalArgumentException("valeur d'ecran hors registre")), amount);
    }

    /** Les valeurs d'ecran posees pendant ce tick. */
    public Map<ResourceKey<GuiValueType>, Integer> screenValues() {
        return Collections.unmodifiableMap(screen);
    }

    /** La cellule en cours est perdue (elle s'arrete a ce tick, sans energie) ; la suivante se charge au tick d'apres. */
    public void loseCell() {
        cellLost = true;
    }

    public boolean cellLost() {
        return cellLost;
    }

    /**
     * Le reacteur ne brule rien pendant {@code ticks} ticks : il garde sa cellule en cours et celles de sa case, et la pause est
     * sauvegardee. Deux pauses ne s'ajoutent pas : la plus longue gagne.
     */
    public void pause(int ticks) {
        pause = Math.max(pause, ticks);
    }

    public int pauseTicks() {
        return pause;
    }
}
