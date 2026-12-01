package fr.piko.storage;

import fr.piko.network.StockKeeperAmountPayload;
import fr.piko.network.StockKeeperSlotPayload;
import fr.piko.network.StockKeeperSyncPayload;
import fr.piko.network.StockKeeperSyncPayload.LineView;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoMenus;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Menu du mainteneur de stock : les 36 cases du joueur, rien d'autre. Les six lignes ne sont pas des cases du menu : leur case est une
 * consigne fantome (un clic en copie la cle depuis la main, sans rien prendre), et le client n'en voit le contenu et l'etat que par
 * {@link StockKeeperSyncPayload}, que {@link #broadcastChanges} envoie quand la revision du mainteneur a change. Le serveur lit le
 * mainteneur lui-meme ; le client lit la derniere synchronisation ({@link #lines}).
 */
public class StockKeeperMenu extends AbstractContainerMenu {
    /** Coin haut gauche des 36 cases du joueur (celui de la premiere case de l'inventaire), en pixels du panneau. */
    public static final int INVENTORY_X = 35, INVENTORY_Y = 152;
    /** La distance (en blocs) au-dela de laquelle le menu se ferme. */
    private static final double MAX_DISTANCE_SQR = 64.0;

    private final ContainerLevelAccess access;
    /** Le mainteneur, cote serveur seulement ; {@code null} cote client et si le bloc n'en est pas un. */
    @Nullable
    private final StockKeeperBlockEntity keeper;
    private final Player player;
    /** Derniere revision envoyee a ce joueur (-1 : rien encore, la premiere diffusion envoie tout). */
    private int sentRevision = -1;
    /** Cote client : ce que le serveur a envoye en dernier, six lignes. */
    private List<LineView> viewLines = emptyLines();

    public static StockKeeperMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new StockKeeperMenu(id, inventory, buf.readBlockPos());
    }

    public StockKeeperMenu(int id, Inventory inventory, BlockPos pos) {
        super(PikoMenus.STOCK_KEEPER.get(), id);
        this.player = inventory.player;
        this.access = ContainerLevelAccess.create(player.level(), pos);
        this.keeper = !player.level().isClientSide && player.level().getBlockEntity(pos) instanceof StockKeeperBlockEntity be ? be : null;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        }
    }

    /**
     * Le menu de mainteneur ouvert de ce joueur, s'il a cet identifiant et que le joueur peut s'en servir (ni spectateur, ni trop loin, bloc
     * toujours la) ; sinon {@code null}. C'est la garde commune des paquets du client : un autre menu ou un autre identifiant ne mene a rien.
     */
    @Nullable
    public static StockKeeperMenu openFor(ServerPlayer player, int containerId) {
        return player.containerMenu instanceof StockKeeperMenu menu && menu.containerId == containerId && !player.isSpectator()
                && menu.stillValid(player) ? menu : null;
    }

    private static List<LineView> emptyLines() {
        return Collections.nCopies(StockKeeperBlockEntity.LINES, LineView.EMPTY);
    }

    /**
     * Les six lignes : celles que le serveur a envoyees en dernier cote client, celles du mainteneur sur le serveur. Une liste neuve a
     * chaque appel du serveur ; l'ecran ne lit que celle du client.
     */
    public List<LineView> lines() {
        return keeper != null ? StockKeeperSyncPayload.of(containerId, keeper).lines() : viewLines;
    }

    /** Cote client : ce que le serveur vient d'envoyer. La liste est completee (ou coupee) a six lignes. */
    public void applySync(StockKeeperSyncPayload payload) {
        List<LineView> lines = new ArrayList<>(emptyLines());
        for (int i = 0; i < StockKeeperBlockEntity.LINES && i < payload.lines().size(); i++) {
            lines.set(i, payload.lines().get(i));
        }
        viewLines = List.copyOf(lines);
    }

    /** Envoie les lignes au joueur quand la revision du mainteneur a change depuis le dernier envoi : jamais un paquet par tick. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (keeper != null && player instanceof ServerPlayer serverPlayer && keeper.revision() != sentRevision) {
            sentRevision = keeper.revision();
            send(serverPlayer, StockKeeperSyncPayload.of(containerId, keeper));
        }
    }

    /** L'envoi lui-meme ; un GameTest le remplace pour compter les envois (un joueur factice n'a pas de connexion qu'on puisse lire). */
    protected void send(ServerPlayer player, StockKeeperSyncPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    /**
     * Un clic sur la case fantome d'une ligne. L'objet en main est lu sur le menu et n'est jamais modifie : la case n'est qu'une consigne,
     * rien n'est pris au joueur. Une ligne hors de [0, 6) ou une action inconnue est ignoree.
     * <ul>
     * <li>main vide : la ligne est videe ;</li>
     * <li>{@link StockKeeperSlotPayload#RIGHT} avec un conteneur plein de liquide : ce liquide ;</li>
     * <li>sinon l'objet en main, a 1 exemplaire (un seau plein est un objet).</li>
     * </ul>
     * Une cle deja sur une autre ligne est refusee par le mainteneur ({@link StockKeeperBlockEntity#setKey}).
     */
    public void slotClick(int line, int action) {
        if (keeper == null || !validLine(line) || (action != StockKeeperSlotPayload.LEFT && action != StockKeeperSlotPayload.RIGHT)) {
            return;
        }
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            keeper.setKey(line, null);
            return;
        }
        if (action == StockKeeperSlotPayload.RIGHT) {
            Optional<FluidStack> fluid = FluidUtil.getFluidContained(carried);
            if (fluid.isPresent()) {
                keeper.setKey(line, CraftKey.of(fluid.get()));
                return;
            }
        }
        keeper.setKey(line, CraftKey.of(carried.copyWithCount(1)));
    }

    /**
     * Change la quantite visee ({@link StockKeeperAmountPayload#FIELD_TARGET}) ou le lot ({@link StockKeeperAmountPayload#FIELD_BATCH}) d'une
     * ligne, ramenee dans [1, 1 000 000] par le mainteneur. Une ligne hors de [0, 6), un champ inconnu ou une ligne vide sont ignores : la
     * saisie ne cree rien, elle regle ce qui est deja la.
     */
    public void setAmount(int line, int field, long amount) {
        if (keeper == null || !validLine(line) || (field != StockKeeperAmountPayload.FIELD_TARGET && field != StockKeeperAmountPayload.FIELD_BATCH)) {
            return;
        }
        keeper.setAmount(line, field == StockKeeperAmountPayload.FIELD_BATCH, amount);
    }

    private static boolean validLine(int line) {
        return line >= 0 && line < StockKeeperBlockEntity.LINES;
    }

    /** Il n'y a pas d'autre case que celles du joueur : Maj + clic ne deplace rien. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    /** Le bloc est toujours la, a 8 blocs au plus, et c'est toujours le mainteneur que ce menu a ouvert (un autre, pose a sa place, est un autre menu). */
    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, blockPos) -> level.getBlockState(blockPos).is(PikoBlocks.STOCK_KEEPER.get())
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= MAX_DISTANCE_SQR
                && (level.isClientSide || (keeper != null && level.getBlockEntity(blockPos) == keeper)), true);
    }
}
