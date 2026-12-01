package fr.piko.storage;

import fr.piko.Piko;
import fr.piko.PikoConfig;
import fr.piko.compat.curios.CuriosSlots;
import fr.piko.registry.PikoAttachments;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Ce que le chargeur sans fil sait des joueurs : ou les trouver, s'ils sont lies et a portee, et ce qu'ils portent, dans l'ordre de charge.
 * <p>
 * Les emplacements de Curios sont lus par sa capacite d'entite {@code curios:item_handler}, retrouvee par son nom ({@link CuriosSlots}) : sans
 * Curios, elle n'a aucun fournisseur et rend null, et Piko n'a pas besoin de lui pour compiler.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class WirelessCharging {
    /** Joueurs factices des GameTests, que la liste des joueurs du serveur ne connait pas. Vide en jeu. */
    public static final Map<UUID, ServerPlayer> TEST_PLAYERS = new ConcurrentHashMap<>();

    private WirelessCharging() {}

    /**
     * Accroupi, main vide, sur un chargeur sans fil : le jeu ne laisse pas repondre un bloc des que l'une des deux mains tient quelque chose,
     * et une torche dans la seconde main suffirait a perdre le geste de liaison (la torche serait posee a la place). Le geste ne regarde que
     * la main principale : le chargeur repond.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() == InteractionHand.MAIN_HAND && player.isSecondaryUseActive() && player.getMainHandItem().isEmpty()
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof WirelessChargerBlock) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    /** Le joueur {@code id} s'il est en ligne, sinon null. */
    @Nullable
    public static ServerPlayer online(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player != null ? player : TEST_PLAYERS.get(id);
    }

    /** Le chargeur auquel le joueur est lie, ou null. */
    @Nullable
    public static GlobalPos link(Player player) {
        return player.hasData(PikoAttachments.WIRELESS_CHARGER) ? player.getData(PikoAttachments.WIRELESS_CHARGER) : null;
    }

    public static boolean linkedTo(Player player, GlobalPos charger) {
        return charger.equals(link(player));
    }

    /** Portee 0 : partout, toutes dimensions ; sinon un rayon en blocs autour du chargeur, dans sa dimension. */
    public static boolean inRange(GlobalPos charger, Player player, int range) {
        if (range <= 0) {
            return true;
        }
        return charger.dimension() == player.level().dimension()
                && player.distanceToSqr(Vec3.atCenterOf(charger.pos())) <= (double) range * range;
    }

    /**
     * Ce que porte le joueur, dans l'ordre de charge : armure (du casque aux bottes), main, seconde main, Curios, barre d'action, reste de
     * l'inventaire. Chaque pile une seule fois (l'objet tenu est aussi dans la barre d'action), sans la liste noire. Seulement les piles
     * d'un seul objet : l'energie d'une pile vaut pour chacun de ses objets, et la partager la doublerait.
     */
    public static List<ItemStack> targets(Player player) {
        Set<ItemStack> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<String> blacklist = Set.copyOf(PikoConfig.WIRELESS_CHARGER_BLACKLIST.get());
        List<ItemStack> targets = new ArrayList<>();
        Inventory inventory = player.getInventory();
        List<ItemStack> ordered = new ArrayList<>(inventory.armor.reversed());
        ordered.add(inventory.getSelected());
        ordered.addAll(inventory.offhand);
        ordered.addAll(CuriosSlots.stacks(player));
        ordered.addAll(inventory.items);
        for (ItemStack stack : ordered) {
            if (stack.getCount() == 1 && seen.add(stack) && !blacklist.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) {
                targets.add(stack);
            }
        }
        return targets;
    }
}
