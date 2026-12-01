package fr.piko.machine;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineFamily;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Les cinq familles de machines de Piko, avec la palette de la refonte (docs/refonte-design/DIRECTION.md). Les tons clair et sombre
 * de la chimie et de Stellaria ne sont pas dans la palette : ils sont derives de leur accent.
 */
public final class PikoMachineFamilies {
    public static final DeferredRegister<MachineFamily> FAMILIES = DeferredRegister.create(PikoRegistries.MACHINE_FAMILY_KEY, Piko.MOD_ID);

    /** Transformation (broyeur, purificateur, presse, assembleur de circuits, distillateur...) : cyan. */
    public static final DeferredHolder<MachineFamily, MachineFamily> TRANSFORMATION = FAMILIES.register("transformation",
            () -> new MachineFamily(0x3EC9D5, 0x9CFFF5, 0x1F5F6E));
    /** Chaleur et energie (four, fonderie, generateurs, chargeur, forge...) : orange. */
    public static final DeferredHolder<MachineFamily, MachineFamily> HEAT = FAMILIES.register("heat",
            () -> new MachineFamily(0xF18716, 0xFFB45A, 0xA8400C));
    /** Chimie (pompe, electrolyseur, generateur a hydrogene, injecteur, dissolveur) : vert. */
    public static final DeferredHolder<MachineFamily, MachineFamily> CHEMISTRY = FAMILIES.register("chemistry",
            () -> new MachineFamily(0x43C86D, 0x8FE6A8, 0x1F6E3A));
    /** Stockage et fabrication (ordinateur central, lecteur, terminaux, grappe...) : violet fluix. */
    public static final DeferredHolder<MachineFamily, MachineFamily> STORAGE = FAMILIES.register("storage",
            () -> new MachineFamily(0xA35CFF, 0xD0A8FF, 0x5A2AA0));
    /** Stellaria (teleporteur, controleur de portail, autel d'impregnation...) : or. */
    public static final DeferredHolder<MachineFamily, MachineFamily> STELLARIA = FAMILIES.register("stellaria",
            () -> new MachineFamily(0xF8D04A, 0xFFE99A, 0x9C7A12));

    private PikoMachineFamilies() {}
}
