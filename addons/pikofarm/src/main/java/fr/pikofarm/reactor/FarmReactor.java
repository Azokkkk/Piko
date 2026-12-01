package fr.pikofarm.reactor;

import fr.piko.api.PikoRegistries;
import fr.piko.api.reactor.ReactorButtonEvent;
import fr.piko.api.reactor.ReactorFuel;
import fr.piko.api.reactor.ReactorModifier;
import fr.piko.api.reactor.ReactorTickEvent;
import fr.piko.api.reactor.ReactorView;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmAttachments;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Le Pikoium dans le Reacteur Stellaire de Piko : la cellule de Pikoium, combustible x4, et l'instabilite qu'elle apporte.
 * A chaque tick d'un reacteur qui brule une cellule de Pikoium, la stabilite (sur la BE du controleur) va d'un point par seconde vers sa
 * cible et la production suit la puissance choisie. Sous 30 : un avertissement aux joueurs proches ; sous 10 : l'arret d'urgence, qui perd
 * la cellule et met le reacteur en pause 5 minutes. Une cellule seulement chargee (pause, reserve pleine, autre cellule qui brule) ne
 * change rien : l'ecran recoit les deux valeurs, pour regler la puissance avant le depart. Rien ne casse ni ne blesse :
 * un serveur est multijoueur. Les autres reacteurs ne sont pas touches. Les stabilisateurs de la coque relevent la cible.
 */
@EventBusSubscriber(modid = PikoFarm.MOD_ID)
public final class FarmReactor {
    public static final DeferredRegister<ReactorFuel> FUELS = DeferredRegister.create(PikoRegistries.REACTOR_FUEL_KEY, PikoFarm.MOD_ID);
    /** La cellule de Pikoium : production x4, vapeur et duree d'une cellule de fusion. */
    public static final DeferredHolder<ReactorFuel, ReactorFuel> PIKOIUM_CELL = FUELS.register("pikoium_cell",
            () -> new ReactorFuel(FarmItems.PIKOIUM_CELL, 4, 1, 1));
    public static final DeferredRegister<ReactorModifier> MODIFIERS = DeferredRegister.create(PikoRegistries.REACTOR_MODIFIER_KEY, PikoFarm.MOD_ID);
    /** Le stabilisateur : +4 a la cible. */
    public static final DeferredHolder<ReactorModifier, ReactorModifier> STABILIZER = MODIFIERS.register("reactor_stabilizer",
            () -> new ReactorModifier(FarmBlocks.REACTOR_STABILIZER));
    /** Le stabilisateur refroidi : +8 tant qu'il a du liquide de refroidissement. */
    public static final DeferredHolder<ReactorModifier, ReactorModifier> COOLED_STABILIZER = MODIFIERS.register("cooled_reactor_stabilizer",
            () -> new ReactorModifier(FarmBlocks.COOLED_REACTOR_STABILIZER));
    /** Les boutons - et + du panneau d'instabilite : la puissance change de 25. */
    public static final int POWER_DOWN = ReactorButtonEvent.FIRST_ADDON_ID, POWER_UP = ReactorButtonEvent.FIRST_ADDON_ID + 1;
    /** Les joueurs avertis : a 32 blocs du controleur, au plus une fois par 30 secondes. */
    public static final int WARNING_RANGE = 32;
    public static final int WARNING_TICKS = 600;
    /** L'arret d'urgence : 6 000 ticks (5 minutes) de pause. */
    public static final int STOP_TICKS = 6000;

    private FarmReactor() {}

    /** Un tick de reacteur forme ; une erreur de l'addon ne remonte jamais jusqu'au reacteur de Piko. */
    @SubscribeEvent
    public static void onTick(ReactorTickEvent event) {
        try {
            tick(event);
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.debug("PikoFarm : tick du reacteur ignore", e);
        }
    }

    /** Les boutons - et + du panneau ; une erreur de l'addon ne remonte jamais jusqu'a l'ecran de Piko. */
    @SubscribeEvent
    public static void onButton(ReactorButtonEvent event) {
        try {
            button(event);
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.debug("PikoFarm : bouton du reacteur ignore", e);
        }
    }

    private static void button(ReactorButtonEvent event) {
        int step = event.id() == POWER_DOWN ? -25 : event.id() == POWER_UP ? 25 : 0;
        if (step == 0) {
            return;
        }
        event.setHandled();
        ReactorView view = event.view();
        BlockEntity controller = view.level().getBlockEntity(view.pos());
        if (controller == null) {
            return;
        }
        // l'etat borne la puissance entre 25 et 100, par crans de 25
        ReactorState state = controller.getData(FarmAttachments.REACTOR_STATE);
        ReactorState next = state.withPower(state.power() + step);
        if (!next.equals(state)) {
            controller.setData(FarmAttachments.REACTOR_STATE, next);
            controller.setChanged();
        }
    }

    /** Vrai si le reacteur brule ou a charge une cellule de Pikoium. */
    public static boolean pikoium(ReactorView view) {
        Holder<ReactorFuel> burning = view.burningFuel();
        return burning != null && burning.is(PIKOIUM_CELL.getKey()) || view.loadedFuel().is(FarmItems.PIKOIUM_CELL.get());
    }

