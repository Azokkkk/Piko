package fr.piko.machine;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineFamily;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.MachineType;
import fr.piko.api.machine.TierMode;
import fr.piko.recipe.PikoMachineRecipeKinds;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les sept machines de traitement de Piko, rangees dans le registre de l'API piko:machine_type. */
public final class PikoMachineTypes {
    public static final DeferredRegister<MachineType> TYPES = DeferredRegister.create(PikoRegistries.MACHINE_TYPE_KEY, Piko.MOD_ID);

    public static final DeferredHolder<MachineType, MachineType> CRUSHER =
            register("crusher", 1, PikoMachineRecipeKinds.CRUSHING, 20, 200, TierMode.COLUMNS, PikoMachineFamilies.TRANSFORMATION);
    public static final DeferredHolder<MachineType, MachineType> PURIFIER =
            register("purifier", 1, PikoMachineRecipeKinds.PURIFYING, 40, 300, TierMode.COLUMNS, PikoMachineFamilies.TRANSFORMATION);
    /** Sans genre de recette : il cuit par les recettes de cuisson vanilla. */
    public static final DeferredHolder<MachineType, MachineType> ELECTRIC_FURNACE =
            register("electric_furnace", 1, null, 20, 100, TierMode.COLUMNS, PikoMachineFamilies.HEAT);
    public static final DeferredHolder<MachineType, MachineType> ALLOY_SMELTER =
            register("alloy_smelter", 2, PikoMachineRecipeKinds.ALLOYING, 30, 200, TierMode.COLUMNS, PikoMachineFamilies.HEAT);
    public static final DeferredHolder<MachineType, MachineType> ELECTRIC_PRESS =
            register("electric_press", 1, PikoMachineRecipeKinds.PRESSING, 20, 150, TierMode.COLUMNS, PikoMachineFamilies.TRANSFORMATION);
    public static final DeferredHolder<MachineType, MachineType> CIRCUIT_ASSEMBLER =
            register("circuit_assembler", 3, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, 40, 300, TierMode.BATCH, PikoMachineFamilies.TRANSFORMATION);
    public static final DeferredHolder<MachineType, MachineType> TRANSMUTER =
            register("transmuter", 2, PikoMachineRecipeKinds.TRANSMUTING, 200, 400, TierMode.COLUMNS, PikoMachineFamilies.TRANSFORMATION);

    private PikoMachineTypes() {}

    private static DeferredHolder<MachineType, MachineType> register(String id, int inputs, PikoMachineRecipeKinds recipe, int energy, int ticks,
            TierMode tiers, DeferredHolder<MachineFamily, MachineFamily> family) {
        Optional<ResourceKey<MachineRecipeKind>> recipeKey = Optional.ofNullable(recipe).map(kind -> kind.holder().getKey());
        ResourceKey<MachineFamily> familyKey = family.getKey();
        return TYPES.register(id, () -> new MachineType(inputs, recipeKey, energy, ticks, tiers, familyKey));
    }
}
