package fr.pikofarm.machine.module;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.logic.ModuleEffects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/** Ce qu'une case de la baie a modules porte : rien, ou un module, avec le plafond de son type par machine. */
public enum ModuleKind implements StringRepresentable {
    NONE("none", 0),
    SPEED("speed", ModuleEffects.MAX_SPEED),
    EFFICIENCY("efficiency", ModuleEffects.MAX_EFFICIENCY),
    CONDENSER("condenser", ModuleEffects.MAX_CONDENSER),
    PRECISION("precision", ModuleEffects.MAX_PRECISION),
    PRESSURE("pressure", ModuleEffects.MAX_PRESSURE),
    STABILITY("stability", ModuleEffects.MAX_STABILITY),
    REDSTONE("redstone", ModuleEffects.MAX_REDSTONE),
    // toujours apres ceux, pour garder leurs numeros
    QUANTUM("quantum", ModuleEffects.MAX_QUANTUM),
    YIELD("yield", ModuleEffects.MAX_YIELD);

    /** Les modules, sans la case vide, dans l'ordre des lots. */
    public static final ModuleKind[] MODULES = {SPEED, EFFICIENCY, CONDENSER, PRECISION, PRESSURE, STABILITY, REDSTONE, QUANTUM, YIELD};

    private final String name;
    private final int cap;

    ModuleKind(String name, int cap) {
        this.name = name;
        this.cap = cap;
    }

    /** Le plus de modules de ce type qu'une baie porte (celui que la machine compte). */
    public int cap() {
        return cap;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** Le module d'un identifiant de definition ({@code pikofarm:pressure}, champ required_module) ; vide pour un autre. */
    public static Optional<ModuleKind> byId(ResourceLocation id) {
        for (ModuleKind kind : MODULES) {
            if (id.getNamespace().equals(PikoFarm.MOD_ID) && id.getPath().equals(kind.name)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }

    /** Le module d'un objet ; {@link #NONE} pour tout autre objet. */
    public static ModuleKind of(ItemStack stack) {
        return stack.getItem() instanceof ModuleItem module ? module.kind() : NONE;
    }
}
