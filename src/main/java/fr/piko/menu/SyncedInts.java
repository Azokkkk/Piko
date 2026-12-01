package fr.piko.menu;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.GuiValueSource;

/**
 * Les valeurs d'ecran des machines de Piko : celles de l'API ({@link GuiValueData}, deux emplacements de 16 bits par valeur du registre
 * piko:gui_value), lues aussi par leur constante {@link GuiValue}.
 */
public class SyncedInts extends GuiValueData {
    private SyncedInts(GuiValueSource source) {
        super(source);
    }

    public static SyncedInts server(GuiValueSource host) {
        return new SyncedInts(host);
    }

    public static SyncedInts client() {
        return new SyncedInts(null);
    }

    public int value(GuiValue value) {
        return value(value.token());
    }
}
