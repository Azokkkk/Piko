package fr.piko.api.machine;

import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * La machine de traitement simple d'un addon, que Piko fait tourner : des objets en entree, un objet en sortie, une recette d'un
 * {@link MachineRecipeKind}, les cartes d'amelioration et les paliers. L'addon enregistre son {@link MachineType}, puis son bloc avec
 * {@link #processingMachine} ; le bloc-entite, l'ecran, le JEI et le kit de palier de Piko le prennent sans rien d'autre.
 */
public final class PikoMachines {
    /** Ce que Piko installe : le constructeur de son bloc de machine de traitement. */
    @FunctionalInterface
    public interface Factory {
        Block processingMachine(ResourceKey<MachineType> type, BlockBehaviour.Properties properties);
    }

    @Nullable
    private static volatile Factory factory;

    private PikoMachines() {}

    /** Reserve a Piko, qui l'appelle une fois a sa construction. Un second appel est refuse. */
    public static synchronized void install(Factory installed) {
        if (factory != null) {
            throw new IllegalStateException("La fabrique des machines de Piko est deja installee");
        }
        factory = installed;
    }

    /** Vrai une fois Piko construit. */
    public static boolean isInstalled() {
        return factory != null;
    }

    /**
     * Le bloc d'une machine de traitement de type {@code type}, a creer dans le fournisseur d'un {@code DeferredRegister} de blocs. Le
     * type n'est lu qu'au premier usage : il peut etre enregistre dans le meme mod, apres le bloc.
     *
     * @throws IllegalStateException si Piko n'est pas charge
     */
    public static Block processingMachine(ResourceKey<MachineType> type, BlockBehaviour.Properties properties) {
        Factory installed = factory;
        if (installed == null) {
            throw new IllegalStateException("Piko n'est pas charge : impossible de creer la machine " + type.location());
        }
        return installed.processingMachine(type, properties);
    }

    /** Les proprietes de bloc des machines de Piko : durete, son de metal, outil requis, lumiere quand elle travaille. */
    public static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(3.5f, 6f)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .lightLevel(state -> state.hasProperty(OrientedMachineBlock.LIT) && state.getValue(OrientedMachineBlock.LIT) ? 10 : 0);
    }
}
