package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.craft.CraftingMemory;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : le transfert d'une recette de JEI. {@code processing} choisit l'onglet : l'etabli lit {@code grid} (9 cases au
 * plus, chacune avec ses alternatives ; une case vide est une liste vide), le traitement lit {@code inputs} ({@link #MAX_INPUT_CASES} cases au
 * plus, chacune avec ses alternatives, que le client a deja regroupees) et {@code outputs} (3 au plus, la premiere est la principale ; une
 * sortie n'a pas de choix). Chaque case a au plus {@link #MAX_ALTERNATIVES} alternatives. Les listes sont bornees au decodage : un paquet qui
 * en annonce davantage est refuse avant d'etre lu.
 * <p>
 * Desormais, c'est le serveur qui choisit l'alternative de chaque case, comme pour le terminal de fabrication : ce que le reseau voisin
 * de l'encodeur sait fabriquer, puis ce qu'il a en stock, puis ce que le joueur a, puis la premiere ({@link PatternEncoderMenu#preference}).
 * Le serveur ne croit le client sur rien d'autre que la liste des alternatives, et il ramene son choix aux bornes du motif.
 */
public record PatternEncoderFillPayload(int containerId, boolean processing, List<List<ItemStack>> grid,
                                        List<List<CraftingMemory.Contents.Entry>> inputs,
                                        List<CraftingMemory.Contents.Entry> outputs) implements CustomPacketPayload {
    public static final int GRID_CASES = 9;
    /** Les cases d'entree du traitement, une fois regroupees : trois fois les 9 entrees d'un motif, de quoi garder les choix du serveur. */
    public static final int MAX_INPUT_CASES = 3 * ProcessingPattern.MAX_INPUTS;
    /** Les alternatives d'une case, comme pour le terminal de fabrication ({@link CraftingTerminalFillPayload#MAX_ALTERNATIVES}). */
    public static final int MAX_ALTERNATIVES = CraftingTerminalFillPayload.MAX_ALTERNATIVES;
    public static final Type<PatternEncoderFillPayload> TYPE = new Type<>(Piko.id("pattern_encoder_fill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternEncoderFillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternEncoderFillPayload::containerId,
            ByteBufCodecs.BOOL, PatternEncoderFillPayload::processing,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ALTERNATIVES)).apply(ByteBufCodecs.list(GRID_CASES)), PatternEncoderFillPayload::grid,
            CraftingMemory.Contents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ALTERNATIVES)).apply(ByteBufCodecs.list(MAX_INPUT_CASES)),
            PatternEncoderFillPayload::inputs,
            CraftingMemory.Contents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list(ProcessingPattern.MAX_OUTPUTS)), PatternEncoderFillPayload::outputs,
            PatternEncoderFillPayload::new);

    public PatternEncoderFillPayload {
        grid = grid.stream().map(List::copyOf).toList();
        inputs = inputs.stream().map(List::copyOf).toList();
        outputs = List.copyOf(outputs);
    }

    /**
     * Un remplissage deja choisi : chaque case de l'etabli ou chaque entree n'a qu'une alternative (celle donnee). C'est la forme d'avant,
     * gardee pour les tests et les outils : le serveur la pose telle quelle, sauf une pile vide ou refusee.
     */
    public static PatternEncoderFillPayload chosen(int containerId, boolean processing, List<ItemStack> grid, List<CraftingMemory.Contents.Entry> inputs,
                                                   List<CraftingMemory.Contents.Entry> outputs) {
        return new PatternEncoderFillPayload(containerId, processing, grid.stream().map(stack -> stack.isEmpty() ? List.<ItemStack>of() : List.of(stack)).toList(),
                inputs.stream().map(List::of).toList(), outputs);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternEncoderFillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Les gardes, puis le remplissage. Un paquet est ignore, sans rien changer, si le menu ouvert du joueur n'est pas un encodeur, n'a
     * pas cet identifiant, ou si le joueur est spectateur ou trop loin ({@link PatternEncoderMenu#openFor}). Sinon le serveur choisit
     * l'alternative de chaque case ({@link PatternEncoderMenu#preference}), l'encodeur passe dans l'onglet voulu et ses cases fantomes sont
     * remplacees : une case de l'etabli vaut 1 objet, une ressource du traitement est ramenee dans [1, maximum de sa cle] et une cle vide est
     * retiree. Rien d'autre n'est touche : ni l'objet porte, ni l'inventaire, ni les motifs, ni l'autre onglet.
     */
    public static void apply(ServerPlayer player, PatternEncoderFillPayload payload) {
        PatternEncoderMenu menu = PatternEncoderMenu.openFor(player, payload.containerId());
        if (menu == null) {
            return;
        }
        if (payload.processing()) {
            menu.fillProcessingChoices(payload.inputs(), payload.outputs());
        } else {
            menu.fillCraftingChoices(payload.grid());
        }
    }
}
