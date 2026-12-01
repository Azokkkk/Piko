package fr.piko;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Valeurs d'equilibrage (config serveur, modifiable par partie). */
public final class PikoConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.push("generateurs");
    }

    public static final ModConfigSpec.IntValue COMBUSTION_FE_PER_TICK = BUILDER
            .comment("FE produits par tick par le generateur a combustion")
            .defineInRange("combustionFePerTick", 40, 1, 100_000);

    public static final ModConfigSpec.IntValue SOLAR_FE_PER_TICK = BUILDER
            .comment("FE produits par tick par le panneau solaire simple (de jour)")
            .defineInRange("solarFePerTick", 8, 1, 100_000);

    public static final ModConfigSpec.IntValue ADVANCED_SOLAR_FE_PER_TICK = BUILDER
            .comment("FE produits par tick par le panneau solaire avance (de jour)")
            .defineInRange("advancedSolarFePerTick", 40, 1, 100_000);

    public static final ModConfigSpec.IntValue GEOTHERMAL_FE_PER_TICK = BUILDER
            .comment("FE produits par tick par le generateur geothermique")
            .defineInRange("geothermalFePerTick", 80, 1, 100_000);

    /** Nouvelle cle : l'ancienne valeur de 2 000 ne doit pas rester dans les fichiers deja ecrits. */
    public static final ModConfigSpec.IntValue REACTOR_BASE_FE_PER_TICK = BUILDER
            .comment("FE produits par tick par un Reacteur Stellaire 3x3x3 ; un cube de cote c produit base x (c - 2)^2")
            .defineInRange("reactorBaseFePerTick", 100_000, 1, 1_000_000);

    static {
        BUILDER.pop();
        BUILDER.push("chargeur_sans_fil");
    }

    public static final ModConfigSpec.IntValue WIRELESS_CHARGER_FE_PER_TICK = BUILDER
            .comment("FE par tick que donne un chargeur sans fil, partages entre ses joueurs (chaque objet garde son propre debit)")
            .defineInRange("wirelessChargerFePerTick", fr.piko.storage.WirelessChargerBlockEntity.DEFAULT_FE_PER_TICK, 0, 1_000_000_000);

    public static final ModConfigSpec.IntValue WIRELESS_CHARGER_LOSS_PERCENT = BUILDER
            .comment("Perte du chargeur sans fil, en % : le reseau paie ce pourcentage en plus de ce qu'il donne")
            .defineInRange("wirelessChargerLossPercent", fr.piko.storage.WirelessChargerBlockEntity.DEFAULT_LOSS_PERCENT, 0, 100);

    public static final ModConfigSpec.IntValue WIRELESS_CHARGER_RANGE = BUILDER
            .comment("Portee du chargeur sans fil en blocs, dans sa dimension ; 0 = partout, toutes dimensions")
            .defineInRange("wirelessChargerRange", 0, 0, 30_000_000);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> WIRELESS_CHARGER_BLACKLIST = BUILDER
            .comment("Objets que le chargeur sans fil ne charge jamais (identifiants, ex. « mekanism:energy_tablet »)")
            .defineListAllowEmpty("wirelessChargerBlacklist", List.of(), () -> "", value -> value instanceof String);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private PikoConfig() {}
}
