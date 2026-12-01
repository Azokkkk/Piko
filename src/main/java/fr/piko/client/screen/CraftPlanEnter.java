package fr.piko.client.screen;

/**
 * Ce que la touche Entree fait sur l'ecran de plan de fabrication. La decision seule, sans ecran : {@link CraftPlanScreen}
 * l'execute (le test JUnit la tient). Si la fabrication peut partir (plan a jour pour la quantite affichee, rien ne manque, une unite
 * libre), Entree lance, comme le bouton « Lancer » ; sinon elle calcule, comme « Calculer », et lance des que le plan arrive s'il le permet.
 */
final class CraftPlanEnter {
    enum Action {
        /** Le plan affiche est a jour et complet : lancer. */
        LAUNCH,
        /** Le plan affiche est a jour mais ne peut pas partir (il manque des objets, aucune unite libre) : le recalculer, sans lancer. */
        REFRESH,
        /** Pas de plan a jour : le demander, et lancer a son arrivee s'il peut partir. */
        COMPUTE_THEN_LAUNCH
    }

    private CraftPlanEnter() {}

    /**
     * @param launchable le plan affiche peut partir tel quel (ce que dit le bouton « Lancer » allume)
     * @param fresh      le plan affiche est celui de la quantite du champ
     */
    static Action of(boolean launchable, boolean fresh) {
        if (launchable) {
            return Action.LAUNCH;
        }
        return fresh ? Action.REFRESH : Action.COMPUTE_THEN_LAUNCH;
    }

    /**
     * Le plan qui arrive est-il celui qu'Entree attendait ? Il faut qu'Entree en ait attendu un ({@code awaited} &gt; 0), que ce soit la
     * quantite attendue, et que le champ la montre encore : une quantite changee depuis annule le lancement.
     */
    static boolean launchOnArrival(long awaited, long planAmount, long shownAmount) {
        return awaited > 0 && planAmount == awaited && shownAmount == awaited;
    }
}
