package fr.piko.api.menu;

import fr.piko.api.fluid.FluidTraits;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Le code d'un liquide dans une valeur d'ecran (un entier synchronise) : 0 pour le vide, sinon le numero de sa source dans le
 * registre {@code minecraft:fluid} plus 1. Le registre est synchronise, donc le client relit le meme liquide. Les jauges de Piko
 * ({@code FLUID_KIND}) utilisent ce code ; un ecran d'addon peut le lire et l'ecrire de la meme facon.
 */
public final class FluidKind {
    private FluidKind() {}

    /** Le code du liquide (un liquide qui coule donne le code de sa source). */
    public static int encode(Fluid fluid) {
        Fluid source = FluidTraits.source(fluid);
        return source == Fluids.EMPTY ? 0 : BuiltInRegistries.FLUID.getId(source) + 1;
    }

    /** Le liquide d'un code, ou {@link Fluids#EMPTY} pour 0, un code negatif ou hors du registre. */
    public static Fluid decode(int kind) {
        Fluid fluid = kind <= 0 ? null : BuiltInRegistries.FLUID.byId(kind - 1);
        return fluid == null ? Fluids.EMPTY : fluid;
    }
}
