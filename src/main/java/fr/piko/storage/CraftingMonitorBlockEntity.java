package fr.piko.storage;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.storage.craft.CraftKey;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Entite de l'ecran de fabrication : ce que le coeur de sa grappe fabrique (la cible de la tache) et ce qu'il en reste a recevoir, tels
 * que le rendu les dessine sur la vitre. Le coeur les ecrit ({@link #setDisplay}), le client les lit : ce sont des donnees de
 * synchronisation, jamais une verite. Un ecran qui ne se relit pas (cle absente, illisible) est vide.
 * <p>
 * Ce que l'ecran montre est a bail : tant que le coeur a une tache, il le rafraichit a chaque passage ({@link #setDisplay} note l'heure,
 * meme quand la valeur ne change pas, et alors rien n'est envoye au client). Un ecran qui montre quelque chose et que personne n'a
 * rafraichi depuis plus de {@value #LEASE_TICKS} ticks se vide tout seul, et le client en est prevenu. Cela couvre tout ce que le coeur
 * ne peut pas faire : un ecran sorti de la grappe pendant la tache, un chunk recharge avec l'affichage d'avant, un ecran repris par un
 * autre coeur, un coeur casse ou decharge. Au chargement le bail commence a l'heure du chargement : un coeur qui travaille a le temps de
 * le rafraichir, un affichage perime expire.
 */
public class CraftingMonitorBlockEntity extends PikoBlockEntity {
    /** Le bail de l'affichage : 4 passages du coeur. Un coeur qui travaille rafraichit l'ecran a chaque passage. */
    public static final int LEASE_TICKS = 4 * CpuLogic.DISPATCH_TICKS;
    private static final String DISPLAY = "display";
    private static final String AMOUNT = "amount";

    @Nullable
    private CraftKey displayKey;
    private long displayAmount;
    // l'heure du monde du dernier rafraichissement (ou du chargement) : transitoire, jamais sauvegardee
    private long lastRefresh;
    // pour les tests : combien de mises a jour sont parties vers le client depuis le chargement (jamais ecrit dans le NBT)
    private int updatesSent;

    public CraftingMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.CRAFTING_MONITOR.get(), pos, state);
    }

    // l'etat qu'on lui a donne date d'avant la mise a jour de FORMED par la pose du bloc
    @Override
    public void onLoad() {
        super.onLoad();
        CraftingClusters.alignState(this);
        if (level != null && !level.isClientSide) {
            lastRefresh = level.getGameTime();
        }
    }

    // un affichage que personne ne rafraichit se vide : le test pas cher d'abord (un ecran vide ne coute presque rien)
    @Override
    public void serverTick() {
        if (displayKey != null && level.getGameTime() - lastRefresh > LEASE_TICKS) {
            setDisplay(null, 0);
        }
    }

    /** Ce que la tache fabrique, ou {@code null} : le coeur est libre, ou la grappe ne travaille pas. */
    @Nullable
    public CraftKey displayKey() {
        return displayKey;
    }

    /** Ce qu'il reste a recevoir de la cible (en unites ; en mB pour un liquide) : 0 quand l'ecran est vide. */
    public long displayAmount() {
        return displayAmount;
    }

    /**
     * Change ce que l'ecran montre, et le rafraichit : le bail repart a l'heure du monde, meme si rien ne change. Sans effet sur le
     * client si rien ne change : il n'est prevenu que d'une valeur nouvelle, et le coeur peut l'appeler a chaque passage.
     */
    public void setDisplay(@Nullable CraftKey key, long amount) {
        Level level = getLevel();
        if (level != null) {
            lastRefresh = level.getGameTime();
        }
        long next = key == null ? 0 : Math.max(0, amount);
        if (Objects.equals(displayKey, key) && displayAmount == next) {
            return;
        }
        displayKey = key;
        displayAmount = next;
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            updatesSent++;
        }
    }

    /** Les mises a jour parties vers le client depuis le chargement : pour les tests, qui verifient qu'il n'en part pas sans changement. */
    public int updatesSent() {
        return updatesSent;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (displayKey != null) {
            CraftKey.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), displayKey).result().ifPresent(key -> tag.put(DISPLAY, key));
        }
        // toujours ecrite, meme a 0 : le client ignore un paquet dont le tag est vide (onDataPacket), et il ne saurait jamais que l'ecran
        // s'est vide, la tache finie resterait dessinee sur la vitre
        tag.putLong(AMOUNT, displayAmount);
    }

    // une cle absente ou illisible, ou une quantite absente : l'ecran est vide ou a 0, sans exception ni journal (c'est une donnee de
    // synchronisation, le coeur la reecrit au passage suivant)
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Tag saved = tag.get(DISPLAY);
        displayKey = saved == null ? null : CraftKey.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved).result().orElse(null);
        displayAmount = displayKey == null ? 0 : Math.max(0, tag.getLong(AMOUNT));
    }
}
