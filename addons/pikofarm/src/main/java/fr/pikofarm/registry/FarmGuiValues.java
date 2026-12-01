package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.menu.GuiValueType;
import fr.pikofarm.PikoFarm;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les valeurs d'ecran propres a PikoFarm ; l'energie et la progression sont celles de Piko. */
public final class FarmGuiValues {
    public static final DeferredRegister<GuiValueType> GUI_VALUES = DeferredRegister.create(PikoRegistries.GUI_VALUE_KEY, PikoFarm.MOD_ID);

    /** Le nombre de modules relies, pour l'onglet des modules. */
    public static final DeferredHolder<GuiValueType, GuiValueType> MODULES = GUI_VALUES.register("modules", GuiValueType::new);
    /** L'energie par tick que la machine demande en ce moment. */
    public static final DeferredHolder<GuiValueType, GuiValueType> ENERGY_PER_TICK = GUI_VALUES.register("energy_per_tick", GuiValueType::new);

    /** 1 si le module redstone arrete la machine en ce moment (« Arretee par la redstone »). */
    public static final DeferredHolder<GuiValueType, GuiValueType> HALTED = GUI_VALUES.register("halted", GuiValueType::new);

    /** L'etat du spectrometre : 0 rien, 1 travaille, 2 rang trop haut, 3 non copiable, 4 sortie pleine. */
    public static final DeferredHolder<GuiValueType, GuiValueType> ANALYSIS_STATE = GUI_VALUES.register("analysis_state", GuiValueType::new);

    /** La reserve de matiere du synthetiseur. */
    public static final DeferredHolder<GuiValueType, GuiValueType> MATTER = GUI_VALUES.register("matter", GuiValueType::new);
    /** L'etat du synthetiseur : 0 rien, 1 travaille, 2 pas d'ADN, 3 ADN inconnu, 4 rang trop haut, 5 pas de matiere, 6 pas de catalyseur, 7 sortie pleine, 8 module manquant. */
    public static final DeferredHolder<GuiValueType, GuiValueType> SYNTHESIS_STATE = GUI_VALUES.register("synthesis_state", GuiValueType::new);
    /** Le catalyseur que demande l'ADN en cours : l'identifiant numerique de l'objet plus 1, 0 sans ADN connu. */
    public static final DeferredHolder<GuiValueType, GuiValueType> CATALYST = GUI_VALUES.register("catalyst", GuiValueType::new);
    /** Le risque de rate d'une operation du synthetiseur, en pour mille. */
    public static final DeferredHolder<GuiValueType, GuiValueType> WASTE_RISK = GUI_VALUES.register("waste_risk", GuiValueType::new);
    /** L'etat du recycleur : 0 rien, 1 travaille, 2 reseau necessaire (dechet d'ADN seul), 3 le reseau ne prend plus de donnees. */
    public static final DeferredHolder<GuiValueType, GuiValueType> RECYCLING_STATE = GUI_VALUES.register("recycling_state", GuiValueType::new);
    /** L'etat du sequenceur : 0 rien, 1 travaille, 2 reseau necessaire, 3 recherche necessaire, 4 donnees manquantes, 5 sans effet,
     * 6 rien pour la copie, 7 sortie pleine. */
    public static final DeferredHolder<GuiValueType, GuiValueType> SEQUENCER_STATE = GUI_VALUES.register("sequencer_state", GuiValueType::new);
    /** L'operation choisie au sequenceur : l'ordre de SequencerMath.Operation. */
    public static final DeferredHolder<GuiValueType, GuiValueType> SEQUENCER_OPERATION = GUI_VALUES.register("sequencer_operation",
            GuiValueType::new);
    /** La qualite que donnera le cycle en cours du sequenceur. */
    public static final DeferredHolder<GuiValueType, GuiValueType> SEQUENCER_TARGET = GUI_VALUES.register("sequencer_target", GuiValueType::new);
    /** La qualite de l'ADN copie. */
    public static final DeferredHolder<GuiValueType, GuiValueType> QUALITY = GUI_VALUES.register("quality", GuiValueType::new);

    /** Les donnees de recherche que l'ordinateur peut depenser (le reseau, ou les siennes sans reseau), plafonnees a un int. */
    public static final DeferredHolder<GuiValueType, GuiValueType> RESEARCH_DATA = GUI_VALUES.register("research_data", GuiValueType::new);
    /** Les recherches connues (disque et reseau) : le bit i pour le noeud i de ResearchTree.nodes(). */
    public static final DeferredHolder<GuiValueType, GuiValueType> RESEARCH_KNOWN = GUI_VALUES.register("research_known", GuiValueType::new);
    /** La recherche en cours : son numero + 1, 0 sans recherche. */
    public static final DeferredHolder<GuiValueType, GuiValueType> RESEARCH_CURRENT = GUI_VALUES.register("research_current", GuiValueType::new);
    /** Le Serveur ADN partage-t-il ses disques au reseau ? 1 oui, 0 non. */
    public static final DeferredHolder<GuiValueType, GuiValueType> SHARING = GUI_VALUES.register("sharing", GuiValueType::new);

    /** L'etat de la chambre de fusion : l'ordre des STATE_ de FusionChamberBlockEntity. */
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_STATE = GUI_VALUES.register("chamber_state", GuiValueType::new);
    /** La puissance maximale de la chambre (celle de ses coeurs), et l'energie par tick que demande sa recette, en FE/t. */
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_POWER = GUI_VALUES.register("chamber_power", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_COST = GUI_VALUES.register("chamber_cost", GuiValueType::new);
    /** la sorte de recette en cours (0 aucune, 1 fusion, 2 mutation), sa chance de reussir en %, le module qui manque. */
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_KIND = GUI_VALUES.register("chamber_kind", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_CHANCE = GUI_VALUES.register("chamber_chance", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_MODULE = GUI_VALUES.register("chamber_module", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_MODULE_NEED = GUI_VALUES.register("chamber_module_need", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> CHAMBER_MODULE_HAVE = GUI_VALUES.register("chamber_module_have", GuiValueType::new);

    /** l'etat du fabricateur Piko (l'ordre des STATE_ de PikoFabricatorBlockEntity) et sa marche (1 synthese, 2 Pikoium). */
    public static final DeferredHolder<GuiValueType, GuiValueType> FABRICATOR_STATE = GUI_VALUES.register("fabricator_state", GuiValueType::new);
    /** L'usine universelle : ce qu'elle fait (UniversalFactoryBlockEntity.STATE_*). */
    public static final DeferredHolder<GuiValueType, GuiValueType> FACTORY_STATE = GUI_VALUES.register("factory_state", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> FABRICATOR_KIND = GUI_VALUES.register("fabricator_kind", GuiValueType::new);

    /** la stabilite du reacteur au Pikoium (x10) et sa puissance en %, posees a chaque tick sur l'ecran du reacteur. */
    public static final DeferredHolder<GuiValueType, GuiValueType> REACTOR_STABILITY = GUI_VALUES.register("reactor_stability", GuiValueType::new);
    public static final DeferredHolder<GuiValueType, GuiValueType> REACTOR_POWER = GUI_VALUES.register("reactor_power", GuiValueType::new);

    private FarmGuiValues() {}
}
