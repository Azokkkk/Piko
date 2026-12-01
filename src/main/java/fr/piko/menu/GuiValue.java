package fr.piko.menu;

import fr.piko.api.menu.GuiValueType;
import fr.piko.fluid.PikoFluid;
import fr.piko.registry.PikoFluids;
import net.minecraft.world.level.material.Fluid;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Valeurs entieres synchronisees entre la machine (serveur) et son ecran (client). Chaque constante a son jeton dans le registre de l'API
 * piko:gui_value, sous piko:<nom en minuscules> ; {@link SyncedInts} les transporte dans l'ordre de leur identifiant numerique.
 */
public enum GuiValue {
    ENERGY, MAX_ENERGY, PROGRESS, MAX_PROGRESS, FLUID, MAX_FLUID, BURN, MAX_BURN, GENERATION, STORAGE_USED, STORAGE_CAPACITY, MULTIBLOCK,
    /** Liquide de la jauge : voir {@link #kindOf}. */
    FLUID_KIND,
    /** Second reservoir (sortie du distillateur). */
    FLUID2, MAX_FLUID2, FLUID2_KIND,
    /** Troisieme reservoir (oxygene de l'electrolyseur). */
    FLUID3, MAX_FLUID3, FLUID3_KIND,
    /** Etat affiche en texte (portail stellaire, teleporteur) : cle gui.piko.status.N, voir {@link #STATUS_LINES}. */
    STATUS, DETAIL, LINK_X, LINK_Y, LINK_Z,
    // ajoutes a la fin : l'ordre des valeurs ci-dessus est celui que SyncedInts transporte
    /** Priorite d'un porteur de motifs, de -99 a 99. */
    PRIORITY,
    /** Mode bloquant du fournisseur : 1 si actif. */
    BLOCKING,
    /** Motifs d'etabli poses dans un fournisseur, qu'il ignore. */
    IGNORED_PATTERNS,
    /** Coeur de fabrication : son etat, le numero de {@code CpuSelection.Health} (sa grappe d'abord, puis sa batterie : en regle, sans energie, plusieurs coeurs, trop grande). */
    CLUSTER_HEALTH,
    /** Blocs que le coeur voit dans sa grappe. */
    CLUSTER_SIZE,
    /** Unites de memoire que le coeur offre aux taches (0 si sa grappe n'est pas formee). */
    CAPACITY,
    /** Coprocesseurs de la grappe du coeur. */
    COPROCESSORS,
    /** Mode de selection du coeur : le numero de {@code CpuSelection.Mode}. */
    SELECTION_MODE,
    /**
     * Ce qui ne va pas dans le reseau de l'ordinateur central, que son ecran dit en rouge (bits de {@code StorageControllerBlockEntity}) : 1, il
     * est plus grand que {@code StorageNetworkManager.MAX_MEMBERS} et coupe ; 2, il a plusieurs ordinateurs centraux. Le bit 2 est venu apres
     * le deploiement (meme rang, aucune valeur en plus) : un client d'avant n'y voit que la remarque du reseau trop grand.
     */
    NETWORK_WARNINGS,
    /** 1 si le porteur de motifs (processeur, fournisseur) est visible dans le terminal d'acces aux motifs. */
    ACCESS_VISIBLE,
    /** Progression des traitements 2 a 7 d'une machine a paliers, en milliemes (le premier garde PROGRESS et MAX_PROGRESS). */
    PROCESS_2, PROCESS_3, PROCESS_4, PROCESS_5, PROCESS_6, PROCESS_7,
    /** Machine a paliers : 1 si le tri des entrees est allume. */
    SORTING,
    /** Cote du Reacteur Stellaire forme (3 a 9), 0 sinon. */
    REACTOR_SIZE,
    /** Defaut du reacteur : le numero de {@code ReactorScan.Result} (0 : forme). */
    REACTOR_PROBLEM,
    /** Position du defaut du reacteur, quand il en a une. */
    PROBLEM_X, PROBLEM_Y, PROBLEM_Z,
    /** Energie d'une cellule de fusion dans ce reacteur, en milliers de FE. */
    CELL_KFE,
    /** Exportateur : l'etat de sa carte de fabrication, le numero de {@code StockKeeperBlockEntity.LineState} (0 : pas de carte). */
    CRAFT_STATE,
    /** Exportateur : la quantite que sa carte fait fabriquer (objets, ou mB pour un liquide). */
    CRAFT_AMOUNT,
    /** Batterie : le mode de ses six faces, deux bits par face relative (voir {@code FaceConfig#pack}). */
    ENERGY_FACES,
    /** Fournisseur : la face par laquelle il pousse, {@code PushSides.id} (0 : toutes). */
    PUSH_SIDE,
    /** Fournisseur : ses pages de neuf cases ouvertes (1 + ses ameliorations de capacite). */
    PAGES_OPEN,
    /** Fournisseur : un bit par page qui porte au moins un motif (bit 0 : page 1), pour rendre ceux d'une page fermee. */
    PAGES_USED,
    /** Exportateur : 1 si ce que sa carte fait fabriquer est un liquide (la quantite se lit alors en mB). */
    CRAFT_FLUID,
    /** Exportateur : 1 si son filtre Piko est une liste noire, qu'il n'exporte pas (rien ne sort). */
    FILTER_BLOCKED,
    /** Reacteur : l'identifiant numerique (registre piko:reactor_fuel) du combustible qui brule, plus 1 ; 0 quand rien ne brule. */
    REACTOR_FUEL;

