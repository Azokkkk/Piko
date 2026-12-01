package fr.piko.client.screen;

import java.math.BigInteger;

/**
 * Le calcul d'un champ de quantite, sans ecran : « 64*5 » donne 320. {@link CraftPlanScreen} s'en sert pour son champ ; le test JUnit
 * tient les regles.
 * <ul>
 * <li>les quatre operations et les parentheses, avec les priorites d'usage (« 2+3*4 » donne 14) ; un signe devant un nombre ou une
 * parenthese (« -5+10 ») ;</li>
 * <li>{@code x}, {@code X} et {@code ×} multiplient comme {@code *}, {@code ÷} divise comme {@code /}, {@code −} (le moins
 * typographique) retire comme {@code -} ; les espaces ne comptent pas (« 1 000 » vaut 1000) ;</li>
 * <li>pas de puissance, de virgule ni de multiplication sous-entendue (« 2(3+4) ») : le texte est invalide ;</li>
 * <li>le calcul se fait exactement, en fractions et sans borne ({@link BigInteger}) : rien ne deborde, et « 100/3*3 » vaut 100. Seul le
 * resultat est arrondi, au-dessus : on fabrique de quoi couvrir (« 100/3 » donne 34). Une division par 0 est invalide ;</li>
 * <li>un resultat nul ou negatif est trop petit ; au-dela du maximum, il est ramene au maximum (et l'ecran le dit).</li>
 * </ul>
 */
final class AmountExpression {
    /** La longueur du champ : de quoi ecrire « (64+16)*2*(1000/3) » et bien plus. */
    static final int MAX_LENGTH = 32;
    /** Parentheses et signes imbriques au plus : au-dela, le texte est invalide (et la pile d'appels reste petite, quel que soit le texte). */
    static final int MAX_DEPTH = 64;

    /** Ce que donne un texte. */
    enum Status {
        /** Rien n'est tape. */
        EMPTY,
        /** Une quantite entre 1 et le maximum. */
        VALID,
        /** Le resultat est nul ou negatif. */
        TOO_SMALL,
        /** Le resultat depasse le maximum : on demande le maximum. */
        CAPPED,
        /** Le texte n'est pas un calcul (operateur sans nombre, parenthese ouverte, division par 0…). */
        INVALID
    }

    /** L'issue d'un calcul : la quantite a demander ({@link Status#VALID} : le resultat, {@link Status#CAPPED} : le maximum ; sinon 0). */
    record Result(Status status, long value) {
        /** La quantite se demande : un resultat valide, ou ramene au maximum. */
        boolean usable() {
            return status == Status.VALID || status == Status.CAPPED;
        }
    }

    private AmountExpression() {}

    /** Un caractere que le champ accepte : chiffre, espace, operateur (et ses variantes) ou parenthese. */
    static boolean allowedChar(int c) {
        return c >= '0' && c <= '9' || " +-−*xX×/÷()".indexOf(c) >= 0;
    }

    /** Le filtre du champ : le texte n'a que des caracteres acceptes (le vide aussi) ; il peut etre un calcul pas encore fini. */
    static boolean allowed(String text) {
        return text.chars().allMatch(AmountExpression::allowedChar);
    }

    /** Le texte est un calcul, pas un nombre seul : il a autre chose que des chiffres et des espaces. */
    static boolean calculation(String text) {
        return text.chars().anyMatch(c -> !(c >= '0' && c <= '9') && c != ' ');
    }

    /** Ce que donne {@code text}, la quantite ramenee a {@code max} au plus ({@code max} vaut au moins 1). */
    static Result evaluate(String text, long max) {
        String expression = normalize(text);
        if (expression == null) {
            return new Result(Status.INVALID, 0);
        }
        if (expression.isEmpty()) {
            return new Result(Status.EMPTY, 0);
        }
        Fraction fraction = new Parser(expression).parse();
        if (fraction == null) {
            return new Result(Status.INVALID, 0);
        }
        BigInteger result = fraction.ceiling();
        if (result.signum() <= 0) {
            return new Result(Status.TOO_SMALL, 0);
        }
        if (result.compareTo(BigInteger.valueOf(max)) > 0) {
            return new Result(Status.CAPPED, max);
        }
        return new Result(Status.VALID, result.longValueExact());
    }

