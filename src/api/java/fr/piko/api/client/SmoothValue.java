package fr.piko.api.client;

/**
 * Une valeur d'ecran lissee : elle rattrape sa cible d'une part {@code rate} de l'ecart a chaque tick (20 fois par seconde), et
 * {@link #get} l'interpole entre les deux derniers ticks avec le {@code partialTick} de l'image. Une jauge ou une fleche dessinee avec
 * elle glisse au lieu de sauter quand le serveur envoie une nouvelle valeur.
 * <p>
 * Une progression qui retombe a 0 en fin de cycle doit sauter, pas redescendre en glissant : {@code snapDown} vrai. Le premier tick prend sa
 * cible d'un coup : a l'ouverture d'un ecran, la jauge ne monte pas depuis 0.
 */
public final class SmoothValue {
    /** En dessous de cet ecart, la valeur prend sa cible : elle ne s'en approche pas sans fin. */
    private static final float CLOSE_ENOUGH = 0.001f;

    private final float rate;
    private final boolean snapDown;
    private float previous;
    private float current;
    /** Faux tant que la valeur n'a jamais eu de cible : son premier tick la prend d'un coup, sans glisser depuis 0. */
    private boolean primed;

    /**
     * @param rate     la part de l'ecart rattrapee a chaque tick, dans ]0, 1] (1 : sans lissage, seulement interpolee)
     * @param snapDown vrai si une baisse prend sa cible d'un coup
     */
    public SmoothValue(float rate, boolean snapDown) {
        if (!(rate > 0 && rate <= 1)) {
            throw new IllegalArgumentException("la part rattrapee a chaque tick doit etre dans ]0, 1] : " + rate);
        }
        this.rate = rate;
        this.snapDown = snapDown;
    }

    /** Un tick : la valeur s'approche de {@code target}. */
    public void tick(float target) {
        if (!primed || snapDown && target < current) {
            // la premiere valeur, ou une baisse qui saute : rien a interpoler depuis l'ancienne
            jump(target);
            return;
        }
        previous = current;
        if (Math.abs(target - current) < CLOSE_ENOUGH) {
            current = target;
        } else {
            current += (target - current) * rate;
        }
    }

    /** La valeur prend {@code value} tout de suite, sans glisser. */
    public void jump(float value) {
        previous = value;
        current = value;
        primed = true;
    }

    /** La valeur a dessiner pour cette image : entre les deux derniers ticks, {@code partialTick} ramene dans [0, 1]. */
    public float get(float partialTick) {
        float t = Math.max(0, Math.min(1, partialTick));
        return previous + (current - previous) * t;
    }
}