    private static void tick(ReactorTickEvent event) {
        ReactorView view = event.view();
        if (!pikoium(view)) {
            return;
        }
        Level level = view.level();
        BlockEntity controller = level.getBlockEntity(view.pos());
        if (controller == null) {
            return;
        }
        ReactorState state = controller.getData(FarmAttachments.REACTOR_STATE);
        // chargee seulement, la cellule ne fait bouger ni la stabilite, ni la production, ni les alertes : l'ecran seulement
        ReactorState next = burning(view) ? burn(event, view, state) : state;
        event.setScreenValue(FarmGuiValues.REACTOR_STABILITY, (int) Math.round(next.stability() * 10));
        event.setScreenValue(FarmGuiValues.REACTOR_POWER, next.power());
        if (!next.equals(state)) {
            controller.setData(FarmAttachments.REACTOR_STATE, next);
            controller.setChanged();
        }
    }

    /** Un tick ou la cellule de Pikoium brule : la stabilite, la puissance, le liquide des refroidis et les alertes ; l'etat d'apres. */
    private static ReactorState burn(ReactorTickEvent event, ReactorView view, ReactorState state) {
        Level level = view.level();
        long now = level.getGameTime();
        ReactorState next = state;
        if (now % ReactorStability.STEP_TICKS == 0) {
            double target = ReactorStability.target(view.side(), state.power(), stabilizers(view), cooledStabilizers(view));
            next = next.withStability(ReactorStability.step(state.stability(), target));
            // la seconde comptee, les refroidis paient leur liquide (10 mB chacun) et les joueurs proches ont le progres
            cooled(view).forEach(stabilizer -> stabilizer.drain(now));
            FarmAdvancements.awardNear(level, view.pos(), FarmAdvancements.PIKOIUM_REACTOR, null);
        }
        event.setProduction(event.production() * next.power() / 100);
        // pendant l'arret d'urgence, ni nouvel arret ni avertissement ; rien ne brule pendant la pause, la stabilite y reste a 50
        boolean stopped = now < next.stoppedUntil();
        if (!stopped && next.stability() < ReactorStability.EMERGENCY) {
            event.loseCell();
            event.pause(STOP_TICKS);
            next = next.withStability(ReactorStability.AFTER_STOP).withStoppedUntil(now + STOP_TICKS);
            emergency(level, view.pos());
        } else if (!stopped && next.stability() < ReactorStability.WARNING
                && (next.warnedAt() < 0 || now - next.warnedAt() >= WARNING_TICKS)) {
            next = next.withWarnedAt(now);
            warn(level, view.pos(), next.stability());
        }
        return next;
    }

    /** Vrai si une cellule de Pikoium brule (chargee seulement, elle ne change rien). */
    private static boolean burning(ReactorView view) {
        Holder<ReactorFuel> burning = view.burningFuel();
        return burning != null && burning.is(PIKOIUM_CELL.getKey());
    }

    /** Les stabilisateurs de la coque : +4 chacun. */
    public static int stabilizers(ReactorView view) {
        return view.modifierCount(STABILIZER.getKey());
    }

    /** Les stabilisateurs refroidis qui ont encore du liquide de refroidissement : +8 chacun ; a sec, ils ne comptent pas. */
    public static int cooledStabilizers(ReactorView view) {
        return (int) cooled(view).stream().filter(CooledStabilizerBlockEntity::cooled).count();
    }

    /** Les reservoirs des stabilisateurs refroidis de la coque. */
    private static List<CooledStabilizerBlockEntity> cooled(ReactorView view) {
        List<CooledStabilizerBlockEntity> found = new ArrayList<>();
        for (BlockPos pos : view.modifierPositions(COOLED_STABILIZER.getKey())) {
            if (view.level().getBlockEntity(pos) instanceof CooledStabilizerBlockEntity stabilizer) {
                found.add(stabilizer);
            }
        }
        return found;
    }

    /** Sous 30 : le texte aux joueurs proches et une note grave. */
    private static void warn(Level level, BlockPos pos, double stability) {
        tell(level, pos, Component.translatable("message.pikofarm.reactor.warning", (int) Math.floor(stability)).withStyle(ChatFormatting.GOLD));
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0f, 0.5f);
    }

    /** Sous 10 : des flammes d'ame autour du controleur, le son d'une balise qui s'eteint, et le texte. Aucun degat, aucun bloc touche. */
    private static void emergency(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 1.0, 1.0, 1.0, 0.02);
        }
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0f, 1.0f);
        tell(level, pos, Component.translatable("message.pikofarm.reactor.emergency").withStyle(ChatFormatting.RED));
    }

    private static void tell(Level level, BlockPos pos, Component text) {
        Vec3 center = Vec3.atCenterOf(pos);
        for (Player player : level.players()) {
            if (player.distanceToSqr(center) <= WARNING_RANGE * WARNING_RANGE) {
                player.sendSystemMessage(text);
            }
        }
    }
}