    /** Le chemin inverse, du jeton a la constante, construit au premier usage (les jetons existent alors). */
    private static Map<GuiValueType, GuiValue> byToken;

    private final DeferredHolder<GuiValueType, GuiValueType> token;

    GuiValue() {
        this.token = PikoGuiValues.TYPES.register(name().toLowerCase(Locale.ROOT), GuiValueType::new);
    }

    /** Le jeton de cette valeur dans le registre piko:gui_value. */
    public DeferredHolder<GuiValueType, GuiValueType> token() {
        return token;
    }

    /** La constante de Piko de ce jeton, ou null pour une valeur d'addon. */
    public static GuiValue of(GuiValueType type) {
        Map<GuiValueType, GuiValue> map = byToken;
        if (map == null) {
            map = new IdentityHashMap<>();
            for (GuiValue value : values()) {
                map.put(value.token.get(), value);
            }
            byToken = map;
        }
        return map.get(type);
    }

    /** La valeur de progression du traitement {@code process} (1 a 6 : les traitements 2 a 7). */
    public static GuiValue process(int process) {
        return values()[PROCESS_2.ordinal() + process - 1];
    }

    /** Le traitement (1 a 6) dont {@code value} donne la progression, ou 0 si ce n'en est pas une. */
    public static int processIndex(GuiValue value) {
        int index = value.ordinal() - PROCESS_2.ordinal() + 1;
        return index >= 1 && index <= 6 ? index : 0;
    }

    /** Nombre maximal de lignes d'etat (le texte est coupe a la largeur de l'ecran). */
    public static final int STATUS_LINES = 4;

    /** Code d'un liquide pour l'ecran : celui de l'API, {@link fr.piko.api.menu.FluidKind#encode} (0 pour le vide). */
    public static int kindOf(Fluid fluid) {
        return fr.piko.api.menu.FluidKind.encode(fluid);
    }

    public static int kindOf(FluidStack stack) {
        return kindOf(stack.getFluid());
    }

    public static int kindOf(PikoFluid fluid) {
        return kindOf(PikoFluids.get(fluid).source().get());
    }

    /** Le liquide d'un code de {@link #kindOf} : {@link fr.piko.api.menu.FluidKind#decode}. */
    public static Fluid fluidOf(int kind) {
        return fr.piko.api.menu.FluidKind.decode(kind);
    }
}
