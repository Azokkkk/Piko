package fr.piko.pipe;

/** Reglage d'un cote de tuyau a la cle : livrer, aspirer, ou pas de connexion. */
public enum SideMode {
    NORMAL, EXTRACT, DISABLED;

    /** Mode suivant ; l'extraction n'a de sens que vers un bloc qui n'est pas un tuyau. */
    public SideMode next(boolean extractAllowed) {
        return switch (this) {
            case NORMAL -> extractAllowed ? EXTRACT : DISABLED;
            case EXTRACT -> DISABLED;
            case DISABLED -> NORMAL;
        };
    }
}
