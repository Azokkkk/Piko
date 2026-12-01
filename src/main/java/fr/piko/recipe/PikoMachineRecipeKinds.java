package fr.piko.recipe;

import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.MachineRecipeSerializer;
import fr.piko.registry.PikoRecipeTypes;
import net.minecraft.core.Holder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Les six genres de recettes des machines de Piko (piko:crushing, piko:alloying...), ranges dans piko:machine_recipe_kind. */
public enum PikoMachineRecipeKinds {
    CRUSHING("crushing"),
    PURIFYING("purifying"),
    PRESSING("pressing"),
    ALLOYING("alloying"),
    CIRCUIT_ASSEMBLY("circuit_assembly"),
    TRANSMUTING("transmuting");

    private final String id;
    private final DeferredHolder<MachineRecipeKind, MachineRecipeKind> holder;

    PikoMachineRecipeKinds(String id) {
        this.id = id;
        this.holder = MachineRecipeKind.register(PikoRecipeTypes.KINDS, PikoRecipeTypes.TYPES, PikoRecipeTypes.SERIALIZERS, id);
    }

    public String id() {
        return id;
    }

    public DeferredHolder<MachineRecipeKind, MachineRecipeKind> holder() {
        return holder;
    }

    /** Vrai si l'entree de registre {@code kind} est ce genre. */
    public boolean is(Holder<MachineRecipeKind> kind) {
        return kind.is(holder.getKey());
    }

    public RecipeType<MachineRecipe> type() {
        return holder.get().type();
    }

    public MachineRecipeSerializer serializer() {
        return holder.get().serializer();
    }
}
