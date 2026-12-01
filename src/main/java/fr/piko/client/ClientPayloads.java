package fr.piko.client;

import fr.piko.client.pikocat.ClientShoulderCats;
import fr.piko.client.screen.CraftJobsScreen;
import fr.piko.client.screen.CraftPlanScreen;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.CraftLaunchResultPayload;
import fr.piko.network.CraftPlanPayload;
import fr.piko.network.PatternAccessHoldersPayload;
import fr.piko.network.PatternAccessSlotsPayload;
import fr.piko.network.PatternEncoderNetworkPayload;
import fr.piko.network.PatternEncoderSyncPayload;
import fr.piko.network.PikoCatShoulderPayload;
import fr.piko.network.StarHeatPayload;
import fr.piko.network.StockKeeperSyncPayload;
import fr.piko.network.TerminalContentsPayload;
import fr.piko.network.TerminalItemsPayload;
import fr.piko.storage.PatternAccessMenu;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.StockKeeperMenu;
import fr.piko.storage.TerminalMenu;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;

/** Traitement cote client des paquets (classe jamais chargee sur un serveur dedie). */
public final class ClientPayloads {
    private ClientPayloads() {}

    /**
     * Le menu de terminal que le joueur a ouvert sous cet identifiant : quel que soit l'ecran qui le couvre (le terminal, son plan, ses
     * taches, JEI), le contenu va a la vue du menu. {@code null} : le paquet est ignore (menu referme, autre menu, ancien identifiant).
     */
    @Nullable
    private static TerminalMenu terminalMenu(int containerId) {
        var player = Minecraft.getInstance().player;
        return player != null && player.containerMenu instanceof TerminalMenu menu && menu.containerId == containerId ? menu : null;
    }

    public static void terminalContents(TerminalContentsPayload payload) {
        TerminalMenu menu = terminalMenu(payload.containerId());
        if (menu != null) {
            menu.view().update(payload);
        }
    }

    public static void terminalResources(fr.piko.network.TerminalResourcesPayload payload) {
        TerminalMenu menu = terminalMenu(payload.containerId());
        if (menu != null) {
            menu.view().updateResources(payload);
        }
    }

    public static void terminalAddonResources(fr.piko.network.TerminalAddonResourcesPayload payload) {
        TerminalMenu menu = terminalMenu(payload.containerId());
        if (menu != null) {
            menu.view().updateAddonResources(payload);
        }
    }

    public static void terminalJobs(fr.piko.network.TerminalJobsPayload payload) {
        TerminalMenu menu = terminalMenu(payload.containerId());
        if (menu != null) {
            menu.view().updateJobs(payload.jobs());
        }
    }

    public static void terminalItems(TerminalItemsPayload payload) {
        TerminalMenu menu = terminalMenu(payload.containerId());
        if (menu != null) {
            menu.view().updateItems(payload.changes());
        }
    }

    // plan, resultat de lancement et taches ne concernent que leur ecran, s'il est ouvert : sinon ils sont ignores

    public static void craftPlan(CraftPlanPayload payload) {
        if (Minecraft.getInstance().screen instanceof CraftPlanScreen screen) {
            screen.accept(payload);
        }
    }

    /**
     * Le terminal sans fil ouvert par le clic molette pour un objet a fabriquer : l'ecran de quantite de son plan s'ouvre par-dessus, et
     * Echap ramene au jeu. Ignore si l'ecran ouvert n'est pas celui de ce terminal (le joueur l'a deja ferme, ou un autre menu l'a remplace).
     */
    public static void openCraftPlan(fr.piko.network.OpenCraftPlanPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof fr.piko.client.screen.TerminalScreen terminal && terminal.getMenu().containerId == payload.containerId()) {
            mc.setScreen(new CraftPlanScreen(terminal, payload.target(), 1).returningToGame());
        }
    }

    public static void craftLaunchResult(CraftLaunchResultPayload payload) {
        if (Minecraft.getInstance().screen instanceof CraftPlanScreen screen) {
            screen.launched(payload);
        }
    }

    public static void craftJobs(CraftJobsPayload payload) {
        if (Minecraft.getInstance().screen instanceof CraftJobsScreen screen) {
            screen.accept(payload);
        }
    }

    /** L'etat de l'encodeur ouvert : le menu du joueur, s'il a cet identifiant (l'ecran le lit dans le menu). Sinon le paquet est ignore. */
    public static void patternEncoder(PatternEncoderSyncPayload payload) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof PatternEncoderMenu menu && menu.containerId == payload.containerId()) {
            menu.applySync(payload);
        }
    }

    /** Ce que le reseau voisin de l'encodeur ouvert sait fabriquer : dans le menu, s'il a cet identifiant. Sinon le paquet est ignore. */
    public static void patternEncoderNetwork(PatternEncoderNetworkPayload payload) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof PatternEncoderMenu menu && menu.containerId == payload.containerId()) {
            menu.applyNetwork(payload);
        }
    }

    /** Le PikoCat sur l'epaule d'un joueur (ou son depart) : garde pour la couche qui le dessine. */
    public static void pikocatShoulder(PikoCatShoulderPayload payload) {
        ClientShoulderCats.put(payload);
    }

    /** La chaleur du joueur face a l'Etoile mourante : gardee pour sa jauge. */
    public static void starHeat(StarHeatPayload payload) {
        fr.piko.client.stellaria.StarHeatHud.set(payload);
    }

    /** Un coup d'attraction (la gravite de l'Etoile, l'attraction du Devoreur) : ajoute a la vitesse du joueur local (y intact). */
    public static void starPull(fr.piko.network.StarPullPayload payload) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.setDeltaMovement(fr.piko.network.StarPullPayload.apply(player.getDeltaMovement(), payload.dx(), payload.dz()));
        }
    }

    /** Les lignes du mainteneur ouvert : le menu du joueur, s'il a cet identifiant (l'ecran les lit dans le menu). Sinon le paquet est ignore. */
    public static void stockKeeper(StockKeeperSyncPayload payload) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof StockKeeperMenu menu && menu.containerId == payload.containerId()) {
            menu.applySync(payload);
        }
    }

    /**
     * Le menu d'acces aux motifs que le joueur a ouvert sous cet identifiant : quel que soit l'ecran qui le couvre, la liste et les cases
     * vont a la vue du menu. {@code null} : le paquet est ignore (menu referme, autre menu, ancien identifiant).
     */
    @Nullable
    private static PatternAccessMenu accessMenu(int containerId) {
        var player = Minecraft.getInstance().player;
        return player != null && player.containerMenu instanceof PatternAccessMenu menu && menu.containerId == containerId ? menu : null;
    }

    public static void patternAccessHolders(PatternAccessHoldersPayload payload) {
        PatternAccessMenu menu = accessMenu(payload.containerId());
        if (menu != null) {
            menu.view().apply(payload);
        }
    }

    public static void patternAccessSlots(PatternAccessSlotsPayload payload) {
        PatternAccessMenu menu = accessMenu(payload.containerId());
        if (menu != null) {
            menu.view().apply(payload);
        }
    }
}
