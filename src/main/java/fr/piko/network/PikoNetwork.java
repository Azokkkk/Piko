package fr.piko.network;

import fr.piko.Piko;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoNetwork {
    /**
     * Version du protocole : la monter des qu'un paquet publie change de format (deploye avant l'autocraft : "2", phase 3 : "3", phase 4 : "4",
     * deploye ; "5", la case Liquides dans la synchronisation de l'encodeur ; "6", les valeurs d'ecran des
     * traitements et du tri des machines a paliers ; 5 et 6 deployes ensemble ; "7", les valeurs d'ecran du reacteur
     * modulable ; "8", les paquets des ressources et de la chimie du terminal ;
     * 7 et 8 deployes ensemble ; "9", le PikoCat sur l'epaule ; carte de fabrication : "10", les valeurs
     * d'ecran de l'exportateur ; batteries : "11", la valeur d'ecran des faces d'une batterie ; boss de Stellaria : "12", pour que les clients
     * sans l'Archonte soient refuses avec un message clair ; motifs chimiques : "13", la cle de produit chimique dans les paquets de fabrication ;
     * lots du 23 novembre 2026, deployes ensemble : "14", qui couvre le terminal sans fil en accessoire et son clic molette, la ligne des
     * taches du terminal de fabrication, le choix de l'encodeur selon le reseau, le recul des lignes du mainteneur de stock, les paliers sur
     * toutes les machines et le filtre Piko ; Nova d'abyssium : "15", le composant piko:abyssal et le type de recette
     * piko:nova_abyssal_upgrade ; API publique, lot A1 :
     * "16", les registres synchronises piko:codex_chapter et piko:machine_family, qu'un client sans eux ne peut pas lire ; API publique,
     * "17", les registres piko:machine_recipe_kind, piko:machine_type, piko:upgrade_type et piko:gui_value, et les valeurs
     * d'ecran envoyees dans l'ordre de leur identifiant numerique synchronise ; API publique, "18", le registre synchronise
     * piko:machine_module ; "19", le paquet des ressources d'addon du terminal ; "20", les registres synchronises
     * piko:machine_adapter, piko:pattern_type et piko:disk_type ; "21", les jauges transmettent l'identifiant du liquide ;
     * "22", les recettes de la forge, du moulage et du distillateur en datapack, lues par JEI ; "23", les registres
     * synchronises piko:reactor_fuel, piko:reactor_modifier et piko:forge_heat_source, et la valeur d'ecran du combustible du reacteur ;
     * "24", les registres synchronises piko:cable_tier, piko:battery_tier, piko:solar_tier et piko:pipe_tier ; "25",
     * le composant piko:tool_tier envoye par identifiant ; "26", les registres synchronises piko:infusion et piko:infusion_combo ; "27", le registre synchronise
     * piko:nova_module et l'interrupteur de module envoye par identifiant ; "28", les registres synchronises
     * piko:pikocat_upgrade et piko:astrolabe_target, et la cible de l'astrolabe envoyee par identifiant ; suggestion n° 13 : "29", la case
     * des cartes de vitesse de l'importeur et de l'exportateur, qui change le nombre de cases de leurs ecrans ; raccords des cables : "30",
     * les prises des blocs de transfert, six proprietes de plus qui decalent les numeros des etats de bloc : un client d'avant verrait des
     * blocs faux ; prises des terminaux : "31", les memes six proprietes sur les trois terminaux ; lot 7, tranche 3 : "32", la chaleur de
     * l'Etoile mourante envoyee au joueur et les coups de sa gravite (numerotee "29" sur sa branche, partie avant ces trois lots)).
     */
    public static final String VERSION = "32";

    private PikoNetwork() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToServer(ToggleModulePayload.TYPE, ToggleModulePayload.STREAM_CODEC, ToggleModulePayload::handle);
        registrar.playToServer(OreScanPayload.TYPE, OreScanPayload.STREAM_CODEC, OreScanPayload::handle);
        registrar.playToServer(OpenWirelessTerminalPayload.TYPE, OpenWirelessTerminalPayload.STREAM_CODEC, OpenWirelessTerminalPayload::handle);
        registrar.playToServer(WirelessPickPayload.TYPE, WirelessPickPayload.STREAM_CODEC, WirelessPickPayload::handle);
        registrar.playToServer(TerminalActionPayload.TYPE, TerminalActionPayload.STREAM_CODEC, TerminalActionPayload::handle);
        registrar.playToServer(TerminalFluidPayload.TYPE, TerminalFluidPayload.STREAM_CODEC, TerminalFluidPayload::handle);
        registrar.playToServer(TerminalChemicalPayload.TYPE, TerminalChemicalPayload.STREAM_CODEC, TerminalChemicalPayload::handle);
        registrar.playToServer(ForgeSelectFluidPayload.TYPE, ForgeSelectFluidPayload.STREAM_CODEC, ForgeSelectFluidPayload::handle);
        registrar.playToServer(CraftPlanRequestPayload.TYPE, CraftPlanRequestPayload.STREAM_CODEC, CraftPlanRequestPayload::handle);
        registrar.playToServer(CraftLaunchPayload.TYPE, CraftLaunchPayload.STREAM_CODEC, CraftLaunchPayload::handle);
        registrar.playToServer(CraftJobsWatchPayload.TYPE, CraftJobsWatchPayload.STREAM_CODEC, CraftJobsWatchPayload::handle);
        registrar.playToServer(CraftCancelPayload.TYPE, CraftCancelPayload.STREAM_CODEC, CraftCancelPayload::handle);
        registrar.playToServer(PatternEncoderSlotPayload.TYPE, PatternEncoderSlotPayload.STREAM_CODEC, PatternEncoderSlotPayload::handle);
        registrar.playToServer(PatternEncoderAmountPayload.TYPE, PatternEncoderAmountPayload.STREAM_CODEC, PatternEncoderAmountPayload::handle);
        registrar.playToServer(PatternEncoderFillPayload.TYPE, PatternEncoderFillPayload.STREAM_CODEC, PatternEncoderFillPayload::handle);
        registrar.playToServer(PatternEncoderGhostPayload.TYPE, PatternEncoderGhostPayload.STREAM_CODEC, PatternEncoderGhostPayload::handle);
        registrar.playToServer(PatternAccessClickPayload.TYPE, PatternAccessClickPayload.STREAM_CODEC, PatternAccessClickPayload::handle);
        registrar.playToServer(PatternAccessQuickMovePayload.TYPE, PatternAccessQuickMovePayload.STREAM_CODEC, PatternAccessQuickMovePayload::handle);
        registrar.playToServer(CraftingTerminalFillPayload.TYPE, CraftingTerminalFillPayload.STREAM_CODEC, CraftingTerminalFillPayload::handle);
        registrar.playToClient(TerminalContentsPayload.TYPE, TerminalContentsPayload.STREAM_CODEC, TerminalContentsPayload::handle);
        registrar.playToClient(TerminalItemsPayload.TYPE, TerminalItemsPayload.STREAM_CODEC, TerminalItemsPayload::handle);
        registrar.playToClient(TerminalResourcesPayload.TYPE, TerminalResourcesPayload.STREAM_CODEC, TerminalResourcesPayload::handle);
        registrar.playToClient(TerminalAddonResourcesPayload.TYPE, TerminalAddonResourcesPayload.STREAM_CODEC, TerminalAddonResourcesPayload::handle);
        registrar.playToClient(CraftPlanPayload.TYPE, CraftPlanPayload.STREAM_CODEC, CraftPlanPayload::handle);
        registrar.playToClient(OpenCraftPlanPayload.TYPE, OpenCraftPlanPayload.STREAM_CODEC, OpenCraftPlanPayload::handle);
        registrar.playToClient(CraftLaunchResultPayload.TYPE, CraftLaunchResultPayload.STREAM_CODEC, CraftLaunchResultPayload::handle);
        registrar.playToClient(CraftJobsPayload.TYPE, CraftJobsPayload.STREAM_CODEC, CraftJobsPayload::handle);
        registrar.playToClient(TerminalJobsPayload.TYPE, TerminalJobsPayload.STREAM_CODEC, TerminalJobsPayload::handle);
        registrar.playToClient(PatternAccessHoldersPayload.TYPE, PatternAccessHoldersPayload.STREAM_CODEC, PatternAccessHoldersPayload::handle);
        registrar.playToClient(PatternAccessSlotsPayload.TYPE, PatternAccessSlotsPayload.STREAM_CODEC, PatternAccessSlotsPayload::handle);
        registrar.playToClient(PatternEncoderSyncPayload.TYPE, PatternEncoderSyncPayload.STREAM_CODEC, PatternEncoderSyncPayload::handle);
        registrar.playToClient(PatternEncoderNetworkPayload.TYPE, PatternEncoderNetworkPayload.STREAM_CODEC, PatternEncoderNetworkPayload::handle);
        registrar.playToServer(StockKeeperSlotPayload.TYPE, StockKeeperSlotPayload.STREAM_CODEC, StockKeeperSlotPayload::handle);
        registrar.playToServer(StockKeeperAmountPayload.TYPE, StockKeeperAmountPayload.STREAM_CODEC, StockKeeperAmountPayload::handle);
        registrar.playToClient(StockKeeperSyncPayload.TYPE, StockKeeperSyncPayload.STREAM_CODEC, StockKeeperSyncPayload::handle);
        registrar.playToClient(PikoCatShoulderPayload.TYPE, PikoCatShoulderPayload.STREAM_CODEC, PikoCatShoulderPayload::handle);
        registrar.playToClient(StarHeatPayload.TYPE, StarHeatPayload.STREAM_CODEC, StarHeatPayload::handle);
        registrar.playToClient(StarPullPayload.TYPE, StarPullPayload.STREAM_CODEC, StarPullPayload::handle);
    }
}
