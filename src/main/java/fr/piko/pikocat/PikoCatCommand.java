package fr.piko.pikocat;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /pikocat oublier <joueurs>} (admin) : libere la fiche d'un PikoCat introuvable, pour que son maitre en refasse un. Un
 * chat en poche ou sur l'epaule n'est pas perdu : sa fiche est gardee.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoCatCommand {
    private PikoCatCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("pikocat").requires(source -> source.hasPermission(2))
                .then(Commands.literal("oublier").then(Commands.argument("joueurs", GameProfileArgument.gameProfile())
                        .executes(context -> forget(context.getSource(), GameProfileArgument.getGameProfiles(context, "joueurs"))))));
    }

    /** Oublie la fiche (et le rappel en cours) de chaque joueur dont le chat est dans le monde ; renvoie le nombre de fiches liberees. */
    public static int forget(CommandSourceStack source, Collection<GameProfile> players) {
        PikoCatRegistry registry = PikoCatRegistry.get(source.getServer());
        int count = 0;
        for (GameProfile profile : players) {
            PikoCatRecord record = registry.get(profile.getId()).orElse(null);
            if (record == null) {
                source.sendFailure(Component.translatable("command.piko.pikocat.none", profile.getName()));
            } else if (record.state() != PikoCatState.WORLD) {
                source.sendFailure(Component.translatable("command.piko.pikocat.stored", profile.getName()));
            } else {
                registry.forget(profile.getId());
                PikoCatRecall.forget(profile.getId());
                source.sendSuccess(() -> Component.translatable("command.piko.pikocat.forgotten", profile.getName()), true);
                count++;
            }
        }
        return count;
    }
}
