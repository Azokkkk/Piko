package fr.piko.storage.craft;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Une unite de calcul : le bloc qui garde une tache et la fait avancer. Elle s'inscrit dans {@link CraftingJobs} tant
 * qu'elle est chargee ; le reseau y cherche les taches qui attendent ce qui entre dans le stockage.
 */
public interface CraftingCpu {
    /** Position du bloc, pour savoir de quel reseau l'unite fait partie. */
    BlockPos cpuPos();

    Component cpuName();

    /** Le nom donne a l'objet a l'enclume, ou {@code null} : les ecrans nomment alors l'unite par {@link CpuNames}. */
    @Nullable
    default Component customName() {
        return null;
    }

    /** Vrai pour le coeur d'une grappe : les ecrans le numerotent (« Coeur numero k ») tant qu'il n'a pas de nom. */
    default boolean isCore() {
        return false;
    }

    /** Coprocesseurs de la grappe ; le processeur n'en a pas. */
    default int coprocessors() {
        return 0;
    }

    /** Les demandes que l'unite accepte quand elle est choisie automatiquement ; le processeur les accepte toutes. */
    default CpuSelection.Mode selectionMode() {
        return CpuSelection.Mode.ANY;
    }

    /** Ce qui empeche l'unite de prendre une tache : sa grappe, son energie. Une unite sans ces soucis est {@code OK}. */
    default CpuSelection.Health health() {
        return CpuSelection.Health.OK;
    }

    /** Ce que le choix de l'unite sait d'elle. */
    default CpuSelection.Unit selectionUnit() {
        return new CpuSelection.Unit(isIdle(), health(), memoryCapacity(), coprocessors(), selectionMode());
    }

    /** Unites de memoire qu'une tache peut occuper ici (un objet = 1, 1 000 mB = 1). */
    long memoryCapacity();

    /** La tache en cours, y compris une tache de restitution ; {@code null} si l'unite n'en a pas. */
    @Nullable
    CraftingJob job();

    /** Vrai si l'unite n'a aucune tache (une restitution en cours n'est pas "libre"). */
    default boolean isIdle() {
        return job() == null;
    }

    /** Confie une tache neuve a une unite libre. */
    void start(CraftingJob job);

    /** Annule la tache en cours ; {@code by} est le joueur qui l'a demande, ou {@code null}. */
    void cancel(@Nullable ServerPlayer by);

    /**
     * Le reseau vient d'ajouter quelque chose a la memoire de la tache (interception). L'unite doit le sauvegarder : sans cela,
     * l'objet pourrait etre sorti du stockage sur le disque sans etre entre dans la tache.
     */
    default void memoryChanged() {}
}
