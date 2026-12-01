package fr.piko.tool;

/** Combinaisons : deux impregnations precises sur un meme outil debloquent un effet en plus. */
public enum Combo {
    STAR_FORGE("star_forge", Infusion.AUTOSMELT, Infusion.FORTUNE),
    HYPERSPEED("hyperspeed", Infusion.CELERITY, Infusion.OVERCHARGE),
    UNBREAKABLE("unbreakable", Infusion.TEMPER, Infusion.ECHO),
    LONG_ARM("long_arm", Infusion.REACH, Infusion.MAGNET),
    STAR_TREASURE("star_treasure", Infusion.FORTUNE, Infusion.ECHO);

    private final String id;
    private final Infusion first;
    private final Infusion second;

    Combo(String id, Infusion first, Infusion second) {
        this.id = id;
        this.first = first;
        this.second = second;
    }

    public Infusion first() {
        return first;
    }

    public Infusion second() {
        return second;
    }

    /** Identifiant dans le registre {@code piko:infusion_combo}. */
    public net.minecraft.resources.ResourceLocation key() {
        return fr.piko.Piko.id(id);
    }

    /** L'entree du registre ; son effet reste dans le code de Piko. */
    fr.piko.api.infusion.InfusionCombo toCombo() {
        return new fr.piko.api.infusion.InfusionCombo(first.key(), second.key(), fr.piko.api.infusion.InfusionEffect.NONE);
    }

    public String translationKey() {
        return "combo.piko." + id;
    }

    public boolean active(Infusions infusions) {
        return infusions.has(first) && infusions.has(second);
    }
}
