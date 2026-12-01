package fr.piko.storage;

import fr.piko.network.OpenCraftPlanPayload;
import fr.piko.registry.PikoDataComponents;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftRateLimiter;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Le clic molette (« Choisir le bloc ») avec un terminal sans fil sur soi, cote serveur (#21). Le client l'envoie en survie, quand l'objet
 * du bloc vise n'est pas deja dans l'inventaire et qu'il voit un terminal sans fil relie ({@code WirelessPickBlock}) ; sinon la touche garde
 * son comportement vanilla.
 * <ul>
 *   <li>L'objet est dans le stock : une pile (au plus sa taille de pile) sort du reseau et arrive dans la main, sans jamais ecraser un
 *   objet ({@link #placement}). Inventaire plein : rien ne sort. Le terminal paie une seconde d'ouverture.</li>
 *   <li>Il n'y est pas, mais un motif le fabrique : le terminal s'ouvre (celui de fabrication s'il a ete trouve en premier), puis le client
 *   ouvre l'ecran de quantite du plan ({@link OpenCraftPlanPayload}).</li>
 *   <li>Ni l'un ni l'autre : rien, sans message, comme le vanilla quand l'objet n'est pas dans l'inventaire.</li>
 * </ul>
 * Le terminal retenu est le premier, dans l'ordre de {@link WirelessTerminals#searchOrder}, qui atteint son reseau (relie, a portee,
 * charge). Le modele recu n'est pas verifie contre le bloc vise : le joueur pourrait de toute facon prendre cet objet par le terminal.
 */
public final class WirelessPick {
    /** Ce que le terminal paie pour une prise : une seconde d'ouverture, de ce que coute ce qui le relie ({@link WirelessReach.Reach#cost}). */
    public static final int COST_TICKS = 20;

    private WirelessPick() {}

    /** L'issue d'un clic molette, pour les tests et le journal. */
    public enum Result {
        /** Ignore sans rien dire : spectateur, creatif, menu ouvert, modele vide, ou demande trop rapprochee. */
        IGNORED,
        /** Aucun terminal sans fil sur le joueur. */
        NO_TERMINAL,
        /** Des terminaux, mais aucun n'atteint son reseau (non relie, hors de portee, decharge, autre dimension). */
        NO_REACH,
        /** Le reseau est hors ligne. */
        OFFLINE,
        /** Une pile est sortie du reseau et arrivee dans la main. */
        TAKEN,
        /** En stock, mais l'inventaire est plein : rien n'est sorti. */
        FULL,
        /** Absent du stock mais fabricable : le terminal s'est ouvert, l'ecran de quantite est demande au client. */
        PLAN,
        /** Ni en stock ni fabricable : rien n'est fait ni dit. */
        MISSING
    }

    /**
     * Ou ranger la pile prise : elle va dans la case {@code selected} de la barre, qui devient la case choisie ; si {@code moveTo} vaut 0 ou
     * plus, l'objet qui occupait cette case part d'abord dans la case {@code moveTo} (vide) des trois rangees.
     */
    public record Placement(int selected, int moveTo) {}

    /**
     * Le choix de la case, comme le choix de bloc du vanilla mais sans rien ecraser : la case choisie si elle est vide ; sinon la premiere
     * case vide de la barre en partant de la case choisie (l'ordre de {@link Inventory#getSuitableHotbarSlot}) ; sinon l'objet tenu part
     * dans la premiere case vide des trois rangees et la pile prend sa place. {@code null} si les 36 cases sont pleines. {@code empty} dit
     * si une case de 0 a 35 est vide.
     */
    @Nullable
    public static Placement placement(int selected, IntPredicate empty) {
        int current = Inventory.isHotbarSlot(selected) ? selected : 0;
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            int slot = (current + i) % Inventory.getSelectionSize();
            if (empty.test(slot)) {
                return new Placement(slot, -1);
            }
        }
        for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
            if (empty.test(slot)) {
                return new Placement(current, slot);
            }
        }
        return null;
    }

    /** Le clic molette recu du client : toutes les gardes, puis la prise ou l'ouverture du plan. */
    public static Result apply(ServerPlayer player, ItemStack picked) {
        if (player.isSpectator() || player.getAbilities().instabuild || player.containerMenu != player.inventoryMenu || picked.isEmpty()
                || !CraftRateLimiter.tryPick(player.getUUID(), player.level().getGameTime())) {
            return Result.IGNORED;
        }
        ItemStack template = picked.copyWithCount(1);
        WirelessTerminals.Found found = WirelessTerminals.find(player, stack -> WirelessTerminalItem.problem(stack, player) == null);
        if (found == null) {
            return refuse(player);
        }
        GlobalPos link = WirelessTerminalItem.link(found.stack());
        StorageNetwork network = link == null ? null
                : StorageNetworkManager.find(WirelessReach.networkLevel(link, player.level()), link.pos());
        if (network == null || !network.isActive()) {
            player.displayClientMessage(Component.translatable("gui.piko.craft.offline").withStyle(ChatFormatting.RED), true);
            return Result.OFFLINE;
        }
        int max = template.getMaxStackSize();
        if (!network.extract(template, max, true).isEmpty()) {
            return take(player, found, network, template, max);
        }
        CraftKey key = CraftKey.of(template);
        boolean craftable = network.craftables().stream().anyMatch(stack -> CraftKey.of(stack).equals(key));
        if (!craftable) {
            return Result.MISSING; // comme le vanilla : rien, pas de message
        }
        if (!WirelessTerminalItem.openFrom(player, found.where())) {
            return Result.NO_REACH;
        }
        if (player.containerMenu instanceof TerminalMenu menu && found.where().equals(menu.terminalLocator())) {
            PacketDistributor.sendToPlayer(player, new OpenCraftPlanPayload(menu.containerId, key));
        }
        return Result.PLAN;
    }

    /** Aucun terminal n'atteint son reseau : le message rouge du premier relie (ou du premier tout court), comme le terminal simple. */
    private static Result refuse(ServerPlayer player) {
        WirelessTerminals.Found first = WirelessTerminals.find(player, stack -> WirelessTerminalItem.link(stack) != null);
        if (first == null) {
            first = WirelessTerminals.find(player);
        }
        if (first == null) {
            player.displayClientMessage(Component.translatable("message.piko.wireless.none"), true);
            return Result.NO_TERMINAL;
        }
        player.displayClientMessage(WirelessReach.message(WirelessReach.of(first.stack(), player)).copy().withStyle(ChatFormatting.RED), true);
        return Result.NO_REACH;
    }

    /**
     * La case est choisie avant que rien ne sorte : inventaire plein, le stock ne bouge pas. La pile prise (au plus une pile) va dans une
     * case vide, ou elle tient entiere.
     */
    private static Result take(ServerPlayer player, WirelessTerminals.Found found, StorageNetwork network, ItemStack template, int max) {
        Inventory inventory = player.getInventory();
        Placement placement = placement(inventory.selected, slot -> inventory.getItem(slot).isEmpty());
        if (placement == null) {
            player.displayClientMessage(Component.translatable("message.piko.wireless.pick.full").withStyle(ChatFormatting.RED), true);
            return Result.FULL;
        }
        ItemStack taken = network.extract(template, max, false);
        if (taken.isEmpty()) {
            return Result.MISSING; // le stock a change entre la simulation et le retrait : rien n'a bouge
        }
        if (placement.moveTo() >= 0) {
            inventory.setItem(placement.moveTo(), inventory.getItem(placement.selected()));
        }
        inventory.setItem(placement.selected(), taken);
        inventory.selected = placement.selected();
        ItemStack terminal = found.stack();
        int cost = WirelessReach.of(terminal, player).cost() * COST_TICKS;
        terminal.set(PikoDataComponents.ENERGY.get(), Math.max(0, WirelessTerminalItem.energy(terminal) - cost));
        // comme le choix de bloc du vanilla (handlePickItem) : les cases changees, puis la case choisie
        player.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, placement.selected(), inventory.getItem(placement.selected())));
        if (placement.moveTo() >= 0) {
            player.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, placement.moveTo(), inventory.getItem(placement.moveTo())));
        }
        player.connection.send(new ClientboundSetCarriedItemPacket(inventory.selected));
        return Result.TAKEN;
    }
}
