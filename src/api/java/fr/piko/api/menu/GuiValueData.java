package fr.piko.api.menu;

import fr.piko.api.PikoRegistries;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.ContainerData;

/**
 * Les valeurs d'ecran d'un menu, de la machine (serveur) a son ecran (client). Le reseau de vanilla tronque chaque valeur a 16 bits : chaque
 * entier occupe donc deux emplacements (poids faible, poids fort). Les valeurs sont celles du registre {@code piko:gui_value}, dans l'ordre de
 * leur identifiant numerique, que NeoForge rend identique chez le client et le serveur : une valeur d'addon voyage avec celles de Piko.
 */
public class GuiValueData implements ContainerData {
    @Nullable
    private final GuiValueSource source;
    private final int[] client;

    /** {@code source} : la machine cote serveur ; null cote client, ou les valeurs arrivent du reseau. */
    protected GuiValueData(@Nullable GuiValueSource source) {
        this.source = source;
        this.client = new int[PikoRegistries.GUI_VALUES.size()];
    }

    /** Les valeurs lues chez la machine, pour le menu du serveur. */
    public static GuiValueData server(GuiValueSource host) {
        return new GuiValueData(host);
    }

    /** Les valeurs recues du serveur, pour le menu du client. */
    public static GuiValueData client() {
        return new GuiValueData(null);
    }

    /** La valeur {@code value} : lue chez la machine cote serveur, la derniere recue cote client. */
    public int value(Holder<GuiValueType> value) {
        return source != null ? source.guiValue(value) : client[PikoRegistries.GUI_VALUES.getId(value.value())];
    }

    @Override
    public int get(int index) {
        int value = value(byId(index / 2));
        return index % 2 == 0 ? value & 0xFFFF : (value >>> 16) & 0xFFFF;
    }

    @Override
    public void set(int index, int part) {
        int i = index / 2;
        if (index % 2 == 0) {
            client[i] = (client[i] & 0xFFFF0000) | (part & 0xFFFF);
        } else {
            client[i] = (client[i] & 0xFFFF) | ((part & 0xFFFF) << 16);
        }
    }

    @Override
    public int getCount() {
        return client.length * 2;
    }

    /** L'entree de registre d'un identifiant numerique synchronise. */
    private static Holder<GuiValueType> byId(int id) {
        return PikoRegistries.GUI_VALUES.getHolder(id).orElseThrow(() -> new IllegalStateException("valeur d'ecran inconnue : " + id));
    }
}
