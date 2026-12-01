package fr.piko;

import fr.piko.storage.TerminalSort;
import fr.piko.storage.craft.JobStrip;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Reglages du joueur (config client, {@code piko-client.toml}) : comme AE2 garde le style de ses terminaux dans la sienne, chaque joueur
 * garde la taille, le tri et le filtre des grilles de ses terminaux, quel que soit le terminal ouvert.
 */
public final class PikoClientConfig {
    /** Lignes ou colonnes a 0 : autant que l'ecran en permet (plein ecran, toute la largeur). */
    public static final int FILL = 0;

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.comment("Terminaux du reseau de stockage (et leurs versions sans fil)").push("terminal");
    }

    public static final ModConfigSpec.EnumValue<TerminalSort.Order> SORT = BUILDER
            .comment("Rangement de la grille : AMOUNT (quantite), NAME (nom), MOD")
            .defineEnum("sortBy", TerminalSort.Order.AMOUNT);

    public static final ModConfigSpec.EnumValue<TerminalSort.Direction> DIRECTION = BUILDER
            .comment("Sens du rangement : DESCENDING (decroissant) ou ASCENDING (croissant)")
            .defineEnum("sortDirection", TerminalSort.Direction.DESCENDING);

    public static final ModConfigSpec.EnumValue<TerminalSort.Types> TYPES = BUILDER
            .comment("Ce que la grille montre : ALL (tout), ITEMS (objets), FLUIDS (liquides), CHEMICALS (chimie, avec Mekanism),",
                    "RESOURCES (un type de ressource d'addon, voir resourceKind)")
            .defineEnum("types", TerminalSort.Types.ALL);

    public static final ModConfigSpec.ConfigValue<String> RESOURCE_KIND = BUILDER
            .comment("Avec types = RESOURCES : l'identifiant du type de ressource d'addon montre (l'ADN de PikoFarmAddon : pikofarm:dna)")
            .define("resourceKind", "");

    public static final ModConfigSpec.IntValue ROWS = BUILDER
            .comment("Lignes de la grille du terminal ; 0 : plein ecran")
            .defineInRange("rows", 6, 0, 256);

    public static final ModConfigSpec.IntValue COLUMNS = BUILDER
            .comment("Colonnes de la grille du terminal ; 0 : toute la largeur que JEI laisse")
            .defineInRange("columns", 9, 0, 256);

    public static final ModConfigSpec.IntValue CRAFTING_ROWS = BUILDER
            .comment("Lignes de la grille du terminal de fabrication ; 0 : plein ecran")
            .defineInRange("craftingRows", 4, 0, 256);

    public static final ModConfigSpec.IntValue CRAFTING_COLUMNS = BUILDER
            .comment("Colonnes de la grille du terminal de fabrication ; 0 : toute la largeur que JEI laisse")
            .defineInRange("craftingColumns", 9, 0, 256);

    public static final ModConfigSpec.BooleanValue WIRELESS_PICK_BLOCK = BUILDER
            .comment("Clic molette (choisir le bloc) en survie avec un terminal sans fil sur soi : prend l'objet du bloc vise dans le reseau,",
                    "ou ouvre son plan s'il se fabrique, quand il n'est pas deja dans l'inventaire. false : la touche reste celle du vanilla")
            .define("wirelessPickBlock", true);
    public static final ModConfigSpec.EnumValue<JobStrip.Mode> JOB_STRIP = BUILDER
            .comment("Ligne des taches du terminal de fabrication : MINE (mes taches) ou NETWORK (toutes celles du reseau)")
            .defineEnum("jobStrip", JobStrip.Mode.MINE);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private PikoClientConfig() {}

    /** Change un reglage et l'ecrit aussitot dans le fichier (rien a faire si la valeur ne change pas). */
    public static <T> void set(ModConfigSpec.ConfigValue<T> value, T newValue) {
        if (!newValue.equals(value.get())) {
            value.set(newValue);
            value.save();
        }
    }
}
