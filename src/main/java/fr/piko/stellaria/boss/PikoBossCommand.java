package fr.piko.stellaria.boss;

import fr.piko.Piko;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.CrownPiece;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.DialPiece;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.WellPiece;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /piko boss arena crown|dial|well} (admin, niveau 2) : pose la Couronne celeste, le Cadran ou le Puits de facon que son socle (l'autel, pour le Puits) soit sous les pieds de qui tape la
 * commande. Seulement dans Stellaria.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoBossCommand {
    private PikoBossCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("piko").requires(source -> source.hasPermission(2))
                .then(Commands.literal("boss").then(Commands.literal("arena")
                        .then(Commands.literal("crown").executes(context -> crown(context.getSource())))
                        .then(Commands.literal("dial").executes(context -> dial(context.getSource())))
                        .then(Commands.literal("well").executes(context -> well(context.getSource()))))));
    }

    private static int crown(CommandSourceStack source) {
        if (!placeCrown(source.getLevel(), BlockPos.containing(source.getPosition()), Stellaria.is(source.getLevel()))) {
            source.sendFailure(Component.translatable("command.piko.boss.not_stellaria"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.piko.boss.placed"), true);
        return 1;
    }

    private static int dial(CommandSourceStack source) {
        if (!placeDial(source.getLevel(), BlockPos.containing(source.getPosition()), Stellaria.is(source.getLevel()))) {
            source.sendFailure(Component.translatable("command.piko.boss.not_stellaria"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.piko.boss.placed"), true);
        return 1;
    }

    private static int well(CommandSourceStack source) {
        if (!placeWell(source.getLevel(), BlockPos.containing(source.getPosition()), Stellaria.is(source.getLevel()))) {
            source.sendFailure(Component.translatable("command.piko.boss.not_stellaria"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.piko.boss.placed"), true);
        return 1;
    }

    /**
     * Pose la Couronne dont le socle est sous {@code feet}, et dit si c'est fait : rien ne se pose hors de Stellaria
     * ({@code inStellaria}, que le jeu lit dans le niveau et que les tests donnent a la main).
     */
    public static boolean placeCrown(ServerLevel level, BlockPos feet, boolean inStellaria) {
        if (!inStellaria) {
            return false;
        }
        BlockPos center = CrownLayout.centerFromSocle(feet.below());
        CrownLayout.place(level, center, CrownPiece.box(center), RandomSource.create(feet.asLong()));
        return true;
    }

    /** Pose le Cadran dont le socle est sous {@code feet}, et dit si c'est fait : rien ne se pose hors de Stellaria, comme pour la Couronne. */
    public static boolean placeDial(ServerLevel level, BlockPos feet, boolean inStellaria) {
        if (!inStellaria) {
            return false;
        }
        BlockPos center = DialLayout.centerFromSocle(feet.below());
        DialLayout.place(level, center, DialPiece.box(center), RandomSource.create(feet.asLong()));
        return true;
    }

    /** Pose le Puits dont l'autel est sous {@code feet}, et dit si c'est fait : rien ne se pose hors de Stellaria, comme pour la Couronne. */
    public static boolean placeWell(ServerLevel level, BlockPos feet, boolean inStellaria) {
        if (!inStellaria) {
            return false;
        }
        BlockPos center = WellLayout.centerFromAltar(feet.below());
        WellLayout.place(level, center, WellPiece.box(center), RandomSource.create(feet.asLong()));
        return true;
    }
}
