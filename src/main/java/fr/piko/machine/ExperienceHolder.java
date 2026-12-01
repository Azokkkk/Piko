package fr.piko.machine;

/**
 * Machine qui garde l'experience de ses cuissons, fraction comprise (le four electrique) : elle part vers le joueur qui prend la sortie a la main,
 * ou vers le reseau qui la tire ({@link fr.piko.storage.FurnaceExperience}), jamais vers les deux.
 */
public interface ExperienceHolder {
    float storedExperience();

    void setStoredExperience(float experience);
}
