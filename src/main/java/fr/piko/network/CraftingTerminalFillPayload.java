package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.craft.CraftRateLimiter;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : le « + » de JEI vers la grille du terminal de fabrication. {@code cases} donne, case par case, les alternatives que le
 * client a retenues (au plus {@link #MAX_CASES} cases de {@link #MAX_ALTERNATIVES} alternatives : bornees au decodage, un paquet qui en
 * annonce davantage est refuse avant d'etre lu) ; {@code sets} le nombre de jeux voulus (1, ou 64 avec Maj), ramene a [1, {@link #MAX_SETS}].
 * Le serveur ne croit le client sur rien d'autre que ce choix : il cherche lui-meme les objets dans la grille, le reseau et l'inventaire.
 */
public record CraftingTerminalFillPayload(int containerId, List<List<ItemStack>> cases, int sets) implements CustomPacketPayload {
    public static final int MAX_CASES = 9;
    public static final int MAX_ALTERNATIVES = 32;
    public static final int MAX_SETS = 64;
    public static final Type<CraftingTerminalFillPayload> TYPE = new Type<>(Piko.id("crafting_terminal_fill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftingTerminalFillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftingTerminalFillPayload::containerId,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ALTERNATIVES)).apply(ByteBufCodecs.list(MAX_CASES)), CraftingTerminalFillPayload::cases,
            ByteBufCodecs.VAR_INT, CraftingTerminalFillPayload::sets,
            CraftingTerminalFillPayload::new);

    public CraftingTerminalFillPayload {
        cases = cases.stream().map(List::copyOf).toList();
        sets = Mth.clamp(sets, 1, MAX_SETS);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftingTerminalFillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Les gardes, puis le remplissage. Un paquet est ignore, sans rien changer, si le menu ouvert du joueur n'a pas cet identifiant, n'est pas
     * un terminal de fabrication (sous-classes comprises), n'est plus valide, si le joueur est spectateur, ou s'il a deja rempli une grille
     * dans ce tick ({@link CraftRateLimiter#tryFill}) : la cadence passe en dernier, un paquet refuse avant ne l'use pas.
     */
    public static void apply(ServerPlayer player, CraftingTerminalFillPayload payload) {
        if (player.containerMenu.containerId != payload.containerId() || !(player.containerMenu instanceof CraftingTerminalMenu menu)
                || !menu.stillValid(player) || player.isSpectator() || !CraftRateLimiter.tryFill(player.getUUID(), player.level().getGameTime())) {
            return;
        }
        menu.fill(player, payload.cases(), payload.sets());
    }
}
