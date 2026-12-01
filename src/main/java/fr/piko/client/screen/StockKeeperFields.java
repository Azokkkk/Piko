package fr.piko.client.screen;

import fr.piko.storage.craft.CraftingService;

/**
 * Les regles des champs de quantite de l'ecran du mainteneur de stock, sans ecran : le cran de la molette, les bornes et la lecture du
 * texte saisi. {@link StockKeeperScreen} les execute (le test JUnit les tient).
 */
final class StockKeeperFields {
    /** Sept chiffres au plus : 1 000 000 est le maximum d'une quantite. */
    static final int MAX_DIGITS = 7;
    /** Un objet : 1 ou 16 par cran (Maj) ; un liquide : 100 ou 1 000 mB. */
    static final int ITEM_STEP = 1, ITEM_STEP_FAST = 16, FLUID_STEP = 100, FLUID_STEP_FAST = 1000;

    private StockKeeperFields() {}

    /** Le cran de la molette. */
    static int step(boolean fluid, boolean fast) {
        return fluid ? (fast ? FLUID_STEP_FAST : FLUID_STEP) : (fast ? ITEM_STEP_FAST : ITEM_STEP);
    }

    /** La quantite apres un cran de molette vers le haut ou le bas, ramenee dans [1, {@link CraftingService#MAX_AMOUNT}]. */
    static long wheel(long current, boolean fluid, boolean fast, boolean up) {
        long step = step(fluid, fast);
        return clamp(current + (up ? step : -step));
    }

    static long clamp(long amount) {
        return Math.max(1, Math.min(amount, CraftingService.MAX_AMOUNT));
    }

    /** Le champ n'accepte que des chiffres (et le vide). */
    static boolean digitsOnly(String text) {
        return text.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    /**
     * Les secondes avant le nouvel essai d'une ligne qui recule ({@code retryAt}, heure du monde), arrondies au-dessus : une ligne qui
     * reessaie dans 1 tick dit « 1 s », jamais « 0 s ». 0 si elle n'attend pas ({@code retryAt} a 0, ou deja passe).
     */
    static long retrySeconds(long retryAt, long now) {
        return retryAt <= now ? 0 : (retryAt - now + 19) / 20;
    }

    /** La quantite d'un texte de chiffres, ramenee dans [1, {@link CraftingService#MAX_AMOUNT}] ; {@code -1} si le champ est vide. */
    static long parse(String text) {
        if (text.isEmpty() || !digitsOnly(text) || text.length() > MAX_DIGITS) {
            return -1;
        }
        return clamp(Long.parseLong(text));
    }

    /**
     * Ce qu'un champ fait des valeurs que le serveur lui renvoie. Le champ s'ecrit tout de suite quand le joueur regle (molette, saisie) et
     * le serveur renvoie sa valeur plus tard : sans cela, l'echo d'un cran arrive entre deux crans et reecrit le champ avec une valeur
     * deja depassee, et le cran suivant part de la. Un champ garde donc ce que le joueur a regle tant que l'echo de sa derniere valeur
     * n'est pas arrive ({@link #HOLD_TICKS} au plus : un serveur qui ramene la valeur ailleurs, ou n'en dit rien, ne bloque pas le champ).
     */
    static final class Echo {
        /** Le temps, en ticks, au bout duquel on n'attend plus l'echo d'une valeur envoyee. */
        static final int HOLD_TICKS = 100;

        // la derniere valeur du serveur que le champ a montree
        private long shown = -1;
        // la derniere valeur envoyee dont l'echo n'est pas arrive (-1 : aucune), et le tick de son envoi
        private long pending = -1;
        private long sentAt;

        /** Le joueur vient d'envoyer {@code value} au serveur, au tick {@code tick} : le champ la garde jusqu'a son echo. */
        void sent(long value, long tick) {
            pending = value;
            sentAt = tick;
        }

        /**
         * Le champ doit-il s'ecrire avec {@code server}, la valeur que le serveur donne ? {@code keyChanged} : la cle de la ligne n'est plus
         * celle que le champ montrait (rien n'est plus attendu). Tant que l'echo de la derniere valeur envoyee n'est pas arrive, non : les
         * echos des crans d'avant sont en retard. Un {@code true} vaut aussi pour la valeur qu'on vient de montrer.
         */
        boolean rewrite(long server, boolean keyChanged, long tick) {
            if (keyChanged || server == pending) {
                pending = -1;
            } else if (pending >= 0 && tick - sentAt >= HOLD_TICKS) {
                // l'attente est finie sans echo : le champ montre peut-etre une valeur que le serveur n'a jamais eue (un refus, une borne),
                // la sienne le reecrit meme si c'est celle que le champ montrait avant le reglage
                pending = -1;
                shown = -1;
            }
            if (pending >= 0) {
                return false;
            }
            if (!keyChanged && server == shown) {
                return false;
            }
            shown = server;
            return true;
        }

        /** La valeur que le champ tient pour connue du serveur : celle qu'on lui a envoyee en dernier si son echo n'est pas encore la, sinon {@code server}. */
        long known(long server) {
            return pending >= 0 ? pending : server;
        }

        /** La ligne n'a plus de cle : le champ est vide, rien n'est plus montre ni attendu. */
        void clear() {
            shown = -1;
            pending = -1;
        }
    }
}