    /** Le texte sans espaces, chaque variante remplacee par son operateur ({@code * / -}) ; {@code null} pour un caractere refuse. */
    private static String normalize(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case ' ' -> {}
                case 'x', 'X', '×' -> out.append('*');
                case '÷' -> out.append('/');
                case '−' -> out.append('-');
                default -> {
                    if (!allowedChar(c)) {
                        return null;
                    }
                    out.append(c);
                }
            }
        }
        return out.toString();
    }

    /** Une fraction exacte, reduite, au denominateur positif. */
    private record Fraction(BigInteger numerator, BigInteger denominator) {
        static Fraction of(BigInteger numerator, BigInteger denominator) {
            if (denominator.signum() < 0) {
                numerator = numerator.negate();
                denominator = denominator.negate();
            }
            BigInteger gcd = numerator.gcd(denominator);
            if (gcd.signum() > 0 && !gcd.equals(BigInteger.ONE)) {
                numerator = numerator.divide(gcd);
                denominator = denominator.divide(gcd);
            }
            return new Fraction(numerator, denominator);
        }

        static Fraction whole(BigInteger value) {
            return new Fraction(value, BigInteger.ONE);
        }

        Fraction plus(Fraction other) {
            return of(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)), denominator.multiply(other.denominator));
        }

        Fraction minus(Fraction other) {
            return plus(other.negate());
        }

        Fraction times(Fraction other) {
            return of(numerator.multiply(other.numerator), denominator.multiply(other.denominator));
        }

        /** Le quotient ; {@code null} pour une division par 0. */
        Fraction dividedBy(Fraction other) {
            return other.numerator.signum() == 0 ? null : of(numerator.multiply(other.denominator), denominator.multiply(other.numerator));
        }

        Fraction negate() {
            return new Fraction(numerator.negate(), denominator);
        }

        /** L'entier juste au-dessus (ou egal) : la division tronque vers 0, un reste positif demande donc un de plus. */
        BigInteger ceiling() {
            BigInteger[] division = numerator.divideAndRemainder(denominator);
            return division[1].signum() > 0 ? division[0].add(BigInteger.ONE) : division[0];
        }
    }

    /**
     * Une descente recursive sur le texte normalise : somme de produits, produit de facteurs, facteur = signe et facteur, nombre ou
     * parenthese. Chaque methode rend {@code null} quand le texte n'est pas un calcul.
     */
    private static final class Parser {
        private final String text;
        private int pos;
        private int depth;

        Parser(String text) {
            this.text = text;
        }

        /** Le calcul entier ; {@code null} s'il reste du texte apres (« 64) », « 2(3) »). */
        Fraction parse() {
            Fraction value = sum();
            return value != null && pos == text.length() ? value : null;
        }

        private Fraction sum() {
            Fraction value = product();
            while (value != null && pos < text.length() && (peek() == '+' || peek() == '-')) {
                char op = text.charAt(pos++);
                Fraction right = product();
                if (right == null) {
                    return null;
                }
                value = op == '+' ? value.plus(right) : value.minus(right);
            }
            return value;
        }

        private Fraction product() {
            Fraction value = factor();
            while (value != null && pos < text.length() && (peek() == '*' || peek() == '/')) {
                char op = text.charAt(pos++);
                Fraction right = factor();
                if (right == null) {
                    return null;
                }
                value = op == '*' ? value.times(right) : value.dividedBy(right);
            }
            return value;
        }

        private Fraction factor() {
            if (pos >= text.length() || depth >= MAX_DEPTH) {
                return null;
            }
            depth++;
            try {
                char c = peek();
                if (c == '+' || c == '-') {
                    pos++;
                    Fraction value = factor();
                    return value == null || c == '+' ? value : value.negate();
                }
                if (c == '(') {
                    pos++;
                    Fraction value = sum();
                    if (value == null || pos >= text.length() || peek() != ')') {
                        return null;
                    }
                    pos++;
                    return value;
                }
                int start = pos;
                while (pos < text.length() && peek() >= '0' && peek() <= '9') {
                    pos++;
                }
                return pos == start ? null : Fraction.whole(new BigInteger(text.substring(start, pos)));
            } finally {
                depth--;
            }
        }

        private char peek() {
            return text.charAt(pos);
        }
    }
}
